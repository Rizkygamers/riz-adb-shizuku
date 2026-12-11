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
import java.lang.reflect.Method
import java.util.concurrent.atomic.AtomicReference

/** [ShellExecutor] backed by Shizuku's remote process. Each call spawns a fresh `sh -c`. */
class ShizukuShellExecutor : ShellExecutor {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val current = AtomicReference<Process?>(null)

    /**
     * Shizuku 13 made `Shizuku.newProcess` private in the client API, but the server still
     * implements the `newProcess` binder transaction, so we access it reflectively.
     */
    private val newProcessMethod: Method by lazy {
        Shizuku::class.java
            .getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java,
            )
            .apply { isAccessible = true }
    }

    private fun spawn(command: String): Process {
        val result = newProcessMethod.invoke(null, arrayOf("sh", "-c", command), null, null)
        return result as Process
    }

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
            spawn(command)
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
