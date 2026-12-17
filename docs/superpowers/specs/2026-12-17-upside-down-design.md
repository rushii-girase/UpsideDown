# UpsideDown Android Rotation Utility — Design

**Status:** Draft for user approval  
**Date:** 2026-12-17  
**Project root:** `D:\UpsideDown`

## Intent

Create a small, fast Android utility that lets a user control the device's global screen-rotation behavior. It is a clean-room app with original UpsideDown branding and UI informed by the user's supplied minimalist rotation-utility references. It must not reuse the original APK's code, artwork, name, or visual design.

Success means a user can grant the required permissions, explicitly start rotation control in Auto, change or lock the orientation from either the app or notification shade, leave the app running, and stop it later with the complete pre-control rotation behavior restored.

## Goals

- Provide global rotation control for portrait-first Android phones.
- Offer Auto, Portrait, Landscape, Reverse portrait, and Reverse landscape modes.
- Start in Auto every time the user starts control, including after a prior Stop.
- Keep the selected mode active while the user leaves the app; restore it after reboot when Android and the device allow it.
- Keep a persistent notification with Auto, Lock current, and Stop actions. Tapping the notification body opens the app's mode picker.
- On Stop, end the controller, remove its notification, and restore the complete rotation state captured before control began.
- Explain permission requests in plain language and require the user to start control explicitly after setup.
- Build and install from the command line; Android Studio is not available to the user.
- Keep the app lightweight, ad-free, account-free, and offline.

## Non-goals

- Per-app rotation rules.
- Ads, analytics, accounts, or network access.
- A Pause state or Pause action. Stop is the single inactive action.
- A Quick Settings tile in V1.
- Reproducing the original APK's interface or assets.
- Publishing to the Play Store as part of the initial implementation.

## User flow and behavior

1. **First launch:** Explain why rotation control needs Android's Modify system settings access and, where required, notification permission. Show whether each permission is granted and link to the relevant system settings.
2. **Ready to start:** Once required permissions are granted, show the dashboard in the stopped state with Auto as the default. The user must tap Start; permission completion alone does not activate control.
3. **Start:** Capture the complete rotation state that existed before control began: Auto-rotate on/off and, when it was off, the fixed orientation. Start the controller in Auto and show the ongoing notification. Mode controls are available while active.
4. **Change mode:** Selecting a mode from the dashboard or full picker applies it immediately. Auto follows the orientation sensor; the four fixed modes lock the display to the named orientation.
5. **Notification actions:** Auto switches to sensor-following rotation. Lock current fixes the display to its orientation at the time of the action, mapped to one of the four supported fixed modes. Stop ends control, removes the notification, restores the captured pre-control rotation state, and returns the app to its stopped state.
6. **Notification body:** Opens the app's full mode picker.
7. **Restart after Stop:** A later Start always begins in Auto, not the last manually selected mode.
8. **Leave and reboot:** While active, control remains enabled when the user leaves the app. If the device reboots while control is active, restore the active mode and notification where Android permits. If required system behavior is blocked, report the limitation clearly rather than presenting a false Active state.

The app must not silently start control during permission setup. Denied or revoked permissions leave control stopped and show a clear explanation and recovery path.

## Visual direction

Use the supplied `stitch_minimalist_android_rotation_utility` references as a direction for a calm, minimal UI, not as a template to copy from the original APK:

- Off-white/light neutral surfaces, deep slate text, and mineral teal for active and selected states.
- Single-column phone layout, restrained tonal surfaces and hairline borders; no gradients, heavy shadows, or decorative motion.
- Clear sentence-case labels, short explanations, and touch targets at least 48 dp.
- Small, functional state transitions; honor Android reduced-motion preferences.
- Use original UpsideDown branding and artwork. Avoid runtime font or asset downloads; use native/system typography unless locally bundled fonts are justified during implementation.
- Keep stopped and active states visibly distinct. While stopped, mode controls are inactive; after Start they apply modes immediately.

The updated browser concept is `design\upside-down-mockup-v5.html`. It is a visual prototype only, not an Android implementation.

## Approaches considered

1. **Native Kotlin with Android Views/XML — selected by the assistant.** Fits an Android-only utility, uses platform services directly, and keeps dependencies and runtime overhead low. It also works with a command-line Gradle build.
2. **Kotlin with Jetpack Compose.** Modern UI authoring and state handling, but adds framework surface that is not needed for this small set of screens.
3. **Flutter or React Native.** Could support other platforms later, but adds runtime and build complexity without a cross-platform requirement.

The native Kotlin/Views approach is the smallest fit for the stated Android-only, lightweight goal. Keep implementation boundaries simple; the builder may choose the smallest maintainable split between UI, persisted state, and the foreground controller.

## Constraints and privacy

- The user has no Android Studio. Provide a reproducible Gradle Wrapper workflow and document any required JDK/Android SDK command-line setup. Do not require Android Studio for building or installing.
- Keep dependencies minimal and avoid runtime network requests. Do not request network access unless a later approved feature needs it.
- Persist only the active mode and the pre-control rotation settings needed to restore behavior. Restore both the prior Auto-rotate on/off state and, when it was off, the prior fixed orientation. Do not collect screen content, notification content, or app-usage data.
- Keep signing keys and other secrets outside the repository. Development and release APKs must be distinguishable; release signing instructions must not put a keystore or passwords in GitHub.
- The planned source project is `D:\UpsideDown`. Git initialization and a GitHub remote are separate delivery steps; neither is configured yet.

## Acceptance criteria

- A fresh install opens in the stopped state and does not change rotation before the user taps Start.
- Start activates Auto and shows an ongoing notification.
- Each of the five modes can be selected while active from the app; notification actions perform Auto, Lock current, and Stop as described.
- Tapping the notification body opens the mode picker.
- Stop removes the notification, ends control, restores the Auto-rotate on/off state captured before Start, and restores the prior fixed orientation if Auto-rotate had been off.
- A subsequent Start begins in Auto.
- Leaving the app does not stop active rotation control. Reboot restoration works on supported devices or presents an explicit limitation.
- Missing or revoked permissions cannot be mistaken for successful active control.
- The app can be built with the Gradle Wrapper and installed without Android Studio.
- The UI uses original UpsideDown branding and the approved minimalist direction, with no copied original-APK assets or runtime network dependency.

## Risks and implementation checks

The exact Android API levels, foreground-service requirements, notification permission behavior, system-setting write behavior, and boot restoration limits vary by Android release and OEM. Before implementation, the builder must verify current Android requirements and choose a support baseline, then document any device-specific constraints. In particular, verify that the chosen public Android APIs can implement the required global mode changes and restore both saved rotation settings without overstating guarantees.

No Android version or device/OEM was supplied. The builder should propose a practical minimum Android version and identify any user-device detail needed to validate support before committing to the implementation plan.
