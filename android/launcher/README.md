# Vehicortex Launcher (planned)

Separate APK and future Gradle application module with application ID `com.vehicortex.launcher`. Not included in Gradle yet; no launcher APK or HOME intent is registered by Inspector.

First implement a lightweight original home UI, app shortcuts and an app list. Add verified read-only integration with the shared libraries through explicit APIs; consider authenticated IPC only where a separate process must own state. Test default-home selection and rollback on K2401 without removing OEM launcher, intercepting reverse view or modifying firmware.

Independent build and release workflow/versioning will be added when launcher implementation starts.
