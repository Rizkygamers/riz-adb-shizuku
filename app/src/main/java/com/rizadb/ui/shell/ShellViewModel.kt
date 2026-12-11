package com.rizadb.ui.shell

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rizadb.ServiceLocator
import com.rizadb.data.HistoryStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private val DESTRUCTIVE_PATTERNS = listOf(
    "rm ",
    "pm uninstall",
    "pm clear",
    "reboot",
    "wipe",
    "mkfs",
    "dd "
)

class ShellViewModel(app: Application) : AndroidViewModel(app) {

    private val shell = ServiceLocator.shell
    private val historyStore = HistoryStore(app)

    var command by mutableStateOf("")
        private set
    var running by mutableStateOf(false)
        private set
    var output by mutableStateOf<List<String>>(emptyList())
        private set
    var exitCode by mutableStateOf<Int?>(null)
        private set
    var durationMs by mutableStateOf<Long?>(null)
        private set

    val history: StateFlow<List<String>> = historyStore.history
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    val favorites: StateFlow<List<Pair<String, String>>> = historyStore.favorites
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    fun onCommandChange(value: String) {
        command = value
    }

    fun run() {
        val cmd = command.trim()
        if (running || cmd.isEmpty()) return
        running = true
        exitCode = null
        durationMs = null
        output = emptyList()
        viewModelScope.launch {
            historyStore.addToHistory(cmd)
            try {
                val result = shell.execStreaming(cmd, 60_000L) { line ->
                    output = output + line
                }
                exitCode = result.exitCode
                durationMs = result.durationMs
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                output = output + "Error: ${t.message ?: t::class.java.simpleName}"
                exitCode = -1
            } finally {
                running = false
            }
        }
    }

    fun stop() {
        shell.cancel()
    }

    fun clearOutput() {
        output = emptyList()
        exitCode = null
        durationMs = null
    }

    fun reuse(command: String) {
        this.command = command
    }

    fun saveFavorite(name: String, command: String) {
        viewModelScope.launch { historyStore.addFavorite(name, command) }
    }

    fun removeFavorite(name: String) {
        viewModelScope.launch { historyStore.removeFavorite(name) }
    }

    fun clearHistory() {
        viewModelScope.launch { historyStore.clearHistory() }
    }

    /** True when [command] may destroy data or reboot the device and must be confirmed first. */
    fun needsConfirm(command: String): Boolean {
        val cmd = command.trim()
        return DESTRUCTIVE_PATTERNS.any { cmd.contains(it) }
    }
}
