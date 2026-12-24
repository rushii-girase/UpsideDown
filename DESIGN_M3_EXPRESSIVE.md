# M3 Expressive Bento — Design System Specification (`DESIGN_M3_EXPRESSIVE.md`)

> **Version:** 1.0  
> **Lineage:** Material Design 3 → Material 3 Expressive (Google, 2025–2026)  
> **Target:** Warm, approachable, flagship Android bento interfaces (Android Views / MDC-Android / Compose / Web)  
> **Reusability:** App-agnostic foundation. Copy into any future project or extract as a companion skill alongside `DESIGN.md` (Pocket Instrument).

---

## 1. Philosophy & Identity

An **M3 Expressive Bento** app feels like a modern **Pixel flagship utility**—warm, tactile, glanceable, and unmistakably joyful without sacrificing clarity. Where *Pocket Instrument* communicates through stark monochrome, `1px` hairlines, and technical monospace, **M3 Expressive Bento** communicates through **tonal surface stepping, generous rounded squircles, tri-tonal pastel semantic blocking, bold rounded display typography, and gentle spring physics**.

**Five non-negotiable laws:**
1. **Borderless Tonal Depth:** Hierarchy comes from warm slate-plum surface steps (`#141218` → `#211F26` → `#2B2930`) and high-contrast pastel tonal blocks—**never** `1dp` harsh outlines or blurred drop shadows.
2. **Tri-Tonal Semantic Blocking:** Group distinct product domains with three harmonious pastel roles (Lavender = primary/control, Mint = power/health/online, Amber = ambient/schedule/StandBy) so users recognize every module in milliseconds.
3. **Expressive Shape Contrast:** Pair oversized `28–32dp` bento squircles with `999dp` full capsule pills and `16dp` rounded icon badges. Shape communicates hierarchy and interactivity.
4. **Friendly, Scannable Type:** `Outfit` (ExtraBold/Bold geometric sans) for hero moments + `Inter` (Regular–Bold humanist sans) for effortless reading, tabular metrics, and pill labels. Zero monospace jargon or index prefixes (`01 //`).
5. **Springy, Alive Motion:** Use damped spring physics (slight overshoot on hero pills, switches, dock selection, and ring progress) while keeping data/forms calm and respecting reduced-motion settings.

---

## 2. Color Tokens (Dark Obsidian-Plum + Tri-Tonal Pastels)

| Semantic Token (Android `attr`) | Hex / ARGB | Role & Usage Rule |
| :--- | :--- | :--- |
| `udBackground` | `#141218` | Soft plum-tinted dark canvas (not pure `#000000` OLED). |
| `udSurface` | `#141218` | Window, status bar, navigation bar. |
| `udCardSurface` | `#211F26` | Standard bento tile & grouped row container (borderless). |
| `udCardElevated` | `#2B2930` | Inner icon wells, recessed pill tracks, secondary buttons, dock surface. |
| `udOutline` | `#00000000` | Transparent on standard borderless cards (tonal separation only). |
| `udOutlineStrong` | `#3B383E` | Subtle hairline strictly for inputs, dividers inside dialogs, or focus states. |
| `udInk` | `#E6E0E9` | Primary soft off-white text & icons. (Contrast vs `#141218` ≈ `14.1:1`, AAA) |
| `udInkMuted` | `#CAC4D0` | Secondary metadata, descriptions, inactive dock icons. (Contrast vs `#211F26` ≈ `9.1:1`, AAA) |
| `udInkDim` | `#938F99` | Subtle hints, disabled labels, unfilled chart ticks. |
| **Primary (Lavender)** `udAccent` | `#D0BCFF` | Hero Rotation squircle fill, primary pill CTAs (`Browse`), active dock pill (`Hub`). |
| `udOnAccent` | `#1D192B` | High-contrast dark plum ink seated on `#D0BCFF`. (Contrast ≈ `10.1:1`, AAA) |
| `udAccentContainer` | `#4F378B` | Tonal active chip / selected pill well on dark cards. |
| `udOnAccentContainer` | `#EADDFF` | Ink inside `#4F378B` active chips. |
| **Secondary (Soft Mint)** | `#B8F2E6` | Battery & Charging tile accent, live/online dot, healthy metrics, active data bars. (On-mint ink `#07211C`, contrast ≈ `13.2:1`) |
| **Tertiary (Warm Amber)** | `#FFD88A` | StandBy tile accent, clock/warm cues, `ON` badge, charging peak highlight. (On-amber ink `#261A00`, contrast ≈ `12.6:1`) |
| `udEtaFill` | `#26B8F2E6` | Soft translucent mint highlight strip fill. |
| `udEtaStroke` | `#00000000` | Borderless tonal highlight strip (optional subtle `#40B8F2E6` when needed). |
| `udSeriesSecondary` | `#FFD88A` | Warm Amber secondary chart series (upload / Wi-Fi / temperature). |
| `udDanger` | `#F2B8B5` | M3 dark-scheme error accent (container `#8C1D18`, on-container `#F9DEDC`). |
| `udGridDot` | `#00000000` | Clean matte canvas — no dot-matrix background. |

**Contrast Note:** Every pastel tonal block (`#D0BCFF`, `#B8F2E6`, `#FFD88A`) MUST use its paired deep dark ink (`#1D192B`, `#07211C`, `#261A00`) for buttons, badges, and text—never white on pastel.

---

## 3. Typography System

**Dual-Font Architecture** (strictly offline bundled static TTFs, dual `android:font` + `app:font` XML attrs):

| Role | Font Family | Weights Bundled | Usage |
| :--- | :--- | :--- | :--- |
| **Expressive Display** | `Outfit` | 500, 600, 700, 800 | Hero readouts (`AUTO`, `68%`), screen titles (`Device Control`), StandBy clocks, big widget numbers. |
| **UI Body & Metrics** | `Inter` | 400, 500, 600, 700 | Labels, descriptions, chips, buttons, navigation dock, tabular metrics (`tnum`). |

**Type Scale:**

| Token | Font | Size | Weight | Tracking | Transform | Features |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `ClockHero` | Outfit | `86–92sp` | ExtraBold | `-0.03em` | None | `tnum`, `includeFontPadding="false"` |
| `HeroWord` | Outfit | `40–44sp` | ExtraBold | `-0.02em` | None | None |
| `HeroNumeral` | Outfit | `36–40sp` | ExtraBold | `-0.02em` | None | `tnum` |
| `ScreenTitle` | Outfit | `22–26sp` | Bold | `-0.01em` | None | None |
| `TileTitle` | Outfit | `18–22sp` | Bold | `-0.01em` | None | None |
| `Kicker` | Inter | `11sp` | SemiBold | `+0.10em` | UPPERCASE | None |
| `Body` | Inter | `13–14sp` | Regular/Medium | `0em` | Sentence | None |
| `PillLabel` | Inter | `11–12sp` | Bold | `+0.01em` | Sentence / Title | `tnum` |
| `MicroMeta` | Inter | `10.5–11.5sp` | Medium | `0em` | Sentence | `tnum` |

---

## 4. Spatial Grid & Expressive Shape Scale

- **Base Grid:** `4dp` micro / `8dp` rhythm.
- **Screen Gutter:** `16dp` outer horizontal padding (`20dp` header padding).
- **Bento Gap:** `12dp` between tiles and sections.
- **Corner Radius Scale (Expressive Squircle Contrast):**
  - Hero Anchor Card: `32dp`
  - Bento Tile / Grouped Row Card / Widget Shell: `24dp`–`28dp`
  - Inner Recessed Card / Chart Well / Dialog: `20dp`–`24dp`
  - Icon Badge Squircle: `16dp` (or `999dp` circle for single-action quick icons)
  - Buttons, Chips, Segmented Track, Bottom Dock, Status Pills: `999dp` (full capsule)
- **Elevation & Borders:** `0dp` elevation; **zero** harsh borders on cards. Separation is purely tonal (`#141218` → `#211F26` → `#2B2930`).

---

## 5. Component Specifications

### 5.1 Hub Layout (Concept B Flagship Blueprint)
1. **Header:** Left 2-line stack (`UPSIDEDOWN HUB` kicker + `Device Control` Outfit Bold title). Right: compact `Offline` / live status pill (`#211F26`, `999dp`, mint dot + mint label).
2. **Hero Rotation Squircle (`32dp`, solid `#D0BCFF` Lavender):** Icon squircle + title/subtitle + dark `ACTIVE` pill; oversized `AUTO` readout + dark `Cycle` pill CTA; bottom 4-option segmented pill rail (`Auto` active dark pill | `Port` | `Land` | `180°`).
3. **2×2 Bento Pair (`28dp`, `#211F26`):**
   - **Battery:** Mint circle bolt icon + translucent mint `28.4W` pill; oversized mint `68%`, `Charging`, `34.2°C · Good`.
   - **StandBy:** Amber circle moon icon + solid amber `ON` pill; `StandBy` / `Digital Clock`; full-width dark `Launch →` pill with amber label.
4. **Stacked Utility Rows (`24–28dp`, `#211F26` / `#2B2930`):**
   - **Network & Data:** `16dp` Wi-Fi icon well + `Wi-Fi · 14.8 GB week` + `Hotspot OFF · Local telemetry` + circular `>` chevron.
   - **Widgets:** `16dp` widgets icon well + `Home Screen Widgets` / `18 widgets available` + solid lavender `Browse` pill.
5. **Floating Bottom Capsule Dock (`999dp`, `#211F26`):** 4 thumb-friendly targets — expanded active lavender `Hub` pill + 3 icon-only inactive tabs (`Battery`, `Network`, `Widgets`).

### 5.2 Buttons & Segmented Controls
- **Primary Pill (`999dp`):** `48–52dp` height, `#D0BCFF` fill, `#1D192B` Inter Bold text.
- **Tonal Pill (`999dp`):** `44–48dp` height, `#2B2930` fill, `#E6E0E9` (or domain accent) text.
- **Dark-on-Pastel Pill (`999dp`):** Inside hero lavender cards, use `#1D192B` fill + `#D0BCFF` / `#E6E0E9` text.
- **Segmented Pill Rail:** Full-capsule `#2B2930` track (or `#1D192B` at `10%` alpha on lavender hero) with `4dp` padding and `999dp` active sliding pill.

### 5.3 Switches & Dialogs
- **Expressive Pill Switch:** Native plump M3 rounded capsule (`999dp` track, circular thumb that scales comfortably when checked). Off: `#2B2930` track, `#938F99` thumb. On: `#D0BCFF` track, `#1D192B` thumb (no harsh rectangular edges!).
- **Expressive Dialog:** `#211F26` surface, `28dp` rounded corners, zero outer stroke, Outfit Bold title, Inter body, pill-shaped `Cancel` (text/tonal) and `Confirm` (lavender pill) buttons.

### 5.4 Gauges & Charts
- **Ring Gauges (`BatteryRingGaugeView`, `SpeedRingGaugeView`):** Thick **`10–12dp` smooth rounded-cap (`Cap.ROUND`) continuous arcs** over soft translucent tonal tracks (`#26B8F2E6` / `#26D0BCFF`)—never segmented mechanical ticks! Center readout in `Outfit ExtraBold` (`tnum`).
- **Line Charts (`BatteryChartView`):** Smooth **cubic Bezier curve** (`3dp`, `Cap.ROUND`) with rich soft vertical gradient wash (`#44B8F2E6` → `#00B8F2E6`), borderless recessed `#1B1920` (`20dp` radius) well, subtle dotted lines, pill-ring scrub indicator.
- **Bar Charts (`NetworkChartView`):** Plump **full-capsule / `8dp`-rounded vertical bars** (`#D0BCFF` / `#B8F2E6` primary, `#FFD88A` secondary) over soft rounded `#2B2930` tracks, gentle scrub highlight.

### 5.5 Floating HUD Capsules
- Soft translucent dark plum `#D9211F26` capsule (`999dp` full pill!), **borderless** (no `1dp` harsh hairline), `Inter Bold` (`tnum`), soft domain-colored dot (mint for battery, lavender/amber for network down/up).

### 5.6 Landscape StandBy Suite
- Void `#000000` (OLED burn-in safe, `60s` pixel shift) with soft **`28dp` borderless tonal `#1D1B22` cards** (no `1dp` hairlines).
- **Clock Faces:** `Outfit ExtraBold` rounded big numerals (Digital / Stacked), `24dp` soft rounded Flip tiles, smooth circular minimalist Analog dial with rounded caps.
- **Mini Calendar:** Soft circular pill highlight for today (`#FFD88A` or user accent with dark ink).
- **Focus Ring:** Smooth thick rounded-cap continuous ring (`10–12dp`) with gentle `Decelerate`/`Overshoot` progress animation.
- **Media & Focus Controls:** Full-capsule `999dp` transport & preset pills.

### 5.7 Home-Screen Widgets (18-Widget Suite)
- **Rounded Tonal Faceplates:** `24dp`–`28dp` corner radius (soft Pixel-style squircle!), matte `#211F26` / `#1B1920` borderless tonal surface (zero harsh `1dp` hairlines), tri-tonal accents (`#D0BCFF` Rotation, `#B8F2E6` Battery, `#FFD88A` StandBy/Amber).
- **Typography:** Explicit `@font/outfit` (hero numbers/titles) and `@font/inter` (labels/chips/metadata) in XML and Bitmap renderers (`minSdk = 26`).
- **Quick Tiles (1×1):** Rounded `22–24dp` tonal squircles (Off: `#211F26` + `#CAC4D0`; On: `#4F378B` or `#D0BCFF` + `#1D192B`).
- **RemoteViews Safety:** Full `updateAppWidget()` only (never `partiallyUpdateAppWidget()` for bitmaps), zero `?attr/*` in widget XML/drawables.

---

## 6. Motion Physics

- **Temperament:** Friendly, lively, elastic **M3 Expressive Spring**.
- **Android Views Implementation (no Compose required):**
  - Press feedback: `scaleX/Y = 0.96f` (60ms) → spring back to `1.0f` (`OvershootInterpolator(1.6f)`, `220ms`).
  - Pill / segmented / dock selection: `260ms` with subtle `OvershootInterpolator(1.1f)`.
  - Gauge / ring sweep: `320ms` `DecelerateInterpolator` / `OvershootInterpolator(0.8f)`.
  - Reduced motion: honor system animation scale; keep all states legible without motion.

---

## 7. Pocket Instrument vs. M3 Expressive Bento (Quick Contrast)

| Dimension | Pocket Instrument (Concept A) | M3 Expressive Bento (Concept B) |
| :--- | :--- | :--- |
| **Mood** | Machined hardware faceplate (TE / Nothing OS) | Warm flagship Pixel OS (M3 Expressive) |
| **Canvas** | `#080808` OLED + `14dp` dot grid | `#141218` soft obsidian plum (clean) |
| **Borders** | Crisp `1dp #26FFFFFF` hairlines everywhere | Borderless tonal surface stepping |
| **Corners** | `10dp` / `8dp` / `4–6dp` sharp machined | `32dp` / `28dp` / `16dp` / `999dp` pills |
| **Color** | Monochrome + single `#FF4D2D` Signal | Tri-tonal pastel (`#D0BCFF`, `#B8F2E6`, `#FFD88A`) |
| **Fonts** | `Space Grotesk` + `JetBrains Mono` | `Outfit` + `Inter` |
| **Gauges** | Radial tick marks + `Cap.BUTT` arc | Thick smooth `Cap.ROUND` continuous arc |
| **Charts** | Polyline + flat-top sequencer blocks | Smooth cubic Bezier + plump capsule bars |
| **Switches** | Rectangular `6dp` track / `4dp` thumb | Plump `999dp` capsule track / circle thumb |
| **Motion** | Crisp `140–180ms` mechanical detents | Lively spring overshoot (`220–320ms`) |
