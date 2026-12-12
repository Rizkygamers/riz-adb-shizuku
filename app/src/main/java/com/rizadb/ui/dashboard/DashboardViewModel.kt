package com.rizadb.ui.dashboard

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rizadb.ServiceLocator
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
)

class DashboardViewModel(app: Application) : AndroidViewModel(app) {

    private val shell = ServiceLocator.shell
    private val settings = ServiceLocator.settings
    private val fpsReader = ServiceLocator.fpsReader

    private val _state = MutableStateFlow(DashboardState())
    val state: StateFlow<DashboardState> = _state.asStateFlow()

    private var pollJob: Job? = null
    private var active = false
    private var prevCpu: CpuStat? = null
    private var coreCount = 8
    private var gpuReadAt = 0L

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

        _state.update { s ->
            s.copy(
                cpu = cpu,
                ram = snap.ram,
                gpu = gpu,
                fps = fps,
                cpuHistory = (s.cpuHistory + load).takeLast(60),
                fpsHistory = if (fps != null) (s.fpsHistory + fps.frameMs).takeLast(60) else s.fpsHistory,
            )
        }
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
