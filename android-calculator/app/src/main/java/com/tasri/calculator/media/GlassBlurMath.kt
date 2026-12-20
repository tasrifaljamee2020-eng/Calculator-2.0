package com.tasri.calculator.media

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Android-free image maths for the Vibrant Glass backdrop, so it runs (and is unit-tested) on the plain JVM.
 * [GlassBackdropEngine] is the thin Android layer on top of this.
 *
 * Everything works on raw `IntArray` ARGB pixels (the format of `Bitmap.getPixels`) and never allocates more
 * than a few small working arrays: a 360x640 blur needs about 3 MB in total.
 */
object GlassBlurMath {

    /** Hard ceiling for the blur radius in pixels (the UI limit is lower; this protects against bad input). */
    const val MAX_BLUR_RADIUS = 50

    // ------------------------------------------------------------------------------------------
    // Decoding helpers
    // ------------------------------------------------------------------------------------------

    /**
     * The `BitmapFactory.Options.inSampleSize` to use so that a [width] x [height] image is decoded at the
     * smallest size that is still **at least** [maxDimension] on its longer side (so it can be scaled *down*
     * to exactly [maxDimension] afterwards without losing sharpness).
     *
     * Always a power of two (what the decoders really honour). Examples with `maxDimension = 1340`:
     * a 12 MP photo (4000x3000) -> 2 (decoded 2000x1500 = 12 MB), a 50 MP photo (8160x6120) -> 4
     * (2040x1530 = 12.5 MB), anything up to 2679 px on its long side -> 1.
     * The decoded long side is therefore always below `2 * maxDimension`, which bounds memory.
     */
    fun calculateInSampleSize(width: Int, height: Int, maxDimension: Int): Int {
        if (width <= 0 || height <= 0 || maxDimension <= 0) return 1
        val longSide = max(width, height)
        var sample = 1
        while (sample < (1 shl 30) && longSide / (sample * 2) >= maxDimension) sample *= 2
        return sample
    }

    data class Dimensions(val width: Int, val height: Int)

    /** Scales [width] x [height] down (never up) so the longer side is at most [maxDimension]; sides stay >= 1. */
    fun fitWithin(width: Int, height: Int, maxDimension: Int): Dimensions {
        if (width <= 0 || height <= 0 || maxDimension <= 0) return Dimensions(max(width, 1), max(height, 1))
        val longSide = max(width, height)
        if (longSide <= maxDimension) return Dimensions(width, height)
        fun scaled(side: Int) = max(1, ((side.toLong() * maxDimension + longSide / 2) / longSide).toInt())
        return Dimensions(scaled(width), scaled(height))
    }

    /**
     * How to turn an image with a given EXIF orientation upright: rotate clockwise by [rotationDegrees] first,
     * then mirror left-right if [mirrorHorizontally].
     */
    data class ExifTransform(val rotationDegrees: Float, val mirrorHorizontally: Boolean) {
        val swapsDimensions: Boolean get() = rotationDegrees == 90f || rotationDegrees == 270f
        val isIdentity: Boolean get() = rotationDegrees == 0f && !mirrorHorizontally
    }

    /** Maps an EXIF orientation value (1..8, `ExifInterface.TAG_ORIENTATION`) to its [ExifTransform]. */
    fun exifTransform(orientation: Int): ExifTransform = when (orientation) {
        2 -> ExifTransform(0f, true)          // mirrored
        3 -> ExifTransform(180f, false)
        4 -> ExifTransform(180f, true)        // flipped vertically
        5 -> ExifTransform(90f, true)         // transpose
        6 -> ExifTransform(90f, false)        // typical portrait photo
        7 -> ExifTransform(270f, true)        // transverse
        8 -> ExifTransform(270f, false)
        else -> ExifTransform(0f, false)      // 1 = normal, 0 = undefined, anything else = ignore
    }

    // ------------------------------------------------------------------------------------------
    // Blur
    // ------------------------------------------------------------------------------------------

    /** A UI blur value (any float, including NaN) as a safe integer pixel radius in `0..MAX_BLUR_RADIUS`. */
    fun radiusFor(blur: Float): Int =
        if (blur.isNaN()) 0 else blur.coerceIn(0f, MAX_BLUR_RADIUS.toFloat()).roundToInt()

    /**
     * Integer StackBlur (Mario Klingemann's algorithm), in place on ARGB [pixels] of size [width] x [height].
     *
     * Cost is O(width x height) regardless of [radius]. The result equals two separable passes (horizontal,
     * then vertical) of a triangular kernel with weights `(radius + 1 - |i|)` for `i in -radius..radius`,
     * edge pixels clamped, each pass integer-divided by `(radius + 1)^2`. A uniform image is therefore left
     * exactly unchanged. Alpha is preserved. [radius] is clamped to `0..MAX_BLUR_RADIUS`; 0 is a no-op.
     * No lookup tables, no per-pixel allocation, no RenderScript / AGSL, so it works on every API level.
     */
    fun stackBlurPixels(pixels: IntArray, width: Int, height: Int, radius: Int) {
        require(width > 0 && height > 0) { "empty image" }
        require(pixels.size >= width * height) { "pixel array too small" }
        val rad = radius.coerceIn(0, MAX_BLUR_RADIUS)
        if (rad < 1) return

        val wm = width - 1
        val hm = height - 1
        val wh = width * height
        val div = rad + rad + 1
        val r1 = rad + 1
        val divsum = r1 * r1

        val rr = IntArray(wh)
        val gg = IntArray(wh)
        val bb = IntArray(wh)
        val vmin = IntArray(max(width, height))
        val stackR = IntArray(div)
        val stackG = IntArray(div)
        val stackB = IntArray(div)

        // ---- horizontal pass: pixels -> rr/gg/bb
        var yw = 0
        var yi = 0
        for (y in 0 until height) {
            var rInSum = 0; var gInSum = 0; var bInSum = 0
            var rOutSum = 0; var gOutSum = 0; var bOutSum = 0
            var rSum = 0; var gSum = 0; var bSum = 0
            for (i in -rad..rad) {
                val p = pixels[yi + min(wm, max(i, 0))]
                val si = i + rad
                val pr = (p shr 16) and 0xff
                val pg = (p shr 8) and 0xff
                val pb = p and 0xff
                stackR[si] = pr; stackG[si] = pg; stackB[si] = pb
                val weight = r1 - abs(i)
                rSum += pr * weight; gSum += pg * weight; bSum += pb * weight
                if (i > 0) {
                    rInSum += pr; gInSum += pg; bInSum += pb
                } else {
                    rOutSum += pr; gOutSum += pg; bOutSum += pb
                }
            }
            var sp = rad
            for (x in 0 until width) {
                rr[yi] = rSum / divsum
                gg[yi] = gSum / divsum
                bb[yi] = bSum / divsum

                rSum -= rOutSum; gSum -= gOutSum; bSum -= bOutSum

                val outIndex = (sp - rad + div) % div
                rOutSum -= stackR[outIndex]; gOutSum -= stackG[outIndex]; bOutSum -= stackB[outIndex]

                if (y == 0) vmin[x] = min(x + rad + 1, wm)
                val p = pixels[yw + vmin[x]]
                val pr = (p shr 16) and 0xff
                val pg = (p shr 8) and 0xff
                val pb = p and 0xff
                stackR[outIndex] = pr; stackG[outIndex] = pg; stackB[outIndex] = pb

                rInSum += pr; gInSum += pg; bInSum += pb
                rSum += rInSum; gSum += gInSum; bSum += bInSum

                sp = (sp + 1) % div
                rOutSum += stackR[sp]; gOutSum += stackG[sp]; bOutSum += stackB[sp]
                rInSum -= stackR[sp]; gInSum -= stackG[sp]; bInSum -= stackB[sp]
                yi++
            }
            yw += width
        }

        // ---- vertical pass: rr/gg/bb -> pixels
        for (x in 0 until width) {
            var rInSum = 0; var gInSum = 0; var bInSum = 0
            var rOutSum = 0; var gOutSum = 0; var bOutSum = 0
            var rSum = 0; var gSum = 0; var bSum = 0
            var yp = -rad * width
            for (i in -rad..rad) {
                yi = max(0, yp) + x
                val si = i + rad
                stackR[si] = rr[yi]; stackG[si] = gg[yi]; stackB[si] = bb[yi]
                val weight = r1 - abs(i)
                rSum += rr[yi] * weight; gSum += gg[yi] * weight; bSum += bb[yi] * weight
                if (i > 0) {
                    rInSum += stackR[si]; gInSum += stackG[si]; bInSum += stackB[si]
                } else {
                    rOutSum += stackR[si]; gOutSum += stackG[si]; bOutSum += stackB[si]
                }
                if (i < hm) yp += width
            }
            yi = x
            var sp = rad
            for (y in 0 until height) {
                pixels[yi] = (pixels[yi] and ALPHA_MASK) or
                    ((rSum / divsum) shl 16) or ((gSum / divsum) shl 8) or (bSum / divsum)

                rSum -= rOutSum; gSum -= gOutSum; bSum -= bOutSum

                val outIndex = (sp - rad + div) % div
                rOutSum -= stackR[outIndex]; gOutSum -= stackG[outIndex]; bOutSum -= stackB[outIndex]

                if (x == 0) vmin[y] = min(y + r1, hm) * width
                val p = x + vmin[y]
                stackR[outIndex] = rr[p]; stackG[outIndex] = gg[p]; stackB[outIndex] = bb[p]

                rInSum += stackR[outIndex]; gInSum += stackG[outIndex]; bInSum += stackB[outIndex]
                rSum += rInSum; gSum += gInSum; bSum += bInSum

                sp = (sp + 1) % div
                rOutSum += stackR[sp]; gOutSum += stackG[sp]; bOutSum += stackB[sp]
                rInSum -= stackR[sp]; gInSum -= stackG[sp]; bInSum -= stackB[sp]
                yi += width
            }
        }
    }

    // ------------------------------------------------------------------------------------------
    // Dither
    // ------------------------------------------------------------------------------------------

    /**
     * Adds deterministic +-1 level noise to the RGB channels (alpha untouched). Smooth dark gradients such as
     * the procedural aurora show visible 8-bit banding without it. Same [seed] -> same result.
     */
    fun addDither(pixels: IntArray, seed: Int = 0x2545F491) {
        var state = if (seed == 0) 0x2545F491 else seed
        for (i in pixels.indices) {
            state = state xor (state shl 13)
            state = state xor (state ushr 17)
            state = state xor (state shl 5)
            val p = pixels[i]
            val noise = (state ushr 28) % 3 - 1                 // -1, 0, +1
            val r = (((p shr 16) and 0xff) + noise).coerceIn(0, 255)
            val g = (((p shr 8) and 0xff) + noise).coerceIn(0, 255)
            val b = ((p and 0xff) + noise).coerceIn(0, 255)
            pixels[i] = (p and ALPHA_MASK) or (r shl 16) or (g shl 8) or b
        }
    }

    private const val ALPHA_MASK = -0x1000000     // 0xFF000000
}
