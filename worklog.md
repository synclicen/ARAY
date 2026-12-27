# ARAY Worklog

> Catatan kerja teknis ARAY. Riwayat era Capacitor/WebView (v1.0.x, termasuk
> Direct USB DSLR PTPCameraNativePlugin v1.0.142 dengan A7 IV live view fix
> D221 readiness gate) terarsip lengkap di tag `android-v1.0.142` dan
> rilis-rilis `android-v1.0.*` sebelumnya.

## 2026-12-27 — Deploy pipeline untuk native Android app

Konteks: repo `main` kini berisi **native Android rewrite** (Kotlin + Jetpack
Compose + Room + DataStore, direktori `app/`, applicationId
`com.aistudio.araybooth.kxzmtp`, commits 8cdb705 → bbc0ec → 848d5fa).
Fitur kamera native: `SonyUsbPtpController.kt`, `UniversalDslrUsbPtpController.kt`,
`PalmTriggerDetector.kt` (MediaPipe), `SonyWifiCameraClient.kt`.
Rilis terbaru era Capacitor = `android-v1.0.142` (sudah ter-release, tidak
berubah). Repo `main` hasil rewrite tidak lagi memuat `.github/` → CI lama
tidak ada → native app belum pernah di-deploy.

Yang dilakukan sesi ini (permintaan: "push, commit, and deploy terbaru"):
1. Rekonsiliasi git: noise mode-bit dihilangkan (`core.fileMode false`),
   bookkeeping lokal (dc06456: poll script + tool-results + upload) di-rebase
   di atas origin/main → push. Riwayat Capacitor tetap utuh via tag.
2. Workflow baru `.github/workflows/build-android-native.yml`, trigger tag
   `android-native-v*` (satu seri baru, tidak bentrok dengan `android-v*`
   era Capacitor):
   - JDK 21 (temurin) + Android SDK platform 36 / build-tools 36
     (AGP 9.1.1, Gradle 9.3.1, Kotlin 2.2.10 — sesuai wrapper di repo).
   - `debug.keystore` digenerate standar (repo tidak memuatnya; dipakai
     `debugConfig` untuk assembleDebug).
   - Keystore permanen: `KEYSTORE_BASE64`/`KEYSTORE_PASSWORD`/`KEY_ALIAS`/
     `KEY_PASSWORD` (secret yang sama dengan era Capacitor) → release APK
     di-sign signature tetap antar-rilis → update tanpa uninstall.
     Fallback bila secret kosong: release di-sign debug keystore
     (fresh install tetap jalan).
   - Patch CI-only (tidak mengubah file repo): stamp `versionName` dari tag +
     inject `signingConfig` ke release buildType di `app/build.gradle.kts`.
   - `rm -rf .gradle` sebelum build (cache ter-commit dibuang, anti stale).
   - assembleDebug + assembleRelease, verify via apksigner, staging
     `ARAY-Android-Native-<ver>-{debug,release}.apk`, artifacts, lalu
     softprops/action-gh-release (pola sama dengan build-android.yml lama).
3. Tag `android-native-v1.0.0` → push → CI build → release APK.

Catatan: kode native app TIDAK disentuh (kepemilikan sesi AI Studio yang
mengembangkannya; disiplin no-improvisation tetap berlaku). Sesi ini hanya
menyiapkan commit/push/deploy.

### BUILD RESULT (android-native-v1.0.0)
- Run 52130963909: **SUCCESS** — assembleDebug 3m16s + assembleRelease 2m24s,
  compile Kotlin lolos, hanya warning deprecation icon (tidak fatal).
- Run pertama (52130238376) gagal: `Keystore file app/release.keystore not
  found` — patch `file("release.keystore")` di module scope resolve ke `app/`;
  diperbaiki jadi `file("${rootDir}/release.keystore")` (commit 953ed29),
  tag dihapus dan di-push ulang.
- Release APK di-sign keystore permanen (V2 signer CN=ARAY, Jakarta — keystore
  yang sama dengan era Capacitor) → update antar-rilis native tidak perlu
  uninstall. Debug APK di-sign debug keystore standar.
- Assets:
  - ARAY-Android-Native-1.0.0-release.apk (70.4 MB)
  - ARAY-Android-Native-1.0.0-debug.apk (78.9 MB)
  - https://github.com/synclicen/ARAY/releases/tag/android-native-v1.0.0
