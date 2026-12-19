package com.tasri.calculator.data

import com.tasri.calculator.HistoryEntry
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Dependency-free text format for the history list (one entry per line, newest first):
 * `id TAB timestamp TAB urlencoded(expression) TAB urlencoded(result)`.
 *
 * Bounded by design: at most [MAX_ENTRIES] entries are ever written ([encode]) or parsed ([decode]), the
 * newest ones. Together with the editor's 500-character expression limit this keeps the stored string to a
 * few tens of KB, so cold-start parsing and memory stay tiny even after months of use (and a file written
 * by an older or buggy version with thousands of lines is trimmed the first time it is read).
 *
 * Corrupt lines are skipped instead of failing the whole list, and do not count towards the cap.
 */
object HistoryCodec {

    /** Most entries ever kept. */
    const val MAX_ENTRIES = 100

    fun encode(entries: List<HistoryEntry>, limit: Int = MAX_ENTRIES): String =
        entries.take(limit.coerceIn(0, MAX_ENTRIES)).joinToString("\n") {
            "${it.id}\t${it.timestampMillis}\t${enc(it.expression)}\t${enc(it.result)}"
        }

    /** Returns at most [limit] (and never more than [MAX_ENTRIES]) of the first valid lines, i.e. the newest. */
    fun decode(raw: String, limit: Int = MAX_ENTRIES): List<HistoryEntry> {
        if (raw.isBlank()) return emptyList()
        return raw.lineSequence()
            .mapNotNull(::parseLine)
            .take(limit.coerceIn(0, MAX_ENTRIES))     // sequence: stops parsing once the cap is reached
            .toList()
    }

    private fun parseLine(line: String): HistoryEntry? {
        val parts = line.split('\t')
        if (parts.size != 4) return null
        val id = parts[0].toLongOrNull() ?: return null
        val time = parts[1].toLongOrNull() ?: return null
        return try {
            HistoryEntry(id, dec(parts[2]), dec(parts[3]), time)
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")
    private fun dec(value: String): String = URLDecoder.decode(value, "UTF-8")
}
