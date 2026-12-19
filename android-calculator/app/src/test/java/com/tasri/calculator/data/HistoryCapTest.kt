package com.tasri.calculator.data

import com.tasri.calculator.HistoryEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryCapTest {

    /** Newest first, like the real list: ids count down from [count]. */
    private fun entries(count: Int) = (count downTo 1).map { HistoryEntry(it.toLong(), "$it+1", "${it + 1}", it * 1000L) }

    @Test fun capIsOneHundred() {
        assertEquals(100, HistoryCodec.MAX_ENTRIES)
    }

    @Test fun encodeKeepsOnlyTheNewestHundred() {
        val encoded = HistoryCodec.encode(entries(250))
        assertEquals(100, encoded.lines().size)
        val back = HistoryCodec.decode(encoded)
        assertEquals(100, back.size)
        assertEquals(250L, back.first().id)                    // newest kept
        assertEquals(151L, back.last().id)                     // oldest kept; 150 and older dropped
    }

    @Test fun decodeParsesAtMostTheNewestHundredOfAnOversizedFile() {
        // A file written by an older/buggy version with 5000 entries (bypassing the encoder cap).
        val oversized = entries(5000).joinToString("\n") { "${it.id}\t${it.timestampMillis}\t${it.expression}\t${it.result}" }
        val decoded = HistoryCodec.decode(oversized)
        assertEquals(100, decoded.size)
        assertEquals(5000L, decoded.first().id)
        assertEquals(4901L, decoded.last().id)
    }

    @Test fun decodeStopsParsingOnceTheCapIsReached() {
        // Anything after the 100th valid line is never looked at, so garbage there cannot hurt (or cost) anything.
        val valid = HistoryCodec.encode(entries(100))
        val raw = valid + "\n" + "garbage line\n".repeat(100_000)
        assertEquals(100, HistoryCodec.decode(raw).size)
    }

    @Test fun corruptLinesDoNotCountTowardsTheCap() {
        val lines = ArrayList<String>()
        for (e in entries(120)) {
            lines += "not a valid line"
            lines += HistoryCodec.encode(listOf(e))
        }
        val decoded = HistoryCodec.decode(lines.joinToString("\n"))
        assertEquals(100, decoded.size)
        assertEquals(120L, decoded.first().id)
        assertEquals(21L, decoded.last().id)
    }

    @Test fun exactlyAtAndBelowTheCapIsUntouched() {
        for (n in listOf(0, 1, 99, 100)) {
            val list = entries(n)
            assertEquals(list, HistoryCodec.decode(HistoryCodec.encode(list)))
        }
    }

    @Test fun customLimitsWorkButNeverExceedTheHardCap() {
        val list = entries(150)
        assertEquals(10, HistoryCodec.decode(HistoryCodec.encode(list), limit = 10).size)
        assertEquals(10, HistoryCodec.decode(HistoryCodec.encode(list, limit = 10)).size)
        assertEquals(100, HistoryCodec.decode(HistoryCodec.encode(list, limit = 10_000), limit = 10_000).size)
        assertTrue(HistoryCodec.decode(HistoryCodec.encode(list), limit = -5).isEmpty())
        assertTrue(HistoryCodec.decode(HistoryCodec.encode(list, limit = 0)).isEmpty())
    }

    @Test fun worstCaseStoredSizeStaysSmall() {
        // 100 entries with maximum-length (500 char) expressions made of characters that URL-encode to 9 chars each.
        val worst = (1..100).map { HistoryEntry(it.toLong(), "\u00D7".repeat(500), "9".repeat(30), 1_700_000_000_000L) }
        val bytes = HistoryCodec.encode(worst).toByteArray().size
        assertTrue("stored size $bytes bytes", bytes < 600_000)
        // A realistic history (short expressions) is a few KB.
        val typical = HistoryCodec.encode(entries(100)).toByteArray().size
        assertTrue("typical size $typical bytes", typical < 8_000)
    }

    @Test fun idsAndOrderSurviveTheCap() {
        val back = HistoryCodec.decode(HistoryCodec.encode(entries(300)))
        assertEquals(back.map { it.id }.sortedDescending(), back.map { it.id })
    }
}
