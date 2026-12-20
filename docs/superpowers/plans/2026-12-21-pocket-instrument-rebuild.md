# Pocket Instrument Ground-Up Rebuild Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Rebuild every UI surface, control, chart, gauge, StandBy panel, HUD overlay, and all 18 home-screen widgets in UpsideDown from scratch in the Pocket Instrument design language (removing the `applyChrome()` reskin hack).

**Architecture:** Anchor everything on semantic Android theme attributes (`?attr/ud*` in `attrs.xml` and `styles.xml`) backed by the Pocket Instrument tokens in `DESIGN.md`. Introduce clean, reusable instrument drawables and styles (machined switches, segmented racks, keycap buttons, LED badges, framed dialogs), migrate all custom `Canvas` views and `Bitmap` renderers to instrument geometry (segmented tick arcs, oscilloscope lines, sequencer bars), and rewrite XML layouts to be 100% theme-driven with zero Classic Teal leaks.

**Tech Stack:** Kotlin, Android XML Views, Material 3 (re-styled via semantic attributes), Android `Canvas`, `AppWidgetProvider` / `RemoteViews`, static bundled TTF fonts (`Space Grotesk` + `JetBrains Mono`), JUnit 4.

**Spec:** [DESIGN.md](../../../DESIGN.md) · Research: [pocket-instrument-design-language.md](../../research/pocket-instrument-design-language.md)

## Global Constraints

- Strictly offline: NO `INTERNET` permission, NO new permissions, NO new Gradle dependencies.
- `minSdk = 26`, `targetSdk = 36`, `compileSdk = 36`.
- Dual-font system: `Space Grotesk` (display/headings) + `JetBrains Mono` (telemetry/labels/buttons/tabular numbers with `tnum`).
- Every widget bitmap update MUST use full `AppWidgetManager.updateAppWidget()`, never `partiallyUpdateAppWidget()`.
- Keep both themes working: `Classic Teal` (`AppTheme`) and `Pocket Instrument` (`AppTheme.PocketInstrument`) switch cleanly via `AppThemeManager` without breaking Classic users.
- Verification gate for every phase: `.\gradlew.bat :app:testDebugUnitTest :app:lint :app:assembleDebug` exits `0` with zero errors.

## Review Focus

1. **Theme switching at runtime (Classic ↔ Pocket Instrument):** Switching theme and recreating activities leaves zero stale Classic Teal drawables, stale cached widget bitmaps, or unstyled dialogs.
2. **Launcher font & bitmap memory limits (18 widgets):** Resizing or updating all 18 widgets simultaneously (including 4×2 Smart Stack) must stay well under the `1.5 × screenW × screenH × 4` byte `RemoteViews` limit and render crisply on OEM launchers.
3. **StandBy OLED Night-Red override & pixel shift:** Activating Night-Red mode in a dark room overrides every Pocket Instrument accent (`#FF4D2D` → `#C94A3F`) and keeps `StandByActivity` crash-free with zero missing `?attr/ud*` attributes.
4. **Live telemetry width stability:** Rapidly ticking numbers (bytes/s, mA, W, %, countdown timer) must use `fontFeatureSettings="tnum"` and monospace alignment so cards never jitter horizontally.
5. **Empty / discharging / permission-denied states:** Discharging battery (`Idle`), zero hotspot sessions, missing Usage Access, and missing Overlay permission all render crisp instrument empty states with clear action keycaps.

---

### Task 1: Expand Semantic Tokens, Fix Font XMLs, & Prepare Instrument Drawables

**Files:**
- Modify: `app/src/main/res/font/space_grotesk.xml`, `app/src/main/res/font/jetbrains_mono.xml`
- Modify: `app/src/main/res/values/attrs.xml`, `app/src/main/res/values/styles.xml`, `app/src/main/res/values/colors.xml`
- Modify/Create: `app/src/main/res/drawable/bg_*.xml` (all app-chrome drawables)
- Test: `app/src/test/java/app/upsidedown/rotation/theme/AppThemeManagerTest.kt`

**Interfaces:**
- Produces: Complete `ud*` semantic token contract in `attrs.xml` & `styles.xml`: `udInkDim`, `udSeriesSecondary`, `udDanger`, `udGridDot`, `udChipCornerRadius`, `udInnerCornerRadius`, `udSurfaceStroke`, `udSwitchTrackOff`, `udSwitchTrackOn`, `udSwitchThumbOff`, `udSwitchThumbOn`.
- Produces: Dual-attribute (`android:font` + `app:font`) font XML definitions resolving consistently in framework views, `RemoteViews`, and `Canvas`.
- Produces: Tokenized drawables: `bg_analytics_tile.xml`, `bg_segmented_track.xml`, `bg_status_pill.xml`, `bg_status_dot.xml`, `bg_mode_diagram.xml`, `bg_oled_card.xml`, `bg_swatch_ring.xml`, `bg_instrument_keycap.xml`, `bg_instrument_led_pill.xml`, `bg_instrument_switch_track.xml`, `bg_instrument_switch_thumb.xml`.

- [ ] **Step 1:** Update `space_grotesk.xml` and `jetbrains_mono.xml` to include both `android:font` and `app:font` for every weight entry (note missing 400/600 TTFs if keeping existing assets).
- [ ] **Step 2:** Add missing semantic tokens (`udInkDim`, `udSeriesSecondary`, `udDanger`, `udGridDot`, `udChipCornerRadius`, `udInnerCornerRadius`, `udSurfaceStroke`, switch tokens) to `attrs.xml` and populate them in `AppTheme`, `AppTheme.PocketInstrument`, and `StandByTheme`.
- [ ] **Step 3:** Convert app-chrome drawables (`bg_analytics_tile.xml`, `bg_segmented_track.xml`, `bg_status_pill.xml`, `bg_mode_diagram.xml`, `bg_oled_card.xml`, `bg_swatch_ring.xml`) from hardcoded Classic Teal/20–28dp radii to `?attr/ud*` tokens.
- [ ] **Step 4:** Add machined component drawables: `bg_instrument_keycap.xml`, `bg_instrument_led_pill.xml`, `bg_instrument_switch_track.xml`, `bg_instrument_switch_thumb.xml`.
- [ ] **Step 5:** Run unit test (`AppThemeManagerTest`) and Gradle build verification; commit.

---

### Task 2: Define Instrument Component Styles & Reusable Controls

**Files:**
- Modify: `app/src/main/res/values/styles.xml`
- Create: `app/src/main/java/app/upsidedown/rotation/theme/InstrumentDialogHelper.kt`
- Create: `app/src/main/res/layout/dialog_instrument.xml` (or styled `AlertDialog` theme `InstrumentDialogTheme`)

**Interfaces:**
- Produces: Styles `InstrumentSwitch`, `InstrumentKeycapButton`, `InstrumentIconKeycap`, `InstrumentSectionIndex`, `InstrumentLedBadge`, `InstrumentCard`, `InstrumentDialogTheme`.
- Produces: `InstrumentDialogHelper.builder(context: Context): MaterialAlertDialogBuilder` (themed with `#111111`, `10dp` radius, `1dp #44FFFFFF` stroke, mono action buttons).

- [ ] **Step 1:** Add `InstrumentSwitch` style (rectangular `6dp` track, `4dp` square-rounded thumb via custom thumb/track drawables) and `InstrumentIconKeycap` (`40×40dp`, `8dp` radius, `1dp` hairline) to `styles.xml`.
- [ ] **Step 2:** Add `InstrumentSectionIndex` (`JetBrains Mono 10.5sp`, uppercase, `+0.10em` tracking), `InstrumentLedBadge`, and `InstrumentCard` styles.
- [ ] **Step 3:** Create `InstrumentDialogTheme` and `InstrumentDialogHelper.kt`; update all 5 `AlertDialog.Builder` call sites (`MainActivity`, `RotationControlActivity` ×2, `BatteryActivity`, `HotspotAppUsageActivity`).
- [ ] **Step 4:** Build & verify via Gradle; commit.

---

### Task 3: Redesign Custom Telemetry Gauges & Charts

**Files:**
- Modify: `app/src/main/java/app/upsidedown/rotation/battery/BatteryRingGaugeView.kt`
- Modify: `app/src/main/java/app/upsidedown/rotation/battery/BatteryChartView.kt`
- Modify: `app/src/main/java/app/upsidedown/rotation/network/SpeedRingGaugeView.kt`
- Modify: `app/src/main/java/app/upsidedown/rotation/network/NetworkChartView.kt`

**Interfaces:**
- Consumes: `?attr/udAccent`, `?attr/udOnAccentContainer`, `?attr/udInk`, `?attr/udInkMuted`, `?attr/udInkDim`, `?attr/udOutline`, `?attr/udSeriesSecondary`, `?attr/udFontMono`, `?attr/udIsPocketTheme`.
- Produces: Instrument-mode rendering in all 4 custom views when `udIsPocketTheme` is true (segmented tick gauges, crisp linear/step oscilloscope lines with scanline wash, flat-topped sequencer bars, `JetBrains Mono` axis labels, crosshair + framed marker).

- [ ] **Step 1:** Upgrade `BatteryRingGaugeView` & `SpeedRingGaugeView` to draw precision segmented tick marks (`60` or `36` radial ticks) when Pocket Instrument is active, with `JetBrains Mono Bold` tabular center readout and butt-capped active sweep.
- [ ] **Step 2:** Upgrade `BatteryChartView` to remove hardcoded `#E07A5F`, render recessed `#0C0C0C` plot frame, crisp `1dp` hairline crosshair, square/dot active marker, `JetBrains Mono` Y-axis labels, and optional thermal warning overlay in `udDanger` / `udSeriesSecondary`.
- [ ] **Step 3:** Upgrade `NetworkChartView` to render sequencer-block vertical bars (`2dp` corner radius) inside recessed `#181818` column tracks, resolve all series colors from `?attr/ud*`, and use `JetBrains Mono` axis labels.
- [ ] **Step 4:** Add unit/sanity tests if applicable and run Gradle build + lint; commit.

---

### Task 4: Rebuild All 7 Portrait Tool Screens & Remove `applyChrome()` Reskin Hack

**Files:**
- Modify: `app/src/main/res/layout/activity_main.xml` (keep Classic layout or unify cleanly) & `app/src/main/res/layout/activity_main_pocket.xml`
- Modify: `app/src/main/res/layout/activity_rotation_control.xml`
- Modify: `app/src/main/res/layout/activity_battery.xml`
- Modify: `app/src/main/res/layout/activity_network.xml`
- Modify: `app/src/main/res/layout/activity_hotspot_app_usage.xml`
- Modify: `app/src/main/res/layout/activity_widgets.xml`
- Modify: `app/src/main/res/layout/activity_standby_settings.xml`
- Modify: `app/src/main/java/app/upsidedown/rotation/theme/AppThemeManager.kt`
- Modify: Corresponding Activity `.kt` files where views or colors are set programmatically.

**Interfaces:**
- Consumes: Task 1 tokens/drawables, Task 2 styles/controls, Task 3 instrument charts/gauges.
- Produces: Native semantic XML across all 7 portrait screens with zero hardcoded `@color/primary`, zero hardcoded `20dp/24dp` card radii, zero hardcoded `@font/(commissioner|red_hat_display)`, and `AppThemeManager.applyChrome()` reduced strictly to setting the optional `PocketDotGridDrawable` background (no recursive view-tree color/font/radius rewriting).

- [ ] **Step 1:** Audit and migrate `activity_rotation_control.xml` to semantic `?attr/ud*` tokens, `01 // INDEX` headers, `InstrumentIconKeycap` back button, `10dp` mode tiles with crisp orientation diagrams, and `InstrumentButton` actions.
- [ ] **Step 2:** Migrate `activity_battery.xml` (hero gauge module, 2×2 tabular readout rack, `bg_eta_strip`, `InstrumentSwitch` toggles, `SegmentedRack` chart range/metric selectors).
- [ ] **Step 3:** Migrate `activity_network.xml` & `activity_hotspot_app_usage.xml` (live LED header pill, speed gauge module, 2×2 telemetry cells, `SegmentedRack` tabs/sorts, hairline-separated list cards).
- [ ] **Step 4:** Migrate `activity_widgets.xml` (Widget Studio with framed hardware preview cards, theme/accent swatches, `InstrumentSwitch` toggles) & `activity_standby_settings.xml` (live framed preview, clock style keycap selector, square-rounded swatches, `InstrumentSwitch` rows).
- [ ] **Step 5:** Simplify `AppThemeManager.applyChrome()` so it only applies `PocketDotGridDrawable` (or root background) and no longer mutates child text/colors/radii/fonts.
- [ ] **Step 6:** Run full Gradle check (`testDebugUnitTest`, `lint`, `assembleDebug`); commit.

---

### Task 5: Rebuild Both Floating HUD Overlay Services

**Files:**
- Modify: `app/src/main/java/app/upsidedown/rotation/battery/BatteryHudService.kt`
- Modify: `app/src/main/java/app/upsidedown/rotation/network/NetworkHudService.kt`

**Interfaces:**
- Consumes: `AppThemeManager.isPocket(context)` and semantic Pocket Instrument colors (`#D9080808`, `#33FFFFFF`, `#FF4D2D`, `#FAFAFA`, `#A1A1AA`, `R.font.jetbrains_mono`).
- Produces: Machined `6dp`-radius hardware HUD capsules with `1dp` hairline border, `tnum` monospace live readouts, and leading `#FF4D2D` micro-dot indicator when Pocket Instrument is active.

- [ ] **Step 1:** Update `BatteryHudService` overlay container to use Pocket Instrument capsule styling and `JetBrains Mono` when `AppThemeManager.isPocket(this)` is true.
- [ ] **Step 2:** Update `NetworkHudService` dual down/up readout capsule to use Pocket Instrument styling, `JetBrains Mono`, and signal/monochrome series colors when Pocket Instrument is active.
- [ ] **Step 3:** Verify build & lint; commit.

---

### Task 6: Rebuild Landscape StandBy Suite (Theme, 4 Clock Faces, 3 Panels)

**Files:**
- Modify: `app/src/main/res/values/styles.xml` (`StandByTheme` + `StandByTheme.PocketInstrument`)
- Modify: `app/src/main/res/layout/activity_standby.xml`
- Modify: `app/src/main/java/app/upsidedown/rotation/standby/StandByActivity.kt`
- Modify: `app/src/main/java/app/upsidedown/rotation/standby/AnalogClockFaceView.kt`
- Modify: `app/src/main/java/app/upsidedown/rotation/standby/FlipClockView.kt`
- Modify: `app/src/main/java/app/upsidedown/rotation/standby/FocusRingView.kt`
- Modify: `app/src/main/java/app/upsidedown/rotation/standby/MiniCalendarView.kt`

**Interfaces:**
- Consumes: `AppThemeManager.isPocket(context)`, `StandByPreferences` (including Night-Red override).
- Produces: Dedicated Pocket Instrument StandBy presentation:
  - `DIGITAL` / `STACKED` clocks in `Space Grotesk Bold` (`86–88sp`, `tnum`).
  - `FlipClockView` with machined `10dp` plates, `#000000` hinge seam, `1dp` border, and `Space Grotesk` / `JetBrains Mono`.
  - `AnalogClockFaceView` with Braun/TE rectangular indices & sweeping `#FF4D2D` second hand.
  - `MiniCalendarView` with `JetBrains Mono` and `4dp` square-rounded today block.
  - `FocusRingView` with 60-tick segmented dial.
  - Rectangular media transport keycap deck & `4dp`-tall segmented bottom page indicator.

- [ ] **Step 1:** Add `StandByTheme.PocketInstrument` (inheriting pure `#000000` OLED void + Pocket Instrument `ud*` tokens) and apply it in `StandByActivity.onCreate()` based on `AppThemeManager.isPocket(this)`.
- [ ] **Step 2:** Update `FlipClockView`, `AnalogClockFaceView`, `FocusRingView`, and `MiniCalendarView` to render Pocket Instrument geometry & fonts while honoring Night-Red overrides.
- [ ] **Step 3:** Update `activity_standby.xml` card radii (`12dp`), borders (`1dp #26FFFFFF`), font refs (via `?attr/udFont*`), media transport buttons, and bottom rectangular pagination indicators.
- [ ] **Step 4:** Build & run tests/lint; commit.

---

### Task 7: Rebuild All 18 Home-Screen Widgets & Both Bitmap Renderers

**Files:**
- Modify: `app/src/main/java/app/upsidedown/rotation/widgets/BatteryArcBitmapRenderer.kt`
- Modify: `app/src/main/java/app/upsidedown/rotation/widgets/WidgetChartsBitmapRenderer.kt`
- Modify: `app/src/main/java/app/upsidedown/rotation/widgets/QuickTileWidgetProvider.kt`
- Modify: `app/src/main/java/app/upsidedown/rotation/widgets/*WidgetProvider.kt` (all theme-aware providers)
- Modify: `app/src/main/res/drawable/bg_widget_*.xml` (all 17 widget chrome drawables)
- Modify: `app/src/main/res/layout/widget_*.xml` (all 21 widget layouts)

**Interfaces:**
- Consumes: `WidgetPreferencesStore` (accent/theme), `AppThemeManager.isPocket(context)`.
- Produces: Unified Pocket Instrument home-screen widget suite (`12dp` matte `#111111` faceplates, `1dp #26FFFFFF` hairline frames, explicit `Space Grotesk` / `JetBrains Mono` typography in XML, ticked arc gauges, sequencer 7-day bars, crisp oscilloscope sparklines, LED quick tiles). All updates remain full `updateAppWidget()` calls respecting the `RemoteViews` bitmap parcel cap.

- [ ] **Step 1:** Update `BatteryArcBitmapRenderer.kt` & `WidgetChartsBitmapRenderer.kt` to accept theme/instrument flags and fonts (`Space Grotesk` / `JetBrains Mono`), replacing hardcoded `red_hat_display`, `commissioner`, `#272B2B`, `#E07A5F`, `#663F484A`. Render ticked arcs, flat-topped sequencer bars, crisp sparklines, and 60-tick focus rings.
- [ ] **Step 2:** Rebuild widget chrome drawables (`bg_widget_instrument.xml`, `bg_widget_bento_tile.xml`, `bg_widget_squircle_on/off.xml`, `bg_widget_chip_active/inactive.xml`, `bg_widget_dot_active/inactive.xml`, `bg_widget_stack_peek.xml`, `bg_widget_tile_inner.xml`, `bg_widget_pill_shell.xml`, `bg_widget_stop_pill.xml`) with `12dp`/`8dp`/`4dp` machined geometry and Signal/monochrome variants.
- [ ] **Step 3:** Update all 21 `widget_*.xml` layouts to declare `android:fontFamily="@font/space_grotesk"` or `@font/jetbrains_mono` explicitly and replace hardcoded Classic Teal colors with Pocket-compatible tokenized/tinted attributes (starting with `widget_smart_stack.xml`, `widget_bento.xml`, `widget_data_7day.xml`, then the remaining 18 layouts).
- [ ] **Step 4:** Update `QuickTileWidgetProvider.kt` and all widget providers to push Signal/monochrome states via full `updateAppWidget()` and refresh immediately when theme changes in `MainActivity`.
- [ ] **Step 5:** Run full Gradle verification (`testDebugUnitTest`, `lint`, `assembleDebug`); commit.

---

### Task 8: Final Audit, Device Verification & Skill Extraction Readiness

**Files:**
- Verify: All 8 Activities, 2 HUD overlays, 4 StandBy clocks, 3 StandBy panels, 18 widgets on Realme 8 (RMX3085, Android 13)
- Update: `graphify update .`

- [ ] **Step 1:** Run grep audit verifying zero leftover `@color/primary` / `#8DD2DC` / `#004F57` / `#A8EEF8` leaks in Pocket Instrument layouts, drawables, or Bitmap renderers.
- [ ] **Step 2:** Install debug APK on Realme 8; visually inspect every screen, both themes (switch Classic ↔ Pocket Instrument live), StandBy Night-Red mode, HUD overlays, and all 4 widget size classes (1×1, 2×1, 2×2, 4×2).
- [ ] **Step 3:** Run `.\gradlew.bat :app:testDebugUnitTest :app:lint :app:assembleDebug` and `graphify update .`.
- [ ] **Step 4:** Commit & push final verified state to `main`. (Optional follow-up: package `DESIGN.md` into a reusable `pocket-instrument` Antigravity skill.)
