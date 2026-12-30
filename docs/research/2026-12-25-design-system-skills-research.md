# Design System Skills Research & Architecture Synthesis

**Date:** 2026-12-25  
**Source Specs:** `DESIGN.md` (Pocket Instrument v1.0), `DESIGN_M3_EXPRESSIVE.md` (M3 Expressive Bento v1.0)  
**Target:** Two portable, app-agnostic, cross-agent (`agentskills.io`-compatible) skills: `m3-expressive-bento` and `pocket-instrument`.

---

## 1. Primary Design Sources

### 1.1 Material 3 Expressive (Google, 2025–2026)
- **Motion Physics:** Replaces fixed duration/easing curves with spring-based physics (`Expressive` scheme with gentle overshoot for hero moments/interactions; `Standard` scheme with minimal bounce for dense tools/forms).
  - Source: Material Design 3 — *Motion physics & springs*: https://m3.material.io/styles/motion/overview/how-it-works
- **Expanded Shape Library & Contrast:** Introduces 35 geometric/organic shapes, built-in shape morphing (`androidx.graphics.shapes`), and larger rounded container tokens (`20dp` Large, `32dp` Extra Large, `48dp` Extra Extra Large, `999dp` full-pill defaults).
  - Source: Material Design 3 — *Shapes*: https://m3.material.io/styles/shape/overview
- **Typography & Emphasized Styles:** 30 type styles (15 baseline + 15 emphasized) pairing expressive geometric display type with humanist body text and tabular numerals (`tnum`) for live metrics.
  - Source: Material Design 3 — *Typography*: https://m3.material.io/styles/typography/overview
- **Platform Honesty:** Experimental Compose APIs (`MaterialExpressiveTheme`, `LoadingIndicator`, `ButtonGroup`, `SplitButtonLayout`) do not exist in Android XML Views / MDC `1.12.0` or Web CSS; authentic M3 Expressive Bento can be achieved cleanly with semantic tokens, `28–32dp` borderless squircles, `999dp` capsules, `Cap.ROUND` / cubic Bezier `Canvas` drawing, and `OvershootInterpolator` / CSS spring curves.

### 1.2 Pocket Instrument (Dieter Rams → Teenage Engineering → Nothing OS)
- **Dieter Rams (Braun):** *"Weniger, aber besser"* ("Less, but better"). Honest materials, zero decorative gradients or drop shadows, grid-locked clarity, and neutral monochrome fields paired with a single functional accent.
  - Source: Design Museum — *Dieter Rams: 10 Principles for Good Design*: https://designmuseum.org/discover-design/all-stories/dieter-rams-10-principles-for-good-design
- **Teenage Engineering (OP-1 Field & OP-XY):** OP-XY refines TE's visual grammar into strict monochrome grayscale + tactical bright red/orange for active/recording states, anchored by 16-step linear sequencer grids and minimalist vector instruments.
  - Source: Teenage Engineering — *OP-XY* & *OP-1 Field*: https://teenage.engineering/products/op-xy , https://teenage.engineering/guides/op-1-field
- **Nothing OS:** Pairs dot-matrix accents, clean geometric sans, and monospace telemetry over pure black (`#000000` / `#080808`) with surgical red/signal accents and flat, hairline-framed instrument widgets.
  - Source: Nothing — https://nothing.tech/

---

## 2. Battle-Tested Android Engineering Patterns (Codebase Audit)

Distilled from production implementation and device testing:

1. **Semantic Theme Token Contract (`attrs.xml` + `styles.xml`):**
   - Defining unified `?attr/*` tokens (surfaces, inks, accents, corner radii, stroke widths, switch drawables, font families, and theme boolean flags) allows sub-screens and custom `Canvas` views to share 100% of their XML layouts across radically different visual languages.
2. **Dual-Attribute Font XML (`res/font/*.xml`):**
   - Every `<font>` entry must declare **both** `android:font`/`android:fontStyle`/`android:fontWeight` **and** `app:font`/`app:fontStyle`/`app:fontWeight` so framework `TextView`s, AppCompat/Material views, `RemoteViews` (`android:fontFamily` on API 26+), and `ResourcesCompat.getFont()` for `Canvas` resolve identical weights.
3. **Custom `Canvas` Gauges & Charts:**
   - Resolve theme flags and tokens once at view construction; use `fontFeatureSettings = "tnum"` for live numeric readouts; branch geometry cleanly (`Cap.ROUND` continuous arcs + cubic Bezier + capsule bars for M3 Expressive Bento vs. `Cap.BUTT` 40-tick radial arcs + step/linear polylines + flat-top sequencer blocks for Pocket Instrument).
4. **Text Scaling & Locale Safety:**
   - Use `minHeight` instead of fixed `height` on bento tiles so large system font scales do not clip content.
   - Format telemetry numbers with `Locale.US` when consistent decimal dots are expected in monospace/tabular readouts.
5. **Safe Live Theme Switching:**
   - Calling `Activity.recreate()` immediately after dismissing a theme picker dialog can crash on OEM skins (e.g., ColorOS). Dismiss the dialog first, persist state and trigger background widget refresh using `applicationContext` (wrapped in `try/catch`), and restart the activity cleanly via `Intent` (`FLAG_ACTIVITY_CLEAR_TOP or FLAG_ACTIVITY_NEW_TASK`) + fade transition + `finish()`.
6. **`RemoteViews` Widget Constraints (Android Developers Primary Docs):**
   - Zero `?attr/*` references in widget XMLs or drawables (`AppWidgetHost` inflates in the launcher's theme, not the app's). Swap static drawables via `setInt(id, "setBackgroundResource", resId)`.
   - Never call `partiallyUpdateAppWidget()` when pushing `Bitmap`s (leaks prior bitmap IPC allocations); always use full `AppWidgetManager.updateAppWidget()`.
   - Keep total bitmap memory per update under `1.5 × screenWidth × screenHeight × 4` bytes.
   - Source: https://developer.android.com/develop/ui/views/appwidgets/enhance
