package com.rizadb.ui.dashboard

import android.app.Application
import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rizadb.ServiceLocator
import com.rizadb.data.ConfigBackup
import com.rizadb.data.HistoryStore
import com.rizadb.domain.Preset
import com.rizadb.domain.Tweaks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

data class BatteryInfo(
    val percent: Int,
    val tempC: Float,
    val charging: Boolean,
    val currentMa: Float,
    val remainingMin: Int,
)

data class DashboardState(
    val cpu: CpuInfo? = null,
    val ram: RamInfo? = null,
    val gpu: GpuInfo? = null,
    val battery: BatteryInfo? = null,
    val fps: FpsSample? = null,
    val cpuHistory: List<Int> = emptyList(),
    val fpsHistory: List<Float> = emptyList(),
    val refreshSec: Float = 1f,
    val thermalStatus: Int? = null,
)

/** 0 NONE .. 6 SHUTDOWN, Indonesian labels for the UI. */
fun thermalLabel(status: Int): String = when (status) {
    0 -> "Normal"
    1 -> "Ringan"
    2 -> "Sedang"
    3 -> "Berat"
    4 -> "Kritis"
    5 -> "Darurat"
    6 -> "Matikan"
    else -> "#$status"
}

class DashboardViewModel(app: Application) : AndroidViewModel(app) {

    private val shell = ServiceLocator.shell
    private val settings = ServiceLocator.settings
    private val repo = ServiceLocator.tweaks
    private val fpsReader = ServiceLocator.fpsReader
    private val historyStore = HistoryStore(app)

    private val _state = MutableStateFlow(DashboardState())
    val state: StateFlow<DashboardState> = _state.asStateFlow()

    private val _activePreset = MutableStateFlow<String?>(null)
    val activePreset: StateFlow<String?> = _activePreset.asStateFlow()

    private val _presetBusy = MutableStateFlow(false)
    val presetBusy: StateFlow<Boolean> = _presetBusy.asStateFlow()

    private val _presetMessage = MutableStateFlow<String?>(null)
    val presetMessage: StateFlow<String?> = _presetMessage.asStateFlow()

    private val _backupMessage = MutableStateFlow<String?>(null)
    val backupMessage: StateFlow<String?> = _backupMessage.asStateFlow()

    private var pollJob: Job? = null
    private var active = false
    private var prevCpu: CpuStat? = null
    private var coreCount = 8
    private var gpuReadAt = 0L
    private var thermalReadAt = 0L

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) = updateBattery(intent)
    }

    init {
        val app = getApplication<Application>()
        runCatching {
            val sticky = app.registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            updateBattery(sticky)
        }
        viewModelScope.launch {
            settings.refreshIntervalSec.collect { value ->
                _state.update { it.copy(refreshSec = value) }
            }
        }
        viewModelScope.launch {
            settings.activePreset.collect { value -> _activePreset.value = value }
        }
    }

    fun applyPreset(preset: Preset) {
        if (_presetBusy.value) return
        if (!shell.available) {
            _presetMessage.value = "Shizuku tidak aktif"
            return
        }
        _presetBusy.value = true
        viewModelScope.launch {
            val byId = Tweaks.all.associateBy { it.id }
            var failed: String? = null
            for ((id, enabled) in preset.states) {
                val tweak = byId[id] ?: continue
                val result = repo.setEnabled(tweak, enabled)
                if (!result.ok && failed == null) failed = tweak.name
            }
            if (failed == null) {
                _activePreset.value = preset.id
                settings.setActivePreset(preset.id)
                _presetMessage.value = "Preset diterapkan: ${preset.name}"
            } else {
                _presetMessage.value = "Sebagian gagal ($failed) — cek izin/ROM"
            }
            _presetBusy.value = false
        }
    }

    fun setActive(value: Boolean) {
        if (value == active) return
        active = value
        if (value) startPolling() else pollJob?.cancel()
    }

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            coreCount = SysInfo.coreCount(shell)
            while (isActive) {
                pollOnce()
                val seconds = _state.value.refreshSec.coerceIn(0.5f, 5f)
                delay((seconds * 1000).toLong())
            }
        }
    }

    private suspend fun pollOnce() {
        if (!shell.available) return

        val snap = SysInfo.snapshot(shell, coreCount)
        val load = snap.cpuStat?.let { cur ->
            val previous = prevCpu
            prevCpu = cur
            if (previous != null) SysInfo.cpuLoad(previous, cur) else 0
        } ?: 0
        val cpu = CpuInfo(loadPercent = load, freqsMHz = snap.freqsMHz)

        val gpu = if (System.currentTimeMillis() - gpuReadAt >= 5_000L) {
            SysInfo.gpu(shell).also { gpuReadAt = System.currentTimeMillis() }
        } else {
            _state.value.gpu
        }
        val fps = runCatching { fpsReader.sample() }.getOrNull()
        val now = System.currentTimeMillis()
        val thermal = if (now - thermalReadAt >= 10_000L) {
            thermalReadAt = now
            SysInfo.thermalStatus(shell)
        } else {
            _state.value.thermalStatus
        }

        _state.update { s ->
            s.copy(
                cpu = cpu,
                ram = snap.ram,
                gpu = gpu,
                fps = fps,
                thermalStatus = thermal,
                cpuHistory = (s.cpuHistory + load).takeLast(60),
                fpsHistory = if (fps != null) (s.fpsHistory + fps.frameMs).takeLast(60) else s.fpsHistory,
            )
        }
    }

    // ponytail: plain JSON file in Download via MediaStore; no SAF picker for export.
    // Switch to CreateDocument when the user needs to choose the folder.
    fun exportBackup() {
        viewModelScope.launch {
            _backupMessage.value = runCatching {
                val (history, favorites) = historyStore.exportData()
                val json = ConfigBackup.exportJson(settings.exportMap(), history, favorites)
                withContext(Dispatchers.IO) {
                    val resolver = getApplication<Application>().contentResolver
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, "rizadb-backup.json")
                        put(MediaStore.Downloads.MIME_TYPE, "application/json")
                        put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    }
                    val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                        ?: error("tidak bisa menulis Download")
                    resolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                        ?: error("gagal membuka file")
                }
                "Backup tersimpan di Download/rizadb-backup.json"
            }.getOrElse { "Gagal backup: ${it.message ?: it::class.java.simpleName}" }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            _backupMessage.value = runCatching {
                val text = withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openInputStream(uri)
                        ?.bufferedReader()?.use { it.readText() }
                } ?: error("file kosong")
                val parsed = ConfigBackup.parse(text)
                if (parsed.settings.isEmpty() && parsed.history.isEmpty() && parsed.favorites.isEmpty()) {
                    error("file backup tidak valid")
                }
                settings.importMap(parsed.settings)
                historyStore.importData(parsed.history, parsed.favorites)
                "Dipulihkan: ${parsed.settings.size} setelan, ${parsed.history.size} riwayat, ${parsed.favorites.size} favorit"
            }.getOrElse { "Gagal restore: ${it.message ?: it::class.java.simpleName}" }
        }
    }

    fun copyDeviceInfo() {
        viewModelScope.launch {
            _backupMessage.value = runCatching {
                val info = buildDeviceInfo()
                val app = getApplication<Application>()
                val clipboard = app.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Riz ADB info", info))
                "Info perangkat disalin ke clipboard"
            }.getOrElse { "Gagal menyalin: ${it.message ?: it::class.java.simpleName}" }
        }
    }

    suspend fun buildDeviceInfo(): String {
        val app = getApplication<Application>()
        val version = runCatching {
            app.packageManager.getPackageInfo(app.packageName, 0).versionName
        }.getOrNull() ?: "dev"
        val sb = StringBuilder()
        sb.appendLine("Riz ADB v$version")
        sb.appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})")
        sb.appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
        sb.appendLine("Shizuku: ${if (shell.available) "aktif" else "tidak aktif"}")
        sb.appendLine("Preset: ${_activePreset.value ?: "-"}")
        _state.value.thermalStatus?.let { sb.appendLine("Thermal: ${thermalLabel(it)} ($it)") }
        val active = mutableListOf<String>()
        if (shell.available) {
            for (t in Tweaks.all) {
                if (!t.statusReadable) continue
                if (runCatching { repo.status(t) }.getOrDefault(false)) active.add(t.name)
            }
        }
        sb.append("Tweak aktif: ").append(if (active.isEmpty()) "-" else active.joinToString(", "))
        return sb.toString()
    }

    private fun updateBattery(intent: Intent?) {
        if (intent == null) return
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val percent = if (level >= 0 && scale > 0) level * 100 / scale else -1

        val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        val tempC = if (tempTenths != Int.MIN_VALUE) tempTenths / 10f else 0f

        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val bm = getApplication<Application>().getSystemService(BatteryManager::class.java)
        val rawCurrent = bm?.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: 0L
        val currentMa = if (abs(rawCurrent) > 10_000L) rawCurrent / 1000f else rawCurrent.toFloat()

        val chargeUah = bm?.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER) ?: -1L
        val remainingMin = if (chargeUah > 0 && currentMa != 0f) {
            val hours = chargeUah / (abs(currentMa) * 1000f)
            (hours * 60f).toInt()
        } else {
            -1
        }

        _state.update {
            it.copy(battery = BatteryInfo(percent, tempC, charging, currentMa, remainingMin))
        }
    }

    override fun onCleared() {
        runCatching { getApplication<Application>().unregisterReceiver(batteryReceiver) }
        super.onCleared()
    }
}
