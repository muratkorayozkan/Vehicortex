# Vehicortex development laboratory

**0.3.0-dev** extends the existing Android hardware inspector. All screens are development tools for stationary/bench testing, not a production launcher or driving aid.

## Build

Use JDK 17, Android SDK 35, and Gradle 8.9:

```sh
gradle :app:assembleDebug :app:lintDebug
```

The manual **Android Inspector** workflow runs offline core regression tests, compiles/lints the APK and publishes a debug prerelease with its SHA-256. No Actions artifact is uploaded. The package ID is unchanged. GitHub's ephemeral debug signing key may differ between workflow runs; back up existing reports before removing an older installation if Android rejects an update due to signature mismatch.

## Modules

| Screen | What works without the car |
| --- | --- |
| Hardware report | Enumerate Android hardware, camera metadata and visible system packages, save JSON |
| Vehicle explorer | Inspect visible vendor packages, log foreground key/system events; save TXT, JSON or accessible vendor APK ZIP |
| Camera probe | Manually start Camera1 ID 0; capture diagnostics, release on focus loss/pause or after a 20-second session. No background reopen |
| CAN log | Import classic CAN candump text, filter by ID/bus, count payload and byte changes, read standard OBD-II single-frame response candidates. No live CAN or diagnostic requests |
| Offline BEV | Import an upright photo, select four ground-plane points, create a perspective warp, save PNG. No metric/lens calibration |
| Historical tiles | Add warped images at manually entered pixel X/Y/yaw. Optional bounded translation-only estimation between similar warps; user must review and apply. Older tiles dimmed, unknown areas gridded. No live data or automatic vehicle tracking |
| Dashboard demo | Interactive simulated speed, engine RPM and front-wheel angle; illustrative steering path, not calibrated to a vehicle |
| BLE discovery | User-initiated 10-second foreground scan of BLE advertisements, no pairing, connections, data writes, or commands |

CAN log format examples (generated test data):

```text
(0.000) can0 123#00010203
(0.100) can0 123 [4] 01 01 02 04
(0.200) can0 7E8#04410C0FA0000000
```

Only classic 11/29-bit data frames are supported. Invalid, remote, error and CAN FD frames are skipped. Import is bounded to 100,000 lines, 16 Mi characters, 2,048 IDs and a 200-frame recent window. OBD candidates are parsed only from standard 11-bit response IDs 7E8–7EF with valid single-frame positive response format. These are recorded data, not real-time telemetry.

### Exporting on the head unit

1. Open **Vehicle explorer** and scan visible vendor packages.
2. Save JSON and export APK ZIP through the Android document picker.
3. If the firmware lacks a working document picker/share sheet, try **JSON → Downloads** and **APK ZIP → Downloads** (Android API 29+). Files should appear in `Download/Vehicortex`; actual vendor file manager visibility must be tested.
4. The ZIP includes `discovery.txt`, `discovery.json` and `export-log.txt`. Unreadable APKs are skipped; a write error aborts the export and reports a possible partial file. No root access is attempted.
5. Keep reports and proprietary vendor APKs private; do not commit them to GitHub.

## Verification and limitations

The desktop regression test uses only Java:

```sh
mkdir -p build/offline-tests
CORE=app/src/main/java/com/vehicortex/inspector
javac -d build/offline-tests "$CORE/CanLog.java" "$CORE/VisionMath.java" tests/OfflineCoreTest.java
java -cp build/offline-tests com.vehicortex.inspector.OfflineCoreTest
```

The native Android UI, lint, APK installation, vehicle compatibility and firmware-specific storage still require validation. BLE permissions on Android 6–11 require the legacy location permission for scanning; Vehicortex does not collect location. On newer Android versions the app requests Nearby Devices permission. No background BLE scan is performed.

Preserve the OEM reverse-camera interface. Do not open the diagnostic camera while maneuvering or rely on its timing. The vendor camera HAL can still contend for the camera even with foreground-only probes. If reverse display response slows, stop the probe and do not use it during reverse transitions.
