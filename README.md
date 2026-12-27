# ARAY — Photo Booth & Event Experience (Android)

> *Are you Ready? and....Yapping!* · **Yap. Snap. Repeat.**

Native Android rewrite of the **ARAY** photo booth and event experience platform, built with **Kotlin**, **Jetpack Compose**, **Material 3**, **CameraX**, **Room**, and **DataStore**.

## Features

- **Offline-First Event & Media Storage**: Local Room database (`aray_database.db`) with SHA-256 checksums and structured event folders (`/Events/ARAY_EVENT_YYYY_NNNN/`).
- **CameraX Photo & Video Booth**:
  - Real-time preview, front/rear flip, mirror toggle, aspect ratios (`9:16`, `1:1`, `4:3`, `16:9`), and configurable countdown (`0/3/5/7/10s`).
  - 9 camera filters (live `RenderEffect` preview on Android 12+ and baked into captured bitmaps).
  - Multi-shot photo capture with automatic built-in or custom PNG frame compositing (`Fit` / `Fill`).
  - Video recording with duration presets from 21 video templates and optional microphone audio.
  - Zero-permission Photo Picker import fallback (`PickVisualMedia`).
- **Templates**: 15 built-in layouts (Purple Haze, Gold, and Silver variants) plus custom transparent PNG frame upload with automatic alpha-hole slot detection.
- **Gallery**: Type/event filtering, sort order, deduplication, raw shot cleanup, bulk delete, pagination, full-screen photo/video viewer, print, and native sharing.
- **Sync Center**: Optional Storage Access Framework (SAF) folder backup with auto-backup toggle, pause/resume, manual sync, retry failed, and progress stats.
- **Printer**: Android Print Service integration with paper sizes (including Custom W×H mm), copies, color/grayscale, orientation, quality, image fit, and test print page.
- **QR Sharing**: Built-in ZXing QR code generator for event share links.
- **License Gate & Onboarding**: Offline SHA-256 / HMAC-SHA256 activation gate with 72-hour grace period, collapsible Developer Mode generator, and 6-step First Run setup wizard.
- **Kiosk Mode**: Locks navigation to the Booth screen with password-protected exit.
- **Adaptive UI**: Responsive sidebar navigation on tablets/landscape screens and bottom bar + More sheet on phones.

## Project Structure

```text
app/src/main/java/com/example/
├── ArayApplication.kt          # Application & manual AppContainer DI
├── MainActivity.kt             # Edge-to-edge host, SAF tree picker, routing
├── data/
│   ├── db/                     # Room entities, DAOs, database
│   ├── license/                # Offline license verification & generator
│   ├── model/                  # Domain models & formatting helpers
│   ├── repository/             # Settings, Event, and Media repositories
│   └── storage/                # StatFs, SAF backup, USB scan, print, sharing
├── domain/
│   ├── Filters.kt              # 9 ColorMatrix camera filters
│   ├── QrCodeGenerator.kt      # ZXing QR code bitmap helper
│   ├── Templates.kt            # 15 built-in templates & PNG hole compositing
│   └── VideoTemplates.kt       # 21 video template definitions
└── ui/
    ├── components/             # Shared ARAY Compose components
    ├── navigation/             # Routes & adaptive AppShell
    ├── screens/                # LicenseGate, FirstRun, Dashboard, Events,
    │                           # Booth, Gallery, Templates, SyncCenter,
    │                           # Printer, Settings
    ├── theme/                  # Purple Haze / Gold / Silver M3 theme + Inter
    └── viewmodel/              # ArayViewModel with reactive StateFlows
```

## Build

Open in Android Studio (AGP 9.1.1, Kotlin 2.2.10, JDK 21) or run:

```bash
./gradlew :app:assembleDebug
```

## Known Limitations

- **External USB Cameras (UVC / Sony PTP)**: `UsbManager` device scanning discovers connected UVC/PTP cameras, but native `libuvccamera` / Sony PTP live-view streaming is not bundled; live preview uses CameraX.
- **Palm Gesture Trigger**: Preferences and sensitivity sliders are preserved in Settings, but on-device MediaPipe hand-landmark inference is not bundled.
- **Video Motion Effects**: Video template duration presets and live filter settings are preserved, while post-capture motion/speed-ramp FFmpeg baking is omitted.
- **GIF / Boomerang Capture**: Gallery filter chips are preserved for compatibility; Booth currently captures composite photos and MP4 videos.
