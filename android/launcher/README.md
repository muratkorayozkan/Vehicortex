# Vehicortex Launcher

Independent Android APK, package `com.vehicortex.launcher`, development version 0.10.0-dev. Inspector remains a separate app.

## Dashboard
- Vehicle-first dashboard: an original Egea-inspired dynamic schematic above speed/RPM, dedicated outside-temperature reading, four configurable metric cards (tap for full vehicle data; long press to replace). All vehicle fields are unavailable until measured. GPS can optionally provide labeled speed estimates only.
- Full vehicle data includes engine/fuel, temperatures, voltage, range, steering, reverse, turbo/load, DPF, TPMS, park sensors, headlight/indicator/brake lights, doors and trunk. Passive state is not parking-gated. Actual CAN/OBD/MCU integration is deferred. Parked demo is strictly separate from live state and never transmits.
- Customize: theme (dark/light/time-of-day), Android media and location permissions, optional Bluetooth status, one Android widget via system picker, idle clock (off by default), and application assignments. FM Radio and Camera are launchable-app shortcuts only. Assistant remains empty. OEM reverse view is not touched.
- Compatible Android media sessions require user-enabled notification access. No notification content is stored or exported. Media volume is the Android media stream, not verified MCU volume.
- GPS journeys are explicit, foreground-only; opening another app ends the trip. Local summaries are limited to 50 and store no coordinates. Data can be deleted. No background tracking; no internet permission. Unavailable/stale GPS speed is blank.
- Default home app opens the Android system picker, not an automatic replacement. First test as a regular app; restore OEM Home before uninstalling. System widget picker and OEM app support depend on firmware.

## 0.3.0-dev additions
- System/English/Turkish UI preference, display scale and three schematic body colors; unknown signal outlines versus known off/on. Android-owned UI can retain the system language.
- Three local saved destinations open maps search via the chosen compatible app or system chooser. No embedded map or maneuver/ETA integration yet.
- Numeric journey history totals and explicit CSV export (no coordinates); older text summaries retained without conversion.
- Shared pure Java vehicle API in core, independent live/demo instances and per-source freshness. No live vehicle transport.

## 0.9.0-dev additions
- Compact bottom icon dock: dedicated Navigation and Media pages preserve settings, saved destinations and controls; Radio and Camera remain shortcuts.
- Read-only K2401/Hiworld OEM adapter for illumination, aggregate openings, individual front doors and reverse events; observed steering-key diagnostics never re-dispatch keys. Actual non-privileged APK receive/read access is pending physical validation. Unverified signals remain unknown. Disable OEM display data in settings. See [OEM integration](../../docs/oem-integration.md).

## 0.10.0-dev additions
- Eight-icon dock remains; Phone/Favorite tiles removed. Animated front-door illustration remains display-only; OEM package routing and valid positional packet count are visible for diagnostics. Direct packet delivery still requires parked validation.
- Outside temperature accepts explicit OEM Celsius/Fahrenheit status text; display expires after five minutes. Initial and updated readings require head-unit verification.
- Independent vehicle Trip A/B fields for distance, average fuel consumption, average speed and elapsed time; a user-initiated factory-menu shortcut where supported. Unknown values stay unavailable until a passive data source is verified. No trip resets or vehicle commands.

## Build
From `android/`, JDK 17, Gradle 8.9, Android SDK 35:
```sh
gradle :launcher:assembleDebug :launcher:lintDebug
```
Independent Actions workflow publishes Launcher prereleases and SHA-256; Inspector is not republished on launcher-only changes. See [architecture](../../docs/architecture.md) and [validation](../../docs/validation.md).
