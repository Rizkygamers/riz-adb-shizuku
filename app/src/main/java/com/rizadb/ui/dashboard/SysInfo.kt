package com.rizadb.ui.dashboard

import com.rizadb.core.ShellExecutor

data class CpuStat(val idle: Long, val total: Long)
data class CpuInfo(val loadPercent: Int, val freqsMHz: List<Int>)
data class RamInfo(val usedGb: Float, val totalGb: Float, val swapUsedGb: Float, val swapTotalGb: Float)
data class GpuInfo(val name: String, val freqMHz: Int?, val loadPercent: Int?)
data class SysSnapshot(val cpuStat: CpuStat?, val ram: RamInfo?, val freqsMHz: List<Int>)

/**
 * Reads /proc and /sys through Shizuku (uid 2000). Apps can't read most of these on
 * Android 11+, so every read goes through the shell executor.
 */
object SysInfo {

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

    suspend fun gpu(shell: ShellExecutor): GpuInfo {
        val name = shell.exec("getprop ro.hardware.egl").stdout.trim().ifBlank {
            shell.exec("getprop ro.board.platform 2>/dev/null").stdout.trim()
        }.ifBlank { "GPU" }

        val cmd = "for p in " +
            "/sys/kernel/ged/hal/current_freq " +
            "/sys/kernel/ged/hal/gpu_utilization " +
            "/sys/class/kgsl/kgsl-3d0/devfreq/cur_freq " +
            "/sys/class/kgsl/kgsl-3d0/gpubusy; do " +
            "echo \"==\$p\"; cat \"\$p\" 2>/dev/null; done"
        val out = shell.exec(cmd, 3_000L).stdout

        val sections = HashMap<String, String>()
        var key: String? = null
        out.lineSequence().forEach { line ->
            if (line.startsWith("==")) {
                key = line.removePrefix("==").trim()
            } else if (key != null && line.isNotBlank()) {
                sections[key!!] = line.trim()
            }
        }

        fun freqToMHz(v: Long): Int = if (v >= 10_000_000L) (v / 1_000_000L).toInt() else (v / 1_000L).toInt()

        val mtkFreq = sections["/sys/kernel/ged/hal/current_freq"]?.toLongOrNull()?.let { freqToMHz(it) }
        val kgslFreq = sections["/sys/class/kgsl/kgsl-3d0/devfreq/cur_freq"]?.toLongOrNull()?.let { freqToMHz(it) }

        var load: Int? = sections["/sys/kernel/ged/hal/gpu_utilization"]?.toIntOrNull()
        sections["/sys/class/kgsl/kgsl-3d0/gpubusy"]?.let { busy ->
            val p = busy.split(Regex("\\s+"))
            if (p.size >= 2) {
                val b = p[0].toLongOrNull()
                val t = p[1].toLongOrNull()
                if (b != null && t != null && t > 0) load = (b * 100 / t).toInt()
            }
        }
        if (load != null) load = load!!.coerceIn(0, 100)

        return GpuInfo(name.ifBlank { "GPU" }, mtkFreq ?: kgslFreq, load)
    }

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
            swapUsedGb = gb(swapTotal - swapFree),
            swapTotalGb = gb(swapTotal),
        )
    }
}
