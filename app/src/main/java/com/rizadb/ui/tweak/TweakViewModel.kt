package com.rizadb.ui.tweak

import android.app.Application
import android.hardware.display.DisplayManager
import android.view.Display
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rizadb.ServiceLocator
import com.rizadb.domain.Tweak
import com.rizadb.domain.Tweaks
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class TweakViewModel(app: Application) : AndroidViewModel(app) {

    private val shell = ServiceLocator.shell
    private val repo = ServiceLocator.tweaks

    val tweaks: List<Tweak> = Tweaks.all

    private val _states = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val states: StateFlow<Map<String, Boolean>> = _states.asStateFlow()

    private val _busyId = MutableStateFlow<String?>(null)
    val busyId: StateFlow<String?> = _busyId.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _refreshModes = MutableStateFlow<List<Int>>(emptyList())
    val refreshModes: StateFlow<List<Int>> = _refreshModes.asStateFlow()

    private val _activeHz = MutableStateFlow(0f)
    val activeHz: StateFlow<Float> = _activeHz.asStateFlow()

    private val _lockedHz = MutableStateFlow<Int?>(null)
    val lockedHz: StateFlow<Int?> = _lockedHz.asStateFlow()

    init {
        refreshAll()
        loadRefresh()
    }

    private fun display(): Display? =
        getApplication<Application>()
            .getSystemService(DisplayManager::class.java)
            ?.getDisplay(Display.DEFAULT_DISPLAY)

    fun refreshAll() {
        viewModelScope.launch {
            val map = HashMap<String, Boolean>()
            for (tweak in tweaks) map[tweak.id] = repo.status(tweak)
            _states.value = map
        }
    }

    fun setTweak(tweak: Tweak, enabled: Boolean) {
        if (_busyId.value != null) return
        _busyId.value = tweak.id
        viewModelScope.launch {
            val result = repo.setEnabled(tweak, enabled)
            if (result.ok) {
                // Read back instead of trusting the request: debug props/ROMs often ignore the command.
                val actual = repo.status(tweak)
                _states.value = _states.value + (tweak.id to actual)
                _message.value = "${tweak.name}: ${if (actual) "ON" else "OFF"}"
                // Mirror tweaks share one setting (fixed-perf vs dynamic), so refresh the switches.
                refreshAll()
            } else {
                _message.value = when {
                    !shell.available -> "Shizuku tidak aktif"
                    else -> "Gagal / tidak didukung: ${result.output.ifBlank { "exit ${result.exitCode}" }}"
                }
                _states.value = _states.value + (tweak.id to repo.status(tweak))
            }
            _busyId.value = null
        }
    }

    fun resetAll() {
        if (_busyId.value != null) return
        _busyId.value = "ALL"
        viewModelScope.launch {
            for (tweak in tweaks) repo.reset(tweak)
            _message.value = "Semua tweak direset ke default"
            _busyId.value = null
            refreshAll()
        }
    }

    fun consumeMessage() {
        _message.value = null
    }

    fun loadRefresh() {
        val display = display() ?: return
        _refreshModes.value = display.supportedModes.map { it.refreshRate.toInt() }.distinct().sorted()
        _activeHz.value = display.refreshRate
        viewModelScope.launch {
            val out = shell.exec("settings get system peak_refresh_rate").stdout.trim()
            _lockedHz.value = out.toFloatOrNull()?.toInt()
        }
    }

    fun lockRefresh(hz: Int) {
        viewModelScope.launch {
            val result = repo.runCommands(
                listOf(
                    "settings put system min_refresh_rate $hz",
                    "settings put system peak_refresh_rate $hz",
                ),
            )
            _message.value = if (result.ok) "Refresh rate dikunci ke ${hz}Hz" else "Gagal mengunci refresh rate"
            loadRefresh()
        }
    }

    fun resetRefresh() {
        viewModelScope.launch {
            val result = repo.runCommands(
                listOf(
                    "settings delete system min_refresh_rate",
                    "settings delete system peak_refresh_rate",
                ),
            )
            _message.value = if (result.ok) "Refresh rate kembali ke default" else "Gagal reset refresh rate"
            loadRefresh()
        }
    }
}
