package com.rizadb.core

/** Result of a single shell invocation run through Shizuku (uid 2000 / shell). */
data class ShellResult(
    val stdout: String,
    val stderr: String,
    val exitCode: Int,
    val durationMs: Long,
) {
    val ok: Boolean get() = exitCode == 0

    /** Combined output, stdout first then stderr, trimmed. */
    val output: String
        get() = listOf(stdout.trim(), stderr.trim()).filter { it.isNotEmpty() }.joinToString("\n")
}

/**
 * Runs shell commands with shell (uid 2000) privileges via Shizuku.
 * exitCode -1 = not started, -2 = killed by timeout.
 */
interface ShellExecutor {
    val available: Boolean
    suspend fun exec(command: String, timeoutMs: Long = 5_000L): ShellResult
    suspend fun execStreaming(
        command: String,
        timeoutMs: Long = 60_000L,
        onLine: (String) -> Unit,
    ): ShellResult
    fun cancel()
}
