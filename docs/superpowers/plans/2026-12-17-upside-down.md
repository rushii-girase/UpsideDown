# UpsideDown Android Rotation Utility Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build a lightweight, clean-room Android app that controls global screen rotation, stays active with a notification, and restores the user's prior rotation state on Stop.

**Architecture:** A single native Activity owns permission setup and the XML UI. A pure Kotlin rotation coordinator captures and restores system state through a small Android settings adapter and persists the active session; a foreground service owns ongoing control and notification actions, and a boot receiver attempts to restore an active session after reboot.

**Tech Stack:** Kotlin, Android platform Views/XML, Gradle Wrapper, Android Gradle Plugin 9.5.3, Gradle 9.6.0, JDK 17, Android SDK 36, JUnit 4. Use platform APIs and SharedPreferences; no AndroidX or runtime libraries unless implementation proves one necessary.

**Spec:** `docs/superpowers/specs/2026-12-17-upside-down-design.md`

## Global Constraints

- Provide global rotation control for portrait-first Android phones; do not add per-app rules.
- Offer Auto, Portrait, Landscape, Reverse portrait, and Reverse landscape modes.
- Start in Auto every time the user starts control, including after a prior Stop.
- Keep the selected mode active while the user leaves the app; restore it after reboot when Android and the device allow it.
- Keep a persistent notification with Auto, Lock current, and Stop actions. Tapping the notification body opens the app's mode picker.
- On Stop, end the controller, remove its notification, and restore the complete rotation state captured before control began.
- Explain permission requests in plain language and require the user to start control explicitly after setup.
- Build and install from the command line; Android Studio is not available to the user.
- Keep the app lightweight, ad-free, account-free, and offline.
- Do not use a Pause state, Quick Settings tile, copied APK code/artwork/branding, analytics, or network access.
- Do not commit signing keys, passwords, or machine-specific Android SDK paths.

## Review Focus

- **Previously disabled Auto-rotate with a fixed orientation:** Stop must restore both original values. Test `RotationSessionCoordinatorTest.stopRestoresBothSavedValues`.
- **Missing or revoked permissions:** Control must not be reported active if system-setting writes or notification delivery are unavailable. Test `PermissionGateTest`; manually revoke each permission while testing on-device.
- **Display rotation variants:** Lock current must map each of the four display rotations to the corresponding fixed mode. Test `RotationModeTest.mapsEveryDisplayRotation`.
- **Repeated or stale notification actions:** Start and Stop must not overwrite the original snapshot or leave duplicate active sessions. Test `RotationSessionCoordinatorTest.startDoesNotReplaceExistingSnapshot` and `RotationCommandTest`.
- **Reboot or OEM restrictions:** A failed background service start must not claim rotation is active or discard the saved session. Test `BootRestorePolicyTest` and the reboot device check in Task 5.

---

## Implementation defaults to confirm during plan review

- Use `minSdk = 26`, `compileSdk = 36`, and `targetSdk = 36`. The user confirmed Android 12 (API 31); the exact device/OEM is unknown, and the proposed minimum supports Android 12.
- Use AGP 9.5.3 with Gradle 9.6.0 and JDK 17. The installed JDK is 25, which is not the documented JDK baseline for this AGP line.
- Use `app.upsidedown.rotation` as a provisional application ID; change it before any public release if the user wants a different permanent identifier.
- Use the `specialUse` foreground-service type on Android 14+ for this user-visible, long-running controller, with subtype text `User-started global screen-rotation control with a persistent notification.` Verify the current platform requirements during implementation. The app is not being published to Google Play in this scope.
- Initialize a local Git repository and add a `.gitignore`; do not configure a remote or push until the user supplies/selects the GitHub repository.

## File Structure

```text
D:\UpsideDown\
  .gitignore
  README.md
  settings.gradle.kts
  build.gradle.kts
  gradle.properties
  gradlew
  gradlew.bat
  gradle\wrapper\gradle-wrapper.jar
  gradle\wrapper\gradle-wrapper.properties
  app\
    build.gradle.kts
    src\main\
      AndroidManifest.xml
      java\app\upsidedown\rotation\
        MainActivity.kt
        SettingsActivity.kt
        permission\PermissionGate.kt
        rotation\RotationMode.kt
        rotation\RotationSnapshot.kt
        rotation\RotationSettings.kt
        rotation\SystemRotationSettings.kt
        rotation\ActiveRotationSession.kt
        rotation\RotationSessionStore.kt
        rotation\SharedPreferencesRotationSessionStore.kt
        rotation\RotationSessionCoordinator.kt
        service\RotationForegroundService.kt
        service\RotationNotification.kt
        service\RotationCommand.kt
        service\BootReceiver.kt
        service\BootRestorePolicy.kt
      res\
        layout\activity_main.xml
        layout\activity_settings.xml
        values\strings.xml
        values\colors.xml
        values\styles.xml
        drawable\
    src\test\java\app\upsidedown\rotation\
      permission\PermissionGateTest.kt
      rotation\RotationModeTest.kt
      rotation\RotationSessionCoordinatorTest.kt
      service\RotationCommandTest.kt
      service\BootRestorePolicyTest.kt
```

Keep the Settings screen limited to permission status, permission recovery links, and app version. Use the supplied mockup and design tokens, with native system typography and no downloaded assets.

## Task 1: Bootstrap a command-line Android project

**Files:**
- Create: `.gitignore`, `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`
- Create: `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`
- Create: `app/src/main/java/app/upsidedown/rotation/MainActivity.kt`
- Create: `app/src/main/res/layout/activity_main.xml`, `app/src/main/res/values/strings.xml`, `app/src/main/res/values/colors.xml`, `app/src/main/res/values/styles.xml`
- Create: Gradle Wrapper files under `gradle/wrapper/`, `gradlew`, and `gradlew.bat`

**Interfaces:**
- Produces: an installable empty application with namespace/application ID `app.upsidedown.rotation`; AGP 9.5.3, Gradle 9.6.0, JDK 17, `minSdk = 26`, `compileSdk = 36`, and `targetSdk = 36`.
- Produces: a platform-only Kotlin/XML app module and JUnit 4 test support. Do not add Compose, AndroidX, ads, or network permissions.

- [x] **Step 1: Set up command-line prerequisites**

Install/use JDK 17 and Android SDK Command-Line Tools under `%LOCALAPPDATA%\Android\Sdk`. Set `ANDROID_HOME` and `ANDROID_SDK_ROOT`, accept SDK licenses, and install `platform-tools`, `platforms;android-36`, and `build-tools;36.0.0` with `sdkmanager.bat`. Do not install Android Studio.

- [x] **Step 2: Create the Gradle project and wrapper**

Use the official Gradle 9.6.0 distribution once to generate the wrapper. Pin AGP 9.5.3 and Gradle 9.6.0; use AGP's built-in Kotlin support. Set the SDK values and provisional application ID above. Create `.gitignore` entries for `local.properties`, `.gradle/`, build output, and signing files.

- [x] **Step 3: Add a minimal launchable Activity and layout**

Create a platform `Activity` that inflates `activity_main.xml` and displays the UpsideDown app name. Keep the starter screen intentionally small; the product UI is added in Task 3.

- [x] **Step 4: Build the starter APK**

Run: `.\gradlew.bat :app:assembleDebug`  
Expected: `BUILD SUCCESSFUL` and `app\build\outputs\apk\debug\app-debug.apk` exists.

- [x] **Step 5: Commit the buildable baseline**

```powershell
git add .gitignore settings.gradle.kts build.gradle.kts gradle.properties app gradle gradlew gradlew.bat docs design
git commit -m "build: bootstrap UpsideDown Android app" -m "Co-authored-by: Copilot <223556219+Copilot@users.noreply.github.com>"
```

## Task 2: Implement rotation modes, snapshot persistence, and coordinator

**Files:**
- Create: `app/src/main/java/app/upsidedown/rotation/rotation/RotationMode.kt`
- Create: `app/src/main/java/app/upsidedown/rotation/rotation/RotationSnapshot.kt`
- Create: `app/src/main/java/app/upsidedown/rotation/rotation/RotationSettings.kt`
- Create: `app/src/main/java/app/upsidedown/rotation/rotation/SystemRotationSettings.kt`
- Create: `app/src/main/java/app/upsidedown/rotation/rotation/ActiveRotationSession.kt`
- Create: `app/src/main/java/app/upsidedown/rotation/rotation/RotationSessionStore.kt`
- Create: `app/src/main/java/app/upsidedown/rotation/rotation/SharedPreferencesRotationSessionStore.kt`
- Create: `app/src/main/java/app/upsidedown/rotation/rotation/RotationSessionCoordinator.kt`
- Test: `app/src/test/java/app/upsidedown/rotation/rotation/RotationModeTest.kt`
- Test: `app/src/test/java/app/upsidedown/rotation/rotation/RotationSessionCoordinatorTest.kt`

**Interfaces:**
- Produces: `enum class RotationMode { AUTO, PORTRAIT, LANDSCAPE, REVERSE_PORTRAIT, REVERSE_LANDSCAPE }` and `RotationMode.fromDisplayRotation(rotation: Int): RotationMode`.
- Produces: `data class RotationSnapshot(val autoRotateEnabled: Boolean, val userRotation: Int)` and `data class ActiveRotationSession(val original: RotationSnapshot, val mode: RotationMode)`.
- Produces: `RotationSettings.canWrite(): Boolean`, `readSnapshot(): RotationSnapshot`, `applyMode(mode: RotationMode)`, and `restore(snapshot: RotationSnapshot)`.
- Produces: `RotationSessionStore.load(): ActiveRotationSession?`, `save(session: ActiveRotationSession)`, and `clear()`.
- Produces: `RotationSessionCoordinator.start(): RotationOperationResult`, `setMode(mode: RotationMode): RotationOperationResult`, `lockCurrent(displayRotation: Int): RotationOperationResult`, and `stop(): RotationOperationResult`.
- Produces: `RotationSessionCoordinator(settings: RotationSettings, store: RotationSessionStore)`.
- Produces: `sealed interface RotationOperationResult` with `Success`, `PermissionRequired`, and `Failure(cause: Exception)` cases.

- [x] **Step 1: Write mode and coordinator tests**

Add `RotationModeTest.mapsEveryDisplayRotation`:

```kotlin
@Test fun mapsEveryDisplayRotation() {
    assertEquals(RotationMode.PORTRAIT, RotationMode.fromDisplayRotation(0))
    assertEquals(RotationMode.LANDSCAPE, RotationMode.fromDisplayRotation(1))
    assertEquals(RotationMode.REVERSE_PORTRAIT, RotationMode.fromDisplayRotation(2))
    assertEquals(RotationMode.REVERSE_LANDSCAPE, RotationMode.fromDisplayRotation(3))
}
```

Add `RotationSessionCoordinatorTest.stopRestoresBothSavedValues`, `startDoesNotReplaceExistingSnapshot`, `startAfterStopBeginsInAuto`, and `failedRestoreRetainsSnapshot`. The first test asserts `stop()` returns `Success`, the fake settings equal the original `RotationSnapshot(autoRotateEnabled = false, userRotation = 2)`, and `store.load()` is null. The repeated-start test asserts the first snapshot is unchanged after selecting another mode and calling `start()` again. The restart test asserts the new session mode is `AUTO`. The failure test makes fake restoration fail and asserts the session remains persisted.

```kotlin
@Test fun stopRestoresBothSavedValues() {
    val original = RotationSnapshot(autoRotateEnabled = false, userRotation = 2)
    val settings = FakeRotationSettings(original)
    val store = FakeRotationSessionStore()
    val coordinator = RotationSessionCoordinator(settings, store)
    assertEquals(RotationOperationResult.Success, coordinator.start())
    coordinator.setMode(RotationMode.LANDSCAPE)
    assertEquals(RotationOperationResult.Success, coordinator.stop())
    assertEquals(original, settings.snapshot)
    assertNull(store.load())
}
```

- [x] **Step 2: Run the targeted tests and confirm they fail**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "app.upsidedown.rotation.rotation.RotationModeTest" --tests "app.upsidedown.rotation.rotation.RotationSessionCoordinatorTest"`  
Expected: FAIL because the rotation domain and coordinator are not implemented.

- [x] **Step 3: Implement the mode, settings, and persistence interfaces**

Map `AUTO` to system auto-rotate enabled. Map each fixed mode to auto-rotate disabled plus its corresponding `USER_ROTATION`. Capture both `ACCELEROMETER_ROTATION` and `USER_ROTATION`. Persist the original snapshot with a synchronous SharedPreferences commit before changing settings; an already-active Start must not replace it. When restoring a previously locked state, disable auto-rotate before restoring `USER_ROTATION`; when restoring Auto, restore `USER_ROTATION` before enabling auto-rotate. Clear the session only after restoration succeeds. Return typed results for missing permission and operation failure; do not report a successful change if a system write fails.

- [x] **Step 4: Run rotation unit tests**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "app.upsidedown.rotation.rotation.RotationModeTest" --tests "app.upsidedown.rotation.rotation.RotationSessionCoordinatorTest"`  
Expected: PASS for all mode mappings, first-start capture, repeated Start, mode changes, complete Stop restoration, and restoration failure retention.

- [x] **Step 5: Commit the rotation domain**

```powershell
git add app/src/main/java/app/upsidedown/rotation/rotation app/src/test/java/app/upsidedown/rotation/rotation
git commit -m "feat: add rotation state coordinator" -m "Co-authored-by: Copilot <223556219+Copilot@users.noreply.github.com>"
```

## Task 3: Add permission gates and the native UI

**Files:**
- Create: `app/src/main/java/app/upsidedown/rotation/permission/PermissionGate.kt`
- Modify: `app/src/main/java/app/upsidedown/rotation/MainActivity.kt`
- Modify: `app/src/main/AndroidManifest.xml`
- Create: `app/src/main/java/app/upsidedown/rotation/SettingsActivity.kt`
- Modify: `app/src/main/res/layout/activity_main.xml`
- Create: `app/src/main/res/layout/activity_settings.xml`
- Modify: `app/src/main/res/values/strings.xml`, `colors.xml`, and `styles.xml`
- Create: `app/src/test/java/app/upsidedown/rotation/permission/PermissionGateTest.kt`

**Interfaces:**
- Consumes: `RotationMode`, `RotationSessionCoordinator`, and the session store from Task 2.
- Produces: `data class PermissionReadiness(val canWriteSettings: Boolean, val canPostNotifications: Boolean) { val canStart: Boolean }` and `PermissionGate.readiness(apiLevel: Int, canWriteSettings: Boolean, canPostNotifications: Boolean): PermissionReadiness`.
- Produces: a dashboard with Stopped/Active status, explicit Start/Stop, five mode choices, permission explanation/recovery, and a Settings screen containing permission state and app version.

- [x] **Step 1: Test readiness rules**

Add `PermissionGateTest.missingSystemWritePermissionBlocksStart`, `notificationPermissionBlocksStartOnApi33Plus`, and `notificationPermissionIsNotRequiredBeforeApi33`. Assert `canStart` is false when system-write access is missing; false when API 33+ notifications are denied; and true when write access is granted below API 33 even though no runtime notification grant exists.

```kotlin
@Test fun notificationPermissionBlocksStartOnApi33Plus() {
    val readiness = PermissionGate.readiness(
        apiLevel = 33,
        canWriteSettings = true,
        canPostNotifications = false
    )
    assertFalse(readiness.canStart)
}
```

- [x] **Step 2: Run permission-gate tests and confirm they fail**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "app.upsidedown.rotation.permission.PermissionGateTest"`  
Expected: FAIL because `PermissionGate` is not implemented.

- [x] **Step 3: Implement the permission gate and screens**

Declare `WRITE_SETTINGS` and `POST_NOTIFICATIONS` in the manifest. Explain Modify system settings before opening `Settings.ACTION_MANAGE_WRITE_SETTINGS`. Request `POST_NOTIFICATIONS` on API 33+ and re-check grants when the Activity resumes. Do not start the controller automatically after granting permissions; Start remains an explicit user action. Keep mode controls disabled while stopped. Use the mockup's neutral surfaces, slate text, mineral-teal active state, sentence-case copy, 48 dp minimum touch targets, and platform typography.

- [x] **Step 4: Verify permission logic and build**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "app.upsidedown.rotation.permission.PermissionGateTest" :app:assembleDebug`  
Expected: permission tests pass and the debug APK builds.

- [x] **Step 5: Commit the permission flow and UI**

```powershell
git add app/src/main/java/app/upsidedown/rotation app/src/main/res app/src/test/java/app/upsidedown/rotation/permission
git commit -m "feat: add permission flow and rotation dashboard" -m "Co-authored-by: Copilot <223556219+Copilot@users.noreply.github.com>"
```

## Task 4: Add the foreground controller and notification actions

**Files:**
- Create: `app/src/main/java/app/upsidedown/rotation/service/RotationForegroundService.kt`
- Create: `app/src/main/java/app/upsidedown/rotation/service/RotationNotification.kt`
- Create: `app/src/main/java/app/upsidedown/rotation/service/RotationCommand.kt`
- Create: `app/src/test/java/app/upsidedown/rotation/service/RotationCommandTest.kt`
- Modify: `app/src/main/AndroidManifest.xml`
- Modify: `app/src/main/java/app/upsidedown/rotation/MainActivity.kt`

**Interfaces:**
- Consumes: `RotationSessionCoordinator` and `PermissionGate`.
- Produces: `RotationCommand.fromAction(action: String?): RotationCommand?` for `ACTION_START`, `ACTION_SET_MODE`, `ACTION_LOCK_CURRENT`, and `ACTION_STOP`; notification content opens the mode picker and its actions send the matching commands.

- [x] **Step 1: Test command parsing**

Add `RotationCommandTest.mapsEveryAction` and `unknownActionIsRejected`. Assert each of the four action strings maps to its matching command and an unknown or null string returns null.

```kotlin
@Test fun unknownActionIsRejected() {
    assertNull(RotationCommand.fromAction("unrecognized"))
    assertNull(RotationCommand.fromAction(null))
}
```

- [x] **Step 2: Run command tests and confirm they fail**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "app.upsidedown.rotation.service.RotationCommandTest"`  
Expected: FAIL because command parsing is not implemented.

- [x] **Step 3: Implement the foreground service and notification**

Start the service only from an explicit user action after both permissions are ready. Create a notification channel, show an ongoing notification with the current mode, and provide Auto, Lock current, and Stop actions. Route all changes through the Task 2 coordinator. Stop must restore the full snapshot before clearing it or removing the notification; on failure, keep the error visible and do not claim Stopped successfully.

For Android 14+, declare `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, and `android:foregroundServiceType="specialUse"` with the subtype `User-started global screen-rotation control with a persistent notification.` Verify that this remains the correct type for the current target SDK and device behavior. Return `START_STICKY`; on a null restart intent, restore the existing session without recapturing the original settings. The foreground service must be entered promptly when started. Do not request overlay or unrelated permissions.

If write access is revoked mid-session, do not report a mode change or Stop as successful; preserve the saved snapshot, keep an actionable error state, and re-check permissions when the Activity resumes. Never clear the recovery snapshot after a failed restore.

- [x] **Step 4: Run command tests and build**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "app.upsidedown.rotation.service.RotationCommandTest" :app:assembleDebug`  
Expected: tests pass and the foreground-service manifest/package builds.

- [x] **Step 5: Commit the service and notification**

```powershell
git add app/src/main/AndroidManifest.xml app/src/main/java/app/upsidedown/rotation
git add app/src/test/java/app/upsidedown/rotation/service
git commit -m "feat: add rotation foreground service and notification" -m "Co-authored-by: Copilot <223556219+Copilot@users.noreply.github.com>"
```

## Task 5: Restore active sessions after process death or reboot

**Files:**
- Create: `app/src/main/java/app/upsidedown/rotation/service/BootReceiver.kt`
- Create: `app/src/main/java/app/upsidedown/rotation/service/BootRestorePolicy.kt`
- Create: `app/src/test/java/app/upsidedown/rotation/service/BootRestorePolicyTest.kt`
- Modify: `app/src/main/AndroidManifest.xml`
- Modify: `app/src/main/java/app/upsidedown/rotation/service/RotationForegroundService.kt`
- Modify: `app/src/main/java/app/upsidedown/rotation/MainActivity.kt`

**Interfaces:**
- Consumes: the persisted `ActiveRotationSession`, permission gate, and foreground service from earlier tasks.
- Produces: `BootRestorePolicy.shouldRestore(session: ActiveRotationSession?, permissionsReady: Boolean): Boolean`; receiver starts restoration only for a previously active session and never captures a new pre-control snapshot.

- [x] **Step 1: Test boot restore policy**

Add `BootRestorePolicyTest.requiresSavedSessionAndPermissions`. Assert the policy is false for a null session or missing permissions, and true for an active session with permissions. Verify saved-mode and original-snapshot preservation in the on-device reboot check in Step 4.

```kotlin
@Test fun requiresSavedSessionAndPermissions() {
    val activeSession = ActiveRotationSession(
        original = RotationSnapshot(autoRotateEnabled = false, userRotation = 2),
        mode = RotationMode.LANDSCAPE
    )
    assertFalse(BootRestorePolicy.shouldRestore(session = null, permissionsReady = true))
    assertFalse(BootRestorePolicy.shouldRestore(session = activeSession, permissionsReady = false))
    assertTrue(BootRestorePolicy.shouldRestore(session = activeSession, permissionsReady = true))
}
```

- [x] **Step 2: Run policy tests and confirm they fail**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "app.upsidedown.rotation.service.BootRestorePolicyTest"`  
Expected: FAIL because boot restoration policy is not implemented.

- [x] **Step 3: Implement process and boot restoration**

Register for `BOOT_COMPLETED`. If a persisted session exists and permissions remain available, restore its saved active mode and notification. On a service restart with a null intent, load the existing session rather than capturing the current system settings as a new baseline. If Android refuses a background service start, preserve the session and show a clear inactive/recovery state when the app next opens.

- [ ] **Step 4: Run unit tests and perform the reboot device check**

Run: `.\gradlew.bat :app:testDebugUnitTest --tests "app.upsidedown.rotation.service.BootRestorePolicyTest" :app:assembleDebug`  
Expected: tests pass and APK builds. Install on the user's phone, start control in a non-Auto mode, reboot, and verify either that the selected mode and notification return or that the app clearly explains why Android/OEM policy blocked restoration. Then tap Stop and verify the original full rotation state is restored. The device portion remains blocked until a phone is connected.

- [x] **Step 5: Commit session restoration**

```powershell
git add app/src/main/AndroidManifest.xml app/src/main/java/app/upsidedown/rotation
git add app/src/test/java/app/upsidedown/rotation/service/BootRestorePolicyTest.kt
git commit -m "feat: restore active rotation after reboot" -m "Co-authored-by: Copilot <223556219+Copilot@users.noreply.github.com>"
```

## Task 6: Complete device verification and command-line handoff

**Files:**
- Create/update: `README.md`
- Modify: `.gitignore` only if build or signing outputs are not already excluded

**Interfaces:**
- Consumes: the completed app and Gradle Wrapper from Tasks 1–5.
- Produces: command-line build/install instructions and a verified debug APK at `app\build\outputs\apk\debug\app-debug.apk`.

- [x] **Step 1: Run the complete automated checks**

Run: `.\gradlew.bat :app:testDebugUnitTest :app:lint :app:assembleDebug`  
Expected: all unit tests and lint pass; the debug APK exists.

- [x] **Step 2: Document setup, build, and install**

In `README.md`, document the JDK 17 and command-line SDK setup, `sdkmanager.bat` packages and license acceptance, `.\gradlew.bat` build/test commands, APK output path, USB debugging, and `adb install -r`. State that Android Studio is not required. Do not include an SDK absolute path or signing secret.

- [ ] **Step 3: Verify the user-facing scenarios on the connected phone**

Install with: `adb install -r .\app\build\outputs\apk\debug\app-debug.apk`

Manually verify: permission denial/recovery; explicit Start in Auto; all five modes; notification Auto/Lock current/Stop; notification body opens the picker; Stop restores both saved rotation values; next Start begins in Auto; app remains active when backgrounded; reboot restoration or clear limitation; and no ads, account, or network permission.

- [x] **Step 4: Commit the command-line handoff (device verification pending)**

```powershell
git add README.md .gitignore
git commit -m "docs: add command-line build and install guide" -m "Co-authored-by: Copilot <223556219+Copilot@users.noreply.github.com>"
```

Do not configure a GitHub remote or push until the user selects the repository and supplies its URL.

## Official Android References

- [Settings.System](https://developer.android.com/reference/android/provider/Settings.System) — `ACCELEROMETER_ROTATION`, `USER_ROTATION`, and user-granted system-setting writes.
- [Android SDK Command-Line Tools / sdkmanager](https://developer.android.com/tools/sdkmanager) — install SDK packages without Android Studio.
- [Android Gradle Plugin 9.5 release notes](https://developer.android.com/build/releases/agp-9-5-0-release-notes) — AGP, Gradle, JDK, and maximum SDK compatibility.
- [Foreground service types](https://developer.android.com/develop/background-work/services/fgs/service-types) and [background-start restrictions](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start) — service declarations, special-use constraints, and boot behavior.
- [Notification runtime permission](https://developer.android.com/develop/ui/views/notifications/notification-permission) — Android 13+ notification permission and foreground-service notification visibility.
- [Android 16 SDK setup](https://developer.android.com/about/versions/16/setup-sdk) — compile and target SDK 36.
