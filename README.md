# UpsideDown

UpsideDown is a small, offline Android utility for controlling screen rotation. It supports Auto, Portrait, Landscape, Reverse portrait, and Reverse landscape. While active, the notification offers Auto, Lock current, and Stop. Stop restores the rotation settings captured before control started.

The app has no ads, account, analytics, or network access. It requires Android 8.0 (API 26) or newer. Android Studio is not required.

## Build requirements

- JDK 17
- Android SDK Command-Line Tools
- Android SDK Platform 36
- Android SDK Build Tools 36.0.0
- Android Platform Tools (for `adb` install)

Install JDK 17 and the Android Command-Line Tools using their official distributions. Set `JAVA_HOME` to the JDK 17 installation and add its `bin` directory to `PATH`. Set the SDK environment variables in PowerShell:

```powershell
$env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME
$env:PATH = "$env:ANDROID_HOME\platform-tools;$env:PATH"
```

Accept the SDK licenses and install the required packages:

```powershell
$sdkmanager = Join-Path $env:ANDROID_HOME 'cmdline-tools\latest\bin\sdkmanager.bat'
& $sdkmanager "--sdk_root=$env:ANDROID_HOME" --licenses
& $sdkmanager "--sdk_root=$env:ANDROID_HOME" 'platform-tools' 'platforms;android-36' 'build-tools;36.0.0'
```

## Build and test

Run these commands from the project root:

```powershell
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:lint
.\gradlew.bat :app:assembleDebug
```

The installable debug APK is:

```text
app\build\outputs\apk\debug\app-debug.apk
```

## Install on a phone

On the Android phone, enable Developer options and USB debugging. Connect it over USB, approve the debugging prompt, then confirm that `adb devices -l` lists the device. Install or update the debug APK from the project root:

```powershell
adb install -r .\app\build\outputs\apk\debug\app-debug.apk
```

Open UpsideDown, grant Modify system settings access, and on Android 13 or newer allow notifications. Return to the app and tap **Start in Auto**; granting permissions does not start rotation control automatically. The notification stays available while control is active. Stop restores both the previous Auto-rotate setting and its saved fixed orientation.

## Device verification

The automated unit tests, Android lint, and debug build pass. The reboot flow, notification actions, physical rotation behavior, and full-state restoration still need to be verified on a connected Android phone. Background-start and reboot behavior can vary by Android version and device manufacturer; if boot restoration is blocked, reopen the app and use **Resume control** or Stop to restore the saved state.
