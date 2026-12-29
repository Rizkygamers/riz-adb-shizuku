package com.rizadb.domain

/**
 * A single toggleable tweak. Adding a feature = adding one [Tweak] to [Tweaks.all];
 * no UI change needed (see PRD §9).
 *
 * @param onCommands executed in order to turn the tweak ON
 * @param offCommands executed in order to turn the tweak OFF / reset to system default
 * @param statusCommand command whose raw output is parsed by [isOn]
 * @param statusReadable false when the ROM has no way to read this tweak's state back
 *   (e.g. fixed performance mode: `cmd power` only has `set-...`, no `get-...`). The
 *   UI then remembers the last requested state for the current app session.
 * @param transient true when the effect is lost on reboot (setprop, forced thermal/fixed
 *   perf modes, wifi low-latency, force-idle) and must be re-applied manually.
 */
data class Tweak(
    val id: String,
    val name: String,
    val description: String,
    val onCommands: List<String>,
    val offCommands: List<String>,
    val statusCommand: String,
    val isOn: (String) -> Boolean,
    val warning: String? = null,
    val statusReadable: Boolean = true,
    val transient: Boolean = false,
)
