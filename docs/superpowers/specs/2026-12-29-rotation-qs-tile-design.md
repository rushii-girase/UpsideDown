# Rotation Quick Settings Tile — Design Spec

**Date:** 2026-12-29  
**Project:** UpsideDown (`d:\UpsideDown`, minSdk 26, targetSdk 36, compileSdk 36)  
**Constraints:** Strictly offline, zero new permissions, zero new Gradle dependencies.

---

## Goal
Provide a single **Quick Settings Tile** (`TileService`) in the Android notification drawer that toggles `RotationForegroundService` **ON and OFF** in the background without opening UpsideDown or closing the user's current foreground application.

---

## Design

### 1. `RotationTileService` (`app.upsidedown.rotation.service.RotationTileService`)
- Extends `android.service.quicksettings.TileService` (API 24+, covered by `minSdk = 26`).
- Registered in `AndroidManifest.xml` with `android:exported="true"`, `android:permission="android.permission.BIND_QUICK_SETTINGS_TILE"`, `android:icon="@drawable/ic_mode_auto"`, `android:label="@string/qs_rotation_tile_label"`, and `<intent-filter>` for `android.service.quicksettings.action.QS_TILE`.
- **State reading (`onStartListening`):**
  - Reads the active session from `SharedPreferencesRotationSessionStore(getSharedPreferences("rotation_session", MODE_PRIVATE))`.
  - Sets `qsTile.state = Tile.STATE_ACTIVE` when a session exists, `Tile.STATE_INACTIVE` otherwise.
  - Sets `qsTile.label = getString(R.string.qs_rotation_tile_label)` (`"Rotation"`).
  - On API 29+ (`Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q`), sets `qsTile.subtitle` to the active mode name (`"Auto"`, `"Portrait"`, `"Landscape"`, `"180°"`, `"Rev. Landscape"`) when active, or `"Off"` when inactive.
  - Calls `qsTile.updateTile()`.
- **Click behavior (`onClick`):**
  - Evaluates via a pure, unit-tested helper `RotationTilePolicy.resolveClickAction(isActive, permissionsReady)`:
    - **If active (`Stop`):** Sends `RotationCommand.ACTION_STOP` to `RotationForegroundService` (`startService(...)`) and optimistically updates tile to `STATE_INACTIVE`. Foreground app stays untouched.
    - **If inactive & permissions ready (`Start`):** Starts `RotationForegroundService` (`RotationCommand.ACTION_START`) via `ContextCompat.startForegroundService(this, intent)` and optimistically updates tile to `STATE_ACTIVE`. Foreground app stays untouched.
    - **If inactive & permissions missing (`OpenPermissions`):** Collapses the shade and launches `RotationControlActivity` (`Intent.FLAG_ACTIVITY_NEW_TASK`) using `PendingIntent` on API 34+ (`startActivityAndCollapse(PendingIntent)`) or `startActivityAndCollapse(Intent)` on API 26–33 so the user can grant `WRITE_SETTINGS` / `POST_NOTIFICATIONS`.

### 2. Two-Way Sync (`RotationForegroundService`)
- In `RotationForegroundService.notifyStateChanged(error: String?)`, call `TileService.requestListeningState(this, ComponentName(this, RotationTileService::class.java))` (wrapped in `try/catch` so OEM launcher/SysUI quirks never crash the service) so toggling rotation from the app, notification, or home-screen widget immediately refreshes the Quick Settings tile.
