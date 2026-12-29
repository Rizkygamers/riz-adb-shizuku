package com.rizadb.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.historyDataStore by preferencesDataStore(name = "rizadb_history")

private const val MAX_HISTORY = 50

/**
 * DataStore Preferences backed store for the last commands used and named favorites.
 *
 * Encoding: history entries are joined with "\n"; favorite entries are joined with "\n"
 * and each "name to command" pair is split by "\t". This keeps the storage dependency-free
 * (no kotlinx.serialization needed).
 */
class HistoryStore(context: Context) {

    private val dataStore = context.applicationContext.historyDataStore

    private val historyKey = stringPreferencesKey("history")
    private val favoritesKey = stringPreferencesKey("favorites")

    /** Last [MAX_HISTORY] commands, newest first. */
    val history: Flow<List<String>> = dataStore.data.map { prefs ->
        decodeLines(prefs[historyKey])
    }

    /** Favorites as name to command pairs, in insertion order. */
    val favorites: Flow<List<Pair<String, String>>> = dataStore.data.map { prefs ->
        decodePairs(prefs[favoritesKey])
    }

    suspend fun addToHistory(command: String) {
        val cmd = command.trim()
        if (cmd.isEmpty()) return
        dataStore.edit { prefs ->
            val updated = (listOf(cmd) + decodeLines(prefs[historyKey]).filterNot { it == cmd })
                .take(MAX_HISTORY)
            prefs[historyKey] = encodeLines(updated)
        }
    }

    suspend fun clearHistory() {
        dataStore.edit { prefs -> prefs.remove(historyKey) }
    }

    suspend fun addFavorite(name: String, command: String) {
        val key = name.trim()
        val cmd = command.trim()
        if (key.isEmpty() || cmd.isEmpty()) return
        dataStore.edit { prefs ->
            val updated = decodePairs(prefs[favoritesKey]).filterNot { it.first == key } + (key to cmd)
            prefs[favoritesKey] = encodePairs(updated)
        }
    }

    suspend fun removeFavorite(name: String) {
        dataStore.edit { prefs ->
            val updated = decodePairs(prefs[favoritesKey]).filterNot { it.first == name }
            prefs[favoritesKey] = encodePairs(updated)
        }
    }

    suspend fun exportData(): Pair<List<String>, List<Pair<String, String>>> {
        val prefs = dataStore.data.first()
        return decodeLines(prefs[historyKey]) to decodePairs(prefs[favoritesKey])
    }

    suspend fun importData(history: List<String>, favorites: List<Pair<String, String>>) {
        dataStore.edit { prefs ->
            prefs[historyKey] = encodeLines(history.take(MAX_HISTORY))
            prefs[favoritesKey] = encodePairs(favorites)
        }
    }

    private fun encodeLines(items: List<String>): String = items.joinToString("\n")

    private fun decodeLines(value: String?): List<String> =
        value?.split("\n")?.filter { it.isNotEmpty() } ?: emptyList()

    private fun encodePairs(pairs: List<Pair<String, String>>): String =
        pairs.joinToString("\n") { "${it.first}\t${it.second}" }

    private fun decodePairs(value: String?): List<Pair<String, String>> =
        value?.split("\n")?.mapNotNull { line ->
            val tab = line.indexOf('\t')
            if (tab <= 0) null else line.substring(0, tab) to line.substring(tab + 1)
        } ?: emptyList()
}
