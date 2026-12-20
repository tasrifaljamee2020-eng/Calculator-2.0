package com.tasri.calculator.media

import java.io.ByteArrayOutputStream
import java.io.File
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Uses tiny synthetic sfnt fonts built in memory, so no font binaries are needed in the repo. */
class FontFileInspectorTest {

    private val created = ArrayList<File>()

    @After fun cleanUp() {
        created.forEach { it.delete() }
    }

    // ---------------------------------------------------------------- synthetic font builder

    private fun ByteArrayOutputStream.u16(v: Int) { write(v shr 8); write(v) }
    private fun ByteArrayOutputStream.u32(v: Long) { write((v shr 24).toInt()); write((v shr 16).toInt()); write((v shr 8).toInt()); write(v.toInt()) }

    private class Segment(val start: Int, val end: Int, val delta: Int = 0, val glyphs: IntArray? = null)

    private fun format4(segments: List<Segment>): ByteArray {
        val all = segments + Segment(0xFFFF, 0xFFFF, delta = 1)         // mandatory terminator
        val n = all.size
        val glyphArray = ArrayList<Int>()
        val rangeOffsets = IntArray(n)
        all.forEachIndexed { i, s ->
            if (s.glyphs != null) {
                rangeOffsets[i] = (n - i) * 2 + glyphArray.size * 2
                glyphArray.addAll(s.glyphs.toList())
            }
        }
        val out = ByteArrayOutputStream()
        out.u16(4)
        out.u16(16 + 8 * n + glyphArray.size * 2)
        out.u16(0)
        out.u16(n * 2); out.u16(0); out.u16(0); out.u16(0)
        all.forEach { out.u16(it.end) }
        out.u16(0)
        all.forEach { out.u16(it.start) }
        all.forEach { out.u16(it.delta and 0xFFFF) }
        rangeOffsets.forEach { out.u16(it) }
        glyphArray.forEach { out.u16(it) }
        return out.toByteArray()
    }

    private fun single(cp: Int, glyph: Int) = Segment(cp, cp, delta = glyph - cp)

    private class Group(val start: Long, val end: Long, val startGlyph: Long)

    private fun format12(groups: List<Group>): ByteArray {
        val out = ByteArrayOutputStream()
        out.u16(12); out.u16(0)
        out.u32(16L + 12L * groups.size)
        out.u32(0)
        out.u32(groups.size.toLong())
        groups.forEach { out.u32(it.start); out.u32(it.end); out.u32(it.startGlyph) }
        return out.toByteArray()
    }

    private class Subtable(val platform: Int, val encoding: Int, val data: ByteArray)

    private fun cmap(vararg subtables: Subtable): ByteArray {
        val out = ByteArrayOutputStream()
        out.u16(0)
        out.u16(subtables.size)
        var offset = 4L + 8L * subtables.size
        subtables.forEach { out.u16(it.platform); out.u16(it.encoding); out.u32(offset); offset += it.data.size }
        subtables.forEach { out.write(it.data) }
        return out.toByteArray()
    }

    /** sfnt with the given tables. [base] is where the table directory starts (0, or 16 inside a collection). */
    private fun font(tables: List<Pair<String, ByteArray>>, signature: Long = 0x00010000L, base: Int = 0): ByteArray {
        val sorted = tables.sortedBy { it.first }
        val out = ByteArrayOutputStream()
        out.u32(signature)
        out.u16(sorted.size); out.u16(0); out.u16(0); out.u16(0)
        var offset = base + 12L + 16L * sorted.size
        val padded = sorted.map { (_, data) -> data + ByteArray((4 - data.size % 4) % 4) }
        sorted.forEachIndexed { i, (tag, data) ->
            out.write(tag.toByteArray(Charsets.US_ASCII))
            out.u32(0)
            out.u32(offset)
            out.u32(data.size.toLong())
            offset += padded[i].size
        }
        padded.forEach { out.write(it) }
        return out.toByteArray()
    }

    private fun simpleFont(cmapTable: ByteArray, signature: Long = 0x00010000L) =
        font(listOf("cmap" to cmapTable, "head" to ByteArray(54)), signature)

    private fun file(bytes: ByteArray): File {
        val f = File.createTempFile("font-test", ".ttf")
        f.writeBytes(bytes)
        created += f
        return f
    }

    private val math = intArrayOf(0x00F7, 0x00D7, 0x2212, 0x221A, 0x03C0)   // ÷ × − √ π

    private val bmpSubtable = format4(
        listOf(single(0x00D7, 1), single(0x00F7, 2), single(0x03C0, 3), single(0x2212, 4), single(0x221A, 5))
    )

    // ---------------------------------------------------------------- coverage

    @Test fun format4FontWithAllMathSymbols() {
        val result = FontFileInspector.inspect(file(simpleFont(cmap(Subtable(3, 1, bmpSubtable)))), math)
        assertTrue(result.isUsableFont)
        assertArrayEquals(booleanArrayOf(true, true, true, true, true), result.coverage)
    }

    @Test fun missingSymbolsAreReportedPerCodePoint() {
        val partial = format4(listOf(single(0x00D7, 1), single(0x00F7, 2), single(0x03C0, 3)))   // no −, no √
        val result = FontFileInspector.inspect(file(simpleFont(cmap(Subtable(3, 1, partial)))), math)
        assertTrue(result.isUsableFont)
        assertArrayEquals(booleanArrayOf(true, true, false, false, true), result.coverage)
    }

    @Test fun asciiOnlyFontHasNoMathSymbols() {
        val ascii = format4(listOf(Segment(0x20, 0x7E, delta = 1 - 0x20)))
        val result = FontFileInspector.inspect(file(simpleFont(cmap(Subtable(3, 1, ascii)))), math)
        assertArrayEquals(booleanArrayOf(false, false, false, false, false), result.coverage)
        assertArrayEquals(booleanArrayOf(true, true), FontFileInspector.inspect(file(simpleFont(cmap(Subtable(3, 1, ascii)))), intArrayOf(0x41, 0x7A)).coverage)
    }

    @Test fun format4SegmentWithGlyphIdArray() {
        // 0x2210..0x2214: glyph ids 0 (missing), 7, 0 (missing), 9, 10
        val ranged = format4(listOf(Segment(0x2210, 0x2214, delta = 0, glyphs = intArrayOf(0, 7, 0, 9, 10))))
        val probes = intArrayOf(0x2210, 0x2211, 0x2212, 0x2213, 0x2214, 0x220F, 0x2215)
        val result = FontFileInspector.inspect(file(simpleFont(cmap(Subtable(3, 1, ranged)))), probes)
        assertArrayEquals(booleanArrayOf(false, true, false, true, true, false, false), result.coverage)
    }

    @Test fun format4GlyphIdArrayWithDeltaAppliesTheDelta() {
        // raw glyph 5 + delta (-5) = 0 -> missing; raw 6 + delta (-5) = 1 -> present
        val ranged = format4(listOf(Segment(0x2212, 0x2213, delta = -5, glyphs = intArrayOf(5, 6))))
        val result = FontFileInspector.inspect(file(simpleFont(cmap(Subtable(3, 1, ranged)))), intArrayOf(0x2212, 0x2213))
        assertArrayEquals(booleanArrayOf(false, true), result.coverage)
    }

    @Test fun format4TerminatorSegmentIsNotACharacter() {
        val result = FontFileInspector.inspect(file(simpleFont(cmap(Subtable(3, 1, bmpSubtable)))), intArrayOf(0xFFFF, 0x10000, -1))
        assertArrayEquals(booleanArrayOf(false, false, false), result.coverage)
    }

    @Test fun format12FontIncludingAstralCharacters() {
        // cmap format 12 requires groups sorted by start code (as every real font has them).
        val full = format12(listOf(Group(0x00D7, 0x00D7, 1), Group(0x00F7, 0x00F7, 2), Group(0x03C0, 0x03C0, 5),
            Group(0x2212, 0x2212, 3), Group(0x221A, 0x221A, 4), Group(0x1D7D8, 0x1D7E1, 100)))
        val sorted = FontFileInspector.inspect(file(simpleFont(cmap(Subtable(3, 10, full)))),
            intArrayOf(0x00F7, 0x221A, 0x1D7D8, 0x1D7E1, 0x1D7E2, 0x1D7D7, 0x41))
        assertArrayEquals(booleanArrayOf(true, true, true, true, false, false, false), sorted.coverage)
    }

    @Test fun format12GlyphZeroIsMissing() {
        val groups = format12(listOf(Group(0x2212, 0x2213, 0)))     // maps 2212 -> glyph 0 (.notdef), 2213 -> glyph 1
        val result = FontFileInspector.inspect(file(simpleFont(cmap(Subtable(3, 10, groups)))), intArrayOf(0x2212, 0x2213))
        assertArrayEquals(booleanArrayOf(false, true), result.coverage)
    }

    @Test fun anyUnicodeSubtableCounts() {
        val onlyDivide = format4(listOf(single(0x00F7, 2)))
        val rest = format12(listOf(Group(0x221A, 0x221A, 1)))
        val result = FontFileInspector.inspect(file(simpleFont(cmap(Subtable(0, 3, onlyDivide), Subtable(3, 10, rest)))), intArrayOf(0x00F7, 0x221A, 0x00D7))
        assertArrayEquals(booleanArrayOf(true, true, false), result.coverage)
    }

    @Test fun macOnlyCmapGivesUndeterminedCoverageButStillAUsableFont() {
        val result = FontFileInspector.inspect(file(simpleFont(cmap(Subtable(1, 0, bmpSubtable)))), math)
        assertTrue(result.isUsableFont)
        assertNull(result.coverage)
    }

    @Test fun openTypeAndAppleSignaturesAreAccepted() {
        val table = cmap(Subtable(3, 1, bmpSubtable))
        assertTrue(FontFileInspector.inspect(file(simpleFont(table, signature = 0x4F54544FL)), math).isUsableFont)   // OTTO
        assertTrue(FontFileInspector.inspect(file(simpleFont(table, signature = 0x74727565L)), math).isUsableFont)   // true
    }

    @Test fun trueTypeCollectionUsesTheFirstFont() {
        val inner = font(listOf("cmap" to cmap(Subtable(3, 1, bmpSubtable)), "head" to ByteArray(54)), base = 16)
        val header = ByteArrayOutputStream().apply { u32(0x74746366L); u32(0x00010000L); u32(1); u32(16) }.toByteArray()
        val result = FontFileInspector.inspect(file(header + inner), math)
        assertTrue(result.isUsableFont)
        assertArrayEquals(booleanArrayOf(true, true, true, true, true), result.coverage)
    }

    // ---------------------------------------------------------------- rejection

    @Test fun nonFontFilesAreRejected() {
        val samples = listOf(
            ByteArray(0),
            ByteArray(11),
            "wOFF".toByteArray() + ByteArray(100),
            byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47) + ByteArray(100),
            "<html><body>not a font</body></html>".toByteArray(),
            ByteArray(500) { 0x41 }
        )
        for (bytes in samples) {
            val result = FontFileInspector.inspect(file(bytes), math)
            assertFalse(result.isUsableFont)
            assertNull(result.coverage)
        }
    }

    @Test fun fontWithoutCmapIsRejected() {
        val noCmap = font(listOf("head" to ByteArray(54), "name" to ByteArray(20)))
        assertFalse(FontFileInspector.inspect(file(noCmap), math).isUsableFont)
    }

    @Test fun tableOutsideTheFileIsRejected() {
        val good = simpleFont(cmap(Subtable(3, 1, bmpSubtable)))
        assertFalse(FontFileInspector.inspect(file(good.copyOf(good.size - 40)), math).isUsableFont)   // truncated download
        assertFalse(FontFileInspector.inspect(file(good.copyOf(30)), math).isUsableFont)
    }

    @Test fun absurdTableCountIsRejected() {
        val bytes = ByteArrayOutputStream().apply { u32(0x00010000L); u16(60_000); u16(0); u16(0); u16(0) }.toByteArray() + ByteArray(64)
        assertFalse(FontFileInspector.inspect(file(bytes), math).isUsableFont)
    }

    @Test fun missingFileIsRejectedNotThrown() {
        assertFalse(FontFileInspector.inspect(File("/definitely/not/here.ttf"), math).isUsableFont)
    }

    @Test fun collectionWithBadOffsetIsRejected() {
        val header = ByteArrayOutputStream().apply { u32(0x74746366L); u32(0x00010000L); u32(1); u32(0x7FFFFFF0L) }.toByteArray()
        assertFalse(FontFileInspector.inspect(file(header + ByteArray(64)), math).isUsableFont)
    }

    // ---------------------------------------------------------------- raw cmap parsing

    @Test fun truncatedOrGarbageCmapGivesNullInsteadOfCrashing() {
        val good = cmap(Subtable(3, 1, bmpSubtable))
        assertNotNull(FontFileInspector.cmapCoverage(good, math))
        for (cut in listOf(0, 1, 3, 5, 11, 12, 20, good.size - 10)) {
            assertNull("cut at $cut", FontFileInspector.cmapCoverage(good.copyOf(cut), math))
        }
        val random = java.util.Random(5)
        repeat(500) {
            val junk = ByteArray(random.nextInt(200)).also { random.nextBytes(it) }
            FontFileInspector.cmapCoverage(junk, math)                              // must never throw
        }
    }

    @Test fun huge12GroupCountIsRejectedSafely() {
        val liar = ByteArrayOutputStream().apply { u16(12); u16(0); u32(28); u32(0); u32(0x0FFFFFFFL); u32(0); u32(0); u32(0) }.toByteArray()
        assertNull(FontFileInspector.cmapCoverage(cmap(Subtable(3, 10, liar)), math))
    }

    @Test fun noCodePointsRequestedGivesAnEmptyAnswer() {
        val result = FontFileInspector.inspect(file(simpleFont(cmap(Subtable(3, 1, bmpSubtable)))), IntArray(0))
        assertTrue(result.isUsableFont)
        assertEquals(0, result.coverage?.size)
    }
}
