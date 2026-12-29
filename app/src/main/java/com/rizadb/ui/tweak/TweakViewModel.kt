package com.rizadb.ui.tweak

import android.app.Application
import android.content.pm.ApplicationInfo
import android.hardware.display.DisplayManager
import android.view.Display
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rizadb.ServiceLocator
import com.rizadb.domain.Tweak
import com.rizadb.domain.Tweaks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Installed app whose ApplicationInfo.category == CATEGORY_GAME; only these accept Game Mode. */
data class GameOption(val pkg: String, val label: String)

class TweakViewModel(app: Application) : AndroidViewModel(app) {

    private val shell = ServiceLocator.shell
    private val repo = ServiceLocator.tweaks
    private val settings = ServiceLocator.settings
    private val minecraft = "com.mojang.minecraftpe"

    val tweaks: List<Tweak> = Tweaks.all

    private val _states = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val states: StateFlow<Map<String, Boolean>> = _states.asStateFlow()

    /** Remembered state for tweaks whose real state the ROM doesn't expose (reset on process death). */
    private val assumed = HashMap<String, Boolean>()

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

    private val _games = MutableStateFlow<List<GameOption>>(emptyList())
    val games: StateFlow<List<GameOption>> = _games.asStateFlow()

    private val _gamePkg = MutableStateFlow<String?>(null)
    val gamePkg: StateFlow<String?> = _gamePkg.asStateFlow()

    private val _gameDownscale = MutableStateFlow(0.7f)
    val gameDownscale: StateFlow<Float> = _gameDownscale.asStateFlow()

    private val _gameFps = MutableStateFlow(0)
    val gameFps: StateFlow<Int> = _gameFps.asStateFlow()

    private val _gameBusy = MutableStateFlow(false)
    val gameBusy: StateFlow<Boolean> = _gameBusy.asStateFlow()

    private val _gameStatus = MutableStateFlow<String?>(null)
    val gameStatus: StateFlow<String?> = _gameStatus.asStateFlow()

    private val _gameAngle = MutableStateFlow(false)
    val gameAngle: StateFlow<Boolean> = _gameAngle.asStateFlow()

    private val _gameDriver = MutableStateFlow(false)
    val gameDriver: StateFlow<Boolean> = _gameDriver.asStateFlow()

    init {
        refreshAll()
        loadRefresh()
        loadGameMode()
    }

    private fun display(): Display? =
        getApplication<Application>()
            .getSystemService(DisplayManager::class.java)
            ?.getDisplay(Display.DEFAULT_DISPLAY)

    fun refreshAll() {
        viewModelScope.launch {
            val map = HashMap<String, Boolean>()
            for (tweak in tweaks) {
                map[tweak.id] = if (tweak.statusReadable) repo.status(tweak) else (assumed[tweak.id] ?: false)
            }
            _states.value = map
        }
    }

    fun setTweak(tweak: Tweak, enabled: Boolean) {
        if (_busyId.value != null) return
        _busyId.value = tweak.id
        viewModelScope.launch {
            val result = repo.setEnabled(tweak, enabled)
            if (result.ok) {
                if (tweak.statusReadable) {
                    // Read back instead of trusting the request: debug props/ROMs often ignore the command.
                    val actual = repo.status(tweak)
                    _message.value = "${tweak.name}: ${if (actual) "ON" else "OFF"}"
                } else {
                    assumed[tweak.id] = enabled
                    _message.value = "${tweak.name}: ${if (enabled) "ON" else "OFF"}"
                }
            } else {
                _message.value = when {
                    !shell.available -> "Shizuku tidak aktif"
                    else -> "Gagal / tidak didukung: ${result.output.ifBlank { "exit ${result.exitCode}" }}"
                }
            }
            refreshAll()
            _busyId.value = null
        }
    }

    fun resetAll() {
        if (_busyId.value != null) return
        _busyId.value = "ALL"
        viewModelScope.launch {
            for (tweak in tweaks) repo.reset(tweak)
            assumed.clear()
            _message.value = "Semua tweak direset ke default"
            _busyId.value = null
            refreshAll()
        }
    }

    fun consumeMessage() {
        _message.value = null
    }

    // ponytail: apply manually, no foreground-game watcher. Add a GameModeService when auto
    // "apply on game start / reset on exit" is actually needed.
    private fun loadGameMode() {
        viewModelScope.launch {
            val savedPkg = settings.gamePkg.first()
            _gameDownscale.value = settings.gameDownscale.first()
            _gameFps.value = settings.gameFps.first()

            val pm = getApplication<Application>().packageManager
            val list = withContext(Dispatchers.IO) {
                val installed = pm.getInstalledApplications(0)
                val games = installed
                    .filter { it.category == ApplicationInfo.CATEGORY_GAME }
                    .map { info ->
                        GameOption(
                            pkg = info.packageName,
                            label = runCatching { pm.getApplicationLabel(info).toString() }
                                .getOrDefault(info.packageName),
                        )
                    }
                // Keep Minecraft selectable even if a launcher/ROM hides its GAME category.
                if (games.none { it.pkg == minecraft } && installed.any { it.packageName == minecraft }) {
                    games + GameOption(minecraft, "Minecraft")
                } else {
                    games
                }
            }.sortedBy { it.label.lowercase() }

            _games.value = list
            val pkg = list.firstOrNull { it.pkg == savedPkg }?.pkg
                ?: list.firstOrNull { it.pkg == minecraft }?.pkg
                ?: list.firstOrNull()?.pkg
            _gamePkg.value = pkg
            if (pkg != null) {
                _gameDownscale.value = settings.gameDownscaleFor(pkg) ?: _gameDownscale.value
                _gameFps.value = settings.gameFpsFor(pkg) ?: _gameFps.value
            }
            refreshGameStatus()
        }
    }

    fun selectGame(pkg: String) {
        _gamePkg.value = pkg
        viewModelScope.launch {
            settings.setGamePkg(pkg)
            // Restore the settings last used for this game; fall back to global defaults.
            _gameDownscale.value = settings.gameDownscaleFor(pkg) ?: settings.gameDownscale.first()
            _gameFps.value = settings.gameFpsFor(pkg) ?: settings.gameFps.first()
            refreshGameStatus()
        }
    }

    fun setGameDownscale(value: Float) {
        _gameDownscale.value = value
        viewModelScope.launch {
            settings.setGameDownscale(value)
            _gamePkg.value?.let { settings.setGameConfig(it, value, _gameFps.value) }
        }
    }

    fun setGameFps(value: Int) {
        _gameFps.value = value
        viewModelScope.launch {
            settings.setGameFps(value)
            _gamePkg.value?.let { settings.setGameConfig(it, _gameDownscale.value, value) }
        }
    }

    fun applyGameMode() {
        if (_gameBusy.value) return
        val pkg = _gamePkg.value ?: run {
            _message.value = "Pilih game dulu"
            return
        }
        _gameBusy.value = true
        viewModelScope.launch {
            val scale = _gameDownscale.value
            val scaleArg = if (scale <= 0f) "disable" else scale.toString()
            // Android 14+ shell only parses `--fps` as an integer; 0 disables the cap.
            val result = repo.runCommands(
                listOf("cmd game set --downscale $scaleArg --fps ${_gameFps.value} $pkg"),
            )
            if (result.ok) settings.setGameConfig(pkg, scale, _gameFps.value)
            _message.value = if (result.ok) {
                "Game Mode aktif: $pkg" + (if (scale > 0f) " · ${scaleArg}x" else "") +
                    " · FPS ${if (_gameFps.value == 0) "bawaan" else _gameFps.value.toString()}"
            } else {
                "Gagal: ${result.output.ifBlank { "exit ${result.exitCode}" }}"
            }
            refreshGameStatus()
            _gameBusy.value = false
        }
    }

    fun resetGameMode() {
        if (_gameBusy.value) return
        val pkg = _gamePkg.value ?: return
        _gameBusy.value = true
        viewModelScope.launch {
            val result = repo.runCommands(listOf("cmd game reset $pkg"))
            _message.value = if (result.ok) "Game Mode direset: $pkg"
            else "Gagal reset: ${result.output.ifBlank { "exit ${result.exitCode}" }}"
            refreshGameStatus()
            _gameBusy.value = false
        }
    }

    private suspend fun refreshGameStatus() {
        val pkg = _gamePkg.value ?: return
        val out = shell.exec("cmd game list-configs $pkg").stdout.trim()
        _gameStatus.value = out.ifBlank { null }
        // ROM ANGLE rules can preset a package to "native", so check the paired value, not just presence.
        val ap = globalList("angle_gl_driver_selection_pkgs")
        val av = globalList("angle_gl_driver_selection_values")
        val ai = ap.indexOf(pkg)
        _gameAngle.value = ai >= 0 && av.getOrNull(ai) == "angle"
        _gameDriver.value = pkg in globalList("updatable_driver_production_opt_in_apps")
    }

    /** Reads a comma-separated Settings.Global list; unset ("null"/empty) is an empty list. */
    private suspend fun globalList(key: String): List<String> =
        shell.exec("settings get global $key").stdout.trim()
            .takeIf { it.isNotEmpty() && it != "null" }
            ?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }
            ?: emptyList()

    private fun putGlobal(key: String, value: String): String =
        if (value.isEmpty()) "settings delete global $key" else "settings put global $key $value"

    /**
     * Per-app ANGLE (OpenGL ES → ANGLE-over-Vulkan). pkgs/values are parallel lists, so we
     * read-modify-write instead of overwriting: other apps' entries must survive.
     */
    fun setGameAngle(enable: Boolean) {
        if (_gameBusy.value) return
        val pkg = _gamePkg.value ?: run { _message.value = "Pilih game dulu"; return }
        _gameBusy.value = true
        viewModelScope.launch {
            val pkgs = globalList("angle_gl_driver_selection_pkgs").toMutableList()
            val values = globalList("angle_gl_driver_selection_values").toMutableList()
            while (values.size < pkgs.size) values.add("default")
            val i = pkgs.indexOf(pkg)
            when {
                enable && i >= 0 -> values[i] = "angle"
                enable -> { pkgs.add(pkg); values.add("angle") }
                i >= 0 -> { pkgs.removeAt(i); if (i < values.size) values.removeAt(i) }
            }
            val result = repo.runCommands(
                listOf(
                    putGlobal("angle_gl_driver_selection_pkgs", pkgs.joinToString(",")),
                    putGlobal("angle_gl_driver_selection_values", values.joinToString(",")),
                ),
            )
            _message.value = if (result.ok) "ANGLE ${if (enable) "ON" else "OFF"}: $pkg"
            else "Gagal: ${result.output.ifBlank { "exit ${result.exitCode}" }}"
            refreshGameStatus()
            _gameBusy.value = false
        }
    }

    /** Per-app updatable "Game Driver". No-op on ROMs whose chipset lacks the driver module. */
    fun setGameDriver(enable: Boolean) {
        if (_gameBusy.value) return
        val pkg = _gamePkg.value ?: run { _message.value = "Pilih game dulu"; return }
        _gameBusy.value = true
        viewModelScope.launch {
            val list = globalList("updatable_driver_production_opt_in_apps").toMutableList()
            if (enable) { if (pkg !in list) list.add(pkg) } else list.remove(pkg)
            val result = repo.runCommands(
                listOf(putGlobal("updatable_driver_production_opt_in_apps", list.joinToString(","))),
            )
            _message.value = if (result.ok) "Game Driver ${if (enable) "ON" else "OFF"}: $pkg"
            else "Gagal: ${result.output.ifBlank { "exit ${result.exitCode}" }}"
            refreshGameStatus()
            _gameBusy.value = false
        }
    }

    /** Doze whitelist + standby active + background allow so the OS doesn't kill the game. */
    fun holdGameInBackground() {
        if (_gameBusy.value) return
        val pkg = _gamePkg.value ?: run { _message.value = "Pilih game dulu"; return }
        _gameBusy.value = true
        viewModelScope.launch {
            val result = repo.runCommands(
                listOf(
                    "dumpsys deviceidle whitelist +$pkg",
                    "am set-standby-bucket $pkg active",
                    "cmd appops set $pkg RUN_ANY_IN_BACKGROUND allow",
                ),
            )
            _message.value = if (result.ok) "Game ditahan di latar: $pkg"
            else "Gagal: ${result.output.ifBlank { "exit ${result.exitCode}" }}"
            _gameBusy.value = false
        }
    }

    // ponytail: standby bucket di-reset ke "frequent", bukan nilai asli (AOSP tak punya "get
    // default"). Cukup untuk berhenti memaksa "active"; sistem re-bucket sendiri dari pemakaian.
    fun releaseGameBackground() {
        if (_gameBusy.value) return
        val pkg = _gamePkg.value ?: return
        _gameBusy.value = true
        viewModelScope.launch {
            val result = repo.runCommands(
                listOf(
                    "dumpsys deviceidle whitelist -$pkg",
                    "am set-standby-bucket $pkg frequent",
                    "cmd appops set $pkg RUN_ANY_IN_BACKGROUND default",
                ),
            )
            _message.value = if (result.ok) "Pelepasan latar: $pkg"
            else "Gagal: ${result.output.ifBlank { "exit ${result.exitCode}" }}"
            _gameBusy.value = false
        }
    }

    /** AOT compile runs long, so it's detached on-device (`&`); we only report that it started. */
    fun compileGameAot() {
        if (_gameBusy.value) return
        val pkg = _gamePkg.value ?: run { _message.value = "Pilih game dulu"; return }
        _gameBusy.value = true
        viewModelScope.launch {
            val result = repo.runCommands(
                listOf("nohup cmd package compile -f -m everything $pkg >/dev/null 2>&1 &"),
            )
            _message.value = if (result.ok) "Kompilasi AOT dimulai (latar): $pkg"
            else "Gagal: ${result.output.ifBlank { "exit ${result.exitCode}" }}"
            _gameBusy.value = false
        }
    }

    fun resetGameAot() {
        if (_gameBusy.value) return
        val pkg = _gamePkg.value ?: return
        _gameBusy.value = true
        viewModelScope.launch {
            val result = repo.runCommands(
                listOf("nohup cmd package compile --reset $pkg >/dev/null 2>&1 &"),
            )
            _message.value = if (result.ok) "AOT direset (default device): $pkg"
            else "Gagal: ${result.output.ifBlank { "exit ${result.exitCode}" }}"
            _gameBusy.value = false
        }
    }

    /** Lighter AOT pass: verifies/compiles without the full `everything` cost. */
    fun verifyGameAot() {
        if (_gameBusy.value) return
        val pkg = _gamePkg.value ?: run { _message.value = "Pilih game dulu"; return }
        _gameBusy.value = true
        viewModelScope.launch {
            val result = repo.runCommands(
                listOf("nohup cmd package compile -m verify -f $pkg >/dev/null 2>&1 &"),
            )
            _message.value = if (result.ok) "Verifikasi AOT dimulai (latar): $pkg"
            else "Gagal: ${result.output.ifBlank { "exit ${result.exitCode}" }}"
            _gameBusy.value = false
        }
    }

    /** Forces the panel to its highest-refresh display mode via `cmd display`. */
    fun forceMaxDisplayMode() {
        val mode = display()?.supportedModes?.maxByOrNull { it.refreshRate }
        if (mode == null) {
            _message.value = "Mode tampilan tidak terdeteksi"
            return
        }
        viewModelScope.launch {
            val result = repo.runCommands(
                listOf(
                    "cmd display set-user-preferred-display-mode ${mode.physicalWidth} ${mode.physicalHeight} ${mode.refreshRate.toInt()} 0",
                ),
            )
            _message.value = if (result.ok) "Panel dipaksa ke ${mode.refreshRate.toInt()} Hz"
            else "Gagal: ${result.output.ifBlank { "exit ${result.exitCode}" }}"
        }
    }

    fun clearDisplayMode() {
        viewModelScope.launch {
            val result = repo.runCommands(listOf("cmd display clear-user-preferred-display-mode 0"))
            _message.value = if (result.ok) "Paksa mode panel dilepas" else "Gagal melepas mode panel"
        }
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
