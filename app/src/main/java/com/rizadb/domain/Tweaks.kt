package com.rizadb.domain

/** Built-in tweaks: PRD F2, F3, F5, F6, F9, F11 plus the extra performance toggles. */
object Tweaks {

    val all: List<Tweak> = listOf(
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
            transient = true,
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
            id = "fixed_perf",
            name = "Mode Performa Tetap",
            description = "Kunci CPU/GPU di mode performa tinggi (fixed performance mode) agar clock tidak turun saat beban naik.",
            onCommands = listOf("cmd power set-fixed-performance-mode-enabled true"),
            offCommands = listOf("cmd power set-fixed-performance-mode-enabled false"),
            statusCommand = "",
            isOn = { it.trim().equals("true", ignoreCase = true) },
            warning = "Boros baterai & panas naik. OFF = mode dinamis (scaling normal).",
            statusReadable = false,
            transient = true,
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
            transient = true,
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
            transient = true,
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
            transient = true,
        ),
        Tweak(
            id = "low_power_mode",
            name = "Mode Hemat Baterai (Low Power)",
            description = "Nyalakan battery saver Android: batasi aktivitas latar, lokasi, dan performa.",
            onCommands = listOf("cmd power set-mode 1"),
            offCommands = listOf("cmd power set-mode 0"),
            statusCommand = "settings get global low_power",
            isOn = { it.trim() == "1" },
            warning = "Agresif: sinkronisasi/notifikasi bisa tertunda dan performa turun. Bisa mati sendiri saat dicas penuh.",
        ),
        Tweak(
            id = "refresh_cap_60",
            name = "Hemat Refresh (Kunci 60Hz)",
            description = "Batasi refresh layar ke 60Hz supaya panel tidak naik ke 90/120Hz.",
            onCommands = listOf(
                "settings put system min_refresh_rate 60",
                "settings put system peak_refresh_rate 60",
            ),
            offCommands = listOf(
                "settings delete system min_refresh_rate",
                "settings delete system peak_refresh_rate",
            ),
            statusCommand = "settings get system peak_refresh_rate; settings get system min_refresh_rate",
            isOn = { raw ->
                val values = raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
                values.size >= 2 && values.all { it.toFloatOrNull()?.let { hz -> hz <= 60f } == true }
            },
            warning = "Sama dengan mengunci refresh di kartu Refresh Rate. Layar terasa kurang mulus untuk panel 90/120Hz.",
        ),
    )
}
