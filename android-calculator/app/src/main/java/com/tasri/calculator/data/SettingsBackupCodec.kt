package com.tasri.calculator.data

import com.tasri.calculator.CustomizationCodec
import com.tasri.calculator.CustomizationSettings
import org.json.JSONException
import org.json.JSONObject

sealed interface BackupDecodeResult {
    data class Success(val settings: CustomizationSettings) : BackupDecodeResult
    data class Error(val reason: String) : BackupDecodeResult
}

/**
 * Offline settings backup. Values use the same keys and strings as [CustomizationCodec], so new settings
 * are included automatically and restore gets the same clamping and fallbacks. Wallpaper and font *files*
 * are not part of a backup.
 */
object SettingsBackupCodec {

    const val FORMAT_ID = "com.tasri.calculator.settings"
    const val FORMAT_VERSION = 1
    private const val MAX_BACKUP_CHARS = 65_536

    private const val FIELD_FORMAT = "format"
    private const val FIELD_VERSION = "version"
    private const val FIELD_SETTINGS = "settings"

    fun toJson(settings: CustomizationSettings): String {
        val values = JSONObject()
        for ((key, value) in CustomizationCodec.encode(settings)) values.put(key, value)
        return JSONObject()
            .put(FIELD_FORMAT, FORMAT_ID)
            .put(FIELD_VERSION, FORMAT_VERSION)
            .put(FIELD_SETTINGS, values)
            .toString(2)
    }

    /**
     * Never throws on bad input. Pass true for [hasWallpaperFile] / [hasFontFile] only if that file exists
     * on this device; otherwise the matching settings are cleared.
     */
    fun fromJson(
        raw: String,
        hasWallpaperFile: Boolean = false,
        hasFontFile: Boolean = false
    ): BackupDecodeResult {
        if (raw.length > MAX_BACKUP_CHARS) {
            return BackupDecodeResult.Error("File is too large to be a settings backup")
        }
        return try {
            val root = JSONObject(raw)
            if (root.optString(FIELD_FORMAT) != FORMAT_ID) {
                return BackupDecodeResult.Error("Not a Calculator settings backup")
            }
            val json = root.optJSONObject(FIELD_SETTINGS)
                ?: return BackupDecodeResult.Error("Backup has no settings")
            val values = HashMap<String, String>()
            for (key in json.keys()) {
                if (!json.isNull(key)) values[key] = json.get(key).toString()
            }
            fromValues(values, hasWallpaperFile, hasFontFile)
        } catch (e: JSONException) {
            BackupDecodeResult.Error("File is not valid JSON")
        } catch (e: StackOverflowError) {
            BackupDecodeResult.Error("File is nested too deeply")
        }
    }

    /** The Android-free half of [fromJson], so that it can be unit-tested on the JVM. */
    internal fun fromValues(
        values: Map<String, String>,
        hasWallpaperFile: Boolean = false,
        hasFontFile: Boolean = false
    ): BackupDecodeResult {
        // Without this, an empty or unrelated object would silently reset every setting.
        val known = CustomizationCodec.encode(CustomizationSettings.Default).keys
        if (values.keys.none { it in known }) {
            return BackupDecodeResult.Error("Backup contains no recognised settings")
        }
        var settings = CustomizationCodec.decode { values[it] }
        if (!hasWallpaperFile) {
            settings = settings.copy(hasCustomWallpaper = false, wallpaperVersion = 0L)
        }
        if (!hasFontFile) {
            settings = settings.copy(customFontName = null, customFontVersion = 0L)
        }
        return BackupDecodeResult.Success(settings)
    }
}
