# Pocket Instrument — Design System Specification (`DESIGN.md`)

> **Version:** 1.0  
> **Lineage:** Dieter Rams (Braun) → Teenage Engineering (OP-1 Field / OP-XY) → Nothing OS  
> **Target:** High-density, tactile, precision-hardware software instruments (Android / mobile / desktop)  
> **Reusability:** App-agnostic foundation. Copy this file into any future project or extract it as an agent skill.

---

## 1. Philosophy & Identity

A **Pocket Instrument** app does not feel like a glossy consumer feed or a generic Material template. It feels like a **machined pocket tool**—a Braun ET66 calculator, a Teenage Engineering OP-XY sequencer, or a Nothing OS telemetry panel held in your hand.

**Five non-negotiable laws:**
1. **Honest Structure ("Less, but better"):** Every surface, border, label, and pixel must communicate function. No decorative gradients, no fake glass blur, no drop shadows (`elevation = 0dp`).
2. **Flat Machined Depth:** Hierarchy is built with **surface luminance steps** (`#080808` → `#111111` → `#181818`) and **1px / 1dp hairline borders** (`#26FFFFFF`), never blurred shadows.
3. **Surgical Signal Accent:** 90–95% of the screen is strict monochrome (OLED black, charcoal, neutral gray, crisp white). **Signal Orange (`#FF4D2D`)** is reserved strictly for active states, live telemetry, alerts, and primary triggers—never wallpaper.
4. **Hardware Grammar Over Generic UI:** Sections carry index numbers (`01 // PRIMARY CONTROL`), states use LED dots (`● LIVE`), controls feel like mechanical detents (segmented racks, sharp-shouldered toggles, boxed keycaps), and charts read like calibrated oscilloscopes and step sequencers.
5. **Grid-First Telemetry:** Every number uses tabular numerals (`tnum`), monospace alignment, explicit units, and baseline discipline so values never jitter horizontally when live data ticks.

---

## 2. Color Tokens (Strict Monochrome + Signal)

| Semantic Token (Android `attr`) | Hex / ARGB | Role & Usage Rule |
| :--- | :--- | :--- |
| `udBackground` | `#080808` | Base OLED faceplate. Always paired with subtle `14dp` dot grid on main app screens. |
| `udSurface` | `#080808` | Window, status bar, navigation bar, StandBy void (`#000000` for pure OLED StandBy). |
| `udCardSurface` | `#111111` | Primary module housing (cards, widget shells, panel frames). |
| `udCardElevated` | `#181818` | Recessed or stepped inner cell (segmented track wells, inactive keycaps, stat tiles). |
| `udOutline` | `#26FFFFFF` | Standard `1dp` hairline module border (`15%` white). |
| `udOutlineStrong` | `#44FFFFFF` | Focused, hovered, or structural divider hairline (`27%` white). |
| `udInk` | `#FAFAFA` | Primary text, hero readouts, active icons. (Contrast vs `#080808` ≈ `18.6:1`, AAA) |
| `udInkMuted` | `#8E8E93` | Micro-labels, units, inactive icons, secondary metadata. (Contrast vs `#111111` ≈ `5.8:1`, AA) |
| `udInkDim` | `#52525B` | Disabled states, grid ticks, inactive ruler marks. |
| `udAccent` | `#FF4D2D` | **Signal Orange.** Live LED dot, active arc/bar, primary CTA fill, active switch track. |
| `udOnAccent` | `#080808` | Text/icons seated directly on `#FF4D2D` fills. (Contrast ≈ `6.4:1`, AA+) |
| `udAccentContainer` | `#2A1410` | Active chip/badge tinted well, pressed ripple. |
| `udOnAccentContainer` | `#FF7A61` | Text/icons inside `#2A1410` active chips or highlighted chart bars. |
| `udEtaFill` | `#332A1410` | Translucent signal highlight strip fill (ETA / Peak banners). |
| `udEtaStroke` | `#66FF4D2D` | Translucent signal highlight strip `1dp` border. |
| `udSeriesSecondary` | `#A1A1AA` | Secondary telemetry series (e.g., upload / Wi-Fi / temp baseline) when monochrome pairing is preferred. |
| `udDanger` | `#D71921` | Destructive actions & thermal/critical warnings (distinct from everyday Signal Orange). |
| `udGridDot` | `#24FFFFFF` | Background dot-matrix pattern dot (`0.85dp` radius, `14dp` pitch). |

**StandBy Night-Red Override (pure dark-room safety):**
- Ink/Accent: `#C94A3F` · Muted/Border: `#6E241E` · Surface: `#080202` · Void: `#000000`.

**Multi-Accent Policy (optional user-selectable hardware RAL accents for StandBy/Widgets):**
- `SIGNAL` `#FF4D2D` (default for Pocket Instrument)
- `AMBER` `#E5A93C` (VU meter / warm LCD)
- `SOFT_WHITE` `#E8ECEC` (Pure monochrome Nothing OS)
- `SAGE` `#7FB069` (Lab CRT green)
- `ICE_BLUE` `#6CB4EE` (Telemetry cyan)
- `CORAL` `#E07A5F` (Warm hardware terracotta)

---

## 3. Typography System

**Dual-Font Architecture** (strictly offline bundled static TTFs):

| Role | Font Family | Weights Bundled | Usage |
| :--- | :--- | :--- | :--- |
| **Display & Headings** | `Space Grotesk` | 400 (Regular*), 500 (Medium), 600 (SemiBold), 700 (Bold) | Hero numerals (`40sp–88sp`), screen titles, module titles, primary readouts. |
| **Telemetry & UI Chrome** | `JetBrains Mono` | 400 (Regular), 500 (Medium), 600 (SemiBold*), 700 (Bold) | Micro-labels, section headers (`01 // LABEL`), units, buttons, pills, chart axes, timestamps, tabular metrics. |

*\*Android XML Rule: Always bundle real static TTFs for every referenced weight and declare **both** `android:font` and `app:font` in `res/font/*.xml` so both framework views and AppCompat/Canvas `ResourcesCompat.getFont()` resolve identical weights.*

**Type Scale & Tracking:**

| Token | Font | Size | Weight | Tracking | Transform | Features |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `ClockHero` | Space Grotesk | `86–88sp` | Bold | `-0.03em` | None | `tnum`, `includeFontPadding="false"` |
| `DisplayHero` | Space Grotesk | `36–48sp` | Bold | `-0.025em` | None | `tnum` |
| `ScreenTitle` | Space Grotesk | `22–26sp` | Bold | `-0.015em` | None | None |
| `ModuleTitle` | Space Grotesk | `15–17sp` | SemiBold | `-0.01em` | None | None |
| `MetricBig` | JetBrains Mono | `20–24sp` | Bold | `-0.01em` | None | `tnum` |
| `ButtonLabel` | JetBrains Mono | `12–13sp` | Bold | `+0.06em` | UPPERCASE | None |
| `SectionIndex` | JetBrains Mono | `10.5–11.5sp` | Bold | `+0.10em` | UPPERCASE | `01 // LABEL` format |
| `MicroLabel` | JetBrains Mono | `9.5–11sp` | Medium | `+0.08em` | UPPERCASE | `tnum` |
| `BodyCompact` | Space Grotesk | `13–14sp` | Regular/Medium | `0em` | Sentence | None |

---

## 4. Spatial Grid, Surface Pattern & Geometry

- **Base Unit:** `4dp` micro-step / `8dp` layout step.
- **Screen Gutter:** `16dp` outer horizontal padding (`20–28dp` in landscape StandBy).
- **Module Gap:** `10dp` between bento cells, `14dp` between major sections.
- **Background Faceplate:** Solid `#080808` overlaid with a `14dp × 14dp` centered dot grid (`0.85dp` radius circles in `#24FFFFFF`).
- **Corner Radius Scale (Precision Machined — NEVER puffy 24–28dp consumer blobs):**
  - Outer App Card / Widget Shell: `10dp` (or `12dp` on large 4×2 launcher widgets)
  - Inner Recessed Cell / Stat Tile / Button: `8dp`
  - Keycap / Segmented Pill / Small Chip / Bar: `4dp`–`6dp`
  - Toggle Track / Hardware Switch: `4dp`–`6dp` (machined rectangular slider) OR `999dp` only for compact indicator dots (`6dp` LED dots) and circular encoders (`40×40dp` icon buttons).
- **Borders:** Always `1dp` solid hairline (`#26FFFFFF`). Never thick `2–3dp` borders except focus rings or active hardware encoder ticks.
- **Elevation:** `0dp` everywhere.

---

## 5. Component Specifications (Ground-Up Instrument Anatomy)

### 5.1 Header Bar & Section Index
- **Top App Bar:** Fixed `56dp` height, no background card. Left: `40×40dp` framed square back button (`8dp` radius, `1dp #26FFFFFF` border, `ic_arrow_back`). Center/Left: `Space Grotesk Bold` title. Right: compact live LED status badge (`● LIVE` inside `#181818` `4dp`-radius box with `#26FFFFFF` border and `#FF4D2D` `6dp` pulsing dot).
- **Section Index Label:** `01 // PRIMARY CONTROL`, `02 // TELEMETRY`, `03 // HISTORY`. Left-aligned `JetBrains Mono 10.5sp`, uppercase, `#8E8E93`, `+0.10em` tracking, optional right-aligned micro-status (`SYNC · 12:40` or `4 ITEMS`).

### 5.2 Module Card (`InstrumentCard`)
- `#111111` background, `10dp` radius, `1dp #26FFFFFF` stroke, `0dp` elevation.
- Optional **registration tick** motif: subtle micro crosshairs/dashes or index tag in top-left/top-right corners inside hero modules (never cluttering small rows).
- Inner sub-cells use `#181818`, `8dp` radius, `1dp #1AFFFFFF` stroke.

### 5.3 Buttons (Hardware Keycaps)
- **Primary Trigger (`InstrumentButton.Primary`):** `48–52dp` height, `8dp` radius, `#FF4D2D` fill, `#080808` uppercase `JetBrains Mono Bold` (`+0.06em`), optional left monospace prefix or crisp `16dp` icon. Pressed state: scale `0.985`, darken fill `#E04022`.
- **Secondary / Keycap (`InstrumentButton.Tonal`):** `44–48dp` height, `8dp` radius, `#181818` fill, `1dp #26FFFFFF` border, `#FAFAFA` uppercase `JetBrains Mono Bold`. Pressed state: border `#44FFFFFF`, fill `#222222`.
- **Destructive (`InstrumentButton.Danger`):** `#2A1410` fill, `1dp #66FF4D2D` border, `#FF7A61` uppercase text.
- **Icon Keycap (`InstrumentButton.Icon`):** `40×40dp`, `8dp` radius, `#111111` fill, `1dp #26FFFFFF` border, `18–20dp` geometric icon.

### 5.4 Toggle Switch (`InstrumentSwitch`)
- Replace puffy Material oval switches with a **machined slide switch**:
  - Track: `44×24dp`, `6dp` radius. Off: `#181818` with `1dp #33FFFFFF` border. On: `#2A1410` with `1dp #FF4D2D` border.
  - Thumb: `16×16dp`, `4dp` radius (sharp rounded square). Off: `#8E8E93` centered left (`4dp` inset). On: `#FF4D2D` centered right (`4dp` inset).
  - Animate thumb translation smoothly (`160ms`, `FastOutSlowInInterpolator`) with haptic `CLOCK_TICK`.

### 5.5 Segmented Rack (`SegmentedRack`)
- Single recessed well (`#181818`, `8dp` radius, `1dp #26FFFFFF` border, `3dp` inner padding).
- Options are equal-weight keycaps (`6dp` radius, `JetBrains Mono 11sp Bold`, uppercase).
- Active segment: `#FF4D2D` fill + `#080808` text (for primary time range/mode selectors) **or** `#2A1410` fill + `1dp #66FF4D2D` border + `#FF7A61` text (for secondary sub-filters).
- Never mix rounded `999dp` pill tabs inside rectangular containers.

### 5.6 Status Pills & LED Badges
- `4dp`–`6dp` radius rectangular chip (never `999dp` lozenge except standalone micro-dots).
- **Live / Active:** `#2A1410` fill, `1dp #66FF4D2D` border, `6dp` `#FF4D2D` LED dot + `#FF7A61` uppercase mono text.
- **Idle / Standby:** `#181818` fill, `1dp #26FFFFFF` border, `6dp` `#52525B` LED dot + `#8E8E93` text.
- **Highlight Strip (ETA / Peak):** `#332A1410` fill, `1dp #66FF4D2D` border, `8dp` radius, split left-mono-signal / right-mono-muted layout.

### 5.7 Dialogs & Modals
- Custom `InstrumentDialog` theme: `#111111` surface, `10dp` radius, `1dp #44FFFFFF` border, dimmed `#CC000000` scrim.
- Title in `Space Grotesk Bold` with optional mono prefix (`// THEME`).
- List items separated by `1dp #1F2729` hairlines with right-aligned LED radio indicator (square/dot).
- Action buttons use `InstrumentButton.Tonal` (Cancel) and `InstrumentButton.Primary` (Confirm).

### 5.8 Gauges (Radial & Arc Instruments)
- **Segmented Tick Arcs** instead of plain thick rounded donuts:
  - Background track: discrete tick marks or thin segmented `#24FFFFFF` ring (`270°` open-bottom for gauges, `360°` for countdowns/rings).
  - Active sweep: crisp flat/butt-capped `#FF4D2D` arc (or high-density radial tick segments illuminated in `#FF4D2D`).
  - Center readout: `JetBrains Mono Bold` (`tnum`) hero value + uppercase micro-label below (`IDLE`, `SLOW`, `FAST`, `LIVE`).
  - Bottom gap pill (where applicable): `#2A1410` fill, `1dp #66FF4D2D` border, `#FF7A61` mono readout.

### 5.9 Charts (Oscilloscope & Sequencer Bars)
- **Plot Frame:** `#0C0C0C` recessed plot area inside `#111111` card, bordered by `1dp #1F2729`.
- **Grid Lines:** Sparse horizontal dotted/dashed lines (`#22FFFFFF`), left Y-axis labels in `JetBrains Mono 9.5sp` (`#8E8E93`, `tnum`).
- **Line Charts (Battery / Speed):** Crisp `2dp` `#FF4D2D` step/linear polyline (no mushy blobs), subtle vertical scanline-style gradient wash (`#33FF4D2D` → `#00FF4D2D`). Optional secondary series in crisp `#A1A1AA` (or `#E07A5F` only for thermal alerts).
- **Bar Charts (Data Usage / 7-Day):** Flat-top / `2dp`-radius **sequencer blocks** seated over `#181818` vertical column tracks. Unselected bars: `#52525B` or `#8E8E93`; today/active/selected bar: `#FF4D2D`.
- **Scrubbing Crosshair:** `1dp` vertical solid `#66FFFFFF` hairline + crisp square/dot data marker (`#FF4D2D` core, `#FAFAFA` 1dp ring) + compact `#111111` bordered tooltip readout at top.

### 5.10 StandBy Landscape Panels & Clock Faces
- Void background `#000000` (pure OLED black, zero dot grid during StandBy to save pixels & avoid burn-in), `±1–3dp` periodic pixel shift every `60s`.
- Panel frames use `#0C0C0C` surface, `12dp` radius, `1dp #26FFFFFF` border.
- **4 Clock Faces:**
  - `DIGITAL`: `Space Grotesk Bold` `88sp` + `#FF4D2D` blinking/solid colon.
  - `STACKED`: Stacked `86sp` tabular digits (`#FAFAFA` hour / `#FF4D2D` minute).
  - `FLIP`: Hard-edged split-flap hardware cards (`10dp` radius, `#111111` upper/lower plates, `2dp #000000` hinge seam, `1dp #26FFFFFF` outer frame, `Space Grotesk` or `JetBrains Mono` numerals).
  - `ANALOG`: Machined Braun/TE dial — 12 crisp rectangular indices (12/3/6/9 heavier), thin `#FAFAFA` hour/minute hands, `#FF4D2D` sweeping second hand with counterbalance tail, small circular hub cap.
- **Mini Calendar:** `JetBrains Mono`, uppercase weekday initials, square-rounded (`4dp`) `#FF4D2D` block for today with `#080808` bold numeral.
- **Focus Ring:** Segmented `60`-tick circular timer dial (like a hardware kitchen timer / TP-7 reel), `#FF4D2D` elapsed ticks, `#24FFFFFF` remaining ticks.
- **Media Deck:** Transport keycaps (`|◄`, `►/║`, `►|`) styled as flat hardware buttons in a single horizontal rack.
- **Page Indicator:** Bottom centered strip of `4dp`-tall rectangular segments (active = `18dp` `#FF4D2D`, inactive = `6dp` `#33FFFFFF`).

### 5.11 Home-Screen Widgets (18-Widget Instrument Suite)
- **Strict Visual Cohesion:** Every widget (1×1, 2×1, 2×2, 4×1, 4×2) uses `#0E0E0E`/`#111111` matte faceplate, `12dp` radius (launcher-friendly), `1dp #26FFFFFF` hairline border, and `JetBrains Mono` / `Space Grotesk` typography.
- **RemoteViews Rules (Android Primary Source):**
  - Use only supported containers (`FrameLayout`, `LinearLayout`, `RelativeLayout`, `GridLayout`) and widgets (`TextView`, `ImageView`, `ProgressBar`, etc.).
  - Never exceed the `RemoteViews` bitmap parcel memory limit (`1.5 × screenWidth × screenHeight × 4` bytes). Always size rendered bitmaps precisely to the widget's dp dimensions.
  - Always push bitmap updates via full `AppWidgetManager.updateAppWidget()` — **never** `partiallyUpdateAppWidget()`, which leaks previous bitmap allocations in IPC memory.
  - Apply custom `@font/space_grotesk` and `@font/jetbrains_mono` directly on widget `TextView`s (`minSdk >= 26`) **and** inside `Canvas` bitmap renderers so widgets match in-app instruments seamlessly.
- **Quick Tiles (1×1):** Square-rounded hardware keycaps (`12dp` radius). Off: `#111111` + `1dp #26FFFFFF` + `#8E8E93` icon. On: `#2A1410` + `1dp #FF4D2D` + `#FF4D2D` icon + tiny top-right LED dot.

---

## 6. Motion & Haptics

- **Temperament:** Mechanical, crisp, damped. Never floaty, bouncy, or slow.
- **Durations:**
  - Press / detent feedback: `60–90ms`
  - Switch / pill / segmented indicator: `140–180ms` (`FastOutSlowInInterpolator`)
  - Gauge / ring progress updates: `220–260ms` (`DecelerateInterpolator`)
  - Panel transitions (StandBy flipper): `220ms` crisp slide
- **Haptics:** Use subtle system ticks (`HapticFeedbackConstants.CLOCK_TICK` / `VIRTUAL_KEY`) on switches, segmented buttons, presets, and chart scrub steps.

---

## 7. Anti-Patterns ("Reskin vs. Ground-Up Instrument")

| Reskin (Wrong ❌) | Ground-Up Pocket Instrument (Right ✅) |
| :--- | :--- |
| Running a runtime tree-walker to repaint Classic Teal layouts | Clean semantic XML using `?attr/ud*` tokens and native instrument components |
| Keeping `20–28dp` puffy rounded cards and pill tabs | Machined `10dp` cards, `8dp` wells, `4–6dp` keycaps/chips |
| Leaving Classic Teal in `bg_*.xml` or Bitmap renderers | Every drawable, icon tint, Canvas view, and Bitmap renderer reads theme tokens |
| Default Material oval switches & generic AlertDialogs | Machined rectangular slide switch & custom framed `InstrumentDialog` |
| Unstyled widget XMLs with launcher system font | Explicit `Space Grotesk` / `JetBrains Mono` typography + `1dp` hairline shells |
| Rainbow accents fighting for attention | Strict monochrome (`#080808`/`#111111`/`#FAFAFA`) + surgical `#FF4D2D` signal |
