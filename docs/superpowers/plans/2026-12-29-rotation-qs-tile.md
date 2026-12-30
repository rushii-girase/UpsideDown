# Rotation Quick Settings Tile Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add a Quick Settings toggle tile (`RotationTileService`) in the notification drawer that turns `RotationForegroundService` ON/OFF without leaving or closing the user's current foreground app.

**Architecture:** Extract pure tile click-decision and state-mapping logic into `RotationTilePolicy` (unit-tested on JVM), implement `RotationTileService` wired to `SharedPreferencesRotationSessionStore` + `PermissionGate` + `RotationForegroundService`, register the service in `AndroidManifest.xml`, and trigger `TileService.requestListeningState` from `RotationForegroundService.notifyStateChanged`.

**Tech Stack:** Kotlin, Android `TileService` (API 26+), `AppCompat`/`ContextCompat` 1.7.0, JUnit 4.13.2.

**Spec:** [2026-12-29-rotation-qs-tile-design.md](../specs/2026-12-29-rotation-qs-tile-design.md)

## Global Constraints
- `minSdk = 26`, `targetSdk = 36`, `compileSdk = 36`.
- Strictly offline: NO `INTERNET` permission, NO new permissions, NO new Gradle dependencies.
- All `PendingIntent`s must include `PendingIntent.FLAG_IMMUTABLE`.
- Maintain existing behavior of `RotationForegroundService` and `RotationNotification`.

## Review Focus
- Tapping the tile while in another app when `WRITE_SETTINGS` or `POST_NOTIFICATIONS` is missing must route to `RotationControlActivity` cleanly (API 34+ `PendingIntent` overload vs API 26–33 `Intent` overload) instead of silently failing.
- Tapping the tile when `isActive == true` must stop `RotationForegroundService` even if permissions were revoked mid-session.
- `TileService.requestListeningState` in `RotationForegroundService` must be wrapped in `try/catch` so SysUI/OEM binder issues never crash the foreground service.
- `qsTile` may be `null` in edge-case lifecycle callbacks; guard with `val tile = qsTile ?: return`.
- Unit tests + `:app:lint` + `:app:assembleDebug` must pass with 0 errors.

---

### Task 1: Pure `RotationTilePolicy` & Unit Tests

**Files:**
- Create: `app/src/main/java/app/upsidedown/rotation/service/RotationTilePolicy.kt`
- Test: `app/src/test/java/app/upsidedown/rotation/service/RotationTilePolicyTest.kt`

**Interfaces:**
- Produces:
  - `enum class RotationTileClickAction { START_SERVICE, STOP_SERVICE, OPEN_PERMISSIONS }`
  - `object RotationTilePolicy { fun resolveClickAction(isActive: Boolean, permissionsReady: Boolean): RotationTileClickAction }`

- [ ] **Step 1: Write the failing test**

Create `app/src/test/java/app/upsidedown/rotation/service/RotationTilePolicyTest.kt`:
```kotlin
package app.upsidedown.rotation.service

import org.junit.Assert.assertEquals
import org.junit.Test

class RotationTilePolicyTest {
    @Test
    fun `inactive with permissions starts service`() {
        assertEquals(
            RotationTileClickAction.START_SERVICE,
            RotationTilePolicy.resolveClickAction(isActive = false, permissionsReady = true)
        )
    }

    @Test
    fun `inactive without permissions opens permissions screen`() {
        assertEquals(
            RotationTileClickAction.OPEN_PERMISSIONS,
            RotationTilePolicy.resolveClickAction(isActive = false, permissionsReady = false)
        )
    }

    @Test
    fun `active always stops service even if permissions revoked`() {
        assertEquals(
            RotationTileClickAction.STOP_SERVICE,
            RotationTilePolicy.resolveClickAction(isActive = true, permissionsReady = true)
        )
        assertEquals(
            RotationTileClickAction.STOP_SERVICE,
            RotationTilePolicy.resolveClickAction(isActive = true, permissionsReady = false)
        )
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "app.upsidedown.rotation.service.RotationTilePolicyTest"`
Expected: FAIL with unresolved reference `RotationTilePolicy` / `RotationTileClickAction`.

- [ ] **Step 3: Implement `RotationTilePolicy.kt`**

Create `app/src/main/java/app/upsidedown/rotation/service/RotationTilePolicy.kt`:
```kotlin
package app.upsidedown.rotation.service

internal enum class RotationTileClickAction {
    START_SERVICE,
    STOP_SERVICE,
    OPEN_PERMISSIONS
}

internal object RotationTilePolicy {
    fun resolveClickAction(isActive: Boolean, permissionsReady: Boolean): RotationTileClickAction =
        when {
            isActive -> RotationTileClickAction.STOP_SERVICE
            permissionsReady -> RotationTileClickAction.START_SERVICE
            else -> RotationTileClickAction.OPEN_PERMISSIONS
        }
}
```

- [ ] **Step 4: Run test to verify it passes**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "app.upsidedown.rotation.service.RotationTilePolicyTest"`
Expected: PASS (3/3 tests).

---

### Task 2: `RotationTileService`, Manifest Registration & Two-Way Sync

**Files:**
- Modify: `app/src/main/res/values/strings.xml`
- Create: `app/src/main/java/app/upsidedown/rotation/service/RotationTileService.kt`
- Modify: `app/src/main/AndroidManifest.xml`
- Modify: `app/src/main/java/app/upsidedown/rotation/service/RotationForegroundService.kt`

**Interfaces:**
- Consumes: `RotationTilePolicy.resolveClickAction`, `SharedPreferencesRotationSessionStore`, `PermissionGate.readiness`, `RotationCommand`, `RotationForegroundService`

- [ ] **Step 1: Add tile label string to `app/src/main/res/values/strings.xml`**

Add:
```xml
    <string name="qs_rotation_tile_label">Rotation</string>
```

- [ ] **Step 2: Implement `RotationTileService.kt`**

Create `app/src/main/java/app/upsidedown/rotation/service/RotationTileService.kt`:
- In `onStartListening()`: load session from `SharedPreferencesRotationSessionStore(getSharedPreferences("rotation_session", MODE_PRIVATE))`, update `qsTile.state` (`Tile.STATE_ACTIVE` vs `Tile.STATE_INACTIVE`), `qsTile.label`, and on API 29+ `qsTile.subtitle` (active mode label or `R.string.standby_status_off`), then `tile.updateTile()`.
- In `onClick()`: check `RotationTilePolicy.resolveClickAction(isActive, permissionsReady())`:
  - `START_SERVICE`: `ContextCompat.startForegroundService(this, Intent(this, RotationForegroundService::class.java).setAction(RotationCommand.ACTION_START))`, update tile state optimistically to `STATE_ACTIVE`.
  - `STOP_SERVICE`: `startService(Intent(this, RotationForegroundService::class.java).setAction(RotationCommand.ACTION_STOP))`, update tile state optimistically to `STATE_INACTIVE`.
  - `OPEN_PERMISSIONS`: launch `RotationControlActivity` (`FLAG_ACTIVITY_NEW_TASK`) via `startActivityAndCollapse(PendingIntent)` on API 34+ (`FLAG_UPDATE_CURRENT or FLAG_IMMUTABLE`) or `startActivityAndCollapse(Intent)` on API 26–33.

- [ ] **Step 3: Register `RotationTileService` in `app/src/main/AndroidManifest.xml`**

Inside `<application>`:
```xml
        <service
            android:name=".service.RotationTileService"
            android:exported="true"
            android:icon="@drawable/ic_mode_auto"
            android:label="@string/qs_rotation_tile_label"
            android:permission="android.permission.BIND_QUICK_SETTINGS_TILE">
            <intent-filter>
                <action android:name="android.service.quicksettings.action.QS_TILE" />
            </intent-filter>
        </service>
```

- [ ] **Step 4: Sync tile from `RotationForegroundService.notifyStateChanged()`**

In `app/src/main/java/app/upsidedown/rotation/service/RotationForegroundService.kt` inside `notifyStateChanged()`, add:
```kotlin
        try {
            android.service.quicksettings.TileService.requestListeningState(
                this,
                android.content.ComponentName(this, RotationTileService::class.java)
            )
        } catch (_: Exception) {
        }
```

- [ ] **Step 5: Verify full test suite, lint, and debug APK build**

Run: `.\gradlew.bat :app:testDebugUnitTest :app:lint :app:assembleDebug`
Expected: `BUILD SUCCESSFUL` with 0 lint errors and all unit tests passing.
