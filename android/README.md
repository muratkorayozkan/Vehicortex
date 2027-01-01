# Vehicortex development laboratory

**0.9.0-dev** adds independent measured ground-reference checks, a privacy-reduced technical hardware summary, and shared demo-state readouts. **0.8.0-dev** reorganizes Inspector into a four-entry home menu, adds a foreground-only experimental camera viewer and separates pure Java core and vision libraries. The preceding offline vision features are retained. These prototype screens are not a production launcher, a verified vehicle camera or a driving aid.

The launcher icon uses the top-down vehicle/sensor motif from the project cover ([source SVG](../assets/brand/vehicortex-icon.svg)). Android 8+ uses native adaptive foreground/background layers; older and OEM launchers have density-specific square/round PNG resources. The app label and package ID remain unchanged.

## Build and distribution

JDK 17, Android SDK 35, Gradle 8.9:

```sh
gradle :app:assembleDebug :app:lintDebug
```

From the `android/` directory, the Android Inspector workflow verifies Android source or workflow changes pushed to main, or runs on manual request. It executes JVM regression tests, builds and lints the debug APK, and publishes a development prerelease plus SHA-256 for Android source changes or manual builds. Workflow-only and Android README changes verify without publishing another APK. Each version requires its own [release notes](../docs/releases/README.md) file; the APK name, tag and description follow the Gradle versionName, and actual automated validation results are appended. If tests or lint fail, no APK is published; the full lint report is printed if available. There is no Actions artifact upload.

The package ID remains unchanged. The separate [Launcher](launcher/README.md) has its own workflow and APK; launcher-only changes do not trigger Inspector publication. GitHub's ephemeral debug signing key may differ between workflow runs; back up existing reports and any locally saved calibration profile settings before deleting an old installation if Android rejects an update due to signature mismatch.

## Modules

| Screen | Functionality |
| --- | --- |
| Hardware report | Separate report page, loaded on demand; background enumeration of Android hardware, camera metadata and visible packages; full JSON save |
| Local Assistant | Empty placeholder; no model, network or assistant functions |
| Camera | Experimental direct view using Camera1 ID 0; no recording or diagnostic controls; closes on focus loss and extended unverified signal |
| Vehicle explorer | Background vendor inventory, structured JSON service/receiver/activity metadata, foreground key/system events, TXT/JSON/vendor APK ZIP export |
| Camera probe | Manually start Camera1 ID 0; aspect-fitted preview, shared status/export data, release on focus loss/pause or after 20 seconds; no background reopen |
| CAN log | Offline classic CAN candump import, ID/bus filter, byte/DLC change counts, timestamp interval statistics, TXT/CSV export, standard OBD-II response candidates |
| Offline vision | Four-corner projective warp, optional user-measured ground rectangle at nominal 80 px/m, local normalized calibration profile |
| Historical tiles | Manually enter pixel X/Y/yaw or estimate a small rigid translation and yaw with two-scale spatial and reverse consistency checks; accumulate only accepted matches; optional ordered sequence stitching; order-dimmed history/unknown regions; PNG export |
| Dashboard simulation | Manual/synthetic speed, RPM, front-wheel angle and gear, timestamped CSV recording and replay, local geometry profiles, illustrative guidance gated by speed and data freshness |
| BLE discovery | Existing user-initiated short scan only. ESP32 integration is deferred |

### Compact landscape layout

The observed K2401 head unit reports 1024×600 physical pixels (SDK API 29). The home page shows Hardware Report, Modules, Local Assistant and Camera in a 2×2 landscape grid (stacked in portrait). Modules opens the original adaptive six-module grid; Home or Back returns from top-level sections. Vision Lab uses a scrollable independent control column in landscape so the two images retain vertical space; button rows wrap into accessible groups. Camera diagnostics use two rows of controls and aspect-fit preview inside the available space. The closed status and TXT export both report 0.0 FPS, while preserving the last session's frame counts and parameters.

### Experimental lens correction (offline)

Open **Offline vision → Lens calibration**. Use **Demo grid** to load a generated checkerboard with known radial coefficient −0.22, or open an upright flat checkerboard photo. Mark long straight lines across the image: endpoint, middle point, endpoint for each of four fit lines, then two separate holdout lines. Include rows and columns away from the optical center in both groups. Fit & correct estimates a single centered division-model coefficient using only the first four lines; it rejects poor geometry, bound hits and unacceptable held-out line residuals. Compare the original/corrected image and report line RMS in input-pixel units. A conservative same-aspect crop avoids invented border pixels.

Save a corrected PNG and open it as an offline source in Vision Lab; reselect all ground-plane corners on the corrected image. Save/load one local lens profile for identical camera, crop and orientation; generated demo profiles cannot be saved. No automatic camera access, EXIF rotation, full intrinsic calibration, tangential distortion estimate, independent real-camera reprojection or verified ground-distance error is claimed. This is not a calibrated parking aid. The current portable Java implementation avoids adding native OpenCV or ABI dependencies until real camera datasets and measured Android 12 and K2401 benchmarks justify them.

Pose matching uses the low-resolution bounded rigid seed, reverse-match consistency, a second resolution for local refinement and a half-fine-pixel/half-degree final search, with disjoint spatial verification samples across nine regions. At full warp scale the final search spacing is 1 px / 0.5°; this is not an accuracy specification. The displayed agreement is the fraction of verification luma residuals within 24 gray levels, not a confidence probability. Historical pixels are opaque and dimmed by relative frame order, not elapsed time. The newest footprint covers overlap; the mask distinguishes latest (teal), older (amber) and unknown (grid). The reported fraction samples a fitted padded square and is not physical area, visibility or obstacle detection.

**Demo sequence** runs a five-view generated textured plane with known poses and reports cumulative error and measured processing time. **Vision report** saves per-pair or sequence pose, quality and stage timings; it does not infer real-world error without independent reference measurements. See the [phone-camera validation plan](../docs/phone-vision-test.md).

**Feature recovery: On** (default) checks direct pose candidates over wider overlap and uses bounded feature matching with RANSAC. Disable it only for baseline comparison. **Feature test** runs five valid and seven adversarial synthetic cases including minor viewpoint perturbation; results are approximate rigid placements, not metric or terrain-aware corrections. Vision report provides the selected path, feature counts, consensus/overlap evidence or rejection stage.


**Ground profile files** and **Lens profile files** import/export versioned, typed text backups of the locally saved profile. Import validates size, type, geometry and numerical ranges; confirmation is required before replacing a saved profile, and separate confirmation before applying to a matching image. Legacy local JSON profiles remain readable. Backups contain no photos or device identifiers. On Android 10+, use **Save to Downloads** for profile/report and PNG exports; the file picker remains available. Synthetic profile saving is disabled. A structurally valid imported file does not establish physical calibration or identical camera mounting.

### Try it without a vehicle

1. Open **Offline vision → Demo pair**. This generated synthetic pair has expected offset +24 px, −16 px, +6°. Press **Match pose**, review the candidate, and **Add tile**. Toggle current/history and save the marked composite if desired.
2. For real offline photographs, use upright images from an identical fixed camera/crop. Tap the four corners of a measured, flat rectangular ground target in TL → TR → BR → BL order. Set both dimensions to 0 for a relative warp, or enter width/depth between 1 and 6 metres. Press **Warp**. Save/load the normalized profile locally; this is not lens calibration and does not establish a verified physical scale.
3. To stitch a sequence, set the same four-corner profile on a representative real photo. Press **Stitch sequence**, choose 2–12 overlapping images named in chronological order (e.g. 001.jpg, 002.jpg). Files are sorted by visible filename; identical/missing names are rejected. The new mosaic stops at the first invalid/uncertain match and never fills unknown areas. The history is explicitly marked NOT LIVE; older tiles are dimmed. Use **Coverage mask** to inspect footprints, **Save history PNG** to export the selected view, and **Vision report** to export pose/timing results. Manual tile addition rejects a different normalized ground profile or mixing synthetic and real-photo history. The estimator is bounded to small motions, fixed scale and a planar texture. Moving objects, low texture, large motion/rotation, lens distortion and changing camera perspective can invalidate results. Do not use it for live maneuvering.
4. Open **Dashboard simulation**. Run the demo or select Manual and adjust signals; Record/Stop rec stores a bounded offline session. Replay or scrub the timeline, export CSV and reopen it. A sample older than 1 s within the replay timeline becomes unknown; guidance is hidden when required data is absent, stale, neutral or above 10 km/h. The sample clock is elapsed milliseconds, not wall-clock time. All values are simulated or imported offline, not from the Fiat Egea.
5. Save, load or delete up to 20 named geometry profiles. The active profile is stored locally, and each session includes a profile snapshot. The example geometry is not calibrated. The last session is retained locally (maximum 3600 samples / 12 minutes); a new recording or successful import replaces it after confirmation. Export other sessions as CSV; there is no multi-session browser yet. Recording and playback stop when the screen is paused.
6. Open **CAN log analyser → Sample**. This is generated data, not an Egea CAN ID map.

CAN log format examples:

```text
(0.000) can0 123#00010203
(0.100) can0 123 [4] 01 01 02 04
(0.200) can0 7E8#04410C0FA0000000
```

Only classic 11/29-bit data frames are supported. Invalid, remote, error and CAN FD frames are skipped. Import is bounded to 100,000 lines, 16 Mi characters, 2,048 IDs and a 200-frame recent window. No transmission or live CAN/OBD access occurs. Timing statistics depend on the log timestamps; non-monotonic timestamps are counted. OBD candidates are parsed only from standard 11-bit response IDs 7E8–7EF with valid single-frame positive response format. No unidentified signal is mapped to vehicle speed or steering.

### Exporting on a head unit

Camera diagnostics and hardware JSON now also have a **Downloads** button on Android 10+; it releases the camera before exporting. Dashboard sessions support the same location. The system picker remains available for Android 6–9.

Open **Vehicle explorer**, wait for scan completion, save JSON and export vendor APK ZIP through the Android document picker. If unavailable, try **JSON → Downloads** and **APK ZIP → Downloads** on API 29+. Files should appear in `Download/Vehicortex`; actual file manager visibility must be tested. The ZIP includes `discovery.txt`, `discovery.json` and `export-log.txt`. Unreadable APKs are skipped; write errors abort and may leave a partial file. Display text may be truncated, but file exports retain the complete report.

**The repository is public. Never commit raw vehicle captures, private exports, vendor APKs, configuration dumps, camera photos, credentials or signing keys.** Use a private channel to share a diagnostic export.

## Verification and limitations

The host regression suite uses only Java:

```sh
bash tests/run-offline-tests.sh
```

The app bounds source photo resolution to 1,600 px, output tiles to 480 px per side, history to 12 tiles, and live diagnostic report display size. Package/hardware enumeration, file IO and rigid matching run off the UI thread; historical PNG export is bounded to 960×960. Host timing is not representative of an Allwinner head unit. The Android 12 (API 31) test device was exercised with v0.6.0-dev at simulated 1024×600 for camera release, report exports, lens demo and dashboard. The v0.7.0-dev synthetic vision additions and session persistence fix passed targeted Android 12 (API 31) bench testing; v0.8.0-dev menu/camera lifecycle and module packaging require targeted tests; physical camera accuracy, OEM coexistence, real signal freshness and vehicle latency remain unverified. See [validation status](../docs/validation.md). For ground verification, open a real upright photo, set the measured rectangle and tap 3–12 independent interior points in Ground check, enter separately measured X/Y coordinates from the top-left, then Check result and export Vision report. Do not reuse fitted corners or infer measurement values from the photo.

Preserve the original reverse-camera interface. Both camera modes are experimental. Do not use during maneuvers or road driving until the OEM handoff and real signal have been separately validated while parked. The direct view is foreground-only, conceals stale/unchanged samples and releases on extended unverified signal; these checks cannot prove a live physical image. If the OEM reverse display response slows, stop the probe; simultaneous use remains unverified. See [vehicle validation](../docs/validation.md).
