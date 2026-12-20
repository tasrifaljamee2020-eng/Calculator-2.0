package com.tasri.calculator.media

import java.io.File
import java.io.IOException
import java.io.RandomAccessFile

/**
 * Reads just enough of an sfnt font file (TrueType / OpenType / TrueType Collection) to answer two questions
 * without loading the whole file or trusting the platform font stack:
 *
 *  1. is it structurally a usable font (valid table directory, a `cmap` table inside the file)?
 *  2. does the font **itself** contain given Unicode characters (looked up in its `cmap`)?
 *
 * Question 2 cannot be answered with `Paint.hasGlyph`: on Android 8-9, `Typeface.createFromFile` appends the
 * system fallback fonts, so `hasGlyph("\u00F7")` is true for almost any font even if the font has no such glyph.
 *
 * Supports `cmap` formats 4 (BMP) and 12 (full Unicode) for Unicode platform subtables, which covers
 * practically every font in the wild. Pure `java.io`, so it is unit-tested on the JVM.
 */
object FontFileInspector {

    /**
     * [isUsableFont] false means: not a valid font file. [coverage] has one entry per requested code point
     * (true = the font has a glyph for it) or is null if the `cmap` uses only formats this reader does not know.
     */
    class Inspection(val isUsableFont: Boolean, val coverage: BooleanArray?) {
        override fun equals(other: Any?): Boolean =
            other is Inspection && isUsableFont == other.isUsableFont && coverage.contentEquals(other.coverage)

        override fun hashCode(): Int = 31 * isUsableFont.hashCode() + (coverage?.contentHashCode() ?: 0)
        override fun toString(): String = "Inspection(isUsableFont=$isUsableFont, coverage=${coverage?.contentToString()})"
    }

    private val NOT_A_FONT = Inspection(isUsableFont = false, coverage = null)

    private const val TAG_CMAP = 0x636D6170           // "cmap"
    private const val MAX_TABLES = 512
    private const val MAX_CMAP_BYTES = 4 * 1024 * 1024

    private class Table(val offset: Long, val length: Long)

    fun inspect(file: File, codePoints: IntArray): Inspection {
        return try {
            RandomAccessFile(file, "r").use { raf -> inspect(raf, raf.length(), codePoints) }
        } catch (e: IOException) {
            NOT_A_FONT
        } catch (e: RuntimeException) {
            NOT_A_FONT
        }
    }

    private fun inspect(raf: RandomAccessFile, fileLength: Long, codePoints: IntArray): Inspection {
        if (fileLength < 12) return NOT_A_FONT
        var directoryOffset = 0L

        val first = ByteArray(16)
        raf.seek(0)
        raf.readFully(first, 0, 12)
        if (!FontImportRules.looksLikeFont(first)) return NOT_A_FONT
        if (u32(first, 0) == 0x74746366L) {                     // "ttcf": use the first font of the collection
            val numFonts = u32(first, 8)
            if (numFonts < 1 || numFonts > 1024 || fileLength < 16) return NOT_A_FONT
            raf.seek(12)
            raf.readFully(first, 12, 4)
            directoryOffset = u32(first, 12)
        }

        val tables = readTableDirectory(raf, directoryOffset, fileLength) ?: return NOT_A_FONT
        val cmap = tables[TAG_CMAP] ?: return NOT_A_FONT
        if (cmap.length < 4 || cmap.length > MAX_CMAP_BYTES) return NOT_A_FONT

        val bytes = ByteArray(cmap.length.toInt())
        raf.seek(cmap.offset)
        raf.readFully(bytes)
        return Inspection(isUsableFont = true, coverage = cmapCoverage(bytes, codePoints))
    }

    private fun readTableDirectory(raf: RandomAccessFile, offset: Long, fileLength: Long): Map<Int, Table>? {
        if (offset < 0 || offset + 12 > fileLength) return null
        val header = ByteArray(12)
        raf.seek(offset)
        raf.readFully(header)
        if (!FontImportRules.looksLikeFont(header) || u32(header, 0) == 0x74746366L) return null
        val numTables = u16(header, 4)
        if (numTables < 1 || numTables > MAX_TABLES) return null
        if (offset + 12 + 16L * numTables > fileLength) return null

        val directory = ByteArray(16 * numTables)
        raf.readFully(directory)
        val tables = HashMap<Int, Table>()
        for (i in 0 until numTables) {
            val base = 16 * i
            val tag = u32(directory, base).toInt()
            val tableOffset = u32(directory, base + 8)
            val tableLength = u32(directory, base + 12)
            if (tableOffset + tableLength > fileLength) return null     // table outside the file: corrupt
            tables[tag] = Table(tableOffset, tableLength)
        }
        return tables
    }

    /**
     * For each of [codePoints]: does this raw `cmap` table map it to a glyph (other than .notdef)?
     * Returns null if no Unicode subtable in a known format is present or the table is malformed.
     */
    fun cmapCoverage(cmap: ByteArray, codePoints: IntArray): BooleanArray? {
        return try {
            val numSubtables = u16(cmap, 2)
            val unicodeSubtables = ArrayList<Int>()
            for (i in 0 until numSubtables) {
                val record = 4 + 8 * i
                val platform = u16(cmap, record)
                val encoding = u16(cmap, record + 2)
                val offset = u32(cmap, record + 4)
                val isUnicode = platform == 0 || (platform == 3 && (encoding == 1 || encoding == 10))
                if (isUnicode && offset < cmap.size) unicodeSubtables.add(offset.toInt())
            }
            val result = BooleanArray(codePoints.size)
            var understood = false
            for (offset in unicodeSubtables) {
                val format = u16(cmap, offset)
                if (format != 4 && format != 12) continue
                understood = true
                for (i in codePoints.indices) {
                    if (result[i]) continue
                    result[i] = if (format == 4) format4Has(cmap, offset, codePoints[i])
                    else format12Has(cmap, offset, codePoints[i])
                }
            }
            if (understood) result else null
        } catch (e: IndexOutOfBoundsException) {
            null                                        // truncated / malformed table
        }
    }

    private fun format4Has(cmap: ByteArray, offset: Int, cp: Int): Boolean {
        if (cp < 0 || cp > 0xFFFF) return false
        val segCountX2 = u16(cmap, offset + 6)
        val endCodes = offset + 14
        val startCodes = endCodes + segCountX2 + 2
        val idDeltas = startCodes + segCountX2
        val idRangeOffsets = idDeltas + segCountX2
        for (i in 0 until segCountX2 / 2) {
            if (cp > u16(cmap, endCodes + 2 * i)) continue          // segments are sorted by end code
            if (cp < u16(cmap, startCodes + 2 * i)) return false
            val delta = u16(cmap, idDeltas + 2 * i)
            val rangeOffset = u16(cmap, idRangeOffsets + 2 * i)
            val glyph = if (rangeOffset == 0) {
                (cp + delta) and 0xFFFF
            } else {
                val address = idRangeOffsets + 2 * i + rangeOffset + 2 * (cp - u16(cmap, startCodes + 2 * i))
                val raw = u16(cmap, address)
                if (raw == 0) 0 else (raw + delta) and 0xFFFF
            }
            return glyph != 0
        }
        return false
    }

    private fun format12Has(cmap: ByteArray, offset: Int, cp: Int): Boolean {
        val numGroups = u32(cmap, offset + 12)
        if (numGroups < 0 || offset + 16L + 12L * numGroups > cmap.size) throw IndexOutOfBoundsException()
        var lo = 0L
        var hi = numGroups - 1
        while (lo <= hi) {                                           // groups are sorted by start code
            val mid = (lo + hi) ushr 1
            val group = offset + 16 + 12 * mid.toInt()
            val start = u32(cmap, group)
            val end = u32(cmap, group + 4)
            when {
                cp < start -> hi = mid - 1
                cp > end -> lo = mid + 1
                else -> return u32(cmap, group + 8) + (cp - start) != 0L
            }
        }
        return false
    }

    private fun u16(b: ByteArray, at: Int): Int {
        if (at < 0 || at + 2 > b.size) throw IndexOutOfBoundsException()
        return ((b[at].toInt() and 0xff) shl 8) or (b[at + 1].toInt() and 0xff)
    }

    private fun u32(b: ByteArray, at: Int): Long {
        if (at < 0 || at + 4 > b.size) throw IndexOutOfBoundsException()
        return ((b[at].toLong() and 0xff) shl 24) or ((b[at + 1].toLong() and 0xff) shl 16) or
            ((b[at + 2].toLong() and 0xff) shl 8) or (b[at + 3].toLong() and 0xff)
    }
}
