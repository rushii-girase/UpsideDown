# Everyday Offline Tools Roadmap — Primary-Source API Research

**Date:** 2026-12-25  
**Project:** UpsideDown (`d:\UpsideDown`)  
**Constraints:** 100% offline (NO `INTERNET`), no root, zero ads/tracking, zero new Gradle deps where possible, works in both **M3 Expressive Bento** and **Pocket Instrument** themes.

---

## Tier 1 — Zero New Permissions (Best Immediate Wins)

| Tool | Everyday Use Case | Android SDK API (Primary Source) | Extra Permissions | Theme Fit |
| :--- | :--- | :--- | :--- | :--- |
| **1. Keep Screen On (Caffeine)** | Reading recipes, PDFs, coding docs, boarding passes, charging on desk without screen timing out (`5m / 15m / 30m / ∞`) | `PowerManager.WakeLock` + `TileService` (Quick Settings tile) + `Settings.System.SCREEN_OFF_TIMEOUT` (app already has `WAKE_LOCK` & `WRITE_SETTINGS`!) | **None** | Expressive Amber pill timer / Pocket countdown tick ring + 1×1 widget |
| **2. Torch Studio (Dimmer + Strobe + SOS)** | Adjustable flashlight brightness (Android 13+), desk lamp/screen soft light, SOS/bike blink strobe | `CameraManager.setTorchMode()` (API 23+, no `CAMERA` perm) & `turnOnTorchWithStrengthLevel()` / `getTorchStrengthLevel()` (API 33+) | **None** | Expressive vertical pill slider / Pocket radial intensity dial + Quick Tile |
| **3. Spirit Level & Clinometer** | Hanging frames/shelves, leveling desks/camera tripods, checking ramp angles | `SensorManager` with `Sensor.TYPE_GRAVITY` (zero extra perms) | **None** | Expressive floating Mint bubble / Pocket crosshair + dual-axis degree readout |
| **4. Compass & Magnetic Meter** | Hiking, direction checking, checking magnet/speaker interference (`µT`) | `SensorManager` with `Sensor.TYPE_ROTATION_VECTOR` + `Sensor.TYPE_MAGNETIC_FIELD` | **None** | Expressive soft dial / Pocket machined 360° degree ring |
| **5. Lux Light Meter** | Checking desk/room lighting for eyes, plant placement, photography | `SensorManager` with `Sensor.TYPE_LIGHT` (`event.values[0]` in lux) | **None** | Expressive smooth arc / Pocket monospace `tnum` readout |
| **6. Device Quick Settings Tiles** | One-tap control from Android shade for Auto-Rotate, 180° Flip, StandBy, Battery HUD, Network HUD, Caffeine, Torch | `android.service.quicksettings.TileService` (`BIND_QUICK_SETTINGS_TILE` service attr) | **None** (uses existing perms) | Native system shade integration |

---

## Tier 2 — Minimal Everyday Utilities (No Internet)

| Tool | Everyday Use Case | Android SDK API | Extra Permissions | Notes |
| :--- | :--- | :--- | :--- | :--- |
| **7. Focus / Pomodoro + Interval Timer** | Study/work sprints, workouts, cooking — promoted from StandBy Panel 2 to a full portrait tool with session history | `CountDownTimer` / `Handler` + `Vibrator` + existing `FocusRingView` | **None** (`VIBRATE` optional) | Reuses existing StandBy Focus engine + widget! |
| **8. Dead-Pixel / Screen & Touch Tester** | Checking a used phone, new screen protector, or ghost touch issues | Pure full-screen `View` color cycle (R/G/B/W/K/Gradients) + touch trail `Canvas` | **None** | 100 lines of Kotlin, super practical |
| **9. Unit & Quick Converter** | Everyday length, weight, temp, data (`MB`/`GiB`), speed (`MB/s` ↔ `Mbps`), battery (`mAh` ↔ `Wh`) | Pure Kotlin math | **None** | Fits UpsideDown's telemetry DNA perfectly |
| **10. Speaker Water-Eject / Tone Generator** | Clearing dust/water from phone speaker (`165 Hz`–`400 Hz` sine sweep) + hearing/speaker L/R test | `android.media.AudioTrack` (PCM sine wave synthesis) | **None** | Huge day-to-day crowd favorite! |
| **11. Decibel / Sound Level Meter** | Checking noisy cafés, concerts, fans, AC hum | `AudioRecord` / `MediaRecorder.maxAmplitude` | `RECORD_AUDIO` (optional runtime) | Clear note: uncalibrated relative dB; offline only |

---

## Tier 3 — High-Impact Power-User Additions

- **Local Clipboard History / Scratchpad** (manual paste button — zero background snooping, quick notes synced with StandBy Desk Note).
- **Offline Storage & RAM Snapshot** (`StatFs` + `ActivityManager.MemoryInfo` — **zero new permissions**, super clean bento card!).
- **Charging Alarm (Target % Alert)** (notify/vibrate at 80% or 95% using existing `BatteryLogService` — protects battery longevity!).

---

## Primary Sources Cited
- Android Developers — *CameraManager (`setTorchMode`, `turnOnTorchWithStrengthLevel`, `getTorchStrengthLevel`)*: https://developer.android.com/reference/android/hardware/camera2/CameraManager
- Android Developers — *Sensors Overview (`TYPE_GRAVITY`, `TYPE_ROTATION_VECTOR`, `TYPE_MAGNETIC_FIELD`, `TYPE_LIGHT`)*: https://developer.android.com/develop/sensors-and-location/sensors/sensors_overview
- Android Developers — *Create custom Quick Settings tiles (`TileService`)*: https://developer.android.com/develop/ui/views/quicksettings-tiles
- Android Developers — *WakeLock (`PowerManager`)*: https://developer.android.com/develop/background-work/background-tasks/awake/wakelock

---

## Recommended First 3 to Build Next
1. **Caffeine (Keep Screen On)** — zero new permissions, works in Hub, Quick Settings shade, and Widgets; genuinely used every single day.
2. **Level + Compass + Lux ("Field Sensors" 3-in-1 tool)** — zero new permissions, showcases both **M3 Expressive Bento** and **Pocket Instrument** Canvas graphics beautifully.
3. **Speaker Water-Eject + Charging Target % Alarm** — zero new permissions, high everyday utility, reuses existing `BatteryLogService` for the charging alert.
