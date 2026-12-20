package com.tasri.calculator.media

import java.io.InputStream
import java.io.OutputStream

/** Android-free rules for importing a user-supplied font file (unit-tested on the JVM). */
object FontImportRules {

    /** Fonts larger than this are rejected (a typical UI font is 100 KB - 2 MB). */
    const val MAX_FONT_BYTES: Long = 15L * 1024 * 1024

    const val MAX_DISPLAY_NAME_LENGTH = 60
    const val FALLBACK_DISPLAY_NAME = "Custom font"

    private const val TAG_TRUETYPE = 0x00010000
    private const val TAG_OTTO = 0x4F54544F        // "OTTO"  OpenType with CFF outlines
    private const val TAG_TRUE = 0x74727565        // "true"  Apple TrueType
    private const val TAG_TTCF = 0x74746366        // "ttcf"  TrueType Collection

    /**
     * True if [header] (the first bytes of a file) starts with a TrueType / OpenType / Apple TrueType /
     * TrueType Collection signature. Checked *before* the file is handed to the platform font parser, so
     * arbitrary files (images, WOFF, HTML, ...) never reach native code.
     */
    fun looksLikeFont(header: ByteArray): Boolean {
        if (header.size < 4) return false
        val tag = ((header[0].toInt() and 0xff) shl 24) or ((header[1].toInt() and 0xff) shl 16) or
            ((header[2].toInt() and 0xff) shl 8) or (header[3].toInt() and 0xff)
        return tag == TAG_TRUETYPE || tag == TAG_OTTO || tag == TAG_TRUE || tag == TAG_TTCF
    }

    /**
     * Copies [input] to [output], stopping as soon as more than [limitBytes] have been read (the size reported
     * by a content provider can be missing or wrong, so the limit is enforced on the actual stream).
     * Returns the number of bytes copied, or -1 if the limit was exceeded (the output is then incomplete).
     */
    fun copyWithLimit(input: InputStream, output: OutputStream, limitBytes: Long): Long {
        val buffer = ByteArray(16 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) return total
            total += read
            if (total > limitBytes) return -1
            output.write(buffer, 0, read)
        }
    }

    /** A short, single-line, user-presentable name from a file name: no path, no extension, no control chars. */
    fun cleanDisplayName(raw: String?): String {
        if (raw == null) return FALLBACK_DISPLAY_NAME
        var name = raw.substringAfterLast('/').substringAfterLast('\\')
        val lower = name.lowercase()
        for (extension in listOf(".ttf", ".otf", ".ttc", ".otc")) {
            if (lower.endsWith(extension)) {
                name = name.dropLast(extension.length)
                break
            }
        }
        name = buildString {
            for (ch in name) append(if (ch.isISOControl() || ch.isWhitespace()) ' ' else ch)
        }.trim().replace(Regex(" {2,}"), " ")
        if (name.length > MAX_DISPLAY_NAME_LENGTH) name = name.take(MAX_DISPLAY_NAME_LENGTH).trimEnd()
        return name.ifBlank { FALLBACK_DISPLAY_NAME }
    }
}
