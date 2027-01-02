# Vehicortex Launcher

Independent Android APK, package `com.vehicortex.launcher`, source version 0.13.1-dev; [previous verified release 0.13.0-dev](https://github.com/muratkorayozkan/Vehicortex/releases/tag/launcher-v0.13.0-dev-53318940247-1). Inspector remains a separate app.

## Dashboard
- Minimal Cockpit pairs the vehicle and Trip A/B with navigation access and MediaSession playback. The navigation card uses the foreground GPS fix and projection connection status; no embedded route. ZLink connection events require parked verification.
- Vehicle-first dashboard: an Egea with selectable silver, blue or graphite body color with light, door, brake and reverse overlays above speed/RPM, dedicated outside-temperature reading, four configurable metric cards (tap for full vehicle data; long press to replace). All vehicle fields are unavailable until measured. GPS can optionally provide labeled speed estimates and foreground direction/position in the navigation card.
- Full vehicle data includes engine/fuel, temperatures, voltage, range, steering, reverse, turbo/load, DPF, TPMS, park sensors, headlight/indicator/brake lights, doors and trunk. Passive state is not parking-gated. Actual CAN/OBD/MCU integration is deferred. Parked demo is strictly separate from live state and never transmits.
- Customize: theme (dark/light/time-of-day), Android media and location permissions, optional Bluetooth status, one Android widget via system picker, idle clock (off by default), and application assignments. FM Radio and Camera are launchable-app shortcuts only. Cortex supports local listening and transcription when a model is installed. OEM reverse view is not touched.
- Compatible Android media sessions require user-enabled notification access. No notification content is stored or exported. Media volume is the Android media stream, not verified MCU volume.
- GPS journeys are explicit, foreground-only; opening another app ends the trip. Local summaries are limited to 50 and store no coordinates. Data can be deleted. No background tracking; internet permission is used for the explicit model download. Unavailable/stale GPS speed is blank.
- Default home app opens the Android system picker, not an automatic replacement. First test as a regular app; restore OEM Home before uninstalling. System widget picker and OEM app support depend on firmware.

## 0.3.0-dev additions
- System/English/Turkish UI preference, display scale and three schematic body colors; unknown signal outlines versus known off/on. Android-owned UI can retain the system language.
- Three local saved destinations open maps search via the chosen compatible app or system chooser. No embedded map or maneuver/ETA integration yet.
- Numeric journey history totals and explicit CSV export (no coordinates); older text summaries retained without conversion.
- Shared pure Java vehicle API in core, independent live/demo instances and per-source freshness. No live vehicle transport.

## 0.9.0-dev additions
- Compact bottom icon dock: dedicated Navigation and Media pages preserve settings, saved destinations and controls; Radio and Camera remain shortcuts.
- Read-only K2401/Hiworld OEM adapter for illumination, aggregate openings, individual front doors and reverse events; observed steering-key diagnostics never re-dispatch keys. Non-privileged APK reception of general illumination and aggregate openings was verified on the target; positional door, reverse and steering-key reception remain unverified. Unverified signals remain unknown. Disable OEM display data in settings. See [OEM integration](../../docs/oem-integration.md).

## 0.10.0-dev additions
- Eight-icon dock remains; Phone/Favorite tiles removed. Animated front-door illustration remains display-only; OEM package routing and valid positional packet count are visible for diagnostics. No valid positional packet arrived in the parked test, including after a temporary recipient-list change and reboot; the OEM configuration was restored.
- Outside temperature accepts explicit OEM Celsius/Fahrenheit status text; display expires after five minutes. An OEM temperature and its startup broadcast were observed, but no usable outside-temperature sample reached the running app in the trial.
- Independent vehicle Trip A/B fields for distance, average fuel consumption, average speed and elapsed time; a user-initiated factory-menu shortcut where supported. Unknown values stay unavailable until a passive data source is verified. No trip resets or vehicle commands.

## Validation status

- [Latest CI run](https://github.com/muratkorayozkan/Vehicortex/actions/runs/53318940247): 179 Launcher policy checks, Cortex Kotlin unit tests, APK build/lint, and Android 10/12 landscape UI regressions (1024 × 600) passed. [Published APK and checksum](https://github.com/muratkorayozkan/Vehicortex/releases/tag/launcher-v0.13.0-dev-53318940247-1).
- Earlier [0.10.0-dev CI](https://github.com/muratkorayozkan/Vehicortex/actions/runs/53170503933): 159 Launcher policy checks passed.
- Parked K2401 head-unit trial: installation and launch, 1024 × 600 layout, illumination and aggregate openings passed. Individual door positions, outside temperature and Trip A/B transport remain unverified. OEM HOME replacement and rollback were not tested. See [OEM investigation](../../docs/oem-integration.md).
- Further vehicle testing is deferred until the next parked session. Unknown signals remain unavailable.

## Build
From `android/`, JDK 17, Gradle 8.9, Android SDK 35:
```sh
gradle :assistant:testDebugUnitTest :launcher:assembleDebug :launcher:lintDebug
```
Independent Actions workflow publishes Launcher prereleases and SHA-256; Inspector is not republished on launcher-only changes. See [architecture](../../docs/architecture.md) and [validation](../../docs/validation.md).

## Cortex and navigation (0.13.1-dev)

The Assistant dock opens a focused listening panel with actual microphone level, explicit permission and pinned microphone/cancel controls. The normal dock is hidden until exiting Cortex, so controls remain reachable at short landscape heights. Optional local wake-word activation defaults on and depends on an installed Turkish speech model and granted microphone permission. Wake is limited to visible Home and paused during reported projection/calls/reversing. No voice commands or AI dialogue in this development step. See the [Cortex module guide](../assistant/README.md).

The single model action downloads the official Turkish model explicitly; Choose ZIP in the same dialog preserves manual import. With the model installed, the 15-second panel displays bounded local speech transcription without executing commands. The dedicated Android voice key defaults on; saved choices are preserved. Version 0.13.1-dev adds permission-aware satellite/network position fallback and bounded last-known fixes (foreground only). Network estimates are marked approximate and never feed speed, heading or journeys. Direction still requires fresh motion-derived GPS; no geocoder, map tiles, ETA or route service. See [development notes](../../docs/releases/launcher/0.13.1-dev.md).

[0.13.1-dev notes](../../docs/releases/launcher/0.13.1-dev.md) · Android CI is required for APK publication; physical verification remains pending.
