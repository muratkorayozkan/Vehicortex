# Vehicortex

![Vehicortex — automotive intelligence platform](assets/brand/vehicortex-cover.svg)

![License](https://img.shields.io/badge/license-All%20Rights%20Reserved-lightgrey) ![Status](https://img.shields.io/badge/status-research%20%26%20development-blue) ![Target](https://img.shields.io/badge/target-Android-3DDC84) ![Vision](https://img.shields.io/badge/vision-OpenCV-5C3EE8) ![Connectivity](https://img.shields.io/badge/connectivity-CAN%20%7C%20BLE-087E8B)

**The intelligence behind your vehicle.**

Vehicortex is an automotive intelligence platform in development for aftermarket Android head units, combining infotainment, computer vision, and vehicle connectivity.

## Project status

Research and development. The Android development laboratory (0.3.1-dev source) includes hardware discovery, manual camera diagnostics, vendor APK/report export, offline CAN-log analysis, photo perspective/historical-tile experiments, BLE discovery and a simulated dashboard. It is not a production launcher or compatible firmware.

- [Android build and module guide](android/README.md)
- [Vehicle validation checklist](docs/validation.md)
- [Development prereleases](https://github.com/muratkorayozkan/Vehicortex/releases)

## Planned features

- Custom Android dashboard and launcher
- Rear-camera bird's-eye view (BEV)
- Virtual surround view using motion-compensated historical imagery
- Optional multi-camera surround view
- CAN bus and OBD-II telemetry and diagnostics
- ESP32/BLE connectivity
- Steering-aware parking guidance, subject to signal availability

## Proposed architecture

```mermaid
flowchart LR
    Camera[Rear camera] --> Vision[Vision engine]
    CAN[Vehicle CAN / OBD-II] --> Link[Vehicle interface]
    BLE[ESP32 / BLE] --> Link
    Link --> Vision
    Vision --> UI[Android dashboard]
    Link --> UI
```

## Proposed technology stack

| Layer | Technology |
| --- | --- |
| Android | Java / Android SDK (current prototype); evaluate Kotlin/Compose for production |
| Computer vision | Java/Android matrix warp and offline translation experiment; OpenCV, C++, NDK/JNI planned |
| Rendering | OpenGL ES |
| Connectivity | BLE, CAN bus, OBD-II |
| Prototyping | Python, MATLAB |

## Roadmap

- [ ] Complete head-unit identification and verified recovery mechanism (initial hardware report obtained)
- [x] Observe legacy Camera1 preview buffers (live-signal validity / OEM coexistence pending)
- [x] Prototype offline perspective warp, without metric calibration
- [ ] Calibrate lens and ground-plane dimensions
- [x] Prototype bounded offline translation estimation and manually aligned history tiles
- [ ] Validate real motion estimation and automatic historical stitching
- [ ] Integrate Android UI and measure latency
- [x] Implement offline classic CAN log analysis and standard OBD response candidates
- [ ] Validate live read-only vehicle telemetry and ESP32 data transport
- [ ] Evaluate optional multi-camera and firmware integration

## Target hardware

Initial validation is planned on a Fiat Egea with an aftermarket Android head unit. Initial NWD/Allwinner hardware and Hiworld decoder observations are documented; camera coexistence and live data compatibility remain unverified. The architecture aims to remain vehicle-independent.

## Safety

Historical camera imagery is not a live view. Unobserved and stale regions must be clearly marked. Preserve the original live rear-camera display and do not rely on this project as a substitute for direct observation. Firmware experiments require verified device compatibility and a recovery path. Initial CAN integration is read-only.

## License

Copyright (c) 2026 Murat Koray Özkan. All rights reserved.

Vehicortex is proprietary software. No open-source license is granted. Third-party components remain subject to their respective licenses. See [LICENSE](LICENSE) for details.

