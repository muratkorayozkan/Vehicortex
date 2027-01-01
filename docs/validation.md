# Vehicortex validation and open tasks

Bench test environment: Android 12 (API 31). Individual tests record the applicable native or simulated resolution and density.

## Target observations (reported / observed)

- Fiat Egea 2017, aftermarket K2401 NWD / Allwinner head unit; reported Android version differs from SDK API 29; hardware report screen_width=1024, screen_height=600 (physical pixels; head-unit density not recorded).
- Hiworld decoder, working existing steering-wheel button integration. Raw CAN input and steering angle are not yet established.
- Legacy Camera1 previously returned 1920×1080 NV21 preview buffers; changed buffers are not proof of a current physical frame.
- The rear camera is powered from the reverse lamp. No continuous image is expected outside reverse. A prior diagnostic preview was associated with delayed OEM reverse view opening.

## Offline implementation status — v0.6.0-dev

- [x] Address v0.3.0-dev Android Lint blockers (v0.3.1-dev build and prerelease succeeded).
- [x] Offline CAN/OBD recorded data analysis, timing, filtering and CSV/TXT reports.
- [x] Four-point ground-plane perspective transform, optional measured scale and reusable local profile.
- [x] Bounded offline rigid motion estimation (translation/yaw) and correct pose composition.
- [x] Historical image mosaic, optional ordered sequence stitching, explicit stale/unknown labeling, PNG export.
- [x] Simulated dashboard and adjustable illustrative parking path model.
- [x] Landscape-oriented development navigation and dark theme.
- [x] Bounded data sizes and off-main-thread inventory, image IO and matching.
- [x] Host regression suite including a large CAN-log import, projective geometry, synthetic motion and parking path checks.
- [x] v0.4.0-dev bench device smoke test: portrait and 2400×1080 landscape, dashboard simulation, CAN log sample/filter/CSV, synthetic vision match (+24 px, −16 px, +6°), history PNG, discovery JSON and Android share chooser, hardware report valid JSON.
- [x] v0.4.0-dev phone camera diagnostic: 1920×1080 NV21, approximately 29–30 FPS after stabilization; release button and exit released Vehicortex's camera client. TXT export verified, but CLOSED export could retain a previous FPS reading.
- [x] v0.4.1-dev source changes: adaptive module grid and separate hardware report; independent scrollable Vision Lab controls; compact discovery and camera controls; aspect-fit preview; centralized camera state summary and FPS regression cases.
- [x] v0.4.1-dev build 13: 54 offline core checks, Android assembleDebug and lintDebug passed; published development APK and SHA-256. On the bench device, verified APK hash; clean reinstall required because successive CI debug signatures differ.
- [x] Bench device 1024×600 virtual landscape at assumed 240 dpi (available width 682 dp, height 299 dp): v0.4.0-dev showed only two module cards and collapsed both Vision Lab image panels; v0.4.1-dev displayed all six cards and retained nonzero image panels while controls scrolled independently. Synthetic pose +24 px / −16 px / +6° was reproduced.
- [x] v0.4.1-dev phone camera at 1024×600 simulated display: 1920×1080 NV21, 29.6 FPS observed, 198 frames retained on release, CLOSED FPS 0.0, no active camera clients after release. Native landscape retest confirmed TXT export with CLOSED FPS 0.0 and 171 frames; no Vehicortex crash observed. Display size, density and rotation restored, camera closed.
- [ ] At the 1024×600/240 dpi virtual profile, the test device's document picker Save button was outside the visible area; native landscape picker worked. Direct Downloads fallback for camera/hardware reports was verified on the bench device with v0.6.0-dev; actual head-unit behavior remains open.
- [x] v0.4.2-dev source: banner-derived adaptive launcher icon and round/density-specific legacy PNG resources; application manifest references both icon variants. Existing package ID, label, signing workflow and functionality unchanged.
- [x] v0.4.2-dev GitHub Actions: 54 offline core checks, Android assembleDebug and lintDebug succeeded; development APK published.
- [ ] Verify actual launcher icon appearance and masking on the bench device and K2401 head unit in v0.4.2-dev; repeat remaining module/export regressions and verify lifecycle on the actual target.
- [ ] Verify Android screen touch/layout, density, actual preview orientation and latency on the K2401 head unit. No production field validation is implied.

## Next parked hardware tests (ESP32 not required)

1. Install the latest development APK. Test sample CAN-log import, demo image match, simulated dashboard and file export screens.
2. Export discovery JSON and vendor APK ZIP. Verify contents and export log; share privately for analysis. APK metadata alone does not establish a supported service interface.
3. Establish a read-only Hiworld/NWD data path and capture format; do not transmit on the CAN bus or probe unknown service methods.
4. Verify steering-wheel angle, reverse status, speed, direction, units and timestamps against independently recorded references.
5. Verify OEM camera response separately. If the experimental preview delays it, abandon simultaneous camera access until the vendor-supported handoff is understood.
6. Check camera supply separately from the software. After power/data path is established, collect upright calibration photos of a measured flat ground target, verify lens model and scale, and record a chronologically named overlapping sequence.
7. Validate actual motion estimate, accumulated drift, blind/unknown areas, stale regions and display latency against measured ground truth before any further in-vehicle integration.

## Deferred

ESP32 BLE/GATT communication is explicitly deferred. Live CAN/OBD acquisition, verified steering angle mapping, metric/lens calibration on the actual camera, real automatic surround view, multi-camera synchronization, replacing the factory launcher, and firmware integration require additional evidence. No guessed CAN signal maps, actuator control, CAN transmission, OEM UI interception, privileged service calls or firmware editing are implemented.

## v0.5.0-dev bench regression gates

- [x] Offline source: timestamped synthetic recording, strict bounded CSV import, stale/unknown display, stored last session and named illustrative geometry profiles.
- [x] Offline source: direct Downloads exports for camera, hardware and session reports; camera release before export.
- [x] GitHub Actions run 52151044707: 84 offline core checks, assembleDebug and lintDebug passed; development APK published ([release](https://github.com/muratkorayozkan/Vehicortex/releases/tag/inspector-v0.5.0-dev-52151044707-1)).
- [x] v0.6.0-dev bench device dashboard: demo recording produced 103 samples across 21.3 s; replay advanced to 2.5 s before stopping. Direct Downloads CSV contained the v1 session header, illustrative geometry and 103 data rows (106 lines total).
- [x] v0.6.0-dev bench device at 1024×600/240 dpi: Camera1 diagnostic returned 1920×1080 NV21 (3,110,400 bytes/frame), 74 changed frames; release reported CLOSED and 0.0 FPS. Direct Downloads camera TXT and full hardware JSON were created; JSON parsed with schema 2 and screen dimensions 1024×600.
- [x] Bench device v0.6.0-dev, 1024×600/240 dpi: all four dashboard values visible with independent scrolling. CSV reopened 103 samples / 21.3 s; timeline scrub reached 16.5 s. With an intentionally gapped two-sample CSV, at 2.5 s the four values became unknown and replay reported stale (age 2524 ms).
- [x] Bench device v0.6.0-dev, 1024×600/240 dpi: a named profile persisted through force-stop and re-launch; loading it restored wheelbase from 3.87 m to 2.65 m. Backgrounding stopped recording at 18 samples / 3.5 s. Test profile removed and original geometry/display settings restored.
- [ ] On K2401: check compact dashboard, CSV picker/reopen, scrub/stale gap, named profile persistence, recording stop on background and direct Downloads.
- [ ] Test OEM reverse camera latency and coexistence separately with the parked vehicle. No vehicle-linked telemetry or actuation added.

## v0.6.0-dev vision regression gates

- [x] Source: experimental centered radial model, separate fit/holdout line groups, bounded correction and profile reuse confirmation.
- [x] Source: two-scale pose refinement, reverse consistency, spatial acceptance and relative history-order dimming.
- [x] GitHub Actions run 52566715674: 117 offline core checks, assembleDebug and lintDebug passed; [development APK published](https://github.com/muratkorayozkan/Vehicortex/releases/tag/inspector-v0.6.0-dev-52566715674-1).
- [x] Synthetic checkerboard: fitted known k = −0.22 and +0.18, held-out line RMS 7.530 → 0.000 and 9.241 → 0.000 px respectively. Exact synthetic geometry only, not real-camera calibration.
- [x] Synthetic multi-scale pose: +6/−4 low-resolution pixels and +6°, 99.8% luma agreement, 9/9 spatial regions; 31 ms on CI host (not bench device/K2401).
- [x] 2026-12-29 — bench device v0.6.0-dev clean installation (versionCode 12; different CI debug signature required approved uninstall of the earlier APK). All six modules visible at 1024×600/240 dpi. Lens Lab demo worked in native portrait and simulated landscape; k = −0.2200, fit RMS 9.86 → 0.00 px, holdout RMS 7.53 → 0.00 px. Demo model saving was correctly disabled; actual corrected PNG header verified (800×600). Independent control scrolling exposed export controls in compact landscape.
- [x] Bench device offline vision demo: candidate error 6.4, gap 15.4, 100% agreement and 9/9 regions; Add tile produced a 2/12-tile history with stale/unknown labeling. Synthetic-only test.
- [x] Bench device original 1080×2400 size, 420 dpi and rotation settings restored; camera closed after the diagnostic. No raw camera images or device-specific diagnostic exports are published.
- [ ] Verify real-photo, same-camera lens profile saving/loading on the bench device and K2401; repeat Lens Lab UI, demo fit and PNG export on actual K2401.
- [ ] Test independent checkerboard views and quantified ground-distance error; full intrinsics and physical camera calibration remain open.
- [ ] Measure registration error, drift, false accept/reject, runtime and memory on both devices with independent recorded images.

## v0.6.1-dev persistence fix

- [x] Bench device v0.6.0-dev reproduced a session restoration failure after process restart: the saved CSV preference contained a trailing indentation-only line, which the strict parser treated as a sample. Exported CSV remained available; reimport worked. Confirmed the failure with a host regression against the previous parser.
- [x] Source fix accepts one terminal space/tab-only line without accepting interior blank sample rows or nonempty malformed trailing rows. Host suite: 120 checks passed after the fix (Java 21 compiler with source/target 17; CI must verify Java 17/Android build/lint).
- [x] GitHub Actions run 52572522932: all 120 offline core checks, Android assembleDebug and lintDebug passed; [v0.6.1-dev published](https://github.com/muratkorayozkan/Vehicortex/releases/tag/inspector-v0.6.1-dev-52572522932-1).
- [x] Verified the v0.6.1-dev persistence fix in v0.7.0-dev on the bench device at 1024×600/240 dpi: a newly recorded 18-sample / 3.5 s session and an imported 103-sample / 21.3 s CSV each survived force-stop/relaunch. Prior stale-gap behavior was verified in v0.6.0-dev; not rerun here. Actual K2401 validation remains open.

## v0.7.0-dev offline vision and phone-camera preparation

- [x] Bounded fractional pose search (1 px at full warp scale / 0.5° search steps), independent spatial validation retained. A synthetic fractional pose regression failed with the previous integer fine-grid search and passed after refinement.
- [x] Host footprint ownership and fitted coverage tests: latest wins, separate older/unknown, rotated bounds, duplicate footprint replacement. Historical drawing now uses opaque color dimming rather than alpha blending; actual Android rendering remains to be verified.
- [x] Host ground and lens portable-profile round-trip and rejection cases: version/type, range, incompatible aspect/geometry, residual, length and malformed input. Android import confirmation and export/reopen remain device tests.
- [x] Five-view generated plane benchmark (band-limited texture) placed 5/5, 0.00 px maximum cumulative translation error and 0.00° maximum yaw error on the exact selected synthetic moves. A separate high-frequency-texture exploratory variant was rejected, so general real-image matching is not established. The suite now passes 142 checks on the host (Java 21 compiler with source/target 17); Java 17 Android CI to verify separately.
- [x] GitHub Actions run 52576235245: all 142 offline core checks, Android assembleDebug and lintDebug passed; [v0.7.0-dev APK published](https://github.com/muratkorayozkan/Vehicortex/releases/tag/inspector-v0.7.0-dev-52576235245-1).
- [x] 2026-12-29 — bench device, v0.7.0-dev (versionCode 14): release APK SHA-256 matched published digest; clean install succeeded. At virtual 1024×600/240 dpi, all six modules and independent compact controls remained accessible.
- [x] Bench device synthetic sequence placed 5/5, maximum cumulative position and yaw errors 0.00 px / 0.00°, 9/9 matching regions in each registered pair, total 575.52 ms (first match 224.98 ms; subsequent matches about 88 ms), retained tile bitmap allocation 2,949,120 bytes (not process memory). Generated plane and exact selected moves only.
- [x] Bench device coverage toggle, image and coverage PNG direct Downloads (both 960×960), vision report TXT verified. Coverage UI reported 75% footprint / 25% unknown; exported mask contained teal/latest, amber/older and dark/unknown pixels.
- [x] Bench device ground and lens profile import confirmations, valid synthetic fixtures and direct Downloads exports verified with equivalent values. Cross-type invalid files rejected and existing saved profiles preserved. Corrected demo PNG direct Downloads verified (800×600; synthetic k = −0.2200, holdout RMS 7.53 → 0.00 px; remap 697.2 ms on this run). No physical calibration implied.
- [x] Bench device session persistence regression passed for newly recorded and previously exported/imported CSV sessions after force-stop/relaunch. Removed only generated test profile fixtures and corresponding test preferences, retained vision exports and session data. Restored original 1080×2400, 420 dpi and rotation settings. No observed app crash during this run; independent physical images and K2401 remain untested.
- [ ] Conduct the first independent physical-camera test using [phone-camera validation protocol](phone-vision-test.md) on the bench device; collect measured ground points, motion references, corrected/raw consistency, accepted/rejected pairs, drift and stage timing. No real-camera results yet.
- [ ] Follow with the actual K2401 head unit, physical reverse camera, OEM coexistence and verified vehicle signal validation. ESP32 and signing configuration remain deferred.

## v0.8.0-dev Inspector and architecture gates

- [x] Source: four top-level choices, explicit Home/Back, on-demand hardware report collection, six existing module entries, empty Local Assistant.
- [x] Source: direct Camera viewer (no diagnostic controls or 20-second diagnostic cap), conservative stale cover and release on extended unverified signal; suspend on focus loss/error, no automatic reacquisition after release. OEM priority is not established.
- [x] Source: core and vision Java libraries, Inspector package ID unchanged, independent compilation in the host regression script, launcher directory reserved without an active HOME registration.
- [x] CI run 52943351255: independent Java library compilation, all 147 offline core checks, Android assembleDebug and lintDebug passed; [v0.8.0-dev prerelease published](https://github.com/muratkorayozkan/Vehicortex/releases/tag/inspector-v0.8.0-dev-52943351255-1).
- [ ] Bench device 1024×600: fresh launch, all four entries, submenu Back/Home, configuration change, permission grant/deny, direct preview beyond 20 seconds with changing samples, stale/unavailable state, release on background and return; Camera Probe retains original timeout and reports.
- [ ] K2401 stationary: establish real camera feed, orientation, latency and OEM reverse-view coexistence; test before any road use. Continuous supply and camera source remain vehicle-side prerequisites.
- [ ] Launcher: standalone app and role acceptance/rollback on K2401; factory launcher remains installed.

## Launcher v0.1.0-dev validation

- [x] Source: independent package and Gradle app; no permissions or shared services. Explicit HOME and LAUNCHER filters; no programmatic default change.
- [x] Source: responsive home, unavailable speed/RPM placeholders, configurable component-based favorites, local clock, searchable launchable-app grid, Inspector/settings shortcuts and explicit default-home settings.
- [x] CI run 52944321442: all 12 launcher policy checks, Android assembleDebug and lintDebug passed; [Launcher 0.1.0-dev prerelease published](https://github.com/muratkorayozkan/Vehicortex/releases/tag/launcher-v0.1.0-dev-52944321442-1). Inspector verification run 52944321455 also passed and publication was skipped, retaining its independent v0.8.0-dev release.
- [ ] Bench device: install alongside Inspector 0.8.0-dev; first open as a normal app, simulate 1024×600 landscape, verify all home controls, real clock, unknown speed and RPM, app search, assign/clear/restore favorites, relaunch, launch Inspector and return, rotation, narrow layout and missing/uninstalled-app fallback.
- [ ] Bench device: optional user-approved HOME selection, Home key returning to launcher, restore original Home via system settings, verify normal phone use; no default selection without explicit approval.
- [ ] K2401 parked: confirm HOME selection is supported, OEM launcher restore, steering wheel controls, startup/resume and unchanged OEM reverse camera response. Stop if any OEM behavior is degraded.

## Launcher 0.2.0-dev validation

- [x] CI run 52951334858: 41 launcher policy/state/GPS journey checks passed, assembleDebug and lintDebug passed; [0.2.0-dev prerelease published](https://github.com/muratkorayozkan/Vehicortex/releases/tag/launcher-v0.2.0-dev-52951334858-1). Inspector run 52951334857 passed and release was skipped.
- [ ] Bench device: install separately from Inspector, 1024×600 / 240 dpi and native landscape; verify compact cockpit, all dashboard cards, drawer, theme, widget picker/cancel/removal, screen saver, source labels and unavailable states, permission accept/deny, media controls and journey save/delete/stop-on-pause.
- [ ] Parked demo: each lamp/door/trunk toggle, reverse lights, clear on leave/background. No simulated data on the real dashboard.
- [ ] Parked K2401: OEM reverse/home restoration; verify Android media/radio and actual read-only vehicle state. Only after stationary verification, measure real live indicator/brake/headlamp updates under controlled conditions; no actuator commands.

## Inspector 0.9.0-dev / Launcher 0.3.0-dev

- [x] CI: Inspector run 52967949726 passed 160 offline core checks, assembleDebug and lintDebug; [v0.9.0-dev published](https://github.com/muratkorayozkan/Vehicortex/releases/tag/inspector-v0.9.0-dev-52967949726-1). Launcher run 52967949716 passed 57 policy/state/journey checks, assembleDebug and lintDebug; [v0.3.0-dev published](https://github.com/muratkorayozkan/Vehicortex/releases/tag/launcher-v0.3.0-dev-52967949716-1).
- [ ] Launcher bench: system/English/Turkish preference, text scales, all car colors, missing/on/off schematic state and demo clearing; map search shortcuts (empty, saved, unsupported app fallback), structured GPS summary history, CSV export/cancel and legacy summary preservation. Check 1024×600/240 dpi and native landscape.
- [ ] Inspector bench: real upright measured photo, four corners and 3–12 independent interior checkpoints; compare per-point RMS/max against independently measured references, reject duplicates and invalid input, export report; compare raw-lens/corrected runs separately.
- [ ] Inspector technical summary: picker and Downloads, verify allowlisted Android/API/display/density/graphics/counts and absence of manufacturer/model, package names, USB IDs or raw frames; full local hardware report unaffected.
- [ ] Shared state: live transport remains unavailable; test actual source precedence and freshness only after verified hardware inputs. No actuation.


### Next development package — 0.4.0-dev Launcher / 0.10.0-dev Inspector

- [x] GitHub Actions: Inspector 167 offline core checks and Launcher 75 policy checks passed; both assembleDebug and lintDebug passed; both development APKs and release notes published. Emulator/device verification remains a separate gate.
- [x] [API 31 emulator 1024×600 smoke](https://github.com/muratkorayozkan/Vehicortex/actions/runs/52979655754): both debug APKs installed, activity launch/background/relaunch completed and no application AndroidRuntime crash matched the smoke log. Fixed SDK emulator executable path, Ubuntu runtime libraries and explicit AVD directory. This is not a physical-device or camera test.
- [ ] On Android 12/API 31: validate scenario play/pause/reset and demo/live isolation, dashboard card count/swap/reset persistence, provenance and media source selection; validate session archive/open/delete/retention, synthetic age mask and stress report. Real captures, OEM reverse integration and vehicle signals remain unverified.

### GitHub automated UI regression matrix

- Android 10 (API 29) and Android 12 (API 31), in parallel on standard hosted Linux runners, both at 1024×600 / 240 dpi.
- The existing install, lifecycle and crash smoke tests run before six UI regression scenarios per API: Inspector home/report/module navigation, simulation and session persistence, synthetic vision and timed mask; Launcher navigation and empty app search, parked replay and live-state isolation, dashboard preference persistence/reset.
- UI automation uses ADB/uiautomator against a disposable emulator. It produces a job summary and JUnit XML, with emulator screenshots and app runtime logs on failed scenarios (three-day artifact retention).
- Initial matrix [run 52981852964](https://github.com/muratkorayozkan/Vehicortex/actions/runs/52981852964): both APK builds and lifecycle smoke stages succeeded; expanded UI results are tracked in the linked run. Physical camera, OEM integration, actual vehicle signals and ESP32 are outside this matrix. Release publication now requires a successful API 29/31 matrix for the same commit, followed by the application's host regressions, Android build and lint. Initial run: Inspector 3/3 on each API; Launcher 0/3 on each API due to unavailable UI hierarchy. Launcher refresh now avoids redundant text updates.
- [x] Follow-up [run 52983292640](https://github.com/muratkorayozkan/Vehicortex/actions/runs/52983292640): all six UI scenarios passed on API 29 and API 31 (12/12); 167 offline core and 75 Launcher policy checks passed, both APK builds and lint passed. The release gate permitted [Launcher 0.4.1-dev publication](https://github.com/muratkorayozkan/Vehicortex/releases/tag/launcher-v0.4.1-dev-52983292640-1); Inspector publication was correctly skipped because Inspector source was unchanged. Physical head-unit and live vehicle validation remain pending.

## Inspector v0.15.0-dev — adaptive registration

- [x] Android 12 bench at 1024×600: previous v0.14.0-dev real-camera sequence imported and warped; direct and experimental exposure matching both stopped at 1/5. A four-frame subset stopped at 1/4. Ground points were approximate and no metric reference was available; no physical accuracy claim.
- [x] Local Java regression: 298 checks passed, including five valid and seven rejection cases for both feature-only and integrated matching. The two incorrect direct poses in the wider-translation and small-scale synthetic cases were recovered by the validated feature path. The synthetic test uses known transforms, not camera data.
- [ ] CI: Android build, lint, emulator and Java 17 regression; verify release before installing.
- [ ] Retest the same five private photos at 1024×600 with identical approximate warp, feature recovery Off and On, and save local per-frame diagnostics. Re-test a separately measured dataset with deliberate small pitch, roll and height variation. Compare independent position and angle references, not only accepted frame count.
- [ ] Validate residual projective distortion, ground non-planarity, IMU-assisted orientation and unknown-area masks before using a terrain-aware or live mosaic. Do not force uncertain matches.
