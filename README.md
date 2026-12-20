# Inkroom · Phase 0 candidate

Private, proprietary Android project. Both APKs open **Settings → About device**. This is a temporary writing and diagnostics build. No document library or persistent editor is included. The seven review screens in [design/Inkroom-Review.html](design/Inkroom-Review.html) are illustrative. Open locally in a browser, then switch views with the top bar or arrow keys. Android Studio has corresponding Compose layout studies in core/ui/src/debug/java/TabletPreviews.kt.

## Try the builds

- **Local** (API 23+) collects pen signals and frame timings on the device. The merged APK has no Internet permission. No ML Kit dependency.
- **Lab** (API 26+) installs separately with a .lab application ID suffix. Adds the ML Kit Prompt availability check and English handwriting trials. Installing this variant opts into Google SDKs which may send usage and performance metrics. Model download needs Wi-Fi. No API key or cloud generation is used. See [Google's SDK terms](https://developers.google.com/ml-kit/terms).
- Both builds are debug-signed. Use only for private testing. They use the same disposable debug certificate for this build. Future builds on another machine can require uninstalling the old debug app. The signing key is excluded.
- Follow [DEVICE_TEST.md](DEVICE_TEST.md). The app never retains pad samples after the session. Changing layout or leaving diagnostics can clear the pad and trial scores. Do not put personal notes or real signatures in it.

## Build and verify

Use JDK 17, Android SDK Platform 36, build-tools 35.0.0 and ANDROID_HOME. First build needs Google Maven and Maven Central. The wrapper verifies Gradle 8.13 by SHA-256.

```sh
./gradlew ktlintCheck test :app:lintLocalDebug :app:lintLabDebug :app:assembleDebug :app:runtimeInventory
python3 tools/licenses.py
python3 tools/verify_apks.py
python3 -m pip install -r spikes/pdf/requirements.txt
python3 spikes/pdf/roundtrip.py
python3 spikes/pdf/forms.py
```

Use Python 3.12 on Linux in a virtual environment for the isolated host PDF tests. Run ./gradlew ktlintFormat to apply Kotlin formatting. In Android Studio, select app/localDebug or app/labDebug. Change productName in gradle.properties to an alphanumeric name before shipping to derive both launcher label and app ID. Changing a published app ID would create a different app.

| Output | Local path |
|---|---|
| Local | app/build/outputs/apk/local/debug/app-local-debug.apk |
| Lab | app/build/outputs/apk/lab/debug/app-lab-debug.apk |
| Lint | app/build/reports/ |
| Unit test XML | core/recognition/build/test-results/ and feature/settings/build/test-results/ |
| PDF spike | spikes/pdf/result.json |

The Actions workflow is ready for a private repository. It uploads both debug APKs, lint, test results and the runtime inventory under inkroom-debug for seven days. No remote was configured. The local source archive includes a Git bundle for history. To restore a working checkout with history, run `git clone Inkroom-history.bundle Inkroom-work` from the extracted directory.

## Module boundaries

app wires build variants. core:ui owns Material 3 tokens and design studies. core:ink draws pressure strokes and passes sampled coordinates to core:recognition contracts. feature:settings owns device readouts and the trial UI. core:pdf, core:data, core:ai, feature:library, feature:editor, feature:signing, feature:audio and feature:search are buildable module shells reserved for the agreed phases.

Consult [PLAN.md](PLAN.md), [DECISIONS.md](DECISIONS.md), [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md) and [CHANGELOG.md](CHANGELOG.md). The product specification is preserved in [SPEC.md](SPEC.md).
