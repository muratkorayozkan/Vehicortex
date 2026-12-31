# Vehicortex

![Vehicortex — automotive intelligence platform](assets/brand/vehicortex-cover.svg)

![License](https://img.shields.io/badge/license-All%20Rights%20Reserved-lightgrey) ![Status](https://img.shields.io/badge/status-research%20%26%20development-blue) ![Target](https://img.shields.io/badge/target-Android-3DDC84) ![Vision](https://img.shields.io/badge/vision-OpenCV-5C3EE8) ![Connectivity](https://img.shields.io/badge/connectivity-CAN%20%7C%20BLE-087E8B)

**The intelligence behind your vehicle.**

Vehicortex is an automotive intelligence platform in development for aftermarket Android head units, combining infotainment, computer vision, and vehicle connectivity.

## Project status

Research and development. The Android development laboratory (0.8.0-dev source) includes hardware discovery, manual camera diagnostics, vendor APK/report export, offline CAN-log analysis, experimental ground-plane and radial lens correction with portable profiles, refined rigid pose matching, historical mosaics with coverage masks, synthetic sequence benchmarks and offline vision reports. The offline cockpit retains synthetic recording, CSV replay and local geometry profiles. The separate Launcher (0.2.0-dev source) provides a digital cockpit, timestamped unknown-by-default vehicle fields, isolated vehicle-graphic demo, optional foreground GPS speed/journey summaries, compatible media sessions, theme and widget settings, editable shortcuts and searchable apps. Live vehicle telemetry remains unverified. The Inspector now has a four-entry home menu and an experimental foreground-only camera viewer. ESP32 integration is currently deferred. It is not a production launcher, real-time surround-view system or compatible firmware.

- [Inspector build and module guide](android/README.md)
- [Launcher build and user guide](android/launcher/README.md)
- [Vehicle validation checklist](docs/validation.md)
- [Prioritized development roadmap](docs/roadmap.md)
- [Development prereleases](https://github.com/muratkorayozkan/Vehicortex/releases)
- [Version-by-version release notes](docs/releases/)

## Planned features

- Custom Android dashboard and launcher
- Rear-camera bird's-eye view (BEV)
- Virtual surround view using motion-compensated historical imagery
- Optional multi-camera surround view
- CAN bus and OBD-II telemetry and diagnostics
- ESP32/BLE connectivity
- Steering-aware parking guidance, subject to signal availability

## Platform architecture

```text
Vehicortex/
  android/
    app/       Inspector APK (com.vehicortex.inspector)
    core/      Pure Java session, CAN and diagnostic logic
    vision/    Pure Java offline image geometry and registration
    launcher/  Independent launcher APK (com.vehicortex.launcher)
    tests/     Offline JVM regression suite
  assets/      Shared branding
  docs/        Roadmap, validation and versioned release notes
```

Inspector depends on the two libraries; there is no runtime service or IPC yet. The launcher uses the separate package `com.vehicortex.launcher` and independent releases. Launcher registers its own optional HOME activity; Inspector does not. Selection is user-controlled and K2401 compatibility remains unverified. See [platform design](docs/architecture.md).

## Proposed technology stack

| Layer | Technology |
| --- | --- |
| Android | Java / Android SDK (current prototype); evaluate Kotlin/Compose for production |
| Computer vision | Java/Android projective warp and bounded offline rigid-motion matching; quantitative validation pending |
| Rendering | OpenGL ES |
| Connectivity | BLE, CAN bus, OBD-II |
| Prototyping | Python, MATLAB |

## Roadmap

- [ ] Complete head-unit identification and verified recovery mechanism (initial hardware report obtained)
- [x] Observe legacy Camera1 preview buffers (live-signal validity / OEM coexistence pending)
- [x] Implement offline projective warp and optional measured rectangle profile (actual camera/lens calibration pending)
- [ ] Calibrate lens and ground-plane dimensions
- [x] Implement bounded translation/yaw matching, pose composition and marked offline historical sequence stitching
- [ ] Validate real motion estimation and automatic historical stitching
- [x] Implement development UI, simulated dashboard and bounded offline processing
- [ ] Measure head-unit runtime latency and validate layout
- [x] Implement offline classic CAN log analysis and standard OBD response candidates
- [ ] Validate live read-only Hiworld/NWD vehicle telemetry
- [ ] ESP32 data transport (deferred)
- [ ] Evaluate optional multi-camera and firmware integration

## Target hardware

Initial validation is planned on a Fiat Egea with an aftermarket Android head unit. Initial NWD/Allwinner hardware and Hiworld decoder observations are documented; camera coexistence and live data compatibility remain unverified. The architecture aims to remain vehicle-independent.

## Privacy

This repository is public. Keep vehicle captures, vendor APKs, configuration exports, camera images and secrets out of commits.

## Safety

Historical camera imagery is not a live view. Unobserved and stale regions must be clearly marked. Preserve the original live rear-camera display and do not rely on this project as a substitute for direct observation. Firmware experiments require verified device compatibility and a recovery path. Initial CAN integration is read-only.

## License

Copyright (c) 2026 Murat Koray Özkan. All rights reserved.

Vehicortex is proprietary software. No open-source license is granted. Third-party components remain subject to their respective licenses. See [LICENSE](LICENSE) for details.

