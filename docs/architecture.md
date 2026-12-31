# Platform architecture

One repository, independently versioned applications. Inspector remains the development and validation APK; Launcher is a separate everyday interface rather than a mode of Inspector.

| Component | Purpose | Status |
| --- | --- | --- |
| `android/app` | Inspector, `com.vehicortex.inspector` | Existing APK |
| `android/core` | Pure Java CAN log, offline session, parking geometry, camera-health helpers | Gradle Java library |
| `android/vision` | Pure Java vision math, registration, profiles and benchmarks | Gradle Java library |
| `android/launcher` | Separate `com.vehicortex.launcher` app | Active Gradle app, initial development APK |
| `android/tests` | Host regression suite across both libraries | Existing test suite |

The historical Inspector math/session classes remain package-private. Shared public vehicle state lives in `com.vehicortex.vehicle` in `android/core`; both applications consume that API but own separate instances. Libraries share code, not camera ownership, session storage or process state. Future IPC must be explicit and access-controlled; no exported control service is introduced here.

Inspector maintains its package ID and data paths. Inspector does not register HOME. Launcher registers HOME/DEFAULT and LAUNCHER intent filters; only the user may select it. No system package or firmware is changed. Launcher must preserve the original OEM reverse screen and native launcher as a recovery path. Release independently only after the relevant tests pass.

See [roadmap](roadmap.md) and [validation](validation.md).

## Shared vehicle state (Launcher 0.3.0-dev / Inspector 0.9.0-dev)

The shared model has explicitly isolated live and demo instances. Each field holds per-source timestamps, typed units and bounded values. Fresh inputs resolve by CAN → MCU → OBD → GPS precedence; stale values are unavailable (1.5 s for lamp/indicator/brake/reverse, 5 s otherwise). Inspector uses a demo-only snapshot after its existing replay freshness gate; Launcher uses distinct live and demo state. GPS clearing preserves other sources. GPS may populate speed only; no CAN/OBD/MCU decoder or write path is attached. The schematic consumes passive lamp/door/reverse readings (no park restriction on passive status); commands are not exposed. GPS collection is foreground-only and optional, independent of the future vehicle transport; trip history stores summary only. Media authorization uses Android's user-controlled notification access, not OEM privileges. No Inspector IPC or raw capture sharing.
