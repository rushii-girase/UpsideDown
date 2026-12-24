# M3 Expressive Bento Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add **Concept B — M3 Expressive Bento** as a complete, ground-up 3rd design language in UpsideDown (`AppThemeMode.M3_EXPRESSIVE_BENTO`) spanning Hub (with floating bottom capsule dock & tri-tonal bento cards), all 6 sub-screens, dialogs, switches, custom gauges/charts, floating HUDs, Landscape StandBy suite, and all 18 home-screen widgets — while preserving both `Classic Teal` and `Pocket Instrument` untouched.

**Architecture:** Build directly on the clean `?attr/ud*` semantic token system established during the Pocket Instrument rebuild. Add tri-tonal expressive tokens (`udSecondaryAccent`, `udTertiaryAccent`, `udCardStrokeWidth`, `udIsExpressiveTheme`) and bundle static `Outfit` + `Inter` fonts offline. Ship a dedicated flagship Hub layout (`activity_main_expressive.xml`) matching Stitch Concept B verbatim, plus clean `isExpressive` geometry branches in custom `Canvas` views, HUD overlays, StandBy suite, and widget Bitmap renderers. Zero Jetpack Compose, zero new Gradle deps, zero new permissions.

**Tech Stack:** Kotlin, Android XML Views, Material Components `1.12.0`, Android `Canvas`, `AppWidgetProvider` / `RemoteViews`, static bundled TTF fonts (`Outfit` + `Inter`), JUnit 4.

**Spec:** [DESIGN_M3_EXPRESSIVE.md](../../../DESIGN_M3_EXPRESSIVE.md) · Research: [m3-expressive-bento-design-language.md](../../research/m3-expressive-bento-design-language.md)

## Global Constraints

- Strictly offline: NO `INTERNET` permission, NO new permissions, NO new Gradle dependencies.
- `minSdk = 26`, `targetSdk = 36`, `compileSdk = 36`.
- Dual-font system for Concept B: `Outfit` (500/600/700/800) + `Inter` (400/500/600/700), dual `android:font` + `app:font` XML attrs, `tnum` on dynamic metrics.
- All 3 themes (`Classic Teal`, `Pocket Instrument`, `M3 Expressive Bento`) must switch cleanly at runtime via `MainActivity` theme picker with zero leftover leaks from another theme.
- Always use full `AppWidgetManager.updateAppWidget()` for widget bitmaps; zero `?attr/*` in `widget_*.xml` / `bg_widget_*.xml`.
- Verification gate for every task: `.\gradlew.bat :app:testDebugUnitTest :app:lint :app:assembleDebug` exits `0` with `ANDROID_HOME=C:\Users\Asus\AppData\Local\Android\Sdk`.

## Review Focus

1. **Contrast on pastel blocks:** Every `#D0BCFF`, `#B8F2E6`, and `#FFD88A` fill MUST pair with its deep dark foreground ink (`#1D192B`, `#07211C`, `#261A00`) — never white text on pastel.
2. **Classic & Pocket regression safety:** Adding `M3_EXPRESSIVE_BENTO` must NOT alter a single pixel of `Classic Teal` or `Pocket Instrument`.
3. **Borderless tonal cards vs. hairline cards:** `udCardStrokeWidth` (`0dp` Expressive, `1dp` Pocket/Classic) must apply cleanly without inflating errors or cropping inner content.
4. **Floating dock insets & scrolling:** Hub content must have enough bottom padding so cards are never obscured behind the floating bottom capsule dock on shorter screens.
5. **StandBy Night-Red safety:** Night-Red override (`#C94A3F` / `#6E241E` / `#080202`) must still override Lavender/Mint/Amber when the room is dark.

---

### Task 1: Bundle `Outfit` + `Inter` Fonts, Tri-Tonal Tokens & `AppThemeMode.M3_EXPRESSIVE_BENTO`

**Files:**
- Create: `app/src/main/res/font/outfit*.ttf` + `outfit.xml` (500/600/700/800)
- Create: `app/src/main/res/font/inter*.ttf` + `inter.xml` (400/500/600/700)
- Modify: `app/src/main/res/values/attrs.xml`, `app/src/main/res/values/styles.xml`
- Modify: `app/src/main/java/app/upsidedown/rotation/theme/AppThemeManager.kt`
- Modify: `app/src/test/java/app/upsidedown/rotation/theme/AppThemeManagerTest.kt`

**Interfaces:**
- Produces: `AppThemeMode.M3_EXPRESSIVE_BENTO`, `AppThemeManager.isExpressive(context: Context): Boolean`.
- Produces: `udIsExpressiveTheme`, `udSecondaryAccent`, `udOnSecondaryAccent`, `udSecondaryContainer`, `udTertiaryAccent`, `udOnTertiaryAccent`, `udTertiaryContainer`, `udCardStrokeWidth` in `attrs.xml` and populated in ALL themes (`AppTheme`, `AppTheme.PocketInstrument`, `AppTheme.M3ExpressiveBento`, `StandByTheme`, `StandByTheme.PocketInstrument`, `StandByTheme.M3Expressive`).
- Note: Use bundled official Google Fonts TTFs (or if network-blocked in sandbox, report cleanly so user can drop TTFs in `res/font/`).

- [ ] **Step 1:** Bundle static `Outfit` and `Inter` TTFs in `res/font/` with dual `android:font` + `app:font` XML declarations.
- [ ] **Step 2:** Add tri-tonal & borderless stroke attrs to `attrs.xml`; define `AppTheme.M3ExpressiveBento` and `StandByTheme.M3Expressive` in `styles.xml` matching `DESIGN_M3_EXPRESSIVE.md` hex values verbatim.
- [ ] **Step 3:** Add `M3_EXPRESSIVE_BENTO` enum value & `isExpressive(context)` helper to `AppThemeManager.kt`; ensure `applyChrome()` is a clean no-op for Expressive (solid `#141218` window background, zero dot grid).
- [ ] **Step 4:** Update `AppThemeManagerTest.kt` to cover all 3 `AppThemeMode` values and distinct styles/labels.
- [ ] **Step 5:** Run Gradle verification gate; commit: `feat(theme): add M3 Expressive Bento tokens, Outfit/Inter fonts, and theme mode`.

---

### Task 2: Expressive Controls, Plump Switches, Dialog Theme & Spring Motion Helper

**Files:**
- Create: `app/src/main/java/app/upsidedown/rotation/theme/ExpressiveMotion.kt`
- Create: `app/src/main/res/drawable/bg_expressive_switch_track.xml`, `bg_expressive_switch_thumb.xml`, `bg_expressive_pill.xml`
- Modify: `app/src/main/res/values/styles.xml` (`InstrumentCard` uses `?attr/udCardStrokeWidth`; add `ExpressiveDialogTheme`, `ExpressiveSwitch`)
- Modify: `app/src/main/java/app/upsidedown/rotation/theme/InstrumentDialogHelper.kt` (branch Classic / Pocket / Expressive)

**Interfaces:**
- Produces: `ExpressiveMotion.attachSpringPress(view: View)` (no-op unless `isExpressive`), `ExpressiveMotion.popTransition(view: View)`.
- Produces: `InstrumentDialogHelper.builder(context)` returning `MaterialAlertDialogBuilder(context, R.style.ExpressiveDialogTheme)` (`28dp` borderless `#211F26` dialog, pill buttons) when `isExpressive`.

- [ ] **Step 1:** Create `bg_expressive_switch_track.xml` (`999dp` capsule), `bg_expressive_switch_thumb.xml` (circular thumb), `bg_expressive_pill.xml` (`999dp` tonal pill).
- [ ] **Step 2:** Create `ExpressiveMotion.kt` using `OvershootInterpolator` (zero external deps, honors system animation scale).
- [ ] **Step 3:** Add `ExpressiveDialogTheme` & `strokeWidth="?attr/udCardStrokeWidth"` on `InstrumentCard` (borderless `0dp` in Expressive, `1dp` in Pocket/Classic). Update `InstrumentDialogHelper.kt` to support all 3 themes.
- [ ] **Step 4:** Run Gradle verification gate; commit: `feat(ui): add M3 Expressive Bento dialog theme, pill switch drawables, and spring motion helper`.

---

### Task 3: Flagship M3 Expressive Hub (`activity_main_expressive.xml`) + Floating Bottom Dock

**Files:**
- Create: `app/src/main/res/layout/activity_main_expressive.xml`
- Modify: `app/src/main/java/app/upsidedown/rotation/MainActivity.kt`

**Exact Stitch Concept B Structure:**
- Header: `UPSIDEDOWN HUB` kicker + `Device Control` Outfit Bold + theme button + `Offline` mint pill.
- Hero Lavender `#D0BCFF` `32dp` Rotation squircle: icon badge, `ACTIVE` dark pill, huge `AUTO` + dark `Cycle` pill, 4-mode segmented pill rail (`Auto | Port | Land | 180°` wired to real rotation controls!).
- 2×2 Bento pair (`28dp`, `#211F26`): Mint `#B8F2E6` Battery tile (`68%`, `28.4W` badge, `Charging`, temp/health) & Amber `#FFD88A` StandBy tile (`ON` amber pill, `StandBy`, `Launch →` pill).
- Stacked Utility rows (`24–28dp`): Network & Data (`Wi-Fi · <week> GB`, circle `>` chevron) & Home Screen Widgets (`18 widgets available`, lavender `Browse` pill).
- Floating Bottom Capsule Dock (`999dp`, `#211F26`): Expanded active lavender `Hub` pill + 3 icon-only tabs (`Battery`, `Network`, `Widgets`) navigating to their Activities.

- [ ] **Step 1:** Build `activity_main_expressive.xml` reusing all existing `MainActivity` view IDs (plus dock/mode-rail IDs wired safely as nullable).
- [ ] **Step 2:** Wire `MainActivity.kt` to inflate `activity_main_expressive` when `isExpressive`, handle dock taps, hero Cycle/mode pills, and theme switcher (supporting all 3 modes cleanly).
- [ ] **Step 3:** Run Gradle verification gate; commit: `feat(hub): add flagship M3 Expressive Bento Hub with floating capsule dock`.

---

### Task 4: Expressive Custom Telemetry Gauges & Charts

**Files:**
- Modify: `app/src/main/java/app/upsidedown/rotation/battery/BatteryRingGaugeView.kt`
- Modify: `app/src/main/java/app/upsidedown/rotation/battery/BatteryChartView.kt`
- Modify: `app/src/main/java/app/upsidedown/rotation/network/SpeedRingGaugeView.kt`
- Modify: `app/src/main/java/app/upsidedown/rotation/network/NetworkChartView.kt`

- [ ] **Step 1:** Add `isExpressive` branch in `BatteryRingGaugeView` & `SpeedRingGaugeView`: thick `11dp` `Cap.ROUND` continuous smooth arc over soft translucent tonal track, `Outfit ExtraBold` (`tnum`) center readout, Mint/Lavender accents.
- [ ] **Step 2:** Add `isExpressive` branch in `BatteryChartView`: borderless `#1B1920` `20dp`-radius well, smooth cubic Bezier curve (`3dp`, `Cap.ROUND`), soft pastel gradient wash, `Inter` axis labels.
- [ ] **Step 3:** Add `isExpressive` branch in `NetworkChartView`: plump capsule-rounded (`8dp` radius) bars (`#D0BCFF`/`#B8F2E6` primary, `#FFD88A` secondary) over soft rounded `#2B2930` tracks, `Inter` axis labels.
- [ ] **Step 4:** Verify Classic Teal & Pocket Instrument branches remain 100% intact. Run Gradle gate; commit: `feat(charts): add M3 Expressive smooth arcs, Bezier curves, and capsule bars`.

---

### Task 5: Expressive Portrait Sub-Screen Polish & Floating Pill HUDs

**Files:**
- Modify: `app/src/main/java/app/upsidedown/rotation/battery/BatteryHudService.kt`
- Modify: `app/src/main/java/app/upsidedown/rotation/network/NetworkHudService.kt`
- Minor visual wiring in Activities if needed for expressive pill switch drawable swap & spring press attachment.

- [ ] **Step 1:** Update `BatteryHudService` & `NetworkHudService` with `isExpressive` branch: borderless `#D9211F26` `999dp` full-pill capsule, `Inter Bold` (`tnum`), Mint battery dot / Lavender + Amber network speeds.
- [ ] **Step 2:** Attach `ExpressiveMotion.attachSpringPress` to primary action buttons on sub-screens when `isExpressive`.
- [ ] **Step 3:** Run Gradle gate; commit: `feat(hud): add M3 Expressive full-pill floating HUD capsules and spring press`.

---

### Task 6: Expressive Landscape StandBy Suite (`StandByTheme.M3Expressive`)

**Files:**
- Modify: `app/src/main/java/app/upsidedown/rotation/standby/StandByActivity.kt`
- Modify: `app/src/main/java/app/upsidedown/rotation/standby/AnalogClockFaceView.kt`
- Modify: `app/src/main/java/app/upsidedown/rotation/standby/FlipClockView.kt`
- Modify: `app/src/main/java/app/upsidedown/rotation/standby/FocusRingView.kt`
- Modify: `app/src/main/java/app/upsidedown/rotation/standby/MiniCalendarView.kt`

- [ ] **Step 1:** Select `R.style.StandByTheme_M3Expressive` in `StandByActivity.onCreate()` when `isExpressive`. Soft `28dp` borderless `#1D1B22` cards, `999dp` pill buttons/pagination, honoring Night-Red override.
- [ ] **Step 2:** Add `isExpressive` styling to `FlipClockView` (`24dp` rounded soft tiles, `Outfit ExtraBold`), `AnalogClockFaceView` (soft rounded-cap hands & pill indices), `FocusRingView` (thick `11dp` rounded continuous ring), and `MiniCalendarView` (circular today pill, `Inter`).
- [ ] **Step 3:** Run Gradle gate; commit: `feat(standby): add M3 Expressive rounded StandBy theme and clock faces`.

---

### Task 7: Expressive 18-Widget Suite & Bitmap Renderers

**Files:**
- Modify: `app/src/main/java/app/upsidedown/rotation/widgets/BatteryArcBitmapRenderer.kt`
- Modify: `app/src/main/java/app/upsidedown/rotation/widgets/WidgetChartsBitmapRenderer.kt`
- Modify: `app/src/main/java/app/upsidedown/rotation/widgets/QuickTileWidgetProvider.kt`
- Modify: `app/src/main/java/app/upsidedown/rotation/widgets/*WidgetProvider.kt` (wire `isExpressive`)
- Create: `app/src/main/res/drawable/bg_widget_expressive_*.xml` (24dp borderless tonal `#211F26`, `#4F378B`/`#D0BCFF` active squircles)
- Modify: `app/src/main/java/app/upsidedown/rotation/widgets/WidgetPreferencesStore.kt` (add Lavender / Mint / Amber accents if desired)

- [ ] **Step 1:** Add `isExpressive` rendering mode in `BatteryArcBitmapRenderer` (thick rounded `Cap.ROUND` arc, `Outfit ExtraBold` %, capsule pill) & `WidgetChartsBitmapRenderer` (smooth Bezier sparkline, plump capsule 7-day bars, continuous Focus Ring, `Outfit`/`Inter` clock).
- [ ] **Step 2:** Add static `24dp` borderless tonal `bg_widget_expressive_*.xml` drawables (zero `?attr/*`) and apply them dynamically in widget providers when `AppThemeManager.isExpressive(context)` is true.
- [ ] **Step 3:** Ensure `WidgetUpdater.refreshAll(this)` runs on every theme change across all 3 themes. Keep full `updateAppWidget()` everywhere.
- [ ] **Step 4:** Run Gradle gate + zero-`?attr/` widget audit; commit: `feat(widgets): add M3 Expressive tonal mode across 18 widgets and bitmap renderers`.

---

### Task 8: Final Audit, Device Verification & Graph Update

- [ ] **Step 1:** Run leak audit confirming zero `?attr/` in widgets, zero `INTERNET` permission, zero `partiallyUpdateAppWidget()`, and zero regressions in Classic Teal & Pocket Instrument.
- [ ] **Step 2:** Run `.\gradlew.bat :app:testDebugUnitTest :app:lint :app:assembleDebug` and `graphify update .`.
- [ ] **Step 3:** Install `app-debug.apk` on Realme 8 and switch live across **all 3 themes** (`Classic Teal` ↔ `Pocket Instrument` ↔ `M3 Expressive Bento`).
