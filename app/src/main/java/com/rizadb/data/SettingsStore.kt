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
    }

    val refreshIntervalSec: Flow<Float> = context.settingsDataStore.data.map { it[K.refreshIntervalSec] ?: 2f }
    /** 0 = ikut sistem, 1 = terang, 2 = gelap */
    val themeMode: Flow<Int> = context.settingsDataStore.data.map { it[K.themeMode] ?: 0 }
    val overlayAlpha: Flow<Float> = context.settingsDataStore.data.map { it[K.overlayAlpha] ?: 0.8f }
    val overlayScale: Flow<Float> = context.settingsDataStore.data.map { it[K.overlayScale] ?: 1f }
    val execWarningAck: Flow<Boolean> = context.settingsDataStore.data.map { it[K.execWarningAck] ?: false }
    val gamePkg: Flow<String?> = context.settingsDataStore.data.map { it[K.gamePkg] }
    val gameDownscale: Flow<Float> = context.settingsDataStore.data.map { it[K.gameDownscale] ?: 0.7f }
    val gameFps: Flow<Int> = context.settingsDataStore.data.map { it[K.gameFps] ?: 0 }

    suspend fun setRefreshIntervalSec(value: Float) = edit { it[K.refreshIntervalSec] = value }
    suspend fun setThemeMode(value: Int) = edit { it[K.themeMode] = value }
    suspend fun setOverlayAlpha(value: Float) = edit { it[K.overlayAlpha] = value }
    suspend fun setOverlayScale(value: Float) = edit { it[K.overlayScale] = value }
    suspend fun setExecWarningAck(value: Boolean) = edit { it[K.execWarningAck] = value }
    suspend fun setGamePkg(value: String) = edit { it[K.gamePkg] = value }
    suspend fun setGameDownscale(value: Float) = edit { it[K.gameDownscale] = value }
    suspend fun setGameFps(value: Int) = edit { it[K.gameFps] = value }

    private suspend fun edit(block: suspend (MutablePreferences) -> Unit) {
        context.settingsDataStore.edit(block)
    }
}
