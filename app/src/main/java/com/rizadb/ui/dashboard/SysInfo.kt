package com.rizadb.ui.dashboard

import com.rizadb.core.GlInfo
import com.rizadb.core.ShellExecutor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class CpuStat(val idle: Long, val total: Long)
data class CpuInfo(val loadPercent: Int, val freqsMHz: List<Int>)
data class RamInfo(
    val usedGb: Float,
    val totalGb: Float,
    val freeGb: Float,
    val swapUsedGb: Float,
    val swapTotalGb: Float,
)
data class GpuInfo(val name: String, val freqMHz: Int?, val loadPercent: Int?)
data class SysSnapshot(val cpuStat: CpuStat?, val ram: RamInfo?, val freqsMHz: List<Int>)

/**
 * Reads /proc and /sys through Shizuku (uid 2000). Apps can't read most of these on
 * Android 11+, so every read goes through the shell executor.
 */
object SysInfo {

    private val NUMBER = Regex("-?\\d+")
    private val VARDUMP = Regex("([A-Za-z_]+)\\s*[:=]\\s*(-?\\d+)")

    @Volatile private var cachedGpuName: String? = null

    /** "0-7" -> 8, "0" -> 1, "0,2,4" -> 3. Defaults to 8. */
    suspend fun coreCount(shell: ShellExecutor): Int {
        val raw = shell.exec("cat /sys/devices/system/cpu/present 2>/dev/null").stdout.trim()
        if (raw.isEmpty()) return 8
        return runCatching {
            if (raw.contains("-")) {
                val end = raw.substringAfter("-").substringBefore(",").trim().toInt()
                end + 1
            } else {
                raw.split(",").count { it.isNotBlank() }
            }
        }.getOrDefault(8).coerceIn(1, 16)
    }

    /** One shell round-trip for /proc/stat + /proc/meminfo + per-core frequencies. */
    suspend fun snapshot(shell: ShellExecutor, coreCount: Int): SysSnapshot {
        val cmd = buildString {
            append("cat /proc/stat 2>/dev/null | head -1; echo @@; ")
            append("cat /proc/meminfo 2>/dev/null; echo @@; ")
            append("for i in 0 1 2 3 4 5 6 7 8 9 10 11 12 13 14 15; do ")
            append("cat /sys/devices/system/cpu/cpu\$i/cpufreq/scaling_cur_freq 2>/dev/null || echo 0; done")
        }
        val out = shell.exec(cmd, 4_000L).stdout
        val parts = out.split("@@")
        val cpuStat = parts.getOrNull(0)?.let { parseCpuStat(it) }
        val ram = parts.getOrNull(1)?.let { parseRam(it) }
        val freqs = parts.getOrNull(2)
            ?.lineSequence()
            ?.mapNotNull { it.trim().toLongOrNull() }
            ?.map { (it / 1000).toInt() }
            ?.filter { it > 0 }
            ?.take(coreCount)
            ?.toList()
            ?: emptyList()
        return SysSnapshot(cpuStat, ram, freqs)
    }

    fun cpuLoad(prev: CpuStat, cur: CpuStat): Int {
        val dTotal = cur.total - prev.total
        val dIdle = cur.idle - prev.idle
        if (dTotal <= 0) return 0
        return ((dTotal - dIdle).toDouble() / dTotal * 100).toInt().coerceIn(0, 100)
    }

    private suspend fun gpuName(shell: ShellExecutor): String {
        cachedGpuName?.let { return it }
        // GL renderer is the only reliable source for the real GPU model on this class of
        // device (MTK PowerVR exposes no readable sysfs name). Needs a thread off the main one.
        val renderer = withContext(Dispatchers.Default) { GlInfo.read()?.renderer }
            ?.trim()
            ?.takeIf { it.isNotEmpty() && !it.equals("null", true) }
        if (renderer != null) {
            cachedGpuName = renderer
            return renderer
        }
        val props = shell.exec(
            "getprop ro.hardware.egl; getprop ro.hardware.gralloc; getprop ro.hardware.vulkan; " +
                "getprop ro.board.platform",
            2_000L,
        ).stdout.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        val raw = props.joinToString(" ").lowercase()
        val name = when {
            "adreno" in raw -> "Adreno"
            "mali" in raw -> "Mali"
            "powervr" in raw || "rogue" in raw || "imagination" in raw -> "PowerVR"
            "xclipse" in raw -> "Xclipse"
            props.isNotEmpty() -> props.last().replaceFirstChar { it.uppercase() }
            else -> "GPU"
        }
        cachedGpuName = name
        return name
    }

    suspend fun gpu(shell: ShellExecutor): GpuInfo {
        val name = gpuName(shell)
        val cmd = buildString {
            append("for f in ")
            append("/sys/kernel/ged/hal/current_freq ")
            append("/sys/kernel/ged/hal/current_freqency ")
            append("/sys/kernel/debug/ged/hal/current_freqency ")
            append("/sys/class/kgsl/kgsl-3d0/devfreq/cur_freq ")
            append("/sys/class/kgsl/kgsl-3d0/gpuclk ")
            append("/sys/class/devfreq/gpufreq/cur_freq ")
            append("/sys/class/devfreq/dfrgx/cur_freq ")
            append("/sys/kernel/gpu/gpu_clock ")
            append("/sys/devices/platform/gpusysfs/gpu_clock ")
            append("/sys/devices/platform/*.mali/devfreq/*.mali/cur_freq ")
            append("; do echo \"@F\$f\"; cat \"\$f\" 2>/dev/null; done; ")
            append("for d in /sys/class/devfreq/*; do ")
            append("case \"\$d\" in *gpu*|*mali*|*kgsl*|*ged*|*rgx*|*pvr*) echo \"@F\$d/cur_freq\"; cat \"\$d/cur_freq\" 2>/dev/null;; esac; done; ")
            append("for f in ")
            append("/sys/kernel/ged/hal/gpu_utilization ")
            append("/sys/kernel/gpu/gpu_busy ")
            append("/proc/mali/utilization ")
            append("/sys/kernel/ged/hal/gpu_loading ")
            append("/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage ")
            append("; do echo \"@L\$f\"; cat \"\$f\" 2>/dev/null; done; ")
            append("echo \"@B\"; cat /sys/class/kgsl/kgsl-3d0/gpubusy 2>/dev/null; ")
            append("echo \"@P\"; cat /proc/gpufreq/gpufreq_var_dump /proc/gpufreqv2/gpufreq_var_dump 2>/dev/null | grep -iE 'cur_freq|busy|util|loading' | head -8")
        }
        val out = shell.exec(cmd, 4_000L).stdout

        val data = HashMap<String, MutableList<String>>()
        var current: String? = null
        out.lineSequence().forEach { line ->
            val t = line.trim()
            if (t.startsWith("@")) {
                current = t
                data.getOrPut(t) { mutableListOf() }
            } else if (t.isNotEmpty() && current != null) {
                data.getValue(current!!).add(t)
            }
        }

        var freqMHz: Int? = null
        run tagLoop@{
            for ((key, values) in data) {
                if (!key.startsWith("@F")) continue
                values.forEach { v ->
                    val n = NUMBER.find(v)?.value?.toLongOrNull()
                    if (n != null) {
                        val mhz = freqToMHz(n)
                        if (mhz > 0) { freqMHz = mhz; return@tagLoop }
                    }
                }
            }
        }
        if (freqMHz == null) {
            data["@P"]?.forEach { line ->
                val m = VARDUMP.find(line) ?: return@forEach
                if (m.groupValues[1].contains("freq", ignoreCase = true)) {
                    val mhz = m.groupValues[2].toLongOrNull()?.let(::freqToMHz) ?: 0
                    if (mhz > 0) freqMHz = mhz
                }
            }
        }

        var load: Int? = null
        run loadLoop@{
            for ((key, values) in data) {
                if (!key.startsWith("@L")) continue
                values.forEach { v ->
                    val n = NUMBER.find(v)?.value?.toInt()
                    if (n != null && n in 0..100) { load = n; return@loadLoop }
                }
            }
        }
        if (load == null) {
            data["@B"]?.firstOrNull()?.let { busy ->
                val p = busy.split(Regex("\\s+"))
                val b = p.getOrNull(0)?.toLongOrNull()
                val t = p.getOrNull(1)?.toLongOrNull()
                if (b != null && t != null && t > 0) load = (b * 100 / t).toInt()
            }
        }
        if (load == null) {
            data["@P"]?.forEach { line ->
                val m = VARDUMP.find(line) ?: return@forEach
                val label = m.groupValues[1].lowercase()
                if (label.contains("busy") || label.contains("util") || label.contains("loading")) {
                    load = m.groupValues[2].toLongOrNull()?.toInt()
                }
            }
        }

        return GpuInfo(name, freqMHz, load?.coerceIn(0, 100))
    }

    /** Framework thermal status (0 NONE .. 6 SHUTDOWN), null when the ROM hides it. */
    suspend fun thermalStatus(shell: ShellExecutor): Int? {
        val out = shell.exec(
            "dumpsys thermalservice 2>/dev/null | grep -E 'Thermal Status:|mStatus=' | head -4",
            3_000L,
        ).stdout
        val m = Regex("(?:Thermal Status|mStatus)\\s*[:=]\\s*(\\d+)").find(out) ?: return null
        return m.groupValues[1].toIntOrNull()?.takeIf { it in 0..6 }
    }

    /** Normalises a raw GPU clock to MHz (already-MHz values pass through). */
    private fun freqToMHz(v: Long): Int = when {
        v <= 0 -> 0
        v >= 10_000_000L -> (v / 1_000_000L).toInt()
        v >= 10_000L -> (v / 1_000L).toInt()
        else -> v.toInt()
    }.takeIf { it in 1..4000 } ?: 0

    private fun parseCpuStat(text: String): CpuStat? {
        val line = text.lineSequence().firstOrNull { it.trim().startsWith("cpu ") } ?: return null
        val parts = line.trim().split(Regex("\\s+"))
        if (parts.size < 5) return null
        val nums = parts.drop(1).mapNotNull { it.toLongOrNull() }
        if (nums.size < 4) return null
        val idle = nums[3] + (nums.getOrNull(4) ?: 0)
        return CpuStat(idle = idle, total = nums.sum())
    }

    private fun parseRam(text: String): RamInfo? {
        val values = HashMap<String, Long>()
        text.lineSequence().forEach { line ->
            val idx = line.indexOf(':')
            if (idx > 0) {
                val key = line.substring(0, idx).trim()
                val kb = line.substring(idx + 1).trim().split(Regex("\\s+")).firstOrNull()?.toLongOrNull()
                if (kb != null) values[key] = kb
            }
        }
        val total = values["MemTotal"] ?: return null
        val available = values["MemAvailable"] ?: values["MemFree"] ?: 0L
        val swapTotal = values["SwapTotal"] ?: 0L
        val swapFree = values["SwapFree"] ?: 0L
        fun gb(kb: Long) = kb / 1024f / 1024f
        return RamInfo(
            usedGb = gb(total - available),
            totalGb = gb(total),
            freeGb = gb(available),
            swapUsedGb = gb(swapTotal - swapFree),
            swapTotalGb = gb(swapTotal),
        )
    }
}
