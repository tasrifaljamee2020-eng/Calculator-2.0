package com.tasri.calculator.media

import android.content.ComponentCallbacks2
import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.ImageDecoder
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import com.tasri.calculator.GlassLimits
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Collections
import java.util.WeakHashMap
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/**
 * Everything behind the Vibrant Glass backdrop, with a hard memory budget (built for a 3 GB tablet):
 *
 *  - [importWallpaper]: SAF `Uri` -> bounded decode -> EXIF-upright -> max 1340 px -> `filesDir/custom_wallpaper.jpg`.
 *    No storage permission is needed: the picker grants one-shot read access to the chosen `Uri`.
 *  - [generateDefaultAuroraBitmap]: a procedural indigo / periwinkle / magenta aurora (no bundled images).
 *  - [loadSharpBackdrop]: the custom wallpaper (RGB_565, half the RAM) if present, else the aurora.
 *  - [buildFrostedBackdrop]: a small (max 360 px) saturated + StackBlur-ed copy. For bitmaps that came from
 *    [loadSharpBackdrop] the result is also kept in `cacheDir`, so a later cold start only decodes a small JPEG.
 *  - [onTrimMemory] / [trimGeneration]: tells the UI to drop and reload its bitmaps.
 *
 * [buildFrostedBackdrop] (CPU + small file I/O), [stackBlur] and [generateDefaultAuroraBitmap] are blocking:
 * call them off the main thread.
 */
object GlassBackdropEngine {

    const val WALLPAPER_FILE_NAME = "custom_wallpaper.jpg"
    const val WALLPAPER_MAX_DIMENSION = 1340
    const val FROSTED_MAX_DIMENSION = 360
    const val JPEG_QUALITY = 90

    private const val MAX_DECODE_ATTEMPTS = 3
    private const val MAX_SOURCE_DIMENSION = 4096               // pixel-bomb guard, per side
    private const val MAX_SOURCE_PIXELS = 16_777_216L           // and in total (4096 x 4096)
    private const val MAX_AURORA_SIDE = 2048

    private const val FROSTED_CACHE_FILE_NAME = "frosted_cache.jpg"
    private const val FROSTED_KEY_FILE_NAME = "frosted_cache.key"
    private const val FROSTED_JPEG_QUALITY = 95
    private const val FROSTED_CACHE_VERSION = 1                 // bump when the blur or aurora look changes

    /** Which image each sharp bitmap came from. Weak keys: this never keeps a bitmap alive. */
    private val sourceKeys: MutableMap<Bitmap, String> = Collections.synchronizedMap(WeakHashMap<Bitmap, String>())

    @Volatile
    private var cacheDirectory: File? = null
    private val frostedCacheLock = Any()

    private val _trimGeneration = MutableStateFlow(0L)

    /** Increments when the UI should drop its bitmaps and load them again. */
    val trimGeneration: StateFlow<Long> = _trimGeneration.asStateFlow()

    /** Signals only: disk state is untouched, and bitmaps are never recycled while the UI may still draw them. */
    @Suppress("DEPRECATION")        // RUNNING_CRITICAL is no longer delivered on API 34+
    fun onTrimMemory(level: Int) {
        if (level == ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN ||
            level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL
        ) {
            _trimGeneration.update { it + 1 }
        }
    }

    fun wallpaperFile(context: Context): File = File(context.filesDir, WALLPAPER_FILE_NAME)

    fun hasWallpaper(context: Context): Boolean = wallpaperFile(context).isFile

    // ------------------------------------------------------------------------------------------
    // Wallpaper import / clear
    // ------------------------------------------------------------------------------------------

    /**
     * Imports the image behind [uri] as the custom wallpaper. Returns false (and leaves any existing wallpaper
     * untouched) if the image cannot be read, decoded or saved, or if either side exceeds 4096 px. Never throws,
     * never allocates a full-size bitmap: accepted photos are decoded at a reduced size.
     */
    suspend fun importWallpaper(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO + NonCancellable) {
        try {
            val appCtx = context.applicationContext
            if (importWithImageDecoder(appCtx, uri)) true else importWallpaperBlocking(appCtx, uri)
        } catch (e: Exception) {
            false                       // IOException, SecurityException, IllegalArgumentException, ...
        } catch (e: OutOfMemoryError) {
            false
        }
    }

    /** Deletes the custom wallpaper; the UI should then also clear `hasCustomWallpaper` and bump the version. */
    fun clearWallpaper(context: Context) {
        wallpaperFile(context).delete()
        File(context.filesDir, "$WALLPAPER_FILE_NAME.tmp").delete()
        synchronized(frostedCacheLock) {
            File(context.cacheDir, FROSTED_KEY_FILE_NAME).delete()
            File(context.cacheDir, FROSTED_CACHE_FILE_NAME).delete()
        }
    }

    private fun isOversized(width: Int, height: Int): Boolean =
        width > MAX_SOURCE_DIMENSION || height > MAX_SOURCE_DIMENSION ||
            width.toLong() * height > MAX_SOURCE_PIXELS

    private fun importWithImageDecoder(context: Context, uri: Uri): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        var decoded: Bitmap? = null
        var opaque: Bitmap? = null
        return try {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            decoded = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val w = info.size.width
                val h = info.size.height
                if (w > 0 && h > 0) {
                    // Runs on the header, before any pixel memory is allocated.
                    if (isOversized(w, h)) {
                        throw IllegalArgumentException("Image too large")
                    }
                    val fit = GlassBlurMath.fitWithin(w, h, WALLPAPER_MAX_DIMENSION)
                    decoder.setTargetSize(fit.width, fit.height)
                }
            }
            opaque = if (decoded.hasAlpha()) {
                Bitmap.createBitmap(decoded.width, decoded.height, Bitmap.Config.ARGB_8888).also {
                    val canvas = Canvas(it)
                    canvas.drawColor(Color.BLACK)
                    canvas.drawBitmap(decoded, 0f, 0f, null)
                }
            } else {
                decoded
            }
            val destination = wallpaperFile(context)
            val staging = File(context.filesDir, "$WALLPAPER_FILE_NAME.tmp")
            val written = FileOutputStream(staging).use { out ->
                opaque.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            }
            if (!written || !staging.renameTo(destination)) {
                staging.delete()
                false
            } else {
                true
            }
        } catch (e: Exception) {
            false
        } catch (e: OutOfMemoryError) {
            false
        } finally {
            decoded?.recycleQuietly()
            if (opaque !== decoded) opaque?.recycleQuietly()
        }
    }

    private fun importWallpaperBlocking(context: Context, uri: Uri): Boolean {
        val resolver = context.contentResolver

        // 1) Bounds only: no pixels are allocated.
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) } ?: Unit
        val sourceWidth = bounds.outWidth
        val sourceHeight = bounds.outHeight
        if (sourceWidth <= 0 || sourceHeight <= 0) return false
        if (isOversized(sourceWidth, sourceHeight)) return false

        // 2) Orientation (platform ExifInterface, API 24+: no extra dependency).
        val transform = GlassBlurMath.exifTransform(readExifOrientation(resolver, uri))

        // 3) Decode at a power-of-two sample size; on OOM retry at half the size again.
        var sampleSize = GlassBlurMath.calculateInSampleSize(sourceWidth, sourceHeight, WALLPAPER_MAX_DIMENSION)
        var decoded: Bitmap? = null
        var attempts = 0
        while (decoded == null && attempts < MAX_DECODE_ATTEMPTS) {
            try {
                decoded = decodeSampled(resolver, uri, sampleSize) ?: return false
            } catch (e: OutOfMemoryError) {
                sampleSize *= 2
                attempts++
            }
        }
        val source = decoded ?: return false

        var oriented: Bitmap? = null
        var opaque: Bitmap? = null
        try {
            // 4) Upright + scale to max 1340 px in ONE pass (one extra allocation of at most ~7 MB).
            val rotatedWidth = if (transform.swapsDimensions) source.height else source.width
            val rotatedHeight = if (transform.swapsDimensions) source.width else source.height
            val target = GlassBlurMath.fitWithin(rotatedWidth, rotatedHeight, WALLPAPER_MAX_DIMENSION)
            val scale = target.width.toFloat() / rotatedWidth
            val needsWork = !transform.isIdentity || target.width != rotatedWidth || target.height != rotatedHeight
            oriented = if (needsWork) {
                val matrix = Matrix().apply {
                    if (transform.rotationDegrees != 0f) postRotate(transform.rotationDegrees)
                    if (transform.mirrorHorizontally) postScale(-1f, 1f)
                    if (scale != 1f) postScale(scale, scale)
                }
                Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
            } else {
                source
            }

            // 5) JPEG has no alpha: flatten transparent PNG/WebP onto black instead of getting garbage.
            opaque = if (oriented.hasAlpha()) {
                Bitmap.createBitmap(oriented.width, oriented.height, Bitmap.Config.ARGB_8888).also {
                    val canvas = Canvas(it)
                    canvas.drawColor(Color.BLACK)
                    canvas.drawBitmap(oriented, 0f, 0f, null)
                }
            } else {
                oriented
            }

            // 6) Write to a temp file, then replace the real file in one atomic rename.
            val destination = wallpaperFile(context)
            val staging = File(context.filesDir, "$WALLPAPER_FILE_NAME.tmp")
            val written = try {
                FileOutputStream(staging).use { out -> opaque.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out) }
            } catch (e: IOException) {
                false
            }
            if (!written || !staging.renameTo(destination)) {
                staging.delete()
                return false
            }
            return true
        } finally {
            val all = listOfNotNull(source, oriented, opaque)
            for (bitmap in all.distinct()) bitmap.recycleQuietly()
        }
    }

    private fun decodeSampled(resolver: ContentResolver, uri: Uri, sampleSize: Int): Bitmap? {
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    }

    private fun readExifOrientation(resolver: ContentResolver, uri: Uri): Int = try {
        resolver.openInputStream(uri)?.use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL
    } catch (e: Exception) {
        ExifInterface.ORIENTATION_NORMAL                     // PNG, WebP, unreadable metadata: assume upright
    }

    // ------------------------------------------------------------------------------------------
    // Procedural aurora
    // ------------------------------------------------------------------------------------------

    private class AuroraLayer(
        val cx: Float, val cy: Float,          // centre, as a fraction of width / height
        val radius: Float,                     // as a fraction of width
        val stretchY: Float, val rotation: Float,
        val rgb: Int, val alpha: Float
    )

    private val AURORA_BASE_COLORS = intArrayOf(0xFF090620.toInt(), 0xFF120B4A.toInt(), 0xFF1F0C3F.toInt())
    private val AURORA_BASE_STOPS = floatArrayOf(0f, 0.55f, 1f)
    private const val AURORA_MID_ALPHA = 0.34f

    private val AURORA_LAYERS = listOf(
        AuroraLayer(0.16f, 0.10f, 0.80f, 1.45f, 20f, 0x7E8BFF, 0.95f),    // periwinkle, top-left
        AuroraLayer(0.94f, 0.34f, 0.70f, 1.70f, -24f, 0xD94BD0, 0.85f),   // soft magenta, right
        AuroraLayer(0.22f, 0.58f, 0.72f, 1.35f, 38f, 0x4B36F0, 0.90f),    // electric indigo, centre-left
        AuroraLayer(0.80f, 0.90f, 0.62f, 1.30f, -14f, 0xFF7FB2, 0.70f),   // rose, bottom-right
        AuroraLayer(0.04f, 0.92f, 0.50f, 1.45f, 26f, 0x3FD0FF, 0.42f)     // cyan hint, bottom-left
    )

    /**
     * A smooth aurora drawn with gradients only. Stays ARGB_8888 because dark gradients band in RGB_565.
     * A touch of dither noise hides 8-bit banding.
     */
    fun generateDefaultAuroraBitmap(width: Int = 360, height: Int = 640): Bitmap {
        val w = width.coerceIn(2, MAX_AURORA_SIDE)
        val h = height.coerceIn(2, MAX_AURORA_SIDE)
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)

        paint.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), AURORA_BASE_COLORS, AURORA_BASE_STOPS, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)

        for (layer in AURORA_LAYERS) {
            val cx = layer.cx * w
            val cy = layer.cy * h
            val radius = layer.radius * w
            val alpha = (layer.alpha * 255f).roundToInt()
            val colors = intArrayOf(
                (alpha shl 24) or layer.rgb,
                ((alpha * AURORA_MID_ALPHA).roundToInt() shl 24) or layer.rgb,
                layer.rgb                                               // alpha 0: fades to nothing, hue unchanged
            )
            paint.shader = RadialGradient(cx, cy, radius, colors, floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
            canvas.save()
            canvas.rotate(layer.rotation, cx, cy)
            canvas.scale(1f, layer.stretchY, cx, cy)
            canvas.drawRect(cx - radius, cy - radius, cx + radius, cy + radius, paint)
            canvas.restore()
        }

        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        GlassBlurMath.addDither(pixels)
        bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
        bitmap.setHasAlpha(false)
        return bitmap
    }

    // ------------------------------------------------------------------------------------------
    // Frosted (pre-blurred, saturated) backdrop
    // ------------------------------------------------------------------------------------------

    /**
     * A small frosted copy of [source]: long side at most 360 px, saturation multiplied by [vibrancy], then
     * StackBlur-ed with [blurRadius] (both clamped to [GlassLimits]). Served from the disk cache when [source]
     * came from [loadSharpBackdrop] and nothing relevant changed. [source] is never modified or recycled.
     */
    fun buildFrostedBackdrop(source: Bitmap, blurRadius: Float, vibrancy: Float): Bitmap {
        require(!source.isRecycled) { "source bitmap is recycled" }
        val saturation = GlassLimits.clamp(vibrancy, GlassLimits.VIBRANCY, GlassLimits.DEFAULT_VIBRANCY)
        val radius = GlassBlurMath.radiusFor(
            GlassLimits.clamp(blurRadius, GlassLimits.BLUR_RADIUS, GlassLimits.DEFAULT_BLUR_RADIUS)
        )
        val dir = cacheDirectory
        val key = sourceKeys[source]?.let { "$FROSTED_CACHE_VERSION|$it|$radius|$saturation" }
        if (dir != null && key != null) {
            readFrostedCache(dir, key)?.let { return it }
        }

        val safeSource = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && source.config == Bitmap.Config.HARDWARE) {
            source.copy(Bitmap.Config.ARGB_8888, false) ?: throw IllegalArgumentException("cannot read hardware bitmap")
        } else {
            source
        }
        try {
            val size = GlassBlurMath.fitWithin(safeSource.width, safeSource.height, FROSTED_MAX_DIMENSION)
            val out = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(saturation) })
            }
            Canvas(out).drawBitmap(safeSource, null, Rect(0, 0, size.width, size.height), paint)
            stackBlur(out, radius)
            if (dir != null && key != null) writeFrostedCache(dir, key, out)
            return out
        } finally {
            if (safeSource !== source) safeSource.recycleQuietly()
        }
    }

    private fun readFrostedCache(dir: File, key: String): Bitmap? = synchronized(frostedCacheLock) {
        try {
            val keyFile = File(dir, FROSTED_KEY_FILE_NAME)
            if (!keyFile.isFile || keyFile.readText() != key) {
                null
            } else {
                val options = BitmapFactory.Options().apply {
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                    inMutable = true
                }
                BitmapFactory.decodeFile(File(dir, FROSTED_CACHE_FILE_NAME).path, options)
            }
        } catch (e: Exception) {
            null
        } catch (e: OutOfMemoryError) {
            null
        }
    }

    /** The old key is removed first and the new one written last, so a key never describes the wrong image. */
    private fun writeFrostedCache(dir: File, key: String, bitmap: Bitmap) {
        synchronized(frostedCacheLock) {
            val image = File(dir, FROSTED_CACHE_FILE_NAME)
            val keyFile = File(dir, FROSTED_KEY_FILE_NAME)
            val imageTmp = File(dir, "$FROSTED_CACHE_FILE_NAME.tmp")
            val keyTmp = File(dir, "$FROSTED_KEY_FILE_NAME.tmp")
            try {
                keyFile.delete()
                val written = FileOutputStream(imageTmp).use {
                    bitmap.compress(Bitmap.CompressFormat.JPEG, FROSTED_JPEG_QUALITY, it)
                }
                if (written && imageTmp.renameTo(image)) {
                    keyTmp.writeText(key)
                    keyTmp.renameTo(keyFile)
                }
            } catch (e: Exception) {
                // The cache is optional: the next start simply blurs again.
            } finally {
                imageTmp.delete()
                keyTmp.delete()
            }
        }
    }

    /** Blurs [bitmap] in place (it must be mutable). Radius is clamped to 0..[GlassBlurMath.MAX_BLUR_RADIUS]. */
    fun stackBlur(bitmap: Bitmap, radius: Int) {
        require(bitmap.isMutable) { "bitmap must be mutable" }
        val r = radius.coerceIn(0, GlassBlurMath.MAX_BLUR_RADIUS)
        if (r < 1) return
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        GlassBlurMath.stackBlurPixels(pixels, w, h, r)
        bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
    }

    // ------------------------------------------------------------------------------------------
    // Sharp backdrop
    // ------------------------------------------------------------------------------------------

    /**
     * The sharp backdrop, with its long side at most [maxPx]: the custom wallpaper if one is imported and
     * readable, otherwise the procedural aurora.
     */
    suspend fun loadSharpBackdrop(context: Context, maxPx: Int = 1080): Bitmap = withContext(Dispatchers.IO) {
        val limit = maxPx.coerceIn(64, MAX_AURORA_SIDE)
        cacheDirectory = context.applicationContext.cacheDir
        val file = wallpaperFile(context)
        val stamp = "wallpaper:${file.lastModified()}:${file.length()}"   // taken before decoding
        val wallpaper = loadWallpaperOrNull(file, limit)
        if (wallpaper != null) {
            sourceKeys[wallpaper] = "$stamp:${wallpaper.width}x${wallpaper.height}"
            wallpaper
        } else {
            val longSide = min(limit, 960)                       // a smooth gradient needs no more pixels
            generateDefaultAuroraBitmap(width = max(2, longSide * 9 / 16), height = longSide).also {
                sourceKeys[it] = "aurora:${it.width}x${it.height}"
            }
        }
    }

    private fun loadWallpaperOrNull(file: File, limit: Int): Bitmap? {
        if (!file.isFile) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = GlassBlurMath.calculateInSampleSize(bounds.outWidth, bounds.outHeight, limit)
        var target = limit
        repeat(MAX_DECODE_ATTEMPTS) {
            try {
                return decodeOpaque(file, sampleSize, target)
            } catch (e: OutOfMemoryError) {
                sampleSize *= 2                                  // retry at half scale
                target /= 2
            } catch (e: Exception) {
                return null
            }
        }
        return null
    }

    private fun decodeOpaque(file: File, sampleSize: Int, limit: Int): Bitmap? {
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        val decoded = BitmapFactory.decodeFile(file.path, options) ?: return null
        val fit = GlassBlurMath.fitWithin(decoded.width, decoded.height, limit)
        if (fit.width == decoded.width && fit.height == decoded.height) return decoded
        try {
            val scaled = Bitmap.createBitmap(fit.width, fit.height, Bitmap.Config.RGB_565)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
            Canvas(scaled).drawBitmap(decoded, null, Rect(0, 0, fit.width, fit.height), paint)
            return scaled
        } finally {
            decoded.recycleQuietly()
        }
    }

    private fun Bitmap.recycleQuietly() {
        try {
            if (!isRecycled) recycle()
        } catch (e: Exception) {
            // nothing useful to do
        }
    }
}
