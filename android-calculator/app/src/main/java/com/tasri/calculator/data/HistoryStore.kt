package com.tasri.calculator.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.tasri.calculator.HistoryEntry
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/** Where calculation history lives. Local only; nothing ever leaves the device. */
interface HistoryStore {
    /** Newest first. */
    val history: Flow<List<HistoryEntry>>
    suspend fun add(expression: String, result: String, timestampMillis: Long)
    suspend fun clear()
}

/** One app-wide DataStore file: `files/datastore/calculator_history.preferences_pb`. */
val Context.calculatorHistoryDataStore: DataStore<Preferences> by preferencesDataStore(name = "calculator_history")

/** Keeps at most [maxEntries] (default and hard maximum: [HistoryCodec.MAX_ENTRIES]) of the newest entries. */
class DataStoreHistoryStore(
    private val dataStore: DataStore<Preferences>,
    private val maxEntries: Int = HistoryCodec.MAX_ENTRIES
) : HistoryStore {

    init {
        require(maxEntries in 1..HistoryCodec.MAX_ENTRIES) { "maxEntries must be in 1..${HistoryCodec.MAX_ENTRIES}" }
    }

    override val history: Flow<List<HistoryEntry>> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { prefs -> HistoryCodec.decode(prefs[KEY].orEmpty(), maxEntries) }

    override suspend fun add(expression: String, result: String, timestampMillis: Long) {
        dataStore.edit { prefs ->
            val current = HistoryCodec.decode(prefs[KEY].orEmpty(), maxEntries)
            val latest = current.firstOrNull()
            if (latest != null && latest.expression == expression && latest.result == result) {
                return@edit                                        // no consecutive duplicates
            }
            val nextId = (current.maxOfOrNull { it.id } ?: 0L) + 1L
            val updated = (listOf(HistoryEntry(nextId, expression, result, timestampMillis)) + current)
                .take(maxEntries)
            prefs[KEY] = HistoryCodec.encode(updated, maxEntries)
        }
    }

    override suspend fun clear() {
        dataStore.edit { prefs -> prefs.remove(KEY) }
    }

    private companion object {
        val KEY = stringPreferencesKey("entries_v1")
    }
}
