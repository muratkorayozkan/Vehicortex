# Release notes
For each Android version, add a Markdown file named exactly `<versionName>.md` here before publishing (for example, `0.5.0-dev.md`). Update `versionName` and `versionCode` in `android/app/build.gradle` when preparing a new version. The Android Inspector workflow checks the version and note file, derives the APK filename and release tag from it, and adds actual automated validation results to the published description.

Describe user-visible changes relative to the preceding version. List only implemented changes and verified results; leave physical-device or vehicle testing marked as pending when it has not been performed. Do not include phone brand/model, private device identifiers, raw vehicle captures, credentials, or vendor APKs. Use Android version/API, display and measured environment details instead.

Suggested sections:

- **Added** — new capabilities
- **Changed / Fixed** — improvements and resolved issues
- **Validation** — device-specific or other results, when verified
- **Known limitations** — remaining problems and safety restrictions

Launcher uses independent versionCode/versionName in `android/launcher/build.gradle` and notes in `launcher/<versionName>.md`. Its independent workflow publishes only the Launcher APK and SHA-256.

Existing releases keep their own descriptions and assets. Workflow-only or Android README changes run verification without publishing another APK.
