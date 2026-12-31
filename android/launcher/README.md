# Vehicortex Launcher

Independent Android APK, package `com.vehicortex.launcher`, version 0.1.0-dev. The Inspector remains a separate app.

## Initial features
- Speed and engine RPM placeholders explicitly marked unavailable until verified telemetry is connected.
- Responsive clock/date and four locally configurable favorite shortcuts (Navigation, Music, Phone, Favorite).
- Tap an empty favorite to choose an installed launchable app; long-press an assigned favorite to change or clear it. Customize also exposes all four slots.
- Apps opens the searchable launchable-app grid. Inspector opens the installed Vehicortex Inspector if available. Settings opens Android settings.
- Customize → Default home app opens the system's home picker. Choosing a default is a user decision; the APK does not set the default automatically or remove the OEM launcher. When testing, first launch it as an ordinary app. Restore the original Home app before removing this APK.

The launcher does not request camera, location, microphone, CAN, BLE or internet permissions. No fabricated vehicle values, background service, OEM reverse interception or IPC. App visibility depends on Android and vendor policy. This is an initial parked-test build.

## Build
From `android/`, JDK 17, Gradle 8.9, Android SDK 35:
```sh
gradle :launcher:assembleDebug :launcher:lintDebug
```
Independent Actions workflow `android-launcher.yml` publishes Launcher prereleases and SHA-256. Inspector is verified independently and is not republished for launcher-only changes. See [architecture](../../docs/architecture.md) and [validation](../../docs/validation.md).
