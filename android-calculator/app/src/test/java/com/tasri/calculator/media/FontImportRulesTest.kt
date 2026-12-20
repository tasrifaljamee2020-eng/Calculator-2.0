package com.tasri.calculator.media

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FontImportRulesTest {

    private fun bytes(vararg v: Int) = ByteArray(v.size) { v[it].toByte() }

    @Test fun acceptsTheFourFontSignatures() {
        assertTrue(FontImportRules.looksLikeFont(bytes(0x00, 0x01, 0x00, 0x00, 0x00, 0x0A)))   // TrueType
        assertTrue(FontImportRules.looksLikeFont("OTTO".toByteArray()))                          // OpenType / CFF
        assertTrue(FontImportRules.looksLikeFont("true".toByteArray()))                          // Apple TrueType
        assertTrue(FontImportRules.looksLikeFont("ttcf".toByteArray()))                          // collection
    }

    @Test fun rejectsEverythingElse() {
        assertFalse(FontImportRules.looksLikeFont(ByteArray(0)))
        assertFalse(FontImportRules.looksLikeFont(bytes(0x00, 0x01, 0x00)))                      // too short
        assertFalse(FontImportRules.looksLikeFont("wOFF".toByteArray()))                         // WOFF (not supported by Typeface)
        assertFalse(FontImportRules.looksLikeFont("wOF2".toByteArray()))
        assertFalse(FontImportRules.looksLikeFont(bytes(0x89, 0x50, 0x4E, 0x47)))                // PNG
        assertFalse(FontImportRules.looksLikeFont(bytes(0xFF, 0xD8, 0xFF, 0xE0)))                // JPEG
        assertFalse(FontImportRules.looksLikeFont("<htm".toByteArray()))
        assertFalse(FontImportRules.looksLikeFont(bytes(0x00, 0x00, 0x00, 0x00)))
        assertFalse(FontImportRules.looksLikeFont(bytes(0x00, 0x02, 0x00, 0x00)))
        assertFalse(FontImportRules.looksLikeFont("OTTP".toByteArray()))
    }

    @Test fun limitIs15Megabytes() {
        assertEquals(15L * 1024 * 1024, FontImportRules.MAX_FONT_BYTES)
    }

    // ---------------------------------------------------------------- copyWithLimit

    @Test fun copiesEverythingBelowTheLimit() {
        val data = ByteArray(100_000) { (it % 251).toByte() }
        val out = ByteArrayOutputStream()
        assertEquals(100_000L, FontImportRules.copyWithLimit(ByteArrayInputStream(data), out, 1_000_000))
        assertArrayEquals(data, out.toByteArray())
    }

    @Test fun copiesExactlyTheLimit() {
        val data = ByteArray(50_000) { 7 }
        val out = ByteArrayOutputStream()
        assertEquals(50_000L, FontImportRules.copyWithLimit(ByteArrayInputStream(data), out, 50_000))
        assertEquals(50_000, out.size())
    }

    @Test fun oneByteOverTheLimitFails() {
        val data = ByteArray(50_001) { 7 }
        val out = ByteArrayOutputStream()
        assertEquals(-1L, FontImportRules.copyWithLimit(ByteArrayInputStream(data), out, 50_000))
        assertTrue("never writes past the limit, wrote ${out.size()}", out.size() <= 50_000)
    }

    @Test fun anEndlessStreamStopsAtTheLimit() {
        val endless = object : java.io.InputStream() {
            override fun read(): Int = 1
            override fun read(b: ByteArray, off: Int, len: Int): Int { java.util.Arrays.fill(b, off, off + len, 1); return len }
        }
        val out = ByteArrayOutputStream()
        assertEquals(-1L, FontImportRules.copyWithLimit(endless, out, 1_000_000))
        assertTrue(out.size() <= 1_000_000)
    }

    @Test fun emptyStreamCopiesZeroBytes() {
        assertEquals(0L, FontImportRules.copyWithLimit(ByteArrayInputStream(ByteArray(0)), ByteArrayOutputStream(), 10))
    }

    // ---------------------------------------------------------------- cleanDisplayName

    @Test fun displayNamesAreCleaned() {
        assertEquals("Roboto Mono", FontImportRules.cleanDisplayName("Roboto Mono.ttf"))
        assertEquals("Roboto Mono", FontImportRules.cleanDisplayName("Roboto Mono.TTF"))
        assertEquals("DS-Digital", FontImportRules.cleanDisplayName("DS-Digital.otf"))
        assertEquals("Collection", FontImportRules.cleanDisplayName("Collection.ttc"))
        assertEquals("Fira Code", FontImportRules.cleanDisplayName("/storage/emulated/0/Download/Fira Code.ttf"))
        assertEquals("Fira Code", FontImportRules.cleanDisplayName("C:\\fonts\\Fira Code.ttf"))
        assertEquals("My Font", FontImportRules.cleanDisplayName("  My \t\n  Font  .ttf"))
        assertEquals("a.b.c", FontImportRules.cleanDisplayName("a.b.c.ttf"))
        assertEquals("NoExtension", FontImportRules.cleanDisplayName("NoExtension"))
    }

    @Test fun badNamesFallBack() {
        assertEquals(FontImportRules.FALLBACK_DISPLAY_NAME, FontImportRules.cleanDisplayName(null))
        assertEquals(FontImportRules.FALLBACK_DISPLAY_NAME, FontImportRules.cleanDisplayName(""))
        assertEquals(FontImportRules.FALLBACK_DISPLAY_NAME, FontImportRules.cleanDisplayName("   "))
        assertEquals(FontImportRules.FALLBACK_DISPLAY_NAME, FontImportRules.cleanDisplayName(".ttf"))
        assertEquals(FontImportRules.FALLBACK_DISPLAY_NAME, FontImportRules.cleanDisplayName("\u0000\u0001.otf"))
    }

    @Test fun longNamesAreTruncated() {
        val name = FontImportRules.cleanDisplayName("x".repeat(500) + ".ttf")
        assertEquals(FontImportRules.MAX_DISPLAY_NAME_LENGTH, name.length)
        val spaced = FontImportRules.cleanDisplayName("word ".repeat(100) + ".ttf")
        assertTrue(spaced.length <= FontImportRules.MAX_DISPLAY_NAME_LENGTH)
        assertFalse(spaced.endsWith(" "))
    }

    @Test fun controlCharactersNeverSurvive() {
        val name = FontImportRules.cleanDisplayName("Evil\u0007Font\r\nName\u202E.ttf")
        assertTrue(name.none { it.isISOControl() })
        assertFalse(name.contains('\n'))
    }
}
