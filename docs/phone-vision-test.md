# First physical-camera validation: Android 12 (API 31)

The first physical vision dataset will use the phone camera on a stationary indoor flat surface, not the Fiat Egea and not the OEM reverse-camera interface. Vehicortex imports files; use the phone's own camera application to take photos. Simulated 1024×600 layout testing and physical-camera validation are distinct tests. Keep original files and reports private.

## 1. Establish the reference geometry

- Choose a textured, matte, flat floor with a measured rectangular target at least 1×1 m (both dimensions must be between 1 and 6 m in measured mode). Mark its four corners and several independent check points; record their measured coordinates and distances. Avoid people, vehicles, moving objects and reflective surfaces.
- Fix the phone in a stable holder; keep the same rear lens, 1× zoom, height, tilt, orientation, crop and image resolution. Do not hand-hold a moving phone for ground-truth motion. Use a safe floor/table jig and tape measure or a marked scale; do not mount overhead without a secure support.
- Capture an upright checkerboard photo spanning the field of view. In Lens Lab, mark four fit and two independent holdout lines, fit and correct, then save the lens profile and its backup. Inspect a second checkerboard photograph corrected with the saved profile. A single straight-line residual is not full intrinsic calibration.
- If using lens correction, apply exactly the same saved lens model and crop to **every** sequence image, including the representative photograph. Save the corrected copies with distinct zero-padded chronological names (`001.png` through `005.png`) in a local test folder. Never mix corrected and raw images. The original images remain unchanged. Confirm photos appear upright in Vision Lab; normalize orientation externally if the camera stored rotation metadata.

## 2. Small, independently measured movement sequence

Prepare 5 stills with high overlap (initially aim for 75–90%) from the same phone lens and mounting. Mark reference positions and heading before shooting. Keep height and tilt constant. Start with pure translation of roughly 5–15 cm per step and a separate short sequence with small yaw (2–5°), rather than combining complex motions immediately. Include a return-to-start sequence to expose accumulated drift. Record actual movement independently in a table, not from the app estimates.

| Frame | Reference X (cm) | Reference Y (cm) | Reference heading (°) | Notes |
| --- | --- | --- | --- | --- |
| 001 | 0 | 0 | 0 | Anchor |
| 002 | | | | |
| 003 | | | | |
| 004 | | | | |
| 005 | | | | |

Establish coordinate signs for the BEV before comparisons (image X right, Y down; positive rotation clockwise). If the camera setup cannot be held stable or the physical displacement cannot be measured, label that sequence exploratory rather than a quantitatively verified dataset.

## 3. Vehicortex test

1. Run **Offline vision → Demo sequence** at 1024×600; inspect accepted frames, cumulative synthetic errors and mask. Save the vision report. This is a software control, not a camera result.
2. Open the representative real photo, mark target corners TL → TR → BR → BL, enter measured dimensions and Warp. Save the ground profile and backup. Compare distances of the *independent* check points in the warped image against physical measurements (nominal 80 px/m). Four selected corners alone do not validate scale or perspective.
3. Choose **Stitch sequence**, select 2–5 initially, up to 12 named photographs all from the identical camera/crop. Compare estimated relative and cumulative pose to independently measured reference. Stop rather than manually forcing an uncertain match into the validation dataset.
4. Inspect newest-overlap precedence and **Coverage mask**. Teal represents the latest footprint, amber older footprints, grid unknown. A footprint is not verified visibility; the mask percentage is of a fitted display square, not a physical area measurement.
5. From **Vision report**, save the results to Downloads and save both history image and mask PNG. Record the per-frame decode, warp and match timings, total time, accepted/rejected frames and drift. Repeat with an intentionally unrelated or insufficient-overlap image to check rejection. Do not claim real-time operation from still-image timings.

## Initial engineering acceptance (proposed, not measured)

- Independent measured ground-check points: report absolute distance error in cm; use 5 cm as the initial bench target, not a safety tolerance.
- Small-motion set: compare full-scale pixel estimates against measured coordinates using verified 80 px/m scale; initial targets cumulative translation error ≤5 cm and yaw error ≤2°, with no forced acceptance. Assess all steps, not just the last frame.
- Unrelated/low-overlap challenges must not be automatically added when registration is rejected. Unknown areas must remain visibly distinct. Record false rejections too.
- Record phone elapsed times and any memory/thermal symptoms; choose latency targets only after the baseline. Repeat on the actual K2401 later with its own physical camera and OEM camera coexistence checks.

No automatic vehicle control, live acquisition, parking aid, or production 360° validation is implied by success on this dataset.

### Inspector 0.9.0-dev — held-out ground reference measurements

After fitting the measured rectangle, select Ground check. Tap three or more independently measured, distinct interior reference marks (maximum 12); enter physical X (right) and Y (down) from the rectangle's top-left in metres. Choose Check result and export Vision report. Record RMS and maximum millimetre error. Do not use fitted corners or estimate reference coordinates from the image; compare separately for raw and corrected same-camera images. This is a measured test, not a calibration certificate.
