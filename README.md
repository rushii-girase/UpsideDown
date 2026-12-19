# UpsideDown

UpsideDown is a lightweight, strictly **offline** Android utility hub combining **Screen Rotation Control**, an Apple-inspired **Landscape StandBy** lock-screen display, a no-root **Battery & Charging** monitor, and a **Network & Data** tracker.

- **No internet permission**, no ads, no accounts, no analytics, and no `NotificationListenerService`.
- Requires **Android 8.0 (API 26)** or newer (Android Studio is not required).

---

## Features

### Tool Hub
Launch straight into a clean dark Material 3 dashboard with live status cards for all four tools:
- **Rotation control** — shows the active lock mode or stopped state.
- **Landscape StandBy** — shows On/Off status, active clock face, and accent color.
- **Battery & charging** — shows live battery percentage and charging state.
- **Network & data** — shows active connection type (`Mobile` / `Wi-Fi` / `Offline`) and hotspot state.

### Screen Rotation Control
- Supports **Auto**, **Portrait**, **Landscape**, **Reverse portrait**, and **Reverse landscape**.
- Persistent notification actions: **Auto**, **Lock current**, and **Stop**.
- **Stop** restores the exact Auto-rotate and fixed orientation state captured before control started.

### Landscape StandBy *(independent On/Off toggle)*
Turns your locked phone in landscape into a calm, pure `#000000` OLED bedside or desk display across **3 swipeable panels**:

1. **Clock & Smart Stack**
   - **4 Clock Faces:** `Digital`, `Stacked`, `Flip`, and `Analog`.
   - **Mini Calendar:** Compact month grid with week number and today highlighted in your chosen accent.
   - **Battery Details:** Percentage, charging status, plugged type (`AC` / `USB` / `Wireless`), and temperature (`°C`).
   - **Day & Year Progress:** Clean dual progress bars.
   - **Custom Desk Note:** Short personal note saved locally (up to 60 characters).
2. **Music Controller**
   - Compact clock on top with permission-free **Prev / Play-Pause / Next** media controls below (uses standard Android media keys — no notification access needed).
3. **Focus Timer**
   - Circular animated progress ring with **15m**, **25m**, **45m**, and **60m** duration presets, plus **Start / Pause** and **Reset**.

**Personalization & Polish**
- **Theme Color presets:** `Teal`, `Amber`, `Ice Blue`, `Sage`, `Coral`, and `Soft White`.
- **Night Red Mode:** Automatically dims to warm-red monochrome (`#C94A3F`) in low light.
- **OLED Pixel Shift:** Gently shifts content every minute to help prevent burn-in.
- **Smooth Motion:** Directional slide+fade panel swipes, morphing pagination dots, live clock-style preview in Settings, and double-tap to close.

### Battery & Charging *(no root, strictly offline)*
- **Live Hero Card:** Device model, animated circular battery ring gauge with live wattage (`W`), charging speed & **Full in …** ETA strip, plus capacity, health, and technology summary.
- **Live Telemetry Tiles (2×2):** Current (`mA`, with `CURRENT_AVERAGE` fallback), voltage (`mV`/`V`, normalized for OEMs reporting volts or microvolts), temperature (`°C`), and power (`W`).
- **Interactive History Charts:** Pure-Canvas chart supporting **24h / 7d / 14d / 1mo / 3mo** ranges and **Level / Power / Current / Voltage / Temp** metrics, with coral temperature overlay, touch scrubbing, pinch-to-zoom, pan, and double-tap reset.
- **Lifetime Analytics & CSV Export:** Tracks charge sessions, top-ups, average charge time, discharge rate (`%/hr`), and peak temperature, with local SQLite logging (event-driven + 60s throttle, Auto Mode unplugged-only, 95-day auto-prune) and SAF **CSV export**.
- **Floating HUD Overlay:** Optional non-blocking overlay with a **3×3 anchor grid** and **Horizontal / Vertical** layout that pauses updates while the screen is off.

### Network & Data *(no root, strictly offline)*
- **Live Speed Hero Card:** Active transport (`Mobile` / `Wi-Fi` / `Hotspot`), circular speed ring gauge, download & upload speeds refreshing every **0.4s** via `TrafficStats` (zero network access), peak session strip, and today's Mobile / Wi-Fi totals.
- **Usage History Charts:** Interactive pure-Canvas **bar & line charts** supporting **24h / 7d / 14d / 1mo / 3mo / Custom date range** (`MaterialDatePicker`) and **Total / Mobile / Wi-Fi / Hotspot / Speed** metrics, with **12-hour (`h:mm a`)** timestamps, touch scrubbing, pinch-to-zoom, and consistent `Avg / day`, `Peak day`, and `Range total` stats. Pulls real OS hourly/daily buckets from `NetworkStatsManager` when Usage Access is granted (with automatic SQLite fallback).
- **Per-App Data Usage:** Optional user-granted **Usage Access** unlocks top apps and a sortable **All apps** view (`Total` / `Mobile` / `Wi-Fi`) with dual-tone breakdown bars.
- **Hotspot Sessions:** Detects hotspot activity (via `WIFI_AP_STATE_CHANGED` + tethering interfaces), reads live tethering usage via `UID_TETHERING`, and logs sessions with start/end time, duration, total bytes, and editable **manual device tags**. *(Per-device MAC/hostname auto-detection and per-client byte splitting are restricted by Android 10–13 without root.)*
- **Floating Speed HUD & CSV Export:** Optional non-blocking speed overlay (**3×3 anchor grid**, Horizontal/Vertical, pauses on screen-off) plus local SQLite logging (95-day auto-prune) and SAF **CSV export**.

### Home Screen Widgets *(18 resizable widgets, offline, ~0% extra drain)*
All 18 widgets match UpsideDown's dark hardware-instrument aesthetic (`#101414` / `#191C1D` / `#272B2B` / `#8DD2DC`), include **Widget Studio** customization (accent color swatches, Dark / Card / OLED surface styles, live previews, and 1-tap `Add` pinning), and refresh on state changes, tap, and Android's 30-minute cycle — with **zero extra permissions**:

**Core Suite**
- **Rotation Pill** (`2×1` ↔ `4×1`): One-tap Cycle + Stop dot; expands to `Auto | Port | Land | 180°` quick-pick chips.
- **Battery Arc** (`2×2` ↔ `4×2`): 270° open-bottom ring gauge (`%` + `W`); expands to compact Voltage, Current, Health, and Speed tiles.
- **Today Data Split** (`2×2` ↔ `4×1`): Proportional Mobile vs. Wi-Fi split bar, Hotspot active dot, and manual refresh button.
- **UpsideDown Bento** (`4×2` ↔ `4×3`): 4-in-1 dock combining Rotation (**Auto** mode shortcut + Stop pill), StandBy toggle, Battery, and Today Data.
- **UpsideDown Smart Stack** (`2×2` ↔ `4×2`): Per-instance stacked widget (rebuilt without `AdapterViewFlipper` for Realme UI compatibility) with **7 toggleable cards** (**Rotation**, **Battery**, **Data**, **StandBy**, **Clock + StandBy**, **7-Day Data**, **Battery 6h Sparkline**), right-edge `▲ / 7 dots / ▼` rail, and responsive `4×2` wide panels (2×2 quick-pick chips, 2×2 battery telemetry tiles, Mobile/Wi-Fi breakdown, Active Theme + `Launch StandBy` button, Clock date/battery card, inner chart containers).

**Telemetry, StandBy, Timer & Pills**
- **Battery Sparkline** (`4×2`): 6-hour two-tone charge/discharge curve (dashed grid, gradient fill, endpoint glow dot) with peak wattage, temperature, and ETA.
- **Charging Gauge** (`2×2` ↔ `4×1`): Live wattage, voltage, current, temperature, and charging speed badge.
- **StandBy Clock Strip** (`4×1` ↔ `2×2`): Tabular `Red Hat Display` clock bitmap, battery `%`, StandBy monitor switch, and 1-tap `Launch` button.
- **7-Day Data Chart** (`4×2`): Stacked Mobile & Wi-Fi rounded bar chart with crisp day labels (today highlighted) and hotspot badge.
- **Focus Timer** (`2×2` ↔ `2×1`): Pomodoro countdown ring or `Chronometer` pill with Start/Pause and Reset (no exact-alarm permission).
- **Hotspot Session** (`2×2` ↔ `4×1`): Active hotspot pulse dot, session bytes, and elapsed time linking to Hotspot & App Usage.
- **Network Speed Pill** (`2×1`): Latest `↓ / ↑` rate and active transport indicator.
- **Battery Temp & Health** (`2×1`): Compact temperature, health chip, and percentage pill.

**1×1 Single-Tap Quick Tiles**
- **Auto-Rotate**, **180° Flip**, **Battery HUD**, **Network HUD**, and **StandBy** squircle toggles.

---

## Permissions

UpsideDown keeps permissions minimal and strictly local:
- **Modify system settings (`WRITE_SETTINGS`)** — applies your chosen rotation mode.
- **Display over other apps (`SYSTEM_ALERT_WINDOW`)** — rotates locked apps/home screen, opens StandBy over the lock screen, and shows the optional Floating Battery / Speed HUDs.
- **Notifications (`POST_NOTIFICATIONS`)** — keeps rotation controls, the StandBy monitor, local logging, and floating HUDs active.
- **Full-screen notifications (`USE_FULL_SCREEN_INTENT`)** & **Wake lock (`WAKE_LOCK`)** — wakes and displays StandBy when locked in landscape.
- **Network state (`ACCESS_NETWORK_STATE`)** — detects active Mobile vs. Wi-Fi transport offline.
- **Usage Access (`PACKAGE_USAGE_STATS`, optional)** — enables historical `NetworkStatsManager` charts, per-app data breakdown, and `UID_TETHERING` hotspot totals.
- **Run at startup (`RECEIVE_BOOT_COMPLETED`)** — restores active rotation/StandBy state after reboot.

> **No `INTERNET` permission**, **no `READ_PHONE_STATE`**, and **no `BIND_NOTIFICATION_LISTENER_SERVICE`**.

---

## Troubleshooting (Realme / Xiaomi / Oppo)

> On Realme, Xiaomi, or Oppo phones, enable **Allow background activity** in **App info → Battery usage** if StandBy doesn’t open when locked.

On Android 13+:
- Make sure **Notifications** are **Allowed** for UpsideDown.
- Enable **Display over other apps** (called **Appear on top** on Samsung, or **Show on Lock screen** + **Display pop-up windows while running in the background** on Xiaomi/MIUI).
- On Android 14+, allow **Full-screen notifications** if prompted inside **Landscape StandBy Settings**.

---

## Build Requirements

- JDK 17
- Android SDK Command-Line Tools
- Android SDK Platform 36
- Android SDK Build Tools 36.0.0
- Android Platform Tools (`adb`)

Set the SDK environment variables in PowerShell:

```powershell
$env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME
$env:PATH = "$env:ANDROID_HOME\platform-tools;$env:PATH"
```

Accept licenses and install required packages:

```powershell
$sdkmanager = Join-Path $env:ANDROID_HOME 'cmdline-tools\latest\bin\sdkmanager.bat'
& $sdkmanager "--sdk_root=$env:ANDROID_HOME" --licenses
& $sdkmanager "--sdk_root=$env:ANDROID_HOME" 'platform-tools' 'platforms;android-36' 'build-tools;36.0.0'
```

## Build & Test

Run from the project root:

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lint :app:assembleDebug
```

Debug APK output:

```text
app\build\outputs\apk\debug\app-debug.apk
```

## Install on a Phone

Enable **Developer options** and **USB debugging**, connect over USB, verify `adb devices -l`, and run:

```powershell
adb install -r .\app\build\outputs\apk\debug\app-debug.apk
```
