package com.rizadb.ui.dashboard

import com.rizadb.core.ShellExecutor
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class FpsSample(
    val fps: Float,
    val avg: Float,
    val oneLow: Float,
    val frameMs: Float,
    val jank: Int,
)

/**
 * F12 — real FPS from SurfaceFlinger TimeStats (`dumpsys SurfaceFlinger --timestats`).
 *
 * Each call dumps the per-layer stats accumulated since the previous call and then clears
 * them, so the values describe roughly the last poll interval. This is the only FPS source
 * that still works on Android 14+/16 (the old `--latency` frame-stats dump is gone there),
 * hence the legacy path is kept only as a fallback for older ROMs.
 */
class FpsReader(private val shell: ShellExecutor) {

    private val mutex = Mutex()
    private var cachedAt = 0L
    private var cached: FpsSample? = null

    suspend fun currentPackage(): String? {
        val out = shell.exec(
            "dumpsys window 2>/dev/null | grep -m 1 -E 'mCurrentFocus|mFocusedApp'; " +
                "dumpsys activity activities 2>/dev/null | grep -m 1 mResumedActivity",
            3_000L,
        ).stdout
        return FOCUS_REGEX.find(out)?.groupValues?.getOrNull(1)
            ?.takeIf { it != "android" && !it.startsWith("com.android.systemui") }
    }

    /**
     * Dashboard and FPS overlay share one reader; each dump clears TimeStats, so two
     * callers polling independently would fight over the sample window.
     */
    suspend fun sample(): FpsSample? = mutex.withLock {
        val now = System.currentTimeMillis()
        if (now - cachedAt < 900L) return@withLock cached
        sampleNow().also {
            cached = it
            cachedAt = now
        }
    }

    private suspend fun sampleNow(): FpsSample? {
        val pkg = currentPackage() ?: return null
        val raw = shell.exec(
            "dumpsys SurfaceFlinger --timestats -dump -maxlayers 15 -clear -enable 2>/dev/null",
            6_000L,
        ).stdout
        parseTimestats(raw, pkg)?.let { return it }
        return latencyFallback(pkg)
    }

    private fun parseTimestats(raw: String, pkg: String): FpsSample? {
        if (raw.isBlank()) return null
        val lines = raw.lineSequence().map { it.trim() }.toList()
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            if (!line.startsWith("layerName = ")) {
                i++
                continue
            }
            val layerName = line.removePrefix("layerName = ").trim()
            val block = ArrayList<String>()
            var j = i + 1
            while (j < lines.size && !lines[j].startsWith("layerName = ")) {
                block.add(lines[j]); j++
            }
            i = j
            if (!layerName.contains(pkg)) continue

            val fps = field(block, "averageFPS")?.toFloatOrNull()
            if (fps == null || fps <= 0f) continue
            return FpsSample(
                fps = fps,
                avg = fps,
                oneLow = onePercentLow(block) ?: fps,
                frameMs = 1000f / fps,
                jank = field(block, "droppedFrames")?.toIntOrNull() ?: 0,
            )
        }
        return null
    }

    private fun field(block: List<String>, key: String): String? = block
        .firstOrNull { it.startsWith("$key = ") }
        ?.removePrefix("$key = ")
        ?.trim()

    /** 99th-percentile frame time from the present2present histogram -> "1% low" FPS. */
    private fun onePercentLow(block: List<String>): Float? {
        val idx = block.indexOfFirst { it.startsWith("present2present histogram") }
        if (idx < 0) return null
        val buckets = sortedMapOf<Int, Int>()
        var total = 0
        for (line in block.drop(idx + 1)) {
            if (!line.contains("ms=")) break
            HIST_BUCKET.findAll(line).forEach { m ->
                val ms = m.groupValues[1].toInt()
                val count = m.groupValues[2].toInt()
                buckets[ms] = (buckets[ms] ?: 0) + count
                total += count
            }
        }
        if (total == 0) return null
        var acc = 0
        val target = total * 99 / 100
        var p99: Int? = null
        for (ms in buckets.keys) {
            acc += buckets.getValue(ms)
            if (acc >= target) {
                p99 = ms
                break
            }
        }
        val percentile = p99 ?: buckets.lastKey()
        return if (percentile > 0) 1000f / percentile else null
    }

    /** Legacy frame-timestamp path, kept for ROMs where TimeStats is unavailable. */
    private suspend fun latencyFallback(pkg: String): FpsSample? {
        val candidates = shell.exec("dumpsys SurfaceFlinger --list 2>/dev/null", 4_000L).stdout
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && it.contains(pkg) && !it.contains("Background") }
            .distinct()
            .sortedWith(compareBy({ if (it.contains("SurfaceView")) 1 else 0 }, { -it.length }))
        for (layer in candidates.take(6)) {
            val raw = shell.exec("dumpsys SurfaceFlinger --latency \"$layer\" 2>/dev/null", 4_000L).stdout
            compute(parsePresentTimes(raw))?.let { return it }
        }
        return null
    }

    private fun parsePresentTimes(raw: String): List<Long> {
        val lines = raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.size < 2) return emptyList()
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

    private companion object {
        val FOCUS_REGEX = Regex("([A-Za-z0-9_.]+)/[A-Za-z0-9_.$]+")
        val HIST_BUCKET = Regex("(\\d+)ms=(\\d+)")
    }
}
