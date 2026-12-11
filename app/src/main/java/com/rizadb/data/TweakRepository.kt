package com.rizadb.data

import com.rizadb.core.ShellExecutor
import com.rizadb.core.ShellResult
import com.rizadb.domain.Tweak

class TweakRepository(private val shell: ShellExecutor) {

    /** Reads the live system state for [tweak]; false on any error/unsupported ROM. */
    suspend fun status(tweak: Tweak): Boolean =
        runCatching { tweak.isOn(shell.exec(tweak.statusCommand).stdout) }.getOrDefault(false)

    suspend fun setEnabled(tweak: Tweak, enabled: Boolean): ShellResult =
        runCommands(if (enabled) tweak.onCommands else tweak.offCommands)

    /** Runs the OFF commands, which per PRD restore the system default. */
    suspend fun reset(tweak: Tweak): ShellResult = runCommands(tweak.offCommands)

    /** Runs [commands] in order; returns combined output. Non-zero exit of any step fails the batch. */
    suspend fun runCommands(commands: List<String>): ShellResult {
        val out = StringBuilder()
        val err = StringBuilder()
        val start = System.currentTimeMillis()
        var code = 0
        for (command in commands) {
            val r = shell.exec(command)
            if (r.stdout.isNotBlank()) out.append(r.stdout.trim()).append('\n')
            if (r.stderr.isNotBlank()) err.append(r.stderr.trim()).append('\n')
            if (!r.ok) code = r.exitCode
        }
        return ShellResult(out.toString(), err.toString(), code, System.currentTimeMillis() - start)
    }
}
