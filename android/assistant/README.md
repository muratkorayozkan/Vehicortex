# Cortex Assistant

Kotlin Android library used by the Vehicortex Launcher. The initial release uses the existing Java UI architecture. Vosk's native recognition engine is integrated as a dependency; no first-party C++ module is required yet. No audio recording files, cloud traffic or in-vehicle control commands.

## Initial activation

- Tap Assistant to open Cortex. On the first use grant microphone permission via Enable microphone. With permission, a foreground manual session captures only the input level for up to 15 seconds.
- Install the official [vosk-model-small-tr-0.3](https://alphacephei.com/vosk/models) ZIP (approximately 35 MB, Apache-2.0) through Launcher Settings → Cortex → Import Turkish voice model. The app validates a bounded archive and model initialization using app-private, non-backed-up storage. Use only the official archive. Model is not shipped with the APK. Remove it in Settings when desired.
- Hey Cortex is on by default. With permission and a loaded model, keep Launcher Home visible and say “Hey Cortex” / “Hey Korteks” as a standalone phrase. A recognized exact phrase opens the manual microphone panel. No audio is sent outside the device. No trained Cortex-specific wake-word model is included, and Turkish pronunciation recognition is not proven.
- A dedicated Android Assist or Voice Assist key, if delivered to the focused Launcher, can optionally activate the panel. Enable Voice steering key in Settings. The OEM event field displays a recent candidate type, code and long-press value for parked mapping. OEM broadcasts and arbitrary media/volume buttons never trigger the microphone.

## Resource and vehicle tests

1. Fresh install without permission/model: confirm Home setup indicator and no capture. Deny microphone permission; verify usable UI. Grant permission; confirm waveform reacts to actual input and cancels on timeout/back.
2. Import official model and test 30 wake phrases (quiet, fan/radio, engine idle); compare false activations against unrelated speech/music. Repeat with microphone permission denied, model removed, wake disabled, app backgrounded and OEM camera active.
3. Vosk describes typical small models as requiring roughly 300 MB RAM at runtime ([model documentation](https://alphacephei.com/vosk/models)); this is not a measured value for the K2401. Measure APK ABI support, idle and active CPU, RSS/PSS, audio recognition latency and frame rate, e.g. `adb shell dumpsys meminfo com.vehicortex.launcher`, `adb shell top -b -n 1`, `adb shell dumpsys gfxinfo com.vehicortex.launcher`. Compare at least one 10-minute run with wake disabled and enabled. Measure model initialization and p50/p95 activation latency. Record the platform, CPU architecture, RAM and Android version; adjust engine only after observed results.
4. Parked: test dedicated voice key, short/long OEM key observations, media and volume controls, reverse camera latency/ownership, calls and projection. Verify audio released on app switch and that wake is paused when phone projection is reported connected. If audio capture affects factory operation, turn wake off.
5. Verify API 29 and API 31 emulator UI/permission state and Kotlin unit tests with `gradle :assistant:testDebugUnitTest :launcher:assembleDebug :launcher:lintDebug` from android/.

Third-party native libraries: Vosk API (Apache-2.0), JNA (LGPL-2.1-or-later or Apache-2.0). Retain upstream attribution and licenses when distributing dependencies; model has its own Apache-2.0 terms. No model file is committed. Native runtime and physical performance remain unverified.
