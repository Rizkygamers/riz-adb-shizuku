# PRD: Riz ADB

**Versi:** 0.1 (Draft awal) · **Status:** Draft · **Tanggal:** 11 Desember 2026

## 1. Ringkasan

Riz ADB adalah aplikasi Android bergaya "tweak app" yang menjalankan perintah shell lewat **Shizuku API**, jadi pengguna bisa mengubah pengaturan sistem tingkat lanjut tanpa root dan tanpa harus ngetik perintah ADB manual dari PC. Tiap tweak dibungkus jadi toggle/tombol sederhana.

## 2. Tujuan

- Bikin tweak shell yang biasanya ribet jadi bisa dilakukan dengan satu ketukan.
- Tidak butuh root; cukup Shizuku (aktif via Wireless Debugging atau ADB).
- Arsitektur tweak modular supaya fitur baru gampang ditambah.

**Non-goals (versi ini):** root-only tweak, auto-tweak saat boot, profil per-aplikasi, dukungan Android di bawah 11.

## 3. Target Pengguna

Pengguna Android menengah ke atas (gamer, tweaker, power user) yang ingin optimasi performa/grafis tapi tidak mau repot pakai PC dan terminal.

## 4. Persyaratan Teknis

- **Platform:** Android 11+ (menyesuaikan kebutuhan Shizuku non-root).
- **Akses shell:** Shizuku API (`ShizukuProvider`, `Shizuku.requestPermission`, `Shizuku.newProcess` / UserService untuk eksekusi perintah).
- **Bahasa/UI:** Kotlin + Jetpack Compose, Material 3.
- **Penyimpanan state:** DataStore (menyimpan status toggle terakhir).
- **Eksekusi:** semua perintah dijalankan di background thread (coroutine), stderr ditangkap untuk deteksi error.

## 5. Alur Pengguna

1. Buka app → app mengecek Shizuku (terpasang? berjalan? izin diberikan?).
2. Jika belum siap, tampil layar onboarding dengan langkah mengaktifkan Shizuku dan tombol minta izin.
3. Jika siap, masuk ke Dashboard sebagai halaman awal; toggle ada di menu Tweak dan terminal di menu Shell.
4. Pengguna mengetuk toggle → perintah dieksekusi → status dan hasil ditampilkan (sukses/gagal).

## 6. Fitur (Fase 1)

### F1 — Status & Izin Shizuku

Indikator status Shizuku (Tidak terpasang / Tidak berjalan / Izin belum diberikan / Siap) dengan tombol aksi yang sesuai di tiap kondisi.

### F2 — Toggle Dynamic CPU & GPU

- **Deskripsi:** mengatur apakah mode performa sistem fixed atau dinamis.
- **Perintah ON:**

```
cmd power set-fixed-performance-mode-enabled false 2>/dev/null
```

- **Perilaku:** `false` = ON, CPU/GPU memakai mode dinamis (scaling normal). Perintah OFF: `true` untuk fixed performance mode.
- **Catatan:** perintah ini mungkin tidak didukung di semua ROM/versi Android; app harus menampilkan pesan "tidak didukung" kalau gagal.

### F3 — Optimisasi Grafis GPU

- **Deskripsi:** mengatur penggunaan hardware overlay untuk komposisi layar.
- **Perintah ON:**

```
settings put global disable_hw_overlays 0 2>/dev/null
```

- **Perilaku:** nilai `0` = ON, HW overlay aktif (default sistem). Perintah OFF: nilai `1` menonaktifkan overlay sehingga komposisi dipaksa lewat GPU.

### F4 — Exec Cmd (mirip Brevent)

- **Deskripsi:** layar terminal sederhana untuk menjalankan perintah shell bebas lewat Shizuku, tanpa PC.
- **Input:** kolom perintah satu baris, tombol Run, dan tombol Stop untuk proses yang masih jalan.
- **Output:** stdout dan stderr tampil di panel scrollable secara real-time, lengkap dengan exit code dan durasi eksekusi.
- **Riwayat:** 50 perintah terakhir tersimpan dan bisa diketuk untuk dijalankan ulang.
- **Favorit:** perintah bisa disimpan dengan nama (misalnya "Matikan Doze") dan dijalankan dengan satu ketukan.
- **Utilitas:** salin output, bersihkan layar, dan bagikan output sebagai teks.
- **Contoh perintah:**

```
settings get global disable_hw_overlays
dumpsys battery
pm list packages -3
```

- **Batasan:** berjalan dengan hak akses shell (UID 2000), bukan root; perintah yang butuh root akan gagal dengan pesan error dari sistem.
- **Pengaman:** peringatan risiko saat pertama kali membuka fitur, dan konfirmasi tambahan untuk perintah berpotensi destruktif seperti `rm`, `pm uninstall`, dan `reboot`.
- **Timeout:** perintah yang tidak selesai dalam 60 detik dihentikan otomatis, kecuali pengguna memperpanjangnya.

### F5 — Kurangi Beban GPU (Force MSAA)

- **Deskripsi:** menonaktifkan MSAA yang dipaksa sistem pada aplikasi OpenGL ES/EGL, supaya beban render GPU lebih ringan.
- **Perintah ON:** kedua perintah dijalankan berurutan.

```
settings put global debug.egl.force_msaa 0 2>/dev/null
setprop debug.egl.force_msaa false 2>/dev/null
```

- **Perintah OFF (asumsi):** `settings put global debug.egl.force_msaa 1` dan `setprop debug.egl.force_msaa true`.
- **Catatan:** nilai `setprop` bersifat sementara dan kembali ke default setelah reboot; efeknya hanya terasa pada aplikasi/game yang memakai MSAA, dan pada sebagian ROM `debug.egl.force_msaa` bisa diabaikan.
- **Status:** dibaca dengan `getprop debug.egl.force_msaa` agar toggle sesuai kondisi sistem.

### F6 — Balance Animation

- **Deskripsi:** mempercepat animasi sistem ke skala 0,75x, jadi terasa lebih responsif tanpa semua transisi hilang.
- **Perintah ON:** ketiga perintah dijalankan berurutan.

```
settings put global window_animation_scale 0.75
settings put global transition_animation_scale 0.75
settings put global animator_duration_scale 0.75
```

- **Perintah OFF (asumsi):** ketiga nilai dikembalikan ke `1.0` (default sistem).
- **Status:** dibaca dengan `settings get global <nama_setting>`; toggle ON bila ketiganya bernilai 0.75.
- **Pengembangan nanti:** pilihan skala lain (0x, 0.5x, 1.5x) lewat slider atau preset.

### F7 — Dashboard Monitor (CPU, GPU, RAM, Baterai)

- **Deskripsi:** halaman utama berisi kartu monitor real-time, dengan konsep seperti dashboard DevCheck (ringkasan perangkat dalam kartu-kartu), tapi memakai tampilan Material You milik Riz ADB.
- **Kartu CPU:** beban CPU total (%), frekuensi tiap core (MHz), dan grafik area beban CPU beberapa menit terakhir.
- **Kartu GPU:** nama GPU (dari `GL_RENDERER`), frekuensi dan beban GPU (%) bila tersedia.
- **Kartu RAM:** indikator lingkaran persentase, memori terpakai dan total (GB), plus swap/zRAM bila ada.
- **Kartu Baterai:** persentase, suhu (°C), status (mengisi/mengosongkan), arus (mA), dan perkiraan sisa waktu.
- **Interval refresh:** 1 detik secara default, bisa diubah di pengaturan (0,5 / 1 / 2 / 5 detik); update berhenti saat app di background.
- **Sumber data:**

| Data | Sumber |
| --- | --- |
| Frekuensi CPU | `/sys/devices/system/cpu/cpu*/cpufreq/scaling_cur_freq` |
| Beban CPU | `/proc/stat` (selisih antar sampel) |
| RAM | `/proc/meminfo` atau `ActivityManager.MemoryInfo` |
| Baterai | `BatteryManager` dan broadcast `ACTION_BATTERY_CHANGED` |
| GPU (frekuensi/beban) | path sysfs bergantung chipset, misalnya `/sys/kernel/ged/hal/` (MediaTek) atau `/sys/class/devfreq/` |

- **Akses data:** pembacaan file sistem dijalankan lewat Shizuku karena app biasa tidak bisa membaca sebagian file `/proc` dan `/sys` di Android baru.
- **Fallback:** bila data GPU tidak ada di perangkat, kartu hanya menampilkan nama GPU dan teks "Data tidak tersedia di perangkat ini".
- **Catatan:** path GPU berbeda tiap chipset (MediaTek, Snapdragon, Exynos), jadi perlu daftar path per vendor dan deteksi otomatis.

### F8 — Optimasi Aplikasi

- **Deskripsi:** menampilkan daftar aplikasi terpasang dan mengompilasi ulang kode aplikasi (dexopt) supaya terbuka lebih cepat.
- **Daftar aplikasi:** nama, ikon, package name, dan status kompilasi terakhir; ada pencarian dan filter (Pengguna / Sistem).
- **Mode kompilasi:** `speed-profile` (default, seimbang), `speed` (lebih cepat, butuh penyimpanan lebih besar), dan `reset` (kembali ke default sistem).
- **Per aplikasi:**

```
cmd package compile -m speed-profile -f <package>
cmd package compile --reset <package>
```

- **Semua aplikasi:**

```
cmd package compile -m speed-profile -a -f
```

- **Progres:** proses berjalan di background dengan indikator progres dan tombol batal; hasil per aplikasi (berhasil/gagal) ditampilkan di akhir.
- **Catatan:** kompilasi semua aplikasi bisa memakan beberapa menit dan menaikkan suhu serta pemakaian baterai, jadi ada peringatan dan saran dijalankan saat mengisi daya.

### F9 — Doze Paksa

- **Deskripsi:** memaksa perangkat masuk mode Doze untuk menghemat baterai, dengan tombol keluar.
- **Perintah ON:**

```
dumpsys deviceidle enable all
dumpsys deviceidle force-idle
```

- **Perintah OFF:**

```
dumpsys deviceidle unforce
```

- **Status:** dibaca dengan `dumpsys deviceidle get deep`.
- **Catatan:** Doze bisa keluar sendiri saat layar menyala atau perangkat bergerak; perilaku ini perlu diuji di tiap perangkat, dan notifikasi aplikasi bisa tertunda selama Doze aktif.

### F10 — Bersihkan Cache

- **Deskripsi:** membersihkan cache aplikasi untuk melegakan penyimpanan.
- **Semua aplikasi:**

```
pm trim-caches 999G
```

- **Info:** menampilkan perkiraan ruang yang dibebaskan (selisih penyimpanan kosong sebelum dan sesudah).
- **Pengaman:** fitur ini hanya membersihkan cache; tidak ada opsi menghapus data aplikasi, karena berisiko menghapus data dan login pengguna.

### F11 — Improved Ping Stability

- **Deskripsi:** mematikan pemindaian WiFi dan Bluetooth di background supaya lonjakan ping (spike) saat main game online berkurang.
- **Perintah ON:** kedua perintah dijalankan berurutan.

```
settings put global wifi_scan_always_enabled 0
settings put global ble_scan_always_enabled 0
```

- **Perintah OFF (asumsi):** kedua nilai dikembalikan ke `1`.
- **Status:** dibaca dengan `settings get global <nama_setting>`; toggle ON bila keduanya bernilai 0.
- **Catatan:** efeknya terbatas pada spike akibat scan background, bukan menurunkan ping dasar; akurasi lokasi dan fitur seperti auto-connect Bluetooth atau pencarian perangkat bisa sedikit berkurang. Hasil perlu diuji di perangkat, karena sebagian ROM mengabaikan pengaturan ini.

### F12 — FPS Real-Time

- **Deskripsi:** menampilkan FPS aplikasi atau game yang sedang tampil di layar secara real-time, diambil dari data frame SurfaceFlinger lewat Shizuku, bukan estimasi.
- **Tampilan:** kartu FPS di Dashboard dan overlay melayang (floating) yang bisa tampil di atas game.
- **Metrik:** FPS saat ini, rata-rata, 1% low, frame time (ms), dan jumlah jank; grafik frame time beberapa detik terakhir.
- **Cara kerja:**
  1. Deteksi aplikasi di layar: `dumpsys window | grep mCurrentFocus` (atau `dumpsys activity activities`).
  2. Cari layer aplikasi tersebut: `dumpsys SurfaceFlinger --list`.
  3. Ambil timestamp frame terbaru:

```
dumpsys SurfaceFlinger --latency "<nama_layer>"
```

4. Hitung FPS dari selisih timestamp presentasi frame (`presentTime`) dalam jendela 1 detik.

- **Alternatif:** `dumpsys gfxinfo <package> framestats` sebagai cadangan untuk aplikasi biasa; kurang akurat untuk game yang merender lewat SurfaceView atau Vulkan.
- **Overlay:** memakai izin "Tampil di atas aplikasi lain" (`SYSTEM_ALERT_WINDOW`), posisi bisa digeser, ukuran dan transparansi bisa diatur; overlay ditampilkan hanya saat diaktifkan pengguna.
- **Interval:** 1 detik secara default; polling `dumpsys` berhenti otomatis saat layar mati atau fitur dimatikan.
- **Batasan:** `dumpsys` punya overhead kecil, jadi pembacaan sendiri bisa sedikit memengaruhi performa; nama layer dan format output bisa berbeda antar ROM dan versi Android, sehingga perlu diuji di perangkat target. Bila layer tidak ditemukan, app menampilkan "FPS tidak tersedia" dan bukan angka tebakan.
- **Prioritas teknis:** fitur ini paling berisiko di tahap implementasi, jadi disarankan dibuat prototipe dulu di Poco M7 Pro (Android 16) sebelum UI-nya dikerjakan.

### F13 — Kunci Refresh Rate

- **Deskripsi:** memilih dan mengunci refresh rate layar (misalnya 60 / 90 / 120Hz) tanpa masuk ke pengaturan sistem.
- **Pilihan:** daftar mode refresh rate dibaca langsung dari perangkat lewat `Display.getSupportedModes()`, jadi hanya mode yang benar-benar didukung panel yang ditampilkan.
- **Perintah (contoh kunci 90Hz):**

```
settings put system min_refresh_rate 90
settings put system peak_refresh_rate 90
```

- **Reset ke default:** `settings delete system min_refresh_rate` dan `settings delete system peak_refresh_rate`.
- **Status:** dibaca dengan `settings get system min_refresh_rate` dan `settings get system peak_refresh_rate`, lalu dibandingkan dengan refresh rate yang sedang aktif.
- **Tampilan:** pilihan berupa segmented button atau chip, dengan indikator refresh rate yang sedang aktif.
- **Catatan:** nama setting berbeda di tiap ROM (misalnya Xiaomi/HyperOS punya pengaturan sendiri), sebagian aplikasi atau mode hemat daya bisa mengabaikan nilai yang dikunci, dan mengunci rate tinggi menambah pemakaian baterai. Perlu diuji di Poco M7 Pro (HyperOS) sebelum dianggap berfungsi.

## 7. Kebutuhan Fungsional

| ID | Kebutuhan | Prioritas |
| --- | --- | --- |
| FR-1 | Deteksi dan tampilkan status Shizuku secara real-time | Wajib |
| FR-2 | Minta izin Shizuku dari dalam app | Wajib |
| FR-3 | Setiap tweak punya toggle dengan status ON/OFF | Wajib |
| FR-4 | Baca status sistem saat ini (mis. `settings get global disable_hw_overlays`) agar toggle akurat | Wajib |
| FR-5 | Tampilkan hasil eksekusi (sukses/gagal) lewat snackbar | Wajib |
| FR-6 | Log perintah yang sudah dijalankan | Sebaiknya ada |
| FR-7 | Tombol "Reset ke default" untuk semua tweak | Sebaiknya ada |

## 8. Kebutuhan Non-Fungsional

- **Keamanan:** tweak bawaan memakai perintah tetap; Exec Cmd menjalankan input bebas pengguna, hanya atas aksi eksplisit pengguna dan dengan peringatan risiko.
- **Keandalan:** timeout eksekusi (mis. 5 detik) dan penanganan error bila Shizuku mati di tengah proses.
- **Performa:** app ringan, start < 1 detik, tanpa service yang jalan terus.
- **UX:** satu layar utama, label jelas, ada deskripsi singkat dan peringatan per tweak.

## 9. Arsitektur Singkat

- **UI layer:** Compose screen + ViewModel.
- **Domain:** model `Tweak` (id, nama, deskripsi, perintah ON, perintah OFF, perintah cek status).
- **Data:** `ShellExecutor` (wrapper Shizuku) dan `TweakRepository`.
- Menambah tweak baru = menambah satu entri `Tweak` tanpa mengubah UI.

## 10. Risiko

- Perilaku tweak berbeda tiap vendor/ROM (Samsung, Xiaomi, dll.), sehingga hasilnya tidak sama di semua perangkat.
- Shizuku berhenti setelah reboot (non-root), jadi pengguna perlu mengaktifkannya ulang.
- Pengguna salah paham bahwa tweak pasti menaikkan performa; perlu disclaimer yang jujur.

## 11. Metrik Keberhasilan

- Tingkat keberhasilan eksekusi perintah ≥ 95% di perangkat yang didukung.
- Onboarding Shizuku selesai < 2 menit untuk pengguna baru.
- Tidak ada crash saat Shizuku tidak tersedia.

## 12. Pertanyaan Terbuka

1. Apakah perintah OFF-nya sudah benar: `set-fixed-performance-mode-enabled true` dan `disable_hw_overlays 1`?
2. Perlu fitur apply otomatis setelah reboot (dengan Shizuku aktif)?
3. Target versi Android minimum dan merek HP utama?
4. Exec Cmd cukup satu perintah per eksekusi, atau perlu sesi terminal interaktif (stdin) yang tetap terbuka?

## 13. Roadmap

- **Fase 1:** Status Shizuku, F2, F3, F4 (Exec Cmd), F5 (Force MSAA), F6 (Balance Animation), F7 (Dashboard Monitor), F8 (Optimasi Aplikasi), F9 (Doze Paksa), F10 (Bersihkan Cache), F11 (Ping Stability), F12 (FPS Real-Time), F13 (Kunci Refresh Rate), log dasar.
- **Fase 2:** Tweak tambahan (fitur dari kamu selanjutnya), profil preset.
- **Fase 3:** Auto-apply, backup/restore konfigurasi.

## 14. Arah Desain (UI)

Riz ADB memakai **Material You (Material 3)** dengan dynamic color, jadi tampilan mengikuti wallpaper dan tema sistem pengguna.

- **Warna:** dynamic color di Android 12+ (`dynamicLightColorScheme` / `dynamicDarkColorScheme`). Di Android 11 memakai palet statis cadangan dengan satu warna dasar.
- **Tema:** mengikuti sistem (terang/gelap), plus opsi manual di pengaturan.
- **Bentuk & komponen:** komponen Material 3 standar dengan sudut membulat bawaan; list tweak memakai baris dengan `Switch` di kanan, dikelompokkan dalam kartu tonal (`surfaceContainer`).
- **Navigasi:** bottom navigation bar dengan empat tab: Dashboard (halaman awal saat app dibuka), Tweak (daftar toggle F2, F3, F5, F6, F9, F11, F13), Aplikasi (daftar aplikasi, optimasi F8, dan bersihkan cache F10), dan Shell (berisi Exec Cmd beserta riwayat dan favorit).
- **Status Shizuku:** banner ringkas di bagian atas Dashboard, warnanya mengikuti kondisi (siap / belum aktif / izin belum diberikan).
- **Tipografi:** tipografi Material 3 bawaan untuk label dan judul; font monospace khusus untuk input perintah dan output di Exec Cmd.
- **Exec Cmd:** panel output berlatar `surfaceContainerHighest`, input perintah di bagian bawah di atas keyboard, tombol Run sebagai `FilledIconButton`.
- **Prinsip:** tanpa emoji dan tanpa gradient dekoratif; ikon dari Material Symbols; teks label singkat dan teknis.

## 15. Build & CI/CD (GitHub Actions)

Build APK dilakukan otomatis lewat GitHub Actions, jadi tidak perlu Android Studio di lokal untuk rilis.

- **Pemicu:** `push` dan `pull_request` ke branch `main` (build debug), serta tag `v*` (build release dan GitHub Release).
- **Environment:** `ubuntu-latest`, JDK 17, Gradle dengan cache.
- **Output:** APK debug sebagai artifact tiap build; APK release bertanda tangan terlampir di GitHub Release.
- **Signing:** keystore disimpan sebagai secret GitHub (base64), bersama password dan alias key; tidak pernah di-commit ke repo.
- **Secrets yang dibutuhkan:** `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
- **Pemeriksaan:** `lint` dijalankan sebelum build release.

Contoh alur kerja dasar (`.github/workflows/build.yml`):

```yaml
name: Build
on:
  push:
    branches: [main]
    tags: ['v*']
  pull_request:
    branches: [main]

jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: 17
      - uses: gradle/actions/setup-gradle@v4
      - name: Build debug
        run: ./gradlew assembleDebug
      - uses: actions/upload-artifact@v4
        with:
          name: riz-adb-debug
          path: app/build/outputs/apk/debug/*.apk
```

- **Tahap berikutnya:** menambah job release (decode keystore, `assembleRelease`, unggah ke GitHub Release) saat tag dibuat.
- **Versioning:** `versionName` mengikuti tag (misalnya `v0.1.0`), `versionCode` naik otomatis dari nomor run atau jumlah commit.
