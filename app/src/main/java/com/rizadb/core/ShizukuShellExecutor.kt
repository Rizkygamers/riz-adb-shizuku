package com.rizadb.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.util.concurrent.atomic.AtomicReference

/** [ShellExecutor] backed by `Shizuku.newProcess`. Each call spawns a fresh `sh -c`. */
class ShizukuShellExecutor : ShellExecutor {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val current = AtomicReference<Process?>(null)

    override val available: Boolean
        get() = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

    override suspend fun exec(command: String, timeoutMs: Long): ShellResult =
        execStreaming(command, timeoutMs) {}

    override suspend fun execStreaming(
        command: String,
        timeoutMs: Long,
        onLine: (String) -> Unit,
    ): ShellResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        if (!available) return@withContext ShellResult("", "Shizuku tidak aktif", -1, 0L)

        val process = try {
            Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
        } catch (t: Throwable) {
            return@withContext ShellResult("", "Gagal menjalankan: ${t.message}", -1, System.currentTimeMillis() - start)
        }
        current.set(process)

        val out = StringBuilder()
        val err = StringBuilder()
        val o = launch { readStream(process.inputStream, out, onLine) }
        val e = launch { readStream(process.errorStream, err, null) }
        val waiter = async { process.waitFor() }
        val finished = withTimeoutOrNull(timeoutMs) { waiter.await() }
        if (finished == null) process.destroy()
        runCatching { o.join(); e.join() }

        val code = runCatching { process.exitValue() }.getOrDefault(-1)
        current.compareAndSet(process, null)
        ShellResult(
            stdout = out.toString(),
            stderr = err.toString(),
            exitCode = if (finished != null) code else -2,
            durationMs = System.currentTimeMillis() - start,
        )
    }

    override fun cancel() {
        current.get()?.destroy()
    }

    private fun readStream(stream: InputStream, sink: StringBuilder, onLine: ((String) -> Unit)?) {
        try {
            BufferedReader(InputStreamReader(stream)).use { reader ->
                while (true) {
                    val line = reader.readLine() ?: break
                    sink.append(line).append('\n')
                    onLine?.invoke(line)
                }
            }
        } catch (_: Throwable) {
            // stream closed by destroy(); ignore
        }
    }
}
