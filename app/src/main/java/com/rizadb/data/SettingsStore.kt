package com.rizadb.data

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore("rizadb_settings")

class SettingsStore(private val context: Context) {

    private object K {
        val refreshIntervalSec = floatPreferencesKey("refresh_interval_sec")
        val themeMode = intPreferencesKey("theme_mode")
        val overlayAlpha = floatPreferencesKey("overlay_alpha")
        val overlayScale = floatPreferencesKey("overlay_scale")
        val execWarningAck = booleanPreferencesKey("exec_warning_ack")
        val gamePkg = stringPreferencesKey("game_mode_pkg")
        val gameDownscale = floatPreferencesKey("game_mode_downscale")
        val gameFps = intPreferencesKey("game_mode_fps")
        val activePreset = stringPreferencesKey("active_preset")
        val overlayX = intPreferencesKey("overlay_x")
        val overlayY = intPreferencesKey("overlay_y")
    }

    val refreshIntervalSec: Flow<Float> = context.settingsDataStore.data.map { it[K.refreshIntervalSec] ?: 2f }
    /** 0 = ikut sistem, 1 = terang, 2 = gelap */
    val themeMode: Flow<Int> = context.settingsDataStore.data.map { it[K.themeMode] ?: 0 }
    val overlayAlpha: Flow<Float> = context.settingsDataStore.data.map { it[K.overlayAlpha] ?: 0.8f }
    val overlayScale: Flow<Float> = context.settingsDataStore.data.map { it[K.overlayScale] ?: 1f }
    val execWarningAck: Flow<Boolean> = context.settingsDataStore.data.map { it[K.execWarningAck] ?: false }
    val gamePkg: Flow<String?> = context.settingsDataStore.data.map { it[K.gamePkg] }
    /** Default values for games without a saved per-game config. */
    val gameDownscale: Flow<Float> = context.settingsDataStore.data.map { it[K.gameDownscale] ?: 0.7f }
    val gameFps: Flow<Int> = context.settingsDataStore.data.map { it[K.gameFps] ?: 0 }
    val activePreset: Flow<String?> = context.settingsDataStore.data.map { it[K.activePreset] }
    val overlayX: Flow<Int> = context.settingsDataStore.data.map { it[K.overlayX] ?: 32 }
    val overlayY: Flow<Int> = context.settingsDataStore.data.map { it[K.overlayY] ?: 160 }

    private fun downscaleKey(pkg: String) = floatPreferencesKey("game_downscale_$pkg")
    private fun fpsKey(pkg: String) = intPreferencesKey("game_fps_$pkg")

    /** Saved downscale for [pkg], or null when it was never configured. */
    suspend fun gameDownscaleFor(pkg: String): Float? =
        context.settingsDataStore.data.first()[downscaleKey(pkg)]

    suspend fun gameFpsFor(pkg: String): Int? =
        context.settingsDataStore.data.first()[fpsKey(pkg)]

    suspend fun setRefreshIntervalSec(value: Float) = edit { it[K.refreshIntervalSec] = value }
    suspend fun setThemeMode(value: Int) = edit { it[K.themeMode] = value }
    suspend fun setOverlayAlpha(value: Float) = edit { it[K.overlayAlpha] = value }
    suspend fun setOverlayScale(value: Float) = edit { it[K.overlayScale] = value }
    suspend fun setExecWarningAck(value: Boolean) = edit { it[K.execWarningAck] = value }
    suspend fun setGamePkg(value: String) = edit { it[K.gamePkg] = value }
    suspend fun setGameDownscale(value: Float) = edit { it[K.gameDownscale] = value }
    suspend fun setGameFps(value: Int) = edit { it[K.gameFps] = value }
    suspend fun setGameConfig(pkg: String, downscale: Float, fps: Int) = edit {
        it[downscaleKey(pkg)] = downscale
        it[fpsKey(pkg)] = fps
    }
    suspend fun setActivePreset(value: String) = edit { it[K.activePreset] = value }
    suspend fun setOverlayPosition(x: Int, y: Int) = edit {
        it[K.overlayX] = x
        it[K.overlayY] = y
    }

    /** Raw preferences for backup; only the simple types this store actually uses. */
    suspend fun exportMap(): Map<String, Any> =
        context.settingsDataStore.data.first().asMap().mapNotNull { (key, value) ->
            if (value is Boolean || value is Float || value is Int || value is Long || value is String) {
                key.name to value
            } else {
                null
            }
        }.toMap()

    /** Replaces all stored settings (including per-game keys) with [map]. */
    suspend fun importMap(map: Map<String, Any>) = edit { prefs ->
        prefs.clear()
        for ((key, value) in map) {
            when (value) {
                is Boolean -> prefs[booleanPreferencesKey(key)] = value
                is Int -> prefs[intPreferencesKey(key)] = value
                is Float -> prefs[floatPreferencesKey(key)] = value
                is String -> prefs[stringPreferencesKey(key)] = value
            }
        }
    }

    private suspend fun edit(block: suspend (MutablePreferences) -> Unit) {
        context.settingsDataStore.edit(block)
    }
}
