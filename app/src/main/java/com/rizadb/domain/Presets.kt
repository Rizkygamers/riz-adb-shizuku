package com.rizadb.domain

/**
 * Dashboard one-tap profiles. Each preset sets the listed tweaks (id -> enabled) and leaves
 * unrelated tweaks untouched.
 */
data class Preset(
    val id: String,
    val name: String,
    val tagline: String,
    val description: String,
    val states: Map<String, Boolean>,
)

object Presets {

    val all: List<Preset> = listOf(
        Preset(
            id = "power_saving",
            name = "Power Saving",
            tagline = "Hemat baterai",
            description = "Hemat agresif: battery saver, layar 60Hz, mode dinamis, cache & scan dibatasi.",
            states = mapOf(
                "fixed_perf" to false,
                "adaptive_power_off" to false,
                "thermal_override" to false,
                "display_match_content" to false,
                "wifi_low_latency" to false,
                "ram_cache_limit" to true,
                "low_power_mode" to true,
                "refresh_cap_60" to true,
                "ping_stability" to true,
                "doze" to true,
            ),
        ),
        Preset(
            id = "balanced",
            name = "Balanced",
            tagline = "Default stock",
            description = "Kembali ke default/stock: tweak performa dimatikan.",
            states = mapOf(
                "fixed_perf" to false,
                "adaptive_power_off" to false,
                "thermal_override" to false,
                "display_match_content" to false,
                "wifi_low_latency" to false,
                "ram_cache_limit" to false,
                "low_power_mode" to false,
                "refresh_cap_60" to false,
                "ping_stability" to false,
                "doze" to false,
            ),
        ),
        Preset(
            id = "performance",
            name = "Performance",
            tagline = "Performa tinggi",
            description = "Kunci clock tinggi, refresh penuh, cache dibatasi.",
            states = mapOf(
                "fixed_perf" to true,
                "adaptive_power_off" to true,
                "thermal_override" to false,
                "display_match_content" to true,
                "wifi_low_latency" to true,
                "ram_cache_limit" to true,
                "low_power_mode" to false,
                "refresh_cap_60" to false,
                "ping_stability" to true,
                "doze" to false,
            ),
        ),
        Preset(
            id = "extreme",
            name = "Extreme",
            tagline = "Maksimal + panas",
            description = "Semua performa maksimal + Override Thermal (device lebih panas).",
            states = mapOf(
                "fixed_perf" to true,
                "adaptive_power_off" to true,
                "thermal_override" to true,
                "display_match_content" to true,
                "wifi_low_latency" to true,
                "ram_cache_limit" to true,
                "low_power_mode" to false,
                "refresh_cap_60" to false,
                "ping_stability" to true,
                "doze" to false,
            ),
        ),
    )
}
