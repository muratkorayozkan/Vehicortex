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

Launcher → Media source: after user grants the existing notification/media access, a candidate OEM radio session is marked when a recognized vendor package has a radio-related name segment. Title/artist remain session-supplied; no frequency parsing or tuner commands. Missing data remain missing. The source model accepts OEM readings in future, but no production path populates them.

## Parked validation (target hardware)
1. Export the compact summary and compare known installed package names and versions. Check unknown profile on non-OEM Android.
2. Run stock radio; inspect exposed MediaSession title/artist and source selection without issuing any proprietary commands. Verify ordinary media still behaves normally.
3. Baseline factory reverse-camera startup and availability. Do not change its power, priorities or factory settings for this test.
4. Correlate passive signal observations with independently measured states. Only implement a live provider after source, units, timing, permission and validity are verified.
5. Repeat unknown/stale behavior and foreground lifecycle tests. Never infer vehicle movement or authorize actuation from unverified or missing readings.

No root, CAN writes, guessed proprietary protocols, or direct OEM camera interception.
