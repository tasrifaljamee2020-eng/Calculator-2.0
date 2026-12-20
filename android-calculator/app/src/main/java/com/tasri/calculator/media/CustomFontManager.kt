package com.tasri.calculator.media

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Outcome of [CustomFontManager.importFont]. */
sealed interface ImportFontResult {
    /**
     * [displayName] is clean and short enough to store in the settings. [supportsMathSymbols] is true only if the
     * font itself has glyphs for `÷ × − √ π`; if false the font still works, those symbols just come from the
     * system font (which looks inconsistent), so the UI may want to show a hint.
     */
    data class Success(val displayName: String, val supportsMathSymbols: Boolean) : ImportFontResult

    data class Error(val reason: String) : ImportFontResult
}

/**
 * One optional user font (`.ttf` / `.otf`), stored as `filesDir/custom_font.ttf`.
 *
 * Safe by construction: no storage permission (the document picker grants read access to one `Uri`, which is
 * copied immediately); the copy is capped at 15 MB on the real stream; the file signature and `cmap` table are
 * checked in plain Kotlin *before* the platform font parser sees the file; and the installed font is replaced
 * atomically, so a failed import never destroys the previous font.
 */
object CustomFontManager {

    const val FONT_FILE_NAME = "custom_font.ttf"
    private const val IMPORT_TEMP_NAME = "font_import.tmp"

    /** ÷ × − √ π: what the keypad needs. */
    private val MATH_PROBES = intArrayOf(0x00F7, 0x00D7, 0x2212, 0x221A, 0x03C0)

    fun fontFile(context: Context): File = File(context.filesDir, FONT_FILE_NAME)

    fun hasCustomFont(context: Context): Boolean = fontFile(context).isFile

    /**
     * Validates and installs the font behind [uri]. Never throws. On success, store the returned name in the
     * settings together with a new `customFontVersion` (e.g. `System.currentTimeMillis()`).
     */
    suspend fun importFont(context: Context, uri: Uri): ImportFontResult = withContext(Dispatchers.IO) {
        try {
            importFontBlocking(context.applicationContext, uri)
        } catch (e: SecurityException) {
            ImportFontResult.Error("No permission to read that file")
        } catch (e: IOException) {
            ImportFontResult.Error("Could not read the file")
        } catch (e: OutOfMemoryError) {
            ImportFontResult.Error("Not enough memory to load this font")
        } catch (e: RuntimeException) {
            ImportFontResult.Error("This file is not a usable font")
        }
    }

    private fun importFontBlocking(context: Context, uri: Uri): ImportFontResult {
        val resolver = context.contentResolver

        // 1) Name and (advisory) size from the provider.
        var rawName: String? = null
        var reportedSize = -1L
        try {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIndex >= 0 && !cursor.isNull(nameIndex)) rawName = cursor.getString(nameIndex)
                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) reportedSize = cursor.getLong(sizeIndex)
                }
            }
        } catch (e: RuntimeException) {
            // Some providers refuse query(); the stream itself is still checked below.
        }
        if (reportedSize > FontImportRules.MAX_FONT_BYTES) return ImportFontResult.Error(TOO_LARGE)

        val temp = File(context.cacheDir, IMPORT_TEMP_NAME)
        temp.delete()
        try {
            // 2) Stream to a temp file, enforcing the limit on the bytes actually read.
            val copied = resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(temp).use { output -> FontImportRules.copyWithLimit(input, output, FontImportRules.MAX_FONT_BYTES) }
            } ?: return ImportFontResult.Error("Could not open the file")
            if (copied < 0) return ImportFontResult.Error(TOO_LARGE)
            if (copied < 12) return ImportFontResult.Error("The file is empty or not a font")

            // 3) Signature and structure, in plain Kotlin.
            val header = ByteArray(4)
            FileInputStream(temp).use { it.read(header) }
            if (!FontImportRules.looksLikeFont(header)) {
                return ImportFontResult.Error("Not a TrueType/OpenType font (.ttf or .otf)")
            }
            val inspection = FontFileInspector.inspect(temp, MATH_PROBES)
            if (!inspection.isUsableFont) return ImportFontResult.Error("This font file is damaged or unsupported")

            // 4) Let the platform parse it once, as the final proof that it really loads.
            val typeface = try {
                Typeface.createFromFile(temp)
            } catch (e: RuntimeException) {
                return ImportFontResult.Error("Android could not load this font")
            }
            if (typeface == Typeface.DEFAULT) return ImportFontResult.Error("Android could not load this font")

            val supportsMath = inspection.coverage?.all { it } ?: paintSaysMathIsSupported(typeface)

            // 5) Replace the installed font atomically.
            if (!install(context, temp)) return ImportFontResult.Error("Could not save the font")
            cached = null
            return ImportFontResult.Success(FontImportRules.cleanDisplayName(rawName), supportsMath)
        } finally {
            temp.delete()
        }
    }

    /**
     * Last-resort check, only used when the font's `cmap` is in a format [FontFileInspector] does not read.
     * Unreliable on Android 8-9 (system fallback fonts are appended to the typeface), so it can only over-report.
     */
    private fun paintSaysMathIsSupported(typeface: Typeface): Boolean {
        val paint = Paint().apply { this.typeface = typeface }
        return MATH_PROBES.all { paint.hasGlyph(String(Character.toChars(it))) }
    }

    private fun install(context: Context, temp: File): Boolean {
        val destination = fontFile(context)
        try {
            Files.move(temp.toPath(), destination.toPath(), StandardCopyOption.ATOMIC_MOVE)
            return true
        } catch (e: IOException) {
            // Different file systems: stage inside filesDir, then rename within it.
        } catch (e: UnsupportedOperationException) {
        }
        val staging = File(context.filesDir, "$FONT_FILE_NAME.tmp")
        return try {
            temp.copyTo(staging, overwrite = true)
            if (staging.renameTo(destination)) true else { staging.delete(); false }
        } catch (e: IOException) {
            staging.delete()
            false
        }
    }

    // ------------------------------------------------------------------------------------------
    // Loading / clearing
    // ------------------------------------------------------------------------------------------

    private class CachedTypeface(val lastModified: Long, val length: Long, val typeface: Typeface)

    @Volatile
    private var cached: CachedTypeface? = null

    /**
     * The installed custom font, or null if there is none (or it no longer loads). Parsed once and cached until
     * the file changes. Call from a background thread the first time.
     */
    fun loadCustomTypeface(context: Context): Typeface? {
        val file = fontFile(context)
        if (!file.isFile) {
            cached = null
            return null
        }
        val modified = file.lastModified()
        val length = file.length()
        cached?.let { if (it.lastModified == modified && it.length == length) return it.typeface }
        return try {
            Typeface.createFromFile(file).also { cached = CachedTypeface(modified, length, it) }
        } catch (e: RuntimeException) {
            null
        }
    }

    /** Removes the custom font; the UI should then also clear `customFontName` and bump `customFontVersion`. */
    fun clearCustomFont(context: Context) {
        cached = null
        fontFile(context).delete()
        File(context.filesDir, "$FONT_FILE_NAME.tmp").delete()
        File(context.cacheDir, IMPORT_TEMP_NAME).delete()
    }

    private const val TOO_LARGE = "Font is larger than 15 MB"
}
