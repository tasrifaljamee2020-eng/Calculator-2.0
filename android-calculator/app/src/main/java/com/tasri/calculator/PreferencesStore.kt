package com.tasri.calculator

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch

/** Separate file from the calculation history (`calculator_history`). Local to the device, never backed up. */
private val Context.customizationDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "calculator_customization"
)

/**
 * Local-only, thread-safe store for [CustomizationSettings].
 *
 * - **Never blocks the caller.** The disk read starts on a background dispatcher as soon as [get] is
 *   first called; [settings] is `null` until it finishes (normally a few milliseconds).
 * - **Memory is the source of truth.** [update] changes [settings] immediately (so the UI reacts in the
 *   same frame) and persists in the background. Writes go through a conflated single-writer channel:
 *   they cannot be reordered, and a burst of changes costs one disk write.
 * - **Process-wide.** One instance (and one coroutine scope) lives as long as the process, so a pending
 *   write still completes if the Activity is destroyed right after the user taps a setting, and a
 *   rotation or Activity restart sees the already-loaded value instantly.
 *
 * Failure policy: if disk I/O fails, the in-memory value keeps working and the next [update] retries.
 */
class PreferencesStore private constructor(
    private val dataStore: DataStore<Preferences>,
    scope: CoroutineScope
) {
    private val _settings = MutableStateFlow<CustomizationSettings?>(null)

    /** `null` only until the first disk read completes. */
    val settings: StateFlow<CustomizationSettings?> = _settings.asStateFlow()

    private val pendingWrites = Channel<CustomizationSettings>(Channel.CONFLATED)

    init {
        scope.launch {
            val loaded = try {
                val prefs = dataStore.data.first()
                CustomizationCodec.decode { key -> prefs[stringPreferencesKey(key)] }
            } catch (e: IOException) {
                CustomizationSettings.Default
            }
            // If the user already changed something before the read finished, keep their value.
            _settings.compareAndSet(null, loaded)
        }
        scope.launch {
            for (next in pendingWrites) {
                try {
                    dataStore.edit { prefs ->
                        for ((key, value) in CustomizationCodec.encode(next)) {
                            prefs[stringPreferencesKey(key)] = value
                        }
                    }
                } catch (e: IOException) {
                    // Keep running on the in-memory value; the next update() retries.
                }
            }
        }
    }

    /** Replaces the settings. Safe to call from any thread; the last call wins. */
    fun update(newSettings: CustomizationSettings) {
        _settings.value = newSettings
        pendingWrites.trySend(newSettings)
    }

    /** Atomically derives new settings from the current ones (e.g. `store.modify { it.copy(keyShape = ...) }`). */
    fun modify(transform: (CustomizationSettings) -> CustomizationSettings) {
        val updated = _settings.updateAndGet { current -> transform(current ?: CustomizationSettings.Default) }
        if (updated != null) pendingWrites.trySend(updated)
    }

    companion object {
        @Volatile
        private var instance: PreferencesStore? = null

        fun get(context: Context): PreferencesStore =
            instance ?: synchronized(this) {
                instance ?: PreferencesStore(
                    dataStore = context.applicationContext.customizationDataStore,
                    scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
                ).also { instance = it }
            }
    }
}
