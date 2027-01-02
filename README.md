# Vehicortex

![Vehicortex — automotive intelligence platform](assets/brand/vehicortex-cover.svg)

![License](https://img.shields.io/badge/license-All%20Rights%20Reserved-lightgrey) ![Status](https://img.shields.io/badge/status-R%26D-blue) ![Target](https://img.shields.io/badge/target-Android-3DDC84) ![Inspector](https://img.shields.io/badge/Inspector-v0.15.0--dev-5C3EE8) ![Launcher](https://img.shields.io/badge/Launcher-v0.11.0--dev-087E8B)

**The intelligence behind your vehicle.**

Vehicortex is an automotive intelligence platform in development for aftermarket Android head units. It brings together a configurable digital cockpit, vehicle diagnostics and connectivity, experimental computer vision, and future local assistance.

## Project overview

One repository, one main branch, two independently installable Android applications and shared platform development.

| Component | Purpose | Status |
| --- | --- | --- |
| **Vehicortex Platform** | Shared vehicle data, diagnostics, vision and integration architecture | Active R&D |
| **Vehicortex Inspector** | Hardware discovery, diagnostics and vision research laboratory | [v0.15.0-dev](https://github.com/muratkorayozkan/Vehicortex/releases/tag/inspector-v0.15.0-dev-53127861423-1) |
| **Vehicortex Launcher** | Vehicle-oriented Android home screen and digital cockpit | [v0.11.0-dev source](docs/releases/launcher/0.11.0-dev.md) |

The **Cortex Assistant** is an additional capability under development in the Launcher (the Inspector menu remains a placeholder). It is part of the Launcher, with no third APK.

## Vehicortex Inspector

Development and diagnostic laboratory for exploring hardware, validating vehicle inputs and evaluating camera-based algorithms.

- Hardware discovery, device reports and local vendor APK/report export. Development source adds a compact OEM candidate summary (NWD, Allwinner and Hiworld software hints).
- Camera discovery, foreground camera viewer and diagnostics.
- Offline classic CAN log analysis and standard OBD-II response candidates. Bounded recorded replay, individual ECU selection, freshness and timeline CSV. [Baseline/action bit comparison and repeated trial analysis](docs/can-capture-comparison.md), including optional independent control capture.
- Simulated vehicle telemetry, timestamped CSV recording/replay, bounded local session history and local geometry profiles.
- Experimental lens correction, ground-plane perspective transformation and reusable calibration profiles.
- Bounded rigid-motion matching, historical image mosaics with coverage masks, synthetic sequence and stress benchmarks, age-window experiments on synthetic timestamps, and offline vision reports. Development source adds opt-in gain/offset registration recovery and a synthetic exposure benchmark.
- BLE discovery and future vehicle transport integration; ESP32 integration currently deferred.

[Inspector build and module guide](android/README.md) · [Inspector releases](https://github.com/muratkorayozkan/Vehicortex/releases/tag/inspector-v0.15.0-dev-53127861423-1)

## Vehicortex Launcher

Standalone, user-selectable Android launcher designed for widescreen vehicle displays, with a responsive layout targeting 1024 × 600.

- Minimal Cockpit with a two-column multimedia layout, compact digital speed/RPM, dynamic silver Fiat Egea illustration, navigation shortcuts and now-playing card. Outside temperature, Trip A/B and configurable secondary metrics remain available. Home is unbranded; the Launcher name appears in Settings.
- Typed model for 41 vehicle signals, including engine, fuel, temperatures, battery, steering, reversing, lighting, openings, tyres, parking data and independent OEM Trip A/B fields. Unavailable or stale readings remain unknown, with source and availability diagnostics.
- Isolated parked visual demonstration and shared synthetic scenario playback of headlights, indicators, brake/reverse lamps, doors and trunk. Passive live status is intended to update during travel once the signals are verified; no vehicle control commands are implemented.
- Optional, explicitly labeled GPS speed and foreground-only journey summaries stored locally.
- Compatible Android media session metadata, album art, playback controls, preferred media-source selection and media volume. Development source labels candidate OEM radio sessions and uses supplied display metadata.
- Experimental read-only ZLink CarPlay / Android Auto connection, mode, audio and call event observation with expiration, optional diagnostics and shortcuts. Track and navigation metadata remain unverified; decorative street texture is not live guidance.
- Wi-Fi/network, Bluetooth and GPS status; light, dark and time-based automatic themes.
- Eight-icon bottom dock (Apps, Navigation, Media, Radio, Camera, Assistant, Inspector and Settings), searchable application drawer, Android widget hosting, and clock/screen saver.

Raw CAN/OBD/MCU live telemetry and direct camera integration are not yet established. Launcher 0.10.0-dev was installed and launched on the target K2401 head unit as a regular app. The read-only OEM adapter displays general illumination and aggregate openings. Individual front-door packet delivery remains unresolved; OEM outside-temperature reception and Trip A/B transport are not yet verified in the Launcher. Trip A/B remains separate from the GPS journey recorder; no trip resets or vehicle commands. See [parked test findings](docs/oem-integration.md#parked-verification-and-candidate-data-paths-0100-dev). Launcher does not replace the factory HOME app automatically.

[Launcher build and user guide](android/launcher/README.md) · [Launcher v0.11.0-dev notes](docs/releases/launcher/0.11.0-dev.md) · [APK releases](https://github.com/muratkorayozkan/Vehicortex/releases)

## Platform development

Three main technical focus areas:

| Area | Current development | Next steps |
| --- | --- | --- |
| **Infotainment & digital cockpit** | Independent launcher, media, GPS, configurable dashboard | OEM integration and physical display validation |
| **Vehicle connectivity & diagnostics** | Discovery, offline CAN/OBD analysis, typed vehicle state | Verified read-only Hiworld/NWD telemetry and optional ESP32/BLE transport |
| **Computer vision & parking intelligence** | Offline lens/ground calibration, registration and historical stitching | Real-camera validation, measured motion and steering-aware guidance |

## Repository architecture

```text
Vehicortex/
  android/
    app/       Inspector APK (com.vehicortex.inspector)
    core/      Pure Java session, CAN and diagnostic logic
    vision/    Pure Java offline image geometry and registration
    launcher/  Launcher APK (com.vehicortex.launcher)
    assistant/ Kotlin voice activation and audio library (development source)
    tests/     Offline JVM regression suite
  assets/      Shared branding
  docs/        Architecture, roadmap, validation and release notes
```

Inspector depends on core and vision; Launcher depends on core. The development Launcher also depends on the Kotlin assistant library. Both APKs use the pure Java vehicle-state API in separate in-memory instances. There is no runtime service or inter-application IPC yet. Both APKs keep separate package IDs, versions, build workflows and releases. The repository remains a monorepo; application separation is by module, not Git branch.


```mermaid
flowchart TB
    subgraph Inspector["Vehicortex Inspector · android/app"]
        I["Diagnostics & camera discovery"]
        IS["Offline sessions & CAN/OBD analysis"]
        IV["Vision experiments & calibration"]
    end
    subgraph Launcher["Vehicortex Launcher · android/launcher"]
        L["Digital cockpit & vehicle schematic"]
        LM["Media, GPS, apps & widgets"]
        LS["Isolated parked replay"]
        LA["Cortex voice panel"]
    end
    subgraph Core["Shared Vehicortex Core · android/core"]
        C["Typed vehicle state & source freshness"]
        CS["CAN/OBD, session & diagnostic helpers"]
        CR["Synthetic vehicle replay"]
    end
    A["Assistant library · android/assistant<br/>Kotlin · offline audio and model"]
    V["Vision library · android/vision<br/>Image geometry & registration"]
    I --> CS
    IS --> CS
    IS --> C
    IV --> V
    L --> C
    LS --> CR
    IS --> CR
    LA --> A
    LM --> L
    CR --> C
```

Arrows show code dependencies and feature relationships, not runtime communication. Each APK owns its own state and storage; verified live vehicle transport is planned, not connected.

[Platform architecture](docs/architecture.md)

## Latest development source

- Launcher **v0.13.0-dev**: live studio body-color selection, default-enabled dedicated Android voice key, user-initiated official Turkish Vosk download and offline transcript, lightweight foreground GPS direction/position and separate projection connection status. [Development notes](docs/releases/launcher/0.13.0-dev.md). Android CI is required before APK publication; physical verification remains pending.
- Launcher **v0.12.0-dev**: Cortex listening panel, Kotlin module, Vosk-based foreground wake activation enabled by default with model and microphone prerequisites, optional dedicated voice key and OEM key observation. [Development notes](docs/releases/launcher/0.12.0-dev.md) · [Cortex guide](android/assistant/README.md). Hardware activation remains pending.

- Launcher **v0.11.0-dev**: Minimal Cockpit, persistent silver Egea graphic with vehicle-event overlays, compact instrumentation, navigation and media panels, and experimental ZLink projection diagnostics. [Release notes](docs/releases/launcher/0.11.0-dev.md) · [API 29/31 emulator CI passed](https://github.com/muratkorayozkan/Vehicortex/actions/runs/53287815802); physical validation and APK publication not independently verified.

- Launcher **v0.10.0-dev**: vehicle-first cockpit, dynamic door illustration, outside-temperature parser, positional packet diagnostics and separate OEM Trip A/B view. [Release notes](docs/releases/launcher/0.10.0-dev.md) · [Android CI passed](https://github.com/muratkorayozkan/Vehicortex/actions/runs/53170503933) · parked head-unit validation partially complete.
- Launcher **v0.9.0-dev**: experimental OEM illumination, opening and front-door indicators, reverse events, steering-key observation and bottom icon dock with dedicated Media/Navigation pages. Android CI and physical APK validation pending.

- Inspector **v0.15.0-dev**: bounded feature-assisted registration with independent wide-overlap validation, minor synthetic viewpoint perturbations, detailed rejection diagnostics and a feature benchmark. [Android CI passed](https://github.com/muratkorayozkan/Vehicortex/actions/runs/53127861423); private five-frame camera retest pending.

- Inspector **v0.14.0-dev** / Launcher **v0.8.0-dev**: repeated CAN trials, optional vision exposure recovery, per-signal availability reasons. [Android CI passed](https://github.com/muratkorayozkan/Vehicortex/actions/runs/53122982568); physical validation pending.

- Inspector **v0.13.0-dev** / Launcher **v0.7.0-dev**: offline baseline/action CAN comparison, synthetic three-band vision age map and source-aware live data coverage. [CI passed](https://github.com/muratkorayozkan/Vehicortex/actions/runs/52999935077); physical validation pending.

- Inspector **v0.12.0-dev** / Launcher **v0.6.0-dev**: recorded CAN/OBD playback, time-aware ECU-separated candidates, timeline CSV and OEM MediaSession display metadata. CI and hardware validation pending.

- Inspector **v0.11.0-dev** / Launcher **v0.5.0-dev**: read-only OEM discovery foundation, compact report, candidate radio session identification and future OEM source provenance. Hardware validation pending. [OEM research and validation](docs/oem-integration.md).

- Launcher **v0.4.1-dev**: reduces redundant cockpit refresh events; published after the full automated quality gate passed.

- Inspector **v0.10.0-dev**: session archive, privacy-reduced diagnostic bundle, timed synthetic coverage, exposure correction and six-case stress report.
- Inspector **v0.9.0-dev**: independent measured ground-reference error checks and a privacy-reduced technical JSON summary; shared demo-state readouts.
- Launcher **v0.4.0-dev**: shared synthetic replay, source provenance and freshness, selectable card count, media source, journey period and distance chart.
- Launcher **v0.3.0-dev**: Turkish/English UI, display scale, vehicle colors, improved per-signal schematic, locally saved map-search destinations, structured GPS summaries and CSV export; shared source-aware vehicle-state API.

The latest Launcher source passed the 1024 × 600 landscape UI matrix on API 29 and 31 ([CI results](https://github.com/muratkorayozkan/Vehicortex/actions/runs/53287815802)). Previously published APKs passed build, lint and host regression checks. This verifies software regressions, not all physical vehicle data paths.

## Development status

| Component | Automated checks | Android build & lint | Physical head-unit validation |
| --- | --- | --- | --- |
| Inspector v0.15.0-dev | 298 passed | Passed | Pending |
| Launcher v0.11.0-dev | Host checks and emulator matrix passed | Emulator build passed; release lint not independently verified | Pending |
| Launcher v0.10.0-dev | 159 passed | Passed | Partial |

### Parked head-unit validation — Launcher v0.10.0-dev

| Feature | Observed result |
| --- | --- |
| Installation / launch / landscape layout | Passed on the 1024 × 600 target display; vehicle graphic, speed/RPM gauges, metrics and dock visible. |
| General illumination | Passed; distinguishes general on/off only, not low from high beam. |
| Aggregate opening | Passed; door open/close events reached Launcher. |
| Individual front-door data | Not received; OEM logs show the actual front-door state but Launcher received zero valid positional packets, including after a temporary recipient-list change and reboot. Original configuration restored. |
| Outside temperature | OEM display and startup broadcast observed; no usable reading received by the Launcher in the trial. |
| Vehicle Trip A/B | UI available; passive transport not verified. |
| Speed, RPM, reverse, steering and remaining signals | Physical validation pending or unverified; no fabricated data. |

Earlier Inspector builds were bench-tested on Android 12 (API 31). OEM HOME selection/recovery, longer-running lifecycle tests, camera coexistence and the remaining live signals still require validation. Testing is paused until the next parked session. This project is experimental, not a production driving aid.

## Automated quality gate

GitHub Actions runs both APKs at 1024 × 600 / 240 dpi on Android 10 and 12 emulators. The matrix checks activity lifecycle, navigation, offline sessions, synthetic vision, parked replay isolation and settings persistence. Failed scenarios retain JUnit XML, screenshots and runtime logs. Both matrix jobs must succeed before the independent Inspector and Launcher build, lint, host regression and release workflows can publish an APK.

Use [Android emulator smoke](https://github.com/muratkorayozkan/Vehicortex/actions/workflows/android-emulator-smoke.yml) for a manual test-only run (`release_target: none`) or select an application for a gated development release. A successful emulator run does not establish physical camera, CAN or OEM head-unit compatibility.

## Technology

| Layer | Current / planned technology |
| --- | --- |
| Android | Java, Kotlin (Cortex), Android SDK, Gradle, native Android views and Canvas |
| Computer vision | Java image geometry, projective warp, bounded offline rigid registration; OpenCV/GPU alternatives under evaluation |
| Vehicle data | Offline CAN/OBD-II analysis, timestamped state; verified live CAN/MCU/ESP32 transport planned |
| Integration | Android media sessions, GPS, app widgets; BLE transport deferred |
| Prototyping | Python, MATLAB |

## Roadmap

- [x] Independent Inspector and Launcher APKs with versioned CI releases.
- [x] Digital cockpit, configurable metrics, isolated vehicle graphic demo and GPS/Android media features.
- [x] Offline CAN/OBD analysis, synthetic sessions and bounded offline vision algorithms.
- [x] Validate Launcher installation and initial landscape cockpit layout on the actual head unit.
- [ ] Validate longer-running lifecycle and OEM HOME recovery on the actual head unit.
- [ ] Establish verified, read-only NWD/Hiworld vehicle telemetry and compatible OEM radio/camera integration.
- [ ] Calibrate the actual rear camera and validate motion estimation and historical stitching.
- [ ] Evaluate steering-aware parking guidance and optional multi-camera surround view.
- [ ] Validate Cortex activation and microphone coexistence, then add local speech commands and optional cloud dialogue.
- [ ] Develop optional ESP32/BLE transport.

[Prioritized roadmap](docs/roadmap.md) · [Validation checklist](docs/validation.md) · [Release notes](docs/releases/) · [All development releases](https://github.com/muratkorayozkan/Vehicortex/releases)

## Target hardware

Initial target: 2017 Fiat Egea, aftermarket K2401/NWD Allwinner head unit, reported Android API 29, 1024 × 600 physical display, Hiworld CAN decoder. Bench test environment: Android 12 (API 31). The architecture aims to remain vehicle-independent; supported signals, actual camera coexistence and hardware compatibility must be verified.

## Privacy and safety

This repository is public. Do not commit vehicle captures, vendor APKs, configuration exports, camera images, signing keys or secrets. Launcher GPS journeys are optional and foreground-only; summaries store no raw coordinates. Media authorization is optional and notification contents are not stored or exported.

Historical camera imagery is not a live view. Unknown and stale data must remain distinguishable, and demo state must never be presented as actual vehicle data. Preserve the OEM rear-camera display and factory HOME recovery path. Initial vehicle integration is read-only; no vehicle actuation, firmware modification or safety certification is implied. Do not rely on Vehicortex as a substitute for the instrument cluster or direct observation.

## License

Copyright (c) 2026 Murat Koray Özkan. All rights reserved.

Vehicortex is proprietary software. No open-source license is granted. Third-party components remain subject to their respective licenses. See [LICENSE](LICENSE) for details.
