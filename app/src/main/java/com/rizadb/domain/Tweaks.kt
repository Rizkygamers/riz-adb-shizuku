package com.rizadb.domain

/** Built-in tweaks: PRD F2, F3, F5, F6, F9, F11 plus the extra performance toggles. */
object Tweaks {

    val all: List<Tweak> = listOf(
        Tweak(
            id = "dynamic_cpu_gpu",
            name = "Dynamic CPU & GPU",
            description = "Biarkan CPU/GPU memakai mode dinamis (scaling normal) alih-alih fixed performance mode.",
            onCommands = listOf("cmd power set-fixed-performance-mode-enabled false"),
            offCommands = listOf("cmd power set-fixed-performance-mode-enabled true"),
            statusCommand = "",
            isOn = { it.trim().equals("false", ignoreCase = true) },
            warning = "Tidak didukung di semua ROM/versi Android.",
            statusReadable = false,
        ),
        Tweak(
            id = "gpu_overlay",
            name = "Optimisasi Grafis GPU",
            description = "Pakai hardware overlay untuk komposisi layar (default sistem).",
            onCommands = listOf("settings put global disable_hw_overlays 0 2>/dev/null"),
            offCommands = listOf("settings put global disable_hw_overlays 1 2>/dev/null"),
            statusCommand = "settings get global disable_hw_overlays 2>/dev/null",
            isOn = { it.trim() == "0" },
            warning = "Mematikan overlay memaksa komposisi lewat GPU dan bisa memengaruhi kompatibilitas.",
        ),
        Tweak(
            id = "force_msaa",
            name = "Kurangi Beban GPU (Force MSAA)",
            description = "Matikan MSAA paksa pada aplikasi OpenGL ES/EGL agar beban render lebih ringan.",
            onCommands = listOf(
                "settings put global debug.egl.force_msaa 0 2>/dev/null",
                "setprop debug.egl.force_msaa false 2>/dev/null",
            ),
            offCommands = listOf(
                "settings delete global debug.egl.force_msaa 2>/dev/null",
                "setprop debug.egl.force_msaa '' 2>/dev/null",
            ),
            statusCommand = "getprop debug.egl.force_msaa",
            isOn = { it.trim().equals("false", ignoreCase = true) },
            warning = "Nilai setprop hilang setelah reboot; sebagian ROM mengabaikannya.",
        ),
        Tweak(
            id = "balance_animation",
            name = "Balance Animation",
            description = "Skala animasi sistem 0,75x agar lebih responsif tanpa semua transisi hilang.",
            onCommands = listOf(
                "settings put global window_animation_scale 0.75",
                "settings put global transition_animation_scale 0.75",
                "settings put global animator_duration_scale 0.75",
            ),
            offCommands = listOf(
                "settings put global window_animation_scale 1.0",
                "settings put global transition_animation_scale 1.0",
                "settings put global animator_duration_scale 1.0",
            ),
            statusCommand = "settings get global window_animation_scale; " +
                "settings get global transition_animation_scale; " +
                "settings get global animator_duration_scale",
            isOn = { raw ->
                val values = raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
                values.size >= 3 && values.all { it == "0.75" }
            },
        ),
        Tweak(
            id = "doze",
            name = "Doze Paksa",
            description = "Paksa perangkat masuk mode Doze untuk menghemat baterai.",
            onCommands = listOf(
                "dumpsys deviceidle enable all",
                "dumpsys deviceidle force-idle",
            ),
            offCommands = listOf("dumpsys deviceidle unforce"),
            statusCommand = "dumpsys deviceidle get deep",
            isOn = { raw ->
                val t = raw.trim()
                t.contains("IDLE", ignoreCase = true) && !t.contains("ACTIVE", ignoreCase = true)
            },
            warning = "Doze bisa batal sendiri saat layar menyala/bergerak; notifikasi bisa tertunda.",
        ),
        Tweak(
            id = "ping_stability",
            name = "Improved Ping Stability",
            description = "Matikan scan WiFi & Bluetooth background untuk mengurangi lonjakan ping.",
            onCommands = listOf(
                "settings put global wifi_scan_always_enabled 0",
                "settings put global ble_scan_always_enabled 0",
            ),
            offCommands = listOf(
                "settings put global wifi_scan_always_enabled 1",
                "settings put global ble_scan_always_enabled 1",
            ),
            statusCommand = "settings get global wifi_scan_always_enabled; " +
                "settings get global ble_scan_always_enabled",
            isOn = { raw ->
                val values = raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
                values.size >= 2 && values.all { it == "0" }
            },
            warning = "Akurasi lokasi dan auto-connect Bluetooth bisa berkurang.",
        ),
        Tweak(
            id = "vsync_off",
            name = "Nonaktifkan V-Sync",
            description = "Set swap interval 0 agar frame tidak menunggu refresh layar (potensi FPS lebih tinggi).",
            onCommands = listOf("setprop debug.gr.swapinterval 0 2>/dev/null"),
            offCommands = listOf("setprop debug.gr.swapinterval 1 2>/dev/null"),
            statusCommand = "getprop debug.gr.swapinterval",
            isOn = { it.trim() == "0" },
            warning = "Bisa menyebabkan screen tearing; hilang setelah reboot dan diabaikan sebagian app/ROM.",
        ),
        Tweak(
            id = "hw_gpu_accel",
            name = "Hardware GPU Acceleration",
            description = "Paksa akselerasi GPU hardware untuk rendering aplikasi (debug.egl.hw).",
            onCommands = listOf("setprop debug.egl.hw 1 2>/dev/null"),
            offCommands = listOf("setprop debug.egl.hw '' 2>/dev/null"),
            statusCommand = "getprop debug.egl.hw",
            isOn = { it.trim() == "1" },
            warning = "Hilang setelah reboot; sebagian ROM mengabaikannya.",
        ),
        Tweak(
            id = "fixed_perf",
            name = "Mode Performa Tetap",
            description = "Kunci CPU/GPU di mode performa tinggi (fixed performance mode) agar clock tidak turun saat beban naik.",
            onCommands = listOf("cmd power set-fixed-performance-mode-enabled true"),
            offCommands = listOf("cmd power set-fixed-performance-mode-enabled false"),
            statusCommand = "",
            isOn = { it.trim().equals("true", ignoreCase = true) },
            warning = "Boros baterai & panas naik. Kebalikan dari tweak \"Dynamic CPU & GPU\".",
            statusReadable = false,
        ),
        Tweak(
            id = "thermal_override",
            name = "Override Thermal (temporer)",
            description = "Paksa Android melaporkan status termal NONE agar framework tidak buru-buru menurunkan FPS/brightness.",
            onCommands = listOf("cmd thermalservice override-status 0"),
            offCommands = listOf("cmd thermalservice reset"),
            statusCommand = "dumpsys thermalservice 2>/dev/null | grep -E 'IsStatusOverride|Thermal Status'",
            isOn = { it.contains("IsStatusOverride: true") },
            warning = "Hanya level framework; throttle kernel/vendor MTK tetap jalan. Hilang saat reboot dan bikin panas menumpuk.",
        ),
        Tweak(
            id = "game_fps_cap_off",
            name = "Lepas Cap FPS Bawaan (60)",
            description = "Matikan game default frame rate Android supaya game tidak otomatis dikunci 60 FPS.",
            onCommands = listOf("setprop debug.graphics.game_default_frame_rate.disabled true"),
            offCommands = listOf("setprop debug.graphics.game_default_frame_rate.disabled false"),
            statusCommand = "getprop debug.graphics.game_default_frame_rate.disabled",
            isOn = { it.trim().equals("true", ignoreCase = true) },
            warning = "Berlaku bila ROM memakai fitur ini (ro.surface_flinger.game_default_frame_rate_override). Hilang setelah reboot; game harus dibuka ulang.",
        ),
        Tweak(
            id = "ram_cache_limit",
            name = "Batasi Cache Proses (RAM)",
            description = "Batasi app latar yang ditahan sistem jadi 16 agar RAM lebih lega buat game.",
            onCommands = listOf("device_config put activity_manager max_cached_processes 16"),
            offCommands = listOf("device_config delete activity_manager max_cached_processes"),
            statusCommand = "device_config get activity_manager max_cached_processes",
            isOn = { it.trim() == "16" },
            warning = "App yang sering dipindah akan lebih sering reload. Sebagian ROM menolak device_config.",
        ),
        Tweak(
            id = "adaptive_power_off",
            name = "Matikan Adaptive Power Saver",
            description = "Matikan penghemat daya adaptif agar sistem tidak menurunkan performa saat baterai menurun.",
            onCommands = listOf("cmd power set-adaptive-power-saver-enabled false"),
            offCommands = listOf("cmd power set-adaptive-power-saver-enabled true"),
            statusCommand = "",
            isOn = { it.trim().equals("false", ignoreCase = true) },
            warning = "Tidak ada perintah baca-balik; status diingat per sesi. Lebih boros baterai.",
            statusReadable = false,
        ),
        Tweak(
            id = "display_match_content",
            name = "Refresh Tidak Diturunkan",
            description = "Matikan 'match content frame rate' agar refresh layar tidak otomatis turun mengikuti isi (mis. video 24fps).",
            onCommands = listOf("cmd display set-match-content-frame-rate-pref 0"),
            offCommands = listOf("cmd display set-match-content-frame-rate-pref 1"),
            statusCommand = "cmd display get-match-content-frame-rate-pref",
            isOn = { it.contains("0") || it.contains("NEVER") },
            warning = "Default AOSP = 1 (seamless-only). Bisa membuat refresh tetap tinggi walau layar diam.",
        ),
        Tweak(
            id = "wifi_low_latency",
            name = "WiFi Low-Latency",
            description = "Minta WiFi mode latency rendah supaya ping/gerak di game online lebih stabil.",
            onCommands = listOf("cmd wifi force-low-latency-mode enabled"),
            offCommands = listOf("cmd wifi force-low-latency-mode disabled"),
            statusCommand = "",
            isOn = { it.trim().equals("enabled", ignoreCase = true) },
            warning = "Tidak ada baca-balik; status diingat per sesi. Efeknya tergantung router/ROM dan bisa menambah pemakaian baterai.",
            statusReadable = false,
        ),
    )
}
