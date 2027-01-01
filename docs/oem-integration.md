# OEM integration — research and validation

Target: aftermarket NWD K2401 / Allwinner, reported Android 10 (API 29), 1024×600, Hiworld decoder, Fiat Egea 2017. No assumption that an NWD package name identifies a precise firmware or that the decoder exposes raw CAN.

## Reference projects (research only)

| Reference | Relevance | Boundary |
| --- | --- | --- |
| [KlikDash](https://github.com/ashafizullah/klikdash) | NWD K2401 launcher | No root or factory HOME override |
| [Open Car Launcher](https://github.com/Breakeridis/open-car-launcher) | K2401P Android MediaSession radio metadata | Different hardware; use public Android APIs only |
| [Radio+](https://github.com/edman01/radio-plus-open) | OEM radio services | Do not bind or invoke proprietary services |
| [Helm](https://github.com/Joshumpa/helm) | Different Allwinner vendor stack | No imported GPL code or assumed compatibility |
| [Hiworld custom CANBox](https://github.com/latonita/hiworld-custom-canbox) | Decoder families and serial protocol differences | Different vehicle; no guessed Fiat commands |
| [Racelogic Fiat Tipo data list](https://www.racelogic.co.uk/_downloads/vbox/Vehicles/Other/Docs/Fiat-Tipo%202015-.pdf) | Candidate steering and wheel signals | Not a verified decoder map |
| [cantools](https://github.com/cantools/cantools), [SavvyCAN](https://github.com/collin80/SavvyCAN) | Offline log analysis | No transmit or vehicle commands |
| [OpenCV](https://github.com/opencv/opencv), [AVM](https://github.com/xixu-me/AVM) | Calibration and vision research | No copied code in this package |

No third-party source code or assets imported; verify license obligations separately before reuse.

## Current behavior

Inspector → Modules → Vehicle explorer: scan visible package metadata. A candidate profile and role hints are shown above the inventory. **Save compact OEM summary** exports a limited set (up to 100 matching packages, classified by namespace with an explicit truncation flag) of software names, versions and candidate roles; it excludes unique identifiers, paths and event contents. Android package visibility can hide relevant packages. This summary is local, explicitly exported by the user. Full JSON discovery schema 4 includes the summary.

Launcher → Media source: after user grants the existing notification/media access, a candidate OEM radio session is marked when a recognized vendor package has a radio-related name segment. Title/artist remain session-supplied; no frequency parsing or tuner commands. Missing data remain missing. Launcher 0.9.0-dev adds the read-only K2401 adapter described below.

## Parked validation (target hardware)
1. Export the compact summary and compare known installed package names and versions. Check unknown profile on non-OEM Android.
2. Run stock radio; inspect exposed MediaSession title/artist and source selection without issuing any proprietary commands. Verify ordinary media still behaves normally.
3. Baseline factory reverse-camera startup and availability. Do not change its power, priorities or factory settings for this test.
4. Correlate passive signal observations with independently measured states. Verify the experimental adapter receives the same events in an ordinary, non-privileged APK.
5. Repeat unknown/stale behavior and foreground lifecycle tests. Never infer vehicle movement or authorize actuation from unverified or missing readings.

No root, CAN writes, guessed proprietary protocols, or direct OEM camera interception.


## K2401 / Hiworld parked trials — 2027-01-01

ADB observations on the target established the following **Android OEM interface**, not CAN arbitration IDs:

| Input | Mapping | Validation boundary |
| --- | --- | --- |
| `com.android.action.ACTION_BACKCAR_STATE_CHANGE` | `extra_check_from=1`, `extra_back_state=0/1` | Engaged/neutral events observed; OEM camera keeps priority. |
| `com.nwd.ACTION_ILL_STATE_CHANGE` and `Settings.System: high_beam_state` | General illumination only | Both short and long beam tests produced the shared state; do not infer low/high beam. |
| `com.nwd.ACTION_CAN_DOOR_STATE_CHANGE` and `can_door_show_state` | Aggregate opening | All four doors and trunk caused events; aggregate is not a positional bitmap. |
| `com.nwd.can.action_data4_out` / `extra_data4_out` byte array | Type byte at offset 1 = 3, opening flags at offset 2; FL 0x80, FR 0x40 | OEM receiver format inspected; front positions correlate with OEM log observations. Remaining bits 0x3c grouped; no individual rear/trunk/hood indication until repeated physical tests. |
| `com.nwd.action.ACTION_KEY_VALUE` | Short key type 2: 0x0e volume up, 0x0f down, 0x06 previous, 0x05 next, 0x02 mute | Codes observed in OEM logs; actual third-party extra delivery still pending. Never re-dispatch or duplicate OEM keys. |

Adapter auto-detects the two system packages `com.nwd.can.setting` and `com.nwd.backcar`; disable in Launcher settings. Settings values are OEM cached reports read in the foreground, not proof of a live CAN heartbeat. The receiver accepts only the listed actions, uses strict typed values and bounded door packets; event-only readings expire. Unauthenticated OEM broadcasts are display-only. Unknown remains unknown; no control outputs, root, permission bypass or proprietary service calls. The OEM screen automatically opens during reverse and the Inspector cannot show the camera concurrently; no camera ownership override is attempted.

### Next physical validation
- Test with Launcher as a regular app (1024×600, parked): open/close each front door separately, both together; open other doors/trunk and confirm only aggregate warning. Verify hold time and unknown state after timeout.
- Toggle illumination; confirm general light marker, no low/high beam distinction. Check OEM settings read access in the actual APK.
- Test reverse enter/exit and stock camera priority; verify normal return. Try all five steering keys and confirm OEM media actions are not duplicated.
- Verify the eight-icon bottom dock, Navigation/Media pages, and radio/camera app assignments.
- Signals, brake, speed, RPM and steering angle are unverified and remain unavailable absent another valid source.

### Parked verification and candidate data paths (0.10.0-dev)

- Physical front-door activity was independently observed in OEM logs as FL/FR; Launcher received aggregate open/close events but zero valid positional packets. The OEM `can_send_info_package_name` setting contained two factory app recipients. With explicit owner approval, Vehicortex was temporarily appended while preserving both OEM recipients. Repeated parked door cycles with that configuration, including after a full head-unit reboot, still yielded zero valid positional packets. The original recipient setting was restored and verified. This does not prove which internal OEM transport carries position data. Do not automatically modify the setting or claim a working per-door feed.
- The OEM outside-temperature sender uses `com.nwd.android.ACTION_STATUSBAR_STRING` with `extra_string`, sent on change. The documented parser accepts explicit Celsius/Fahrenheit units, rejects unrelated text, the vendor sentinel and out-of-range values, and expires the OEM sample after five minutes. The head unit displayed a temperature and emitted the status-bar broadcast at startup; Launcher was opened later and had no usable reading during the trial. Initial delivery and on-change reception remain unverified in the APK; do not substitute weather or processor readings.
- The OEM driving-data menu exposes Trip A/B distance, average consumption, average speed and elapsed time. The menu can omit fields (not equivalent to zero). No verified external trip broadcast or readable settings value was observed; the UI uses unavailable placeholders and a factory-menu shortcut until a passive source is confirmed. Do not poll proprietary private services, scrape the UI, or reset the vehicle trip counters.

### Validation outcome and next investigation

- Launcher 0.10.0-dev installed and launched successfully on the 1024 × 600 target display. The compact vehicle-first dashboard, gauges, metric cards and eight-icon dock were visible. General illumination and aggregate door events were received.
- The controlled recipient-list experiment did not establish positional transport. Inspect the OEM sender/receiver mechanism and validate a documented or otherwise authorized passive data interface before another vehicle trial. The diagnostic route label also needs exact list-token matching rather than comparing the entire comma-separated list.
- Further parked physical testing is deferred. No raw vehicle logs, OEM software, private measurements or configuration exports are included in the public repository.
