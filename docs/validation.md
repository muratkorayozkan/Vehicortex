# Vehicle integration validation

## Known target (reported / observed)

- Fiat Egea 2017, aftermarket K2401 NWD / Allwinner head unit.
- Reported Android version differs from SDK API 29; API level is the compatibility baseline.
- Hiworld decoder; steering-wheel buttons work with the existing head-unit integration.
- Legacy camera API previously returned 1920×1080 NV21 buffers; a changed buffer is not proof of a current physical frame.
- Rear camera power comes from the reverse lamp. No continuous image is expected outside reverse until the wiring is changed.
- The original reverse view has priority. Previous diagnostic preview was associated with delayed reverse view opening.

## Next parked tests

- [ ] Install the new debug prerelease; check all offline screens and CAN sample import.
- [ ] Export discovery JSON and vendor APK ZIP; confirm files and export log can be opened.
- [ ] Inspect vendor package metadata / user-provided APK export privately before designing vendor integration. An exported component is not enough to establish a supported or accessible interface.
- [ ] Test hardware report save and Android Downloads fallback.
- [ ] Test BLE scan with ESP32 separate from vehicle. Confirm correct advertisement and actual protocol before implementing GATT input.
- [ ] Establish read-only CAN input path and capture format. Do not transmit or probe unknown service methods.
- [ ] Verify steering angle, reverse status, speed, direction, scale and timestamps against independently recorded references.
- [ ] Test the factory camera independently; if an app preview delays its operation, abandon simultaneous camera access until the vendor-supported handoff is understood.
- [ ] After camera power and data path are established, take calibration photos of a measured flat ground target for lens correction and metric BEV.
- [ ] Validate motion estimation and historical stitching offline, with recorded ground truth, then consider supervised stationary and controlled test conditions.
- [ ] Validate optional multi-camera input only after individual camera paths work.

## Explicitly deferred

Live CAN and OBD acquisition, ESP32 GATT protocol, verified steering-angle mapping, actual motion-compensated surround view, metric calibration, multi-camera synchronization, replacing the default launcher, and firmware integration require additional hardware evidence. No guessed CAN decoding, actuator control, CAN transmission, OEM UI interception, privileged service calls or firmware editing are implemented.
