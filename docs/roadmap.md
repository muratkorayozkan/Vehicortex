# Vehicortex — development roadmap

Vehicortex is currently a development laboratory, not a production driving or parking aid. The initial hardware is a Fiat Egea with an aftermarket K2401/NWD Allwinner Android head unit (reported SDK 29, 1024×600, density unknown) and Hiworld decoder. The available bench test device runs Android 12 (API 31). Continue to preserve the OEM reverse-camera display. ESP32 integration and a persistent APK signing key are deferred by choice.

## Phase 1 — bench-ready foundation (no vehicle required)

| Priority | Work item | Acceptance gate |
| --- | --- | --- |
| P0 | Direct Downloads export for camera and hardware diagnostics, safe filenames, export status, optional unified diagnostic bundle | Valid files without depending on the Android document picker; API 29+ and API 23–28 fallback documented; no private export is sent automatically |
| P0 | Typed, timestamped vehicle-state model with source, units, confidence and freshness; replay/demo provider independent of any live transport | Deterministic replay of a synthetic reverse/speed/steering scenario; missing or stale fields clearly marked unknown; no fabricated live values |
| P0 | Repeatable Android smoke and lifecycle tests at 1024×600 and phone landscape; performance sampling (frame time, dropped frames, memory, CPU and camera release) | No crashes, bounded resources, no background camera ownership, documented baseline rather than assumed real-time performance |
| P1 | Production-oriented configurable cockpit/home dashboard, large glanceable widgets, Turkish/English, light/dark, local unit and display preferences | Responsive layout at target screen; simulation remains prominently labeled; driving-relevant views are isolated from diagnostic tools |
| P1 | Local vehicle/camera profiles and session history with schema validation and explicit import/export/delete | Profile round-trip tests; incompatible profiles and malformed files rejected; sensitive captures remain local by default |

### v0.5.0-dev source progress
- Implemented direct Downloads for camera/hardware/session exports; device verification pending.
- Implemented explicitly offline timestamped samples, units, strict bounded CSV, deterministic synthetic scenario and replay freshness gating. Live source validation and measured confidence remain future work.
- Implemented compact offline cockpit, up to 20 local geometry profiles and one persistent last session with explicit CSV archive. Multi-session history, localization, display preferences and hardware performance gates remain open.

## Phase 2 — calibrated vision (offline and phone bench)

| Priority | Work item | Acceptance gate |
| --- | --- | --- |
| P1 | Guided lens calibration from a known checkerboard; image-undistortion and ground-plane calibration workflow (evaluate OpenCV integration) | Quantified reprojection and ground-distance error on held-out measurements; reject poor calibration |
| P1 | Improve frame registration with multi-scale feature/optical-flow methods and robust outlier rejection; confidence and failure handling | Compare with current bounded rigid matching on generated and separately recorded sequences; report drift, invalid matches and processing time |
| P1 | Timestamped occupancy/coverage mask, historical-image age visualization, overlay clear/reset on uncertainty or position discontinuity | Unknown or stale regions are visibly distinct; historical imagery never presented as a current camera view |
| P2 | Optional local object/obstacle highlighting as a research experiment | Evaluate precision/recall, latency and false negatives on labeled sequences; no safety claim, distance guarantee or automatic vehicle actuation |
| P2 | Benchmark CPU/OpenGL ES/native vision alternatives on available devices | Choose implementation using measured throughput, thermal behavior and memory at test resolutions; do not assume GPU improves performance |

### v0.6.0-dev source progress
- Added an experimental centered, one-coefficient radial model using four marked checkerboard lines and two held-out lines, conservative remap crop, synthetic demo, local profile and corrected PNG. Full camera intrinsics, independent real-camera reprojection and verified ground-distance error remain open.
- Added low-scale seed/reverse consistency, second-scale local refinement and nine-region independent agreement gating; frame-order dimming (not capture-time age). Device performance, separate real sequences, feature/optical-flow alternatives and drift validation remain open.
- OpenCV native integration is deferred pending camera datasets and measured device ABI/performance needs; no claim of a full lens calibration.

### v0.7.0-dev source progress
- Prioritize the core vision path over multi-session dashboard history while the vehicle is unavailable. Added quarter-low-pixel / half-degree refinement, synthetic drift benchmark, opaque newest-footprint overlap and coverage visualization; all are still-image experiments.
- Portable lens and ground profiles and direct Downloads PNG/report export support repeatable independent phone-camera tests. Sequence pose, quality and stage-time reports are ready for bench measurement; capture timestamps, physical occupancy, real drift, false-accept/reject rates, CPU/thermal behavior and live integration remain open.
- First independent physical validation is planned on the Android 12 (API 31) test device following [the phone-camera test protocol](phone-vision-test.md); actual head-unit tests follow separately.

### v0.8.0-dev source progress

- Four-entry Inspector home; direct experimental camera viewer separate from the diagnostic controls, release on focus loss and prolonged unverified signal; local assistant is an empty placeholder.
- Split portable Java logic into core and vision Gradle libraries; keep the current application ID and existing local storage. Launcher directory initially documented the next phase; no Inspector HOME role change.

## Phase 3 — parked target-hardware validation and telemetry

| Priority | Work item | Dependency / acceptance gate |
| --- | --- | --- |
| P0 | Validate camera resource ownership and fallback on K2401 with OEM reverse view | Independent stationary trials; no delayed or blocked OEM view. Stop if coexistence fails. Real camera power remains reverse-lamp dependent until separately addressed |
| P0 | Discover verified read-only Hiworld/NWD vehicle data path | Capture and corroborate source, signal, unit, timing and validity; no guessed proprietary CAN map or transmission |
| P1 | Verify reverse status, speed, direction and steering angle if available | Independent reference measurements, explicit missing-data and stale-state behavior; steering-guidance unavailable until verified |
| P1 | Calibrate actual physical camera and ground plane; test stationary and controlled parked-area sequences | Quantified error, drift, view coverage and latency; retain OEM camera and clear limitations |
| P1 | Vehicle-specific parking-path overlay based on validated front-wheel angle, wheelbase and camera calibration | Compare with measured trajectory in controlled testing; no overlay when required input is stale, unknown or uncalibrated |
| P2 | Read-only diagnostics and drive/session summaries | Only verified signals, local storage, explicit consent for export; no DTC clearing, commands or actuation |

## Launcher independent development

- v0.1.0-dev: standalone HOME-capable app, local clock, unknown speed/RPM readouts, configurable favorites, searchable app drawer, Inspector shortcut, settings and independent CI/release stream.
- Pending: Android 12 (API 31) test device 1024×600 layout and lifecycle tests; K2401 default-home compatibility and reversible OEM restore while parked; verified steering controls and media integration only after evidence. Do not expose raw or simulated telemetry as current vehicle data.

## Phase 4 — optional expansion (after evidence)

- Independent Vehicortex Launcher APK with original interface, separate package and versioning; no OEM launcher removal or interception of factory reverse-camera mechanisms. First validate HOME role and rollback on the stationary head unit. See [architecture](architecture.md).
- Multiple cameras with per-camera calibration, synchronization, seam blending and missing-camera behavior.
- ESP32 transport, if resumed, as an interchangeable read-only data provider; no guessed signal mapping or actuator commands.
- Persistent private APK signing key and secure backup, when the owner elects to configure it; no credentials or signing files in the public repository.

Prioritize Phase 1 and Phase 2 work while the vehicle is unavailable. Actual camera/CAN integration is gated by vehicle validation, not by synthetic test success. Never transmit raw vehicle captures, vendor APKs or device identifiers to the public repository.

### Launcher 0.2.0-dev

- Implemented cockpit, selectable metrics and source/freshness model, isolated lamp/door/trunk demo, optional GPS speed and foreground journey history, Android media, connection/volume status, theme/clock saver, selectable app shortcuts and one system widget. Passive live lamp/indicator/brake status must update during travel after verified data integration; active commands remain out of scope.
- Pending: device validation, UI measurements at target resolution, native OEM radio, navigation maneuver data, hardware camera handoff, real CAN/OBD state and wake/sleep. No GPS tracking in the background; no automatic actuator control.

### Launcher 0.3.0-dev / Inspector 0.9.0-dev source and build progress

- Added shared source-aware vehicle state, strict demo/live isolation, Turkish/English Launcher vocabulary, scale/colors, per-signal schematic, saved map searches, structured GPS journey totals and CSV.
- Added measured independent ground reference check (3–12 points) and privacy-reduced technical JSON report to Inspector. Real camera holdout measurements, actual route maneuver integration, full unified diagnostic bundle, timestamped historical-image age and local assistant remain open. Both development builds passed CI (Launcher 57 and Inspector 160 host checks). Validate newest APKs at 1024×600 and Android 12/API 31 bench before OEM trials.


### Launcher 0.4.0-dev / Inspector 0.10.0-dev source changes

- Shared deterministic synthetic scenario, source-quality categories, explicit source invalidation, and immediate state-update notifications. Launcher dedicated scenario playback, two/four dashboard cards, swap/reset, preferred media-session selection, journey date filtering and distance chart; Inspector reuses the scenario without confusing synthetic front-wheel angle with measured steering-wheel angle.
- Inspector bounded eight-session archive, synthetic-time coverage window (excludes unknown, future, expired observations), six-case registration stress report, bounded illumination fallback and privacy-reduced diagnostic bundle; actual image capture times still unknown. Added API 31 emulator CI smoke at 1024×600 for launch/background/return; actual device tests remain separate.
- Still open without hardware: local assistant command UI, full Inspector localization and preferences, navigation provider contract, further widget layout choices, full intrinsic calibration solver and alternative registration algorithms. Actual camera calibration, timestamp verification, CAN/OEM integration and runtime performance remain hardware-gated.

- Released: [Launcher v0.4.0-dev](https://github.com/muratkorayozkan/Vehicortex/releases/tag/launcher-v0.4.0-dev-52977270745-1) (75 checks), [Inspector v0.10.0-dev](https://github.com/muratkorayozkan/Vehicortex/releases/tag/inspector-v0.10.0-dev-52977270756-1) (167 checks). Both Android build and lint succeeded; device verification pending.

### OEM integration foundation — Inspector 0.11.0-dev / Launcher 0.5.0-dev

- Added tentative OEM family and role classification, compact local JSON discovery summary, and OEM source provenance in shared state. Launcher identifies candidate OEM radio MediaSessions without assuming proprietary metadata formats.
- Next stationary hardware gate: export the compact OEM summary; compare actual package/version and service declarations; inspect the existing radio's active MediaSession; confirm OEM rear-camera priority before any further integration.
- Pending: verified passive Hiworld/NWD signal mapping, independent ELM327 comparison, read-only provider implementation, offline replay of verified captures, and enhanced vision tests. No root, vendor commands, firmware modification, vehicle actuation or automatic uploads.

See [OEM integration research and validation](oem-integration.md).

### Offline CAN/OBD replay — Inspector 0.12.0-dev / Launcher 0.6.0-dev

- Previous OEM foundation passed build, lint, 181 Inspector host checks, 75 Launcher host checks and the API 29/31 landscape UI matrix ([CI](https://github.com/muratkorayozkan/Vehicortex/actions/runs/52994824204)).
- Implemented bounded timestamped classic CAN replay, time-based seek/play controls and ECU-separated standard OBD candidates with stale/missing handling and local CSV. Launcher refines standard MediaSession display metadata selection without proprietary tuner access.
- Added deterministic core and Launcher regression cases and a generated replay UI scenario to the existing 1024×600 matrix. New Android builds and actual hardware remain subject to verification.
- Next no-vehicle work: passive-log comparative analysis and signal change correlation; improve historical vision timestamp/coverage and registration alternatives. Real OEM Hiworld signals and physical camera validation remain parked hardware gates.

### Comparative CAN analysis and age map — Inspector 0.13.0-dev / Launcher 0.7.0-dev

- Prior replay/media package [passed both Android landscape emulator jobs, APK build, lint and host tests](https://github.com/muratkorayozkan/Vehicortex/actions/runs/52997527150) (205 Core and 81 Launcher checks); both development releases were published.
- Implemented independent baseline/action capture comparison while preserving exact bus/ID/DLC separation, bit prevalence masks, low-sample and one-sided conditions, ranked candidates, local filtered export and [parked test protocol](can-capture-comparison.md).
- Timed experimental vision coverage now selects the newest eligible capture by timestamp, uses consistent draw and ownership order and reports three age bands. Real capture timing remains unknown.
- Launcher displays the count of actual fresh effective signals by source and reported/estimated/unavailable quality, excluding demo and stale data.
- Next bench work: controlled repeated-log correlation beyond two conditions, registration algorithm alternatives and portable calibration/coverage report refinements. Hiworld mapping, actual camera coexistence and measured vision performance still require stationary target hardware.

### Repeated CAN trials and exposure recovery — Inspector 0.14.0-dev / Launcher 0.8.0-dev

- Previous releases passed the full [Android quality gate](https://github.com/muratkorayozkan/Vehicortex/actions/runs/52999935077) (227 core and 86 Launcher checks).
- Added independent repeated CAN evidence and optional control-baseline agreement with local exports; no automatic signal mapping.
- Vision lab now offers an opt-in gain/offset recovery path and a deterministic ten-case exposure benchmark. Real-image performance is not established.
- Launcher distinguishes missing, stale, invalidated and future-dated live observations without synthesizing values.
- Next no-vehicle work: portable calibration/coverage report refinements, replay candidate review and local assistant command UI. Actual CAN and OEM integration, room/phone camera validation and vehicle camera geometry remain hardware gates.

### Feature-assisted registration — Inspector 0.15.0-dev

- Controlled corner/patch feature matching with mutual ratio checks, deterministic RANSAC, bounded rigid motion and independent wider-overlap verification. A direct estimate that conflicts with verified feature evidence is rejected; a direct estimate that fails wide verification may be replaced by a verified feature estimate.
- Minor synthetic height/scale and viewpoint perturbations can be accepted as approximate rigid placements; substantial geometry change is still rejected. Next: estimate bounded projective transforms and uncertainty, preserve per-pixel validity/visibility masks under warps, and incorporate calibrated camera/IMU orientation before terrain-aware reconstruction. Ground truth and real-camera validation remain open.

## Cortex Assistant and multi-language architecture

The Launcher owns the user interface and permissions. New Kotlin Android code resides in `android/assistant`; existing Java Core, Inspector, Launcher and Vision code remains compatible. Use C++ through measured native libraries (initially Vosk/JNA) and add a first-party NDK module only after a measured bottleneck. Python remains the research and test language.

| Target Launcher version | Work | Acceptance |
| --- | --- | --- |
| 0.12.0-dev | Kotlin module, Cortex voice panel, real microphone meter, local Hey Cortex activation and Android voice-key activation | API 29/31 build, Kotlin tests, UI smoke, permission/cancel/focus/reverse/call tests, official Turkish Vosk model import and parked microphone/steering test |
| 0.13.0-dev | Turkish STT preview, user-triggered model download, voice-key default, vehicle color, lightweight GPS navigation card | Host checks, Android CI, model download/import, transcription and foreground GPS lifecycle validation |
| 0.14.0-dev | Asynchronous district/city naming, memory cache, independent TensorFlow Lite wake foundation; manual/voice steering key priority and Vosk wake removed | Host and Android CI, fallback states, idle microphone release, physical Hiworld mapping pending |
| Next assistant increment | Train and validate a dedicated wake model; streaming windowing and debounce; benchmark on K2401 | Measured CPU/RAM/latency and false accepts/rejects; microphone coexistence with ZLink |
| Later | TTS, bounded local command routing, coroutine/StateFlow evaluation and optional cloud dialogue | Source-aware vehicle queries, media/app controls, no vehicle actuation, consent, no embedded API secrets, stop/cancel and usage controls |
| 0.16.0-dev | Maintenance context and optional proactive announcements | Local-data consent and verified telemetry; no fabricated diagnostics or distracting interactions |

### 0.12.0-dev implementation status (historical; wake replaced in 0.14.0-dev)

- Native Android Views remain in Launcher; Kotlin owns the audio worker, wake policy, waveform and model import. No third APK.
- Hey Cortex defaults to enabled, but starts only after microphone permission, a valid local model and foreground Home focus. It pauses during known reverse/call events, loss of focus and reported CarPlay/Android Auto connection. Manual listening is a 15-second microphone test; it does not execute commands.
- Dedicated Android Assist/Voice Assist key mapping is optional. Inspect raw OEM key type/code/long-click candidate in Settings; no unverified OEM broadcast is allowed to activate the microphone. Existing volume/media handling remains unchanged.
- Physical activation, Turkish recognition quality, native ABI compatibility, memory/CPU, ZLink audio coexistence, OEM camera priority and actual Hiworld key delivery remain open. See [Cortex guide](../android/assistant/README.md).

### 0.13.0-dev implementation

- Implemented photo body-panel tinting in the original studio geometry, default-on Android voice key (saved opt-out preserved), explicit official HTTPS Vosk download and bounded offline panel transcript.
- Added lightweight GPS position and motion-derived cardinal direction with stale/uncertain/mock fixes rejected; reported projection connection is separate from route guidance. No map SDK, map tiles, geocoding or location persistence.
- Android build/lint, Kotlin tests, landscape screenshot inspection, download/native recognition, GPS and real ZLink/Hiworld coexistence remain verification gates. TTS and command routing are deferred to the next increment.

### 0.14.0-dev — released

- Implemented Android Geocoder on a single background worker, bounded district/city cache, rounded coordinates, coarse marker, separate naming toggle and honest unavailable state. No raw coordinates on Home and no map SDK.
- Added independent TensorFlow Lite CPU classifier contract, no model asset or training. Vosk is panel-only; steering/manual activation prioritized and no Home microphone capture. Real OEM key mapping remains pending.
- [Android CI passed](https://github.com/muratkorayozkan/Vehicortex/actions/runs/53335263194) (217 policy checks, 15 Python harness checks, Kotlin tests, build/lint and API 29/31 landscape UI); [APK and checksum published](https://github.com/muratkorayozkan/Vehicortex/releases/tag/launcher-v0.14.0-dev-53335263194-1). On-device geocoder/provider availability, head-unit ABI compatibility, idle/active resource measurements and parked steering/media/audio coexistence tests remain open. Future training and threshold calibration, TTS and command execution are separate tasks.
