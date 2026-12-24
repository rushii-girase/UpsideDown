# M3 Expressive Bento — Primary-Source Research & Architecture Fit Report

**Date:** 2026-12-21  
**Project:** UpsideDown (`d:\UpsideDown`)  
**Companion Spec:** [DESIGN_M3_EXPRESSIVE.md](../../DESIGN_M3_EXPRESSIVE.md)  
**Stitch Preview:** Concept B (`node_15798870852935583667`, `RedesignConceptBM3Expressive.html`)

---

## 1. Primary Design Sources

### 1.1 Material 3 Expressive (Official Google Guidance)
- **Purpose:** Expands baseline Material 3 with stronger hierarchy, emotional clarity, and physics-based motion so users identify primary actions up to **4× faster** than baseline layouts.
- **Core Pillars:**
  1. **Motion Physics (Springs):** Shifts from duration/easing curves to spring stiffness + damping (*Expressive* scheme with gentle overshoot for hero moments/interactions; *Standard* scheme with minimal bounce for dense tools/data).
  2. **Expanded Shape Library & Contrast:** Uses bold rounded shapes (`28–32dp` containers paired with `999dp` capsules and `16dp` icon badges) to clarify roles and groupings.
  3. **Vibrant Semantic Color:** High-contrast tonal containers with paired deep dark foreground inks (`#D0BCFF` → `#1D192B`, `#B8F2E6` → `#07211C`, `#FFD88A` → `#261A00`).
  4. **Typography:** Emphasized geometric display paired with clean humanist body text; tabular numerals for dynamic telemetry.
- **Sources:**
  - Material Design 3 — *M3 Expressive overview*: https://m3.material.io/
  - Material Design 3 — *Motion physics & springs*: https://m3.material.io/styles/motion/overview/how-it-works
  - Material Design 3 — *Typography*: https://m3.material.io/styles/typography/overview
  - Android Developers Blog — *Material 3 Expressive*: https://developer.android.com/

### 1.2 Platform Truth Check (UpsideDown Stack)
- UpsideDown uses **Android XML Views + Material Components `com.google.android.material:material:1.12.0`** (NO Jetpack Compose, NO new Gradle deps, `minSdk = 26`, `targetSdk = 36`, strictly offline).
- **Important API honesty (per `material-expressive-skill`):**
  - Compose-only APIs (`MaterialExpressiveTheme`, `LoadingIndicator`, `ButtonGroup`, `SplitButtonLayout`) are **NOT** available in XML Views / MDC `1.12.0`.
  - We achieve **100% authentic M3 Expressive Bento feel** in zero-dependency XML Views + `Canvas` using:
    - Existing semantic `?attr/ud*` theme tokens (`AppTheme.M3ExpressiveBento` alongside `AppTheme` and `AppTheme.PocketInstrument`).
    - Static bundled `Outfit` (`500/600/700/800`) and `Inter` (`400/500/600/700`) TTFs with dual `android:font` + `app:font` XML declarations.
    - Borderless tonal `MaterialCardView`s (`28dp`/`32dp` radii, `strokeWidth="0dp"`, `cardElevation="0dp"`).
    - Full-capsule `999dp` pill buttons, segmented pill tracks, plump capsule switches, and a custom floating bottom capsule dock on the Hub.
    - Native Android `OvershootInterpolator` / spring-like press feedback helper (`ExpressiveMotion.kt`) — zero external animation libraries!

---

## 2. Existing Architecture Readiness (Huge Advantage)

Because the **Pocket Instrument** rebuild already refactored every UI surface onto semantic `?attr/ud*` attributes, adding **Concept B — M3 Expressive Bento** requires **zero layout duplication on the 6 sub-screens**!

| Surface | Effort Needed for Concept B |
| :--- | :--- |
| **Fonts (`Outfit`, `Inter`)** | Download/bundle static TTFs (500/600/700/800 Outfit; 400/500/600/700 Inter) into `res/font/` with dual XML attrs. *(If unavailable offline, note exact fallback or fetch TTFs locally before committing.)* |
| **Theme Tokens (`attrs.xml`, `styles.xml`)** | Add `udIsExpressiveTheme`, `udSecondaryAccent`, `udTertiaryAccent`, `udOnSecondaryAccent`, `udOnTertiaryAccent`, `udCardStrokeWidth` + full `AppTheme.M3ExpressiveBento` and `StandByTheme.M3Expressive`. |
| **Hub (`activity_main_expressive.xml`)** | Build custom flagship layout matching Stitch Concept B verbatim: Lavender `#D0BCFF` hero Rotation squircle + 4-mode pill rail, Mint Battery & Amber StandBy bento pair, Network & Widgets rows, **floating bottom capsule dock**. |
| **Custom Gauges & Charts (4)** | Add `isExpressive` branch: thick smooth `Cap.ROUND` continuous arcs, smooth cubic Bezier curves with soft pastel gradient wash, plump rounded capsule bars, `Outfit` + `Inter` fonts. |
| **HUD Overlays (2)** | Add `isExpressive` branch: borderless translucent `#D9211F26` `999dp` full-pill capsules with mint/lavender/amber accents. |
| **StandBy Suite (4 clocks + 3 panels)** | Add `StandByTheme.M3Expressive` + soft `28dp` borderless cards, circular Mini Calendar today dot, thick rounded Focus Ring, pill transport deck. |
| **Home-Screen Widgets (18)** | Add M3 Expressive tonal styling in Bitmap renderers + Expressive accent/surface support (`24dp` rounded matte faceplates, `Outfit`/`Inter`, full `updateAppWidget()`). |
| **Switches & Dialogs** | Style `InstrumentSwitch` drawables via `?attr/ud*` OR add `ExpressiveSwitch` / `ExpressiveDialogTheme` selected automatically when `isExpressive`. |

---

## 3. Stitch Concept B Visual Anchor

Verified visually in Stitch (`node_15798870852935583667`):
- Header: `UPSIDEDOWN HUB` kicker + `Device Control` bold title + `Offline` pill (mint dot + mint text).
- Hero card: `#D0BCFF` `32dp` squircle, dark `ACTIVE` pill, huge `AUTO` + dark `Cycle` pill, 4-mode dark/tinted pill rail (`Auto | Port | Land | 180°`).
- Bento pair: `#211F26` `28dp` cards — Mint bolt circle + `28.4W` badge + `68%` mint hero; Amber moon circle + `ON` amber pill + `Launch →` pill with amber label.
- Utility rows: `Wi-Fi · 14.8 GB week` (circle `>` button) & `Home Screen Widgets` (lavender `Browse` pill).
- Floating dock: `#211F26` `999dp` capsule with expanded lavender `Hub` pill + 3 icon tabs (`Battery`, `Network`, `Widgets`).

---

## 4. Next Step

Execute the phased plan in [2026-12-21-m3-expressive-bento-rebuild.md](../superpowers/plans/2026-12-21-m3-expressive-bento-rebuild.md) using the same Subagent-driven process that delivered Pocket Instrument cleanly.
