# Pocket Instrument Design Language — Primary-Source Research & Codebase Gap Report

**Date:** 2026-12-21  
**Project:** UpsideDown (`d:\UpsideDown`)  
**Companion Spec:** [DESIGN.md](../../DESIGN.md)  
**Previous Exploration:** [ui-redesign-directions.md](ui-redesign-directions.md)

---

## 1. Purpose

UpsideDown's first pass at the **Pocket Instrument** theme applied a runtime view-tree walker (`AppThemeManager.applyChrome()`) over existing Classic Teal Material 3 layouts, swapping fonts, radii, and a subset of colors. That produced a hybrid "reskin" with leftover teal drawables, puffy `20–28dp` shapes, generic Material switches/dialogs, and unstyled launcher widgets.

This research establishes:
1. The **primary design lineage and rules** behind the authentic Pocket Instrument language.
2. The **Android platform constraints** for building true instrument-grade `View`s, custom `Canvas` telemetry, StandBy panels, and 18 `RemoteViews` widgets.
3. A **complete gap inventory** of every file in UpsideDown that must be redesigned from scratch.

---

## 2. Design Lineage (Primary Sources)

### 2.1 Dieter Rams / Braun Functionalist Heritage
- Rams' *Ten Principles for Good Design* (*"Weniger, aber besser"* — "Less, but better") anchor the structural honesty of the system:
  - *"Good design makes a product understandable"* — layout and color communicate function without manuals.
  - *"Good design is unobtrusive"* — instruments remain neutral tools rather than loud decorative graphics.
  - *"Good design is thorough down to the last detail"* — strict grid alignment, tabular spacing, and crisp hairlines.
  - *"Good design is as little design as possible"* — eliminate drop shadows, decorative gradients, and redundant chrome.
- On Braun hardware (e.g., ET66 calculator, T-series radios), monochrome matte fields pair with a **single high-contrast accent** (orange/yellow) reserved strictly for functional triggers.
- **Sources:**
  - Design Museum — Dieter Rams: https://designmuseum.org/discover-design/all-stories/dieter-rams-10-principles-for-good-design
  - Design Manifestos — *Ten Principles for Good Design*: https://designmanifestos.org/dieter-rams-ten-principles-for-good-design/

### 2.2 Teenage Engineering (OP-1 Field vs. OP-XY)
- **OP-1 Field** uses literal physical-to-digital color coding (green, orange, blue, white) matching physical rotary encoders, with grid-aligned vector graphics and monospaced readouts.
- **OP-XY** refines the language into a **strict monochrome grayscale gradient + tactical bright red** for recording/active states and parameter locks, anchored by a **16-step linear sequencer grid** and 4-column modular blocks.
- For UpsideDown (an offline utility suite with no physical colored knobs), **OP-XY's monochrome + surgical red/orange grammar** is the exact right fit: it scales cleanly from 1×1 widgets to full telemetry screens while preserving Teenage Engineering's grid discipline and tactile joy.
- **Sources:**
  - Teenage Engineering — OP-1 Field guide: https://teenage.engineering/guides/op-1-field
  - Teenage Engineering — OP-XY official page & guide: https://teenage.engineering/products/op-xy and https://teenage.engineering/guides/op-xy

### 2.3 Nothing OS Visual Grammar
- Nothing pairs three typographic roles: **dot-matrix display** (NDot — used sparingly for clocks/heroes, scaled back in Nothing OS 3.0+ for readability), **clean geometric sans** (for headings/body readability), and **monospace** (for specs, counters, metadata).
- Palette is strictly **pure black (`#000000`) / white (`#FFFFFF`) / neutral technical gray**, with **Red (`#D71921`)** used surgically as an alignment/status focal point.
- Widgets mimic physical instrument panels with flat layouts, crisp borders, dot-matrix accents, and generous negative space.
- **Sources:**
  - Nothing official site: https://nothing.tech/
  - Nothing brand & OS design synthesis: https://www.rainbrand.com/brand/nothing and Android Authority coverage of Nothing OS 3.0 dot-matrix widget evolution.

---

## 3. Android Platform Constraints (Primary Sources)

### 3.1 `RemoteViews` Widget Constraints (18-Widget Suite)
- **Supported containers only:** `FrameLayout`, `LinearLayout`, `RelativeLayout`, `GridLayout` (plus `ViewStub`).
- **Supported views only:** `TextView`, `ImageView`, `Button`, `ImageButton`, `ProgressBar`, `Chronometer`, `AnalogClock`, `TextClock`, `CheckBox`, `RadioButton`, `RadioGroup`, `Switch`, collections (`ListView`, `GridView`, `StackView`, `AdapterViewFlipper`, `ViewFlipper`). **No custom `View` subclasses.**
- **Custom fonts (`@font/*`):** Supported in widget XML layouts via `android:fontFamily="@font/..."` on API 26+ (UpsideDown's `minSdk = 26`). Programmatic `setTypeface()` is **not** exposed on `RemoteViews`.
- **Bitmap IPC memory cap:** Total bitmap memory in a `RemoteViews` update must stay below `1.5 × screenWidth × screenHeight × 4` bytes or the system throws `IllegalArgumentException: RemoteViews for widget update exceeds maximum bitmap memory usage`.
- **No partial bitmap updates:** Android docs explicitly warn that `partiallyUpdateAppWidget()` retains prior bitmap allocations in memory; always use full `updateAppWidget()` when pushing `Canvas`-rendered gauges/charts.
- **Sources:**
  - Android Developers — *App Widgets overview & design*: https://developer.android.com/develop/ui/views/appwidgets
  - Android Developers — *Enhance app widgets* (memory & partial update guidance): https://developer.android.com/develop/ui/views/appwidgets/enhance
  - Android Developers — *Fonts in XML* (API 26+): https://developer.android.com/develop/ui/views/text-and-emoji/fonts-in-xml

### 3.2 Implications for UpsideDown
- Every custom widget graphic (ticked radial arcs, sequencer 7-day bars, cubic/step sparklines, focus countdown rings) must be rendered cleanly via `Canvas` to right-sized `ARGB_8888` bitmaps pushed via `updateAppWidget()`.
- All 21 widget XML layouts can safely declare `android:fontFamily="@font/space_grotesk"` and `@font/jetbrains_mono` directly (with `minSdk = 26`) so text matches the in-app instrument typography without bloating bitmap memory.
- Font XML files (`space_grotesk.xml`, `jetbrains_mono.xml`) must declare **both** `android:font` and `app:font` and ideally bundle dedicated 400 (Regular) and 600 (SemiBold) TTFs so weight rendering is identical across `TextView`, `RemoteViews`, and `Canvas`.

---

## 4. UpsideDown Codebase Gap Analysis (Audit Summary)

Full audit completed across `d:\UpsideDown` (`8` Activities, `9` Activity layouts, `2` HUD overlay services, `8` custom Canvas views, `3` StandBy panels, `4` clock faces, `18` widget providers across `14` files + `21` widget layouts, `2` Bitmap renderers, `26` `bg_*.xml` drawables, `21` `ic_*.xml` vectors, `5` `AlertDialog` calls):

| Area | Current State (Reskin Gaps) | Target (Ground-Up Instrument) |
| :--- | :--- | :--- |
| **Theme Engine** | `AppThemeManager.applyChrome()` walks the view tree at runtime to patch Classic Teal colors, radii, and fonts. | Pure semantic theming (`?attr/ud*` + theme-specific styles & drawables); delete `applyChrome()` patches for Pocket Instrument chrome. |
| **Reusable Drawables (`bg_*.xml`)** | 25 of 26 hardcode Classic Teal (`#004F57`, `#8DD2DC`), `20–28dp` radii, or `#191C1D`. Only `bg_eta_strip.xml` uses `?attr/*`. | Tokenized semantic drawables (`10dp` cards, `8dp` wells, `4–6dp` keycaps/chips, `1dp` hairline borders). |
| **Controls** | Default Material oval `MaterialSwitch`, ad-hoc pill tabs, 5 unstyled `AlertDialog.Builder` calls. | Machined rectangular `InstrumentSwitch`, `SegmentedRack` keycap wells, custom `InstrumentDialog`. |
| **Fonts (`res/font/*.xml`)** | `space_grotesk.xml` & `jetbrains_mono.xml` use `app:font` only; missing dedicated Regular (400) for Space Grotesk and SemiBold (600) for JetBrains Mono. | Dual `android:font` + `app:font` declarations and exact weight TTFs. |
| **App Screens (8)** | 7 of 8 activity layouts still hardcode `@color/primary`, `@color/background`, `cardCornerRadius="20dp/24dp"`, and `@font/(commissioner\|red_hat_display)`. Only `activity_main_pocket.xml` is clean. | All 8 screens built natively on semantic tokens, `01 // INDEX` headers, `10dp` framed modules, LED status pills, and keycap buttons. |
| **Custom Charts & Gauges (4)** | `BatteryChartView`, `BatteryRingGaugeView`, `NetworkChartView`, `SpeedRingGaugeView` use plain rounded donuts/bars and hardcode `#E07A5F` / `#272B2B` / `Typeface.DEFAULT_BOLD`. | Segmented tick gauges, oscilloscope line charts with subtle scanline gradient, sequencer-block bar charts, crisp crosshair tooltips, `JetBrains Mono` axis ticks. |
| **StandBy Suite** | `StandByTheme` uses Classic Teal defaults; `FlipClockView` & `MiniCalendarView` hardcode legacy fonts and `24dp` flip radius. | Dedicated Pocket Instrument `StandByTheme`, machined `10dp` split-flap plates, Braun/TE analog dial, 60-tick focus ring, square-rounded today highlight, rectangular transport deck. |
| **Home-Screen Widgets (18)** | All 21 widget XMLs have zero `@font/*`, dozens of Classic Teal `@color/*` refs (`widget_smart_stack.xml` has 55!); `BatteryArcBitmapRenderer` & `WidgetChartsBitmapRenderer` hardcode `red_hat_display`, `commissioner`, `#272B2B`, `#E07A5F`. | Unified `12dp`-radius instrument faceplates, explicit `Space Grotesk` / `JetBrains Mono` XML fonts, tokenized Bitmap renderers with ticked arcs and sequencer bars, `QuickTile` hardware keycaps with LED dot. |
| **HUD Overlays (2)** | `BatteryHudService` & `NetworkHudService` hardcode Classic colors, `14dp` radius, and `red_hat_display`. | Compact matte `#D9080808` instrument capsules (`6dp` radius, `1dp #33FFFFFF`, `JetBrains Mono tnum`, `#FF4D2D` live indicator). |

---

## 5. Next Step

Execute the phased implementation plan in [2026-12-21-pocket-instrument-rebuild.md](../superpowers/plans/2026-12-21-pocket-instrument-rebuild.md), keeping every build strictly offline (`NO INTERNET`, zero new Gradle dependencies, zero new permissions). Once verified on device, `DESIGN.md` can be packaged verbatim as a reusable Antigravity skill for future projects.
