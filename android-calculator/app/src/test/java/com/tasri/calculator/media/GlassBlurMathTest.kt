package com.tasri.calculator.media

import java.util.Random
import kotlin.math.abs
import kotlin.math.max
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class GlassBlurMathTest {

    // ---------------------------------------------------------------- calculateInSampleSize

    @Test fun smallImagesAreNotSubsampled() {
        assertEquals(1, GlassBlurMath.calculateInSampleSize(800, 600, 1340))
        assertEquals(1, GlassBlurMath.calculateInSampleSize(1340, 1340, 1340))
        assertEquals(1, GlassBlurMath.calculateInSampleSize(2679, 2000, 1340))      // /2 would be 1339 < 1340
        assertEquals(1, GlassBlurMath.calculateInSampleSize(1, 1, 1340))
    }

    @Test fun typicalPhotoSizes() {
        assertEquals(2, GlassBlurMath.calculateInSampleSize(2680, 2000, 1340))      // exactly 2x
        assertEquals(2, GlassBlurMath.calculateInSampleSize(4000, 3000, 1340))      // 12 MP -> 2000x1500
        assertEquals(2, GlassBlurMath.calculateInSampleSize(4032, 3024, 1340))      // typical phone photo
        assertEquals(4, GlassBlurMath.calculateInSampleSize(8160, 6120, 1340))      // 50 MP -> 2040x1530
        assertEquals(4, GlassBlurMath.calculateInSampleSize(8000, 6000, 1340))
        assertEquals(16, GlassBlurMath.calculateInSampleSize(24000, 16000, 1340))
    }

    @Test fun orientationDoesNotMatter() {
        assertEquals(
            GlassBlurMath.calculateInSampleSize(4000, 3000, 1340),
            GlassBlurMath.calculateInSampleSize(3000, 4000, 1340)
        )
    }

    @Test fun panoramasUseTheLongSide() {
        assertEquals(8, GlassBlurMath.calculateInSampleSize(20000, 500, 1340))      // 2500 x 62
    }

    @Test fun invalidInputGivesOne() {
        assertEquals(1, GlassBlurMath.calculateInSampleSize(0, 100, 1340))
        assertEquals(1, GlassBlurMath.calculateInSampleSize(100, -5, 1340))
        assertEquals(1, GlassBlurMath.calculateInSampleSize(4000, 3000, 0))
        assertEquals(1, GlassBlurMath.calculateInSampleSize(4000, 3000, -1))
    }

    @Test fun hugeDimensionsDoNotOverflowOrLoopForever() {
        val sample = GlassBlurMath.calculateInSampleSize(Int.MAX_VALUE, Int.MAX_VALUE, 1)
        assertTrue(sample >= 1)
        assertEquals(1, Integer.bitCount(sample))
    }

    @Test fun sampleSizeIsAlwaysAPowerOfTwoAndKeepsEnoughPixels() {
        val random = Random(42)
        repeat(5_000) {
            val w = 1 + random.nextInt(30_000)
            val h = 1 + random.nextInt(30_000)
            val target = 1 + random.nextInt(3_000)
            val sample = GlassBlurMath.calculateInSampleSize(w, h, target)
            val longSide = max(w, h)
            assertEquals("$w x $h -> $target", 1, Integer.bitCount(sample))
            // Never decodes below the target (unless the image was smaller than the target to begin with)...
            assertTrue("$w x $h -> $target gave $sample", longSide / sample >= minOf(target, longSide))
            // ...and never decodes more than twice as large as needed (this is the memory guarantee).
            assertTrue("$w x $h -> $target gave $sample", longSide / sample < 2 * target || sample == 1)
        }
    }

    @Test fun decodedMemoryIsBoundedForWallpaperImport() {
        // Worst case for 1340: just under 2680 on the long side, 4:3 -> about 5.4 MP -> 21.5 MB as ARGB_8888.
        var worst = 0L
        for (longSide in 1..60_000 step 7) {
            val shortSide = longSide * 3 / 4 + 1
            val sample = GlassBlurMath.calculateInSampleSize(longSide, shortSide, 1340)
            val bytes = (longSide / sample).toLong() * (shortSide / sample) * 4
            worst = max(worst, bytes)
        }
        assertTrue("worst decoded size $worst bytes", worst < 24L * 1024 * 1024)
    }

    // ---------------------------------------------------------------- fitWithin

    @Test fun fitWithinNeverUpscales() {
        assertEquals(GlassBlurMath.Dimensions(300, 200), GlassBlurMath.fitWithin(300, 200, 1340))
        assertEquals(GlassBlurMath.Dimensions(1340, 900), GlassBlurMath.fitWithin(1340, 900, 1340))
    }

    @Test fun fitWithinScalesTheLongSide() {
        assertEquals(GlassBlurMath.Dimensions(1340, 1005), GlassBlurMath.fitWithin(2680, 2010, 1340))
        assertEquals(GlassBlurMath.Dimensions(1005, 1340), GlassBlurMath.fitWithin(2010, 2680, 1340))
        assertEquals(GlassBlurMath.Dimensions(360, 203), GlassBlurMath.fitWithin(1920, 1080, 360))   // 202.5 rounds half up
        assertEquals(GlassBlurMath.Dimensions(360, 360), GlassBlurMath.fitWithin(1000, 1000, 360))
    }

    @Test fun fitWithinKeepsSidesAtLeastOne() {
        assertEquals(GlassBlurMath.Dimensions(360, 1), GlassBlurMath.fitWithin(100_000, 10, 360))
        val d = GlassBlurMath.fitWithin(1, 100_000, 360)
        assertEquals(1, d.width)
        assertEquals(360, d.height)
    }

    @Test fun fitWithinPreservesAspectRatioClosely() {
        val random = Random(7)
        repeat(2_000) {
            val w = 1 + random.nextInt(20_000)
            val h = 1 + random.nextInt(20_000)
            val d = GlassBlurMath.fitWithin(w, h, 360)
            assertTrue(max(d.width, d.height) <= 360)
            if (max(w, h) > 360 && minOf(d.width, d.height) > 20) {
                val before = w.toDouble() / h
                val after = d.width.toDouble() / d.height
                assertEquals("$w x $h", before, after, before * 0.06)
            }
        }
    }

    // ---------------------------------------------------------------- EXIF

    @Test fun exifOrientationMapping() {
        fun t(o: Int) = GlassBlurMath.exifTransform(o)
        assertTrue(t(1).isIdentity)
        assertEquals(GlassBlurMath.ExifTransform(0f, true), t(2))
        assertEquals(GlassBlurMath.ExifTransform(180f, false), t(3))
        assertEquals(GlassBlurMath.ExifTransform(180f, true), t(4))
        assertEquals(GlassBlurMath.ExifTransform(90f, true), t(5))
        assertEquals(GlassBlurMath.ExifTransform(90f, false), t(6))
        assertEquals(GlassBlurMath.ExifTransform(270f, true), t(7))
        assertEquals(GlassBlurMath.ExifTransform(270f, false), t(8))
    }

    @Test fun unknownOrdersAreTreatedAsUpright() {
        for (o in listOf(0, 9, -1, 255, Int.MAX_VALUE)) assertTrue("$o", GlassBlurMath.exifTransform(o).isIdentity)
    }

    @Test fun onlyQuarterTurnsSwapDimensions() {
        val swapping = (1..8).filter { GlassBlurMath.exifTransform(it).swapsDimensions }
        assertEquals(listOf(5, 6, 7, 8), swapping)
    }

    // ---------------------------------------------------------------- radius

    @Test fun radiusIsClampedAndRounded() {
        assertEquals(18, GlassBlurMath.radiusFor(18f))
        assertEquals(18, GlassBlurMath.radiusFor(17.6f))
        assertEquals(0, GlassBlurMath.radiusFor(0f))
        assertEquals(0, GlassBlurMath.radiusFor(-5f))
        assertEquals(0, GlassBlurMath.radiusFor(Float.NaN))
        assertEquals(GlassBlurMath.MAX_BLUR_RADIUS, GlassBlurMath.radiusFor(1_000_000f))
        assertEquals(GlassBlurMath.MAX_BLUR_RADIUS, GlassBlurMath.radiusFor(Float.POSITIVE_INFINITY))
        assertEquals(0, GlassBlurMath.radiusFor(Float.NEGATIVE_INFINITY))
    }

    // ---------------------------------------------------------------- stackBlurPixels

    private fun argb(a: Int, r: Int, g: Int, b: Int) = (a shl 24) or (r shl 16) or (g shl 8) or b
    private fun red(p: Int) = (p shr 16) and 0xff
    private fun green(p: Int) = (p shr 8) and 0xff
    private fun blue(p: Int) = p and 0xff

    private fun randomImage(w: Int, h: Int, seed: Long, alpha: Boolean = false): IntArray {
        val random = Random(seed)
        return IntArray(w * h) { argb(if (alpha) random.nextInt(256) else 255, random.nextInt(256), random.nextInt(256), random.nextInt(256)) }
    }

    /** Straight-from-the-definition separable triangular blur with edge clamping and per-pass integer division. */
    private fun referenceBlur(pixels: IntArray, w: Int, h: Int, radius: Int): IntArray {
        val r1 = radius + 1
        val divsum = r1 * r1
        val shifts = intArrayOf(16, 8, 0)
        val horizontal = Array(3) { IntArray(w * h) }
        for (y in 0 until h) for (x in 0 until w) for (c in 0 until 3) {
            var sum = 0
            for (i in -radius..radius) {
                val xx = (x + i).coerceIn(0, w - 1)
                sum += (r1 - abs(i)) * ((pixels[y * w + xx] shr shifts[c]) and 0xff)
            }
            horizontal[c][y * w + x] = sum / divsum
        }
        val out = IntArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            var packed = pixels[y * w + x] and (0xFF shl 24)
            for (c in 0 until 3) {
                var sum = 0
                for (i in -radius..radius) {
                    val yy = (y + i).coerceIn(0, h - 1)
                    sum += (r1 - abs(i)) * horizontal[c][yy * w + x]
                }
                packed = packed or ((sum / divsum) shl shifts[c])
            }
            out[y * w + x] = packed
        }
        return out
    }

    @Test fun radiusZeroOrNegativeChangesNothing() {
        val image = randomImage(17, 11, 1)
        for (radius in listOf(0, -1, -100)) {
            val copy = image.copyOf()
            GlassBlurMath.stackBlurPixels(copy, 17, 11, radius)
            assertArrayEquals("radius $radius", image, copy)
        }
    }

    @Test fun uniformImagesStayExactlyUniform() {
        for (radius in listOf(1, 2, 5, 18, 40, 50)) for ((w, h) in listOf(1 to 1, 7 to 3, 30 to 20, 3 to 40)) {
            val color = argb(255, 12, 200, 99)
            val image = IntArray(w * h) { color }
            GlassBlurMath.stackBlurPixels(image, w, h, radius)
            assertTrue("radius $radius ${w}x$h", image.all { it == color })
        }
    }

    @Test fun matchesTheDefinitionExactly() {
        val sizes = listOf(1 to 1, 1 to 9, 9 to 1, 2 to 2, 5 to 7, 16 to 16, 31 to 17, 64 to 48)
        for ((w, h) in sizes) for (radius in listOf(1, 2, 3, 7, 18, 33)) {
            val image = randomImage(w, h, seed = (w * 1000 + h * 10 + radius).toLong())
            val expected = referenceBlur(image, w, h, radius)
            val actual = image.copyOf()
            GlassBlurMath.stackBlurPixels(actual, w, h, radius)
            assertArrayEquals("${w}x$h radius $radius", expected, actual)
        }
    }

    @Test fun radiusLargerThanTheImageStillWorks() {
        val image = randomImage(4, 3, 99)
        val expected = referenceBlur(image, 4, 3, 25)
        val actual = image.copyOf()
        GlassBlurMath.stackBlurPixels(actual, 4, 3, 25)
        assertArrayEquals(expected, actual)
    }

    @Test fun alphaIsPreserved() {
        val image = randomImage(20, 12, 5, alpha = true)
        val alphas = image.map { it ushr 24 }
        GlassBlurMath.stackBlurPixels(image, 20, 12, 6)
        assertEquals(alphas, image.map { it ushr 24 })
    }

    @Test fun radiusIsClampedToTheMaximum() {
        val image = randomImage(60, 40, 3)
        val atMax = image.copyOf()
        val beyond = image.copyOf()
        GlassBlurMath.stackBlurPixels(atMax, 60, 40, GlassBlurMath.MAX_BLUR_RADIUS)
        GlassBlurMath.stackBlurPixels(beyond, 60, 40, 1_000_000)
        assertArrayEquals(atMax, beyond)
    }

    @Test fun anImpulseSpreadsSymmetricallyAndMonotonically() {
        val w = 41
        val h = 41
        val image = IntArray(w * h) { argb(255, 0, 0, 0) }
        image[20 * w + 20] = argb(255, 255, 255, 255)
        GlassBlurMath.stackBlurPixels(image, w, h, 8)

        val centre = red(image[20 * w + 20])
        assertTrue(centre in 1..255)
        for (d in 0..12) {
            // 4-fold symmetry around the impulse
            val east = red(image[20 * w + 20 + d])
            assertEquals(east, red(image[20 * w + 20 - d]))
            assertEquals(east, red(image[(20 + d) * w + 20]))
            assertEquals(east, red(image[(20 - d) * w + 20]))
            // non-increasing away from the centre, and exactly zero outside the kernel
            if (d > 0) assertTrue(east <= red(image[20 * w + 20 + d - 1]))
            if (d > 8) assertEquals(0, east)
        }
        // channels stay identical for a grey impulse
        assertTrue(image.all { red(it) == green(it) && green(it) == blue(it) })
    }

    @Test fun blurringConservesBrightnessApproximately() {
        val w = 64
        val h = 64
        val image = IntArray(w * h) { argb(255, 0, 0, 0) }
        for (y in 24 until 40) for (x in 24 until 40) image[y * w + x] = argb(255, 255, 255, 255)
        val before = image.sumOf { red(it).toLong() }
        GlassBlurMath.stackBlurPixels(image, w, h, 6)
        val after = image.sumOf { red(it).toLong() }
        assertTrue("before $before after $after", after <= before)              // integer division only rounds down
        assertTrue("before $before after $after", after >= before * 98 / 100)   // ...and loses well under 2%
    }

    @Test fun blurringFlattensDetail() {
        val w = 32
        val h = 32
        val checker = IntArray(w * h) { if ((it % w + it / w) % 2 == 0) argb(255, 255, 255, 255) else argb(255, 0, 0, 0) }
        GlassBlurMath.stackBlurPixels(checker, w, h, 4)
        val interior = (8 until 24).flatMap { y -> (8 until 24).map { x -> red(checker[y * w + x]) } }
        assertTrue("min ${interior.min()} max ${interior.max()}", interior.all { it in 100..155 })
    }

    @Test fun isDeterministicAndOnlyTouchesTheImageArea() {
        val image = randomImage(10, 10, 8)
        val padded = image.copyOf(120) .also { for (i in 100 until 120) it[i] = 0x12345678 }
        val a = image.copyOf()
        val b = image.copyOf()
        GlassBlurMath.stackBlurPixels(a, 10, 10, 3)
        GlassBlurMath.stackBlurPixels(b, 10, 10, 3)
        assertArrayEquals(a, b)
        GlassBlurMath.stackBlurPixels(padded, 10, 10, 3)
        for (i in 100 until 120) assertEquals(0x12345678, padded[i])           // extra array space untouched
        assertArrayEquals(a, padded.copyOf(100))
    }

    @Test fun rejectsBadArguments() {
        for ((pixels, w, h) in listOf(Triple(IntArray(10), 0, 5), Triple(IntArray(10), 5, 0), Triple(IntArray(10), 4, 4))) {
            try {
                GlassBlurMath.stackBlurPixels(pixels, w, h, 3)
                fail("expected IllegalArgumentException for ${w}x$h with ${pixels.size} pixels")
            } catch (expected: IllegalArgumentException) {
            }
        }
    }

    @Test fun workingSizeBlurIsFast() {
        // Not a benchmark, just a guard against an accidental O(n * radius) or allocation-heavy regression.
        val w = 360
        val h = 640
        val image = randomImage(w, h, 11)
        GlassBlurMath.stackBlurPixels(image.copyOf(), w, h, 18)                // warm-up
        val start = System.nanoTime()
        repeat(5) { GlassBlurMath.stackBlurPixels(image.copyOf(), w, h, 18) }
        val millisPerBlur = (System.nanoTime() - start) / 5 / 1_000_000.0
        assertTrue("360x640 radius 18 took $millisPerBlur ms", millisPerBlur < 250.0)
    }

    // ---------------------------------------------------------------- dither

    @Test fun ditherIsDeterministicSmallAndKeepsAlpha() {
        val base = IntArray(1000) { argb(200, 100, 150, 50) }
        val a = base.copyOf()
        val b = base.copyOf()
        GlassBlurMath.addDither(a, seed = 1)
        GlassBlurMath.addDither(b, seed = 1)
        assertArrayEquals(a, b)
        assertTrue(a.all { (it ushr 24) == 200 })
        assertTrue(a.all { abs(red(it) - 100) <= 1 && abs(green(it) - 150) <= 1 && abs(blue(it) - 50) <= 1 })
        assertTrue("some pixels must change", a.any { it != base[0] })
        val c = base.copyOf()
        GlassBlurMath.addDither(c, seed = 2)
        assertFalse(a.contentEquals(c))
    }

    @Test fun ditherStaysInRangeAtTheExtremes() {
        val black = IntArray(500) { argb(255, 0, 0, 0) }
        val white = IntArray(500) { argb(255, 255, 255, 255) }
        GlassBlurMath.addDither(black)
        GlassBlurMath.addDither(white)
        assertTrue(black.all { red(it) in 0..1 && blue(it) in 0..1 })
        assertTrue(white.all { red(it) in 254..255 && blue(it) in 254..255 })
    }

    @Test fun ditherSeedZeroDoesNotGetStuck() {
        val pixels = IntArray(200) { argb(255, 128, 128, 128) }
        GlassBlurMath.addDither(pixels, seed = 0)
        assertNotEquals(setOf(argb(255, 128, 128, 128)), pixels.toSet())
    }
}
