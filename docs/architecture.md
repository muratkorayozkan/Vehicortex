# Platform architecture

One repository, independently versioned applications. Inspector remains the development and validation APK; Launcher will be a separate everyday interface rather than a mode of Inspector.

| Component | Purpose | Status |
| --- | --- | --- |
| `android/app` | Inspector, `com.vehicortex.inspector` | Existing APK |
| `android/core` | Pure Java CAN log, offline session, parking geometry, camera-health helpers | Gradle Java library |
| `android/vision` | Pure Java vision math, registration, profiles and benchmarks | Gradle Java library |
| `android/launcher` | Separate `com.vehicortex.launcher` app | Active Gradle app, initial development APK |
| `android/tests` | Host regression suite across both libraries | Existing test suite |

The libraries currently retain package-private classes in the historical Inspector namespace to avoid breaking the validated prototype. They compile independently; a stable public API/namespace will be designed before Launcher consumes them. Libraries share code, not camera ownership, session storage or process state. Future IPC must be explicit and access-controlled; no exported control service is introduced here.

Inspector maintains its package ID and data paths. Inspector does not register HOME. Launcher registers HOME/DEFAULT and LAUNCHER intent filters; only the user may select it. No system package or firmware is changed. Launcher must preserve the original OEM reverse screen and native launcher as a recovery path. Release independently only after the relevant tests pass.

See [roadmap](roadmap.md) and [validation](validation.md).
