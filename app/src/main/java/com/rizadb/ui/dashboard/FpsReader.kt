package com.rizadb.ui.dashboard

import com.rizadb.core.ShellExecutor

data class FpsSample(
    val fps: Float,
    val avg: Float,
    val oneLow: Float,
    val frameMs: Float,
    val jank: Int,
)

/**
 * F12 — real FPS from SurfaceFlinger frame timestamps (not an estimate).
 * Returns null when the current layer can't be resolved; callers show "FPS tidak tersedia".
 */
class FpsReader(private val shell: ShellExecutor) {

    suspend fun currentPackage(): String? {
        val out = shell.exec("dumpsys window 2>/dev/null | grep mCurrentFocus").stdout
        val fromWindow = Regex("([A-Za-z0-9_.]+)/[A-Za-z0-9_.$]+").find(out)?.groupValues?.getOrNull(1)
        if (fromWindow != null && fromWindow != "android") return fromWindow

        val alt = shell.exec("dumpsys activity activities 2>/dev/null | grep mResumedActivity").stdout
        return Regex("([A-Za-z0-9_.]+)/[A-Za-z0-9_.$]+").find(alt)?.groupValues?.getOrNull(1)
    }

    suspend fun layers(): List<String> =
        shell.exec("dumpsys SurfaceFlinger --list 2>/dev/null").stdout
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()

    suspend fun sample(): FpsSample? {
        val pkg = currentPackage() ?: return null
        val layer = layers()
            .filter { it.contains(pkg) }
            .maxByOrNull { it.length }
            ?: return null
        val raw = shell.exec("dumpsys SurfaceFlinger --latency \"$layer\" 2>/dev/null", 2_000L).stdout
        return compute(parsePresentTimes(raw))
    }

    private fun parsePresentTimes(raw: String): List<Long> {
        val lines = raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.size < 2) return emptyList()
        // First line is the refresh period in ns; the rest are "desired actual ready".
        return lines.drop(1).mapNotNull { line ->
            val parts = line.split(Regex("\\s+"))
            if (parts.size < 3) return@mapNotNull null
            val present = parts[1].toLongOrNull() ?: return@mapNotNull null
            if (present <= 0L || present == Long.MAX_VALUE) null else present
        }.sorted()
    }

    private fun compute(times: List<Long>): FpsSample? {
        if (times.size < 2) return null
        val cutoff = times.last() - 1_000_000_000L
        val window = times.filter { it >= cutoff }.ifEmpty { times }
        if (window.size < 2) return null

        val diffsMs = window.zipWithNext { a, b -> (b - a) / 1_000_000.0 }.filter { it > 0.0 }
        if (diffsMs.isEmpty()) return null

        val spanMs = (window.last() - window.first()) / 1_000_000.0
        val fps = if (spanMs > 0) ((window.size - 1) / spanMs * 1000.0).toFloat() else 0f
        val avgMs = diffsMs.average()
        val avgFps = if (avgMs > 0) (1000.0 / avgMs).toFloat() else 0f

        val sorted = diffsMs.sorted()
        val slowest = sorted[((sorted.size - 1) * 0.99).toInt().coerceIn(0, sorted.size - 1)]
        val oneLow = if (slowest > 0) (1000.0 / slowest).toFloat() else 0f
        val median = sorted[sorted.size / 2]
        val jank = diffsMs.count { it > median * 2 }

        return FpsSample(
            fps = if (fps.isFinite()) fps else 0f,
            avg = avgFps,
            oneLow = oneLow,
            frameMs = avgMs.toFloat(),
            jank = jank,
        )
    }
}
