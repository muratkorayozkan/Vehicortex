# Vehicortex Launcher

Independent Android APK, package `com.vehicortex.launcher`, [published development prerelease 0.14.0-dev](https://github.com/muratkorayozkan/Vehicortex/releases/tag/launcher-v0.14.0-dev-53335263194-1); [previous development version 0.13.1-dev](../../docs/releases/launcher/0.13.1-dev.md). Inspector remains a separate app.

## Dashboard
- Minimal Cockpit pairs the vehicle and Trip A/B with navigation access and MediaSession playback. The navigation card uses a foreground district/city name and projection connection status; no embedded route. ZLink connection events require parked verification.
- Vehicle-first dashboard: an Egea with selectable silver, blue or graphite body color with light, door, brake and reverse overlays above speed/RPM, dedicated outside-temperature reading, four configurable metric cards (tap for full vehicle data; long press to replace). All vehicle fields are unavailable until measured. GPS can optionally provide labeled speed estimates and foreground direction/position in the navigation card.
- Full vehicle data includes engine/fuel, temperatures, voltage, range, steering, reverse, turbo/load, DPF, TPMS, park sensors, headlight/indicator/brake lights, doors and trunk. Passive state is not parking-gated. Actual CAN/OBD/MCU integration is deferred. Parked demo is strictly separate from live state and never transmits.
- Customize: theme (dark/light/time-of-day), Android media and location permissions, optional Bluetooth status, one Android widget via system picker, idle clock (off by default), and application assignments. FM Radio and Camera are launchable-app shortcuts only. Cortex supports local listening and transcription when a model is installed. OEM reverse view is not touched.
- Compatible Android media sessions require user-enabled notification access. No notification content is stored or exported. Media volume is the Android media stream, not verified MCU volume.
- GPS journeys are explicit, foreground-only; opening another app ends the trip. Local summaries are limited to 50 and store no coordinates. Data can be deleted. No background tracking; internet permission is used for the explicit model download; optional location naming uses Android’s geocoding provider and may depend on connectivity. Unavailable/stale GPS speed is blank.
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

- [Latest 0.14.0-dev CI](https://github.com/muratkorayozkan/Vehicortex/actions/runs/53335263194): 217 Launcher policy checks, 15 Python harness checks, Cortex Kotlin unit tests, APK build/lint, and Android 10/12 landscape UI regressions (1024 × 600) passed. [Published APK and SHA-256 checksum](https://github.com/muratkorayozkan/Vehicortex/releases/tag/launcher-v0.14.0-dev-53335263194-1); physical verification pending.
- Previous [0.13.1-dev CI](https://github.com/muratkorayozkan/Vehicortex/actions/runs/53323530197) passed; [published APK and checksum](https://github.com/muratkorayozkan/Vehicortex/releases/tag/launcher-v0.13.1-dev-53323530197-1).
- Earlier [0.10.0-dev CI](https://github.com/muratkorayozkan/Vehicortex/actions/runs/53170503933): 159 Launcher policy checks passed.
- Parked K2401 head-unit trial: installation and launch, 1024 × 600 layout, illumination and aggregate openings passed. Individual door positions, outside temperature and Trip A/B transport remain unverified. OEM HOME replacement and rollback were not tested. See [OEM investigation](../../docs/oem-integration.md).
- Further vehicle testing is deferred until the next parked session. Unknown signals remain unavailable.

## Build
From `android/`, JDK 17, Gradle 8.9, Android SDK 35:
```sh
gradle :assistant:testDebugUnitTest :launcher:assembleDebug :launcher:lintDebug
```
Independent Actions workflow publishes Launcher prereleases and SHA-256; Inspector is not republished on launcher-only changes. See [architecture](../../docs/architecture.md) and [validation](../../docs/validation.md).

## Cortex and navigation (0.14.0-dev)

- Manual Assistant and dedicated Android Assist/Voice Assist key (default enabled) are the activation paths. An accepted matched, uncancelled key press opens the panel; foreground/focus, existing permission, reverse/call and lifecycle gates remain. Real Hiworld key delivery is still unverified.
- Hey Cortex stays a configurable preference, visibly pending model training. No background or continuous Home microphone capture; no Vosk phrase matcher. TensorFlow Lite and a separate dormant WakeWordEngine adapter are included for future keyword classification. The official Turkish Vosk model is used only for the bounded 15-second panel transcript. No command execution or cloud dialogue.
- Navigation displays a district/locality and city/region instead of raw coordinates. Android Geocoder works off the UI thread using rounded coordinates; estimated network locations are marked approximately. The single in-memory cache expires after ten minutes or significant movement (500 m GPS / 2 km network), and lookups are limited to one outstanding request and 60/120-second cooldowns. It is cleared when leaving foreground/navigation or disabling location naming. The provider can be unavailable or use network services. No street address, persistent location, embedded map, ETA or route data.
- In Navigation, **Location names** is enabled by default and can be disabled independently of GPS direction. Strict GPS speed/trip gates are unchanged; network estimates never feed them.

[0.14.0-dev development notes](../../docs/releases/launcher/0.14.0-dev.md) · [Cortex guide](../assistant/README.md). [Published APK and checksum](https://github.com/muratkorayozkan/Vehicortex/releases/tag/launcher-v0.14.0-dev-53335263194-1). Android CI passed; physical verification remains pending.
