# Vehicortex

![Vehicortex — automotive intelligence platform](assets/brand/vehicortex-cover.svg)

![License](https://img.shields.io/badge/license-All%20Rights%20Reserved-lightgrey) ![Status](https://img.shields.io/badge/status-research%20%26%20development-blue) ![Target](https://img.shields.io/badge/target-Android-3DDC84) ![Vision](https://img.shields.io/badge/vision-OpenCV-5C3EE8) ![Connectivity](https://img.shields.io/badge/connectivity-CAN%20%7C%20BLE-087E8B)

**The intelligence behind your vehicle.**

Vehicortex is an automotive intelligence platform in development for aftermarket Android head units, combining infotainment, computer vision, and vehicle connectivity.

## Project status

Early research and architecture definition. No working release or compatible firmware is available yet.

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
| Android | Kotlin, Jetpack Compose |
| Computer vision | OpenCV, C++, Android NDK/JNI |
| Rendering | OpenGL ES |
| Connectivity | BLE, CAN bus, OBD-II |
| Prototyping | Python, MATLAB |

## Roadmap

- [ ] Identify head-unit SoC, Android build, MCU and recovery mechanism
- [ ] Determine camera interface and Android frame access
- [ ] Calibrate rear camera and prototype bird's-eye view offline
- [ ] Implement motion estimation and historical image stitching
- [ ] Integrate Android UI and measure latency
- [ ] Validate read-only vehicle telemetry
- [ ] Evaluate optional multi-camera and firmware integration

## Target hardware

Initial validation is planned on a Fiat Egea with an aftermarket Android head unit. Exact head-unit specifications and camera compatibility are pending investigation. The architecture aims to remain vehicle-independent.

## Safety

Historical camera imagery is not a live view. Unobserved and stale regions must be clearly marked. Preserve the original live rear-camera display and do not rely on this project as a substitute for direct observation. Firmware experiments require verified device compatibility and a recovery path. Initial CAN integration is read-only.

## License

Copyright (c) 2026 Murat Koray Özkan. All rights reserved.

Vehicortex is proprietary software. No open-source license is granted. Third-party components remain subject to their respective licenses. See [LICENSE](LICENSE) for details.
