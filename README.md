# Riz ADB

Aplikasi Android tweak sistem lewat **Shizuku** (tanpa root, tanpa PC).
Kotlin + Jetpack Compose (Material 3). Lihat `PRD Riz ADB.md` untuk spesifikasi lengkap.

## Fitur Fase 1

- F1 Status & izin Shizuku (onboarding)
- F2 Dynamic CPU & GPU · F3 Optimisasi GPU overlay · F5 Force MSAA · F6 Balance Animation · F9 Doze · F11 Ping Stability · F13 Kunci refresh rate
- F4 Exec Cmd (terminal + riwayat + favorit)
- F7 Dashboard monitor (CPU/GPU/RAM/baterai)
- F8 Optimasi aplikasi (dexopt) · F10 Bersihkan cache
- F12 FPS real-time + overlay

## Build

Tidak perlu Android Studio/Gradle di lokal. Build via GitHub Actions.

1. Push repo ke GitHub (`main`).
2. Build debug otomatis jalan tiap push/PR (`Actions` → artifact `riz-adb-debug`).
3. Rilis: buat tag `v*` → APK release bertanda tangan dilampirkan ke GitHub Release.

### Secrets (untuk release)

`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.

```bash
base64 -w0 keystore.jks   # isi KEYSTORE_BASE64
```

### Build lokal (opsional)

Butuh JDK 17 + Gradle 8.9 + Android SDK 35, lalu `gradle assembleDebug`.

## Struktur

```
app/src/main/java/com/rizadb/
  core/     ShellExecutor (Shizuku.newProcess), status Shizuku
  domain/   Tweak + registry (Tweaks)
  data/     TweakRepository, SettingsStore, HistoryStore
  ui/       dashboard, tweak, apps, shell, onboarding, theme
```

Setiap tweak toggle = satu entri di `domain/Tweaks.kt`; UI tidak perlu diubah.
