package com.tasri.calculator.data

import com.tasri.calculator.HistoryEntry
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Dependency-free text format for the history list (one entry per line, newest first):
 * `id TAB timestamp TAB urlencoded(expression) TAB urlencoded(result)`.
 * Corrupt lines are skipped instead of failing the whole list.
 */
object HistoryCodec {

    fun encode(entries: List<HistoryEntry>): String =
        entries.joinToString("\n") {
            "${it.id}\t${it.timestampMillis}\t${enc(it.expression)}\t${enc(it.result)}"
        }

    fun decode(raw: String): List<HistoryEntry> {
        if (raw.isBlank()) return emptyList()
        return raw.split('\n').mapNotNull { line ->
            val parts = line.split('\t')
            if (parts.size != 4) return@mapNotNull null
            val id = parts[0].toLongOrNull() ?: return@mapNotNull null
            val time = parts[1].toLongOrNull() ?: return@mapNotNull null
            try {
                HistoryEntry(id, dec(parts[2]), dec(parts[3]), time)
            } catch (e: IllegalArgumentException) {
                null
            }
        }
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")
    private fun dec(value: String): String = URLDecoder.decode(value, "UTF-8")
}
