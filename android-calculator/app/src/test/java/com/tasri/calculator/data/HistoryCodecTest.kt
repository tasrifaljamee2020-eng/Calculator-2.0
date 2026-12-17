package com.tasri.calculator.data

import com.tasri.calculator.HistoryEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryCodecTest {

    @Test fun emptyRoundTrip() {
        assertEquals("", HistoryCodec.encode(emptyList()))
        assertTrue(HistoryCodec.decode("").isEmpty())
        assertTrue(HistoryCodec.decode("   \n ").isEmpty())
    }

    @Test fun roundTripPreservesOrderAndUnicode() {
        val entries = listOf(
            HistoryEntry(3, "2\u00D7\u03C0", "6.28318530717959", 1_700_000_003_000),
            HistoryEntry(2, "sin(30)+\u221A(9)", "3.5", 1_700_000_002_000),
            HistoryEntry(1, "10\u00F71\u2212\u2212", "\u22125", 1_700_000_001_000)
        )
        assertEquals(entries, HistoryCodec.decode(HistoryCodec.encode(entries)))
    }

    @Test fun separatorsInsideFieldsAreEscaped() {
        val nasty = HistoryEntry(7, "a\tb\nc|d,e %41 + x", "r\ne\ts", 42)
        assertEquals(listOf(nasty), HistoryCodec.decode(HistoryCodec.encode(listOf(nasty))))
    }

    @Test fun corruptLinesAreSkipped() {
        val good = HistoryEntry(1, "1+1", "2", 10)
        val raw = listOf(
            "garbage",
            "x\t10\t1%2B1\t2",              // bad id
            "1\ty\t1%2B1\t2",               // bad timestamp
            "1\t10\t%zz\t2",                // bad escape
            "1\t10\t1%2B1",                 // missing field
            HistoryCodec.encode(listOf(good))
        ).joinToString("\n")
        assertEquals(listOf(good), HistoryCodec.decode(raw))
    }
}
