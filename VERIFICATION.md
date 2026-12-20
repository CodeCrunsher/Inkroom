# Local verification · Inkroom 0.5 private preview

20 December 2026. These are local test results. No user GitHub repository was contacted, no CI run was launched, and no device or provider was available.

## Executed

- Native Android framework rendering with Robolectric on API 34, 1280 × 850 mdpi, plus synthetic MotionEvents. Each edition runs 11 tests. The suite covers rendering the activity and opening tool panels, writing, undo/redo, split view, typed text and pause-driven recognition. The recognizer in the timing test is a deterministic test double. The production Lab code uses ML Kit. The suite cannot establish recognition accuracy or hardware latency. Native Ink authoring is bypassed under Robolectric.
- SQLite FTS5 on the matching AndroidX host native library. Typed, indexed and handwritten content share a query path. The test verifies prefix matching, location and stale row removal.
- Save, load, ZIP backup, restore-as-copy, preservation of sync identity, rejection of path traversal and an interrupted AtomicFile write. This exercises partial-write recovery without killing a real device process.
- Android PDF export and independent PDFium verification of a text-and-line fixture. Text stayed selectable. The rule bounds and text baseline were within tolerance against the page rendering. A separate Android test exported and reopened a generated 500-page document. The fixture has simple pages.
- Partial versus whole erasing, signature placement scaling and fresh identity, sampled image decoding and pixel comparison, and ranked retrieval from 20 pages.
- Separate native PDFium host suite for scans, 500 pages, a form, password protection, subset fonts and 300 scanned pages. It also rejected malformed input. Four host form edits and ink survived a separate round trip. These exercise the host engine. They do not demonstrate identical behavior in Android PDFBox or a tablet memory bound.
- Android build tool checks for signing, launch activity, ARM64, minimum API, microphone permission, disabled automatic backup and cleartext, and Internet permission only in Lab. The signing tool can report legacy JAR metadata warnings. These APKs use development keys.
- The generated inventory records 191 resolved debug module versions plus separate asset and test notices. A source inspection found no private key files or matching common API-key patterns.

## Build and install status

Both final debug APKs assembled and verified with APK Signature Scheme v2. Kotlin lint passed. Both Android lint reports recorded zero errors and 55 warnings each. The supplied workspace image is the rendered application from the tablet test. A later wrapping adjustment affected only the small guide thumbnail. The software-only API 30 emulator reported a stalled CPU thread during startup. The run was stopped before any installation result. This preview has no verified hardware or full emulator launch.

## Static review

Android lint reported warnings, including the retained Sheet view reference, the JavaScript setting for bundled KaTeX and trust-manager methods inside the transitive Bouncy Castle PKIX library. The app provider client uses the default platform HTTPS validation. No custom trust manager is installed by the app. These findings remain part of the pre-release audit.

## Outstanding

Use DEVICE_TEST.md for real pen, clipboard, gesture, scanner, app-lock, microphone, scoped-storage, accessibility, multi-window, real sync and PDF compatibility checks. Lab has no credentials or seeded model files. No cloud prompt or real lecture was submitted. There is no production key, Play rollout, completed legal review, tested universal provider compatibility or measured 60–120 Hz guarantee.

The archived Phase 0 report below describes earlier builds only.

---
# Local verification · Phase 0 review candidate

20 December 2026. The build ran privately on Linux with Gradle 8.13, JDK 17 and SDK 36. GitHub Actions was not invoked. Recovery after memory pressure used a single Gradle worker and separate assembly and lint runs.

| Check | Observed |
|---|---|
| Gradle build | Both debug APKs assembled. All 13 modules configured. Debug and release test tasks passed. |
| Kotlin formatting | ktlintCheck passed. |
| Unit tests | 7 unique tests passed in both debug and release. Three cover p95 timing and four cover scoring and prompts. |
| Android lint | Local 0 errors and 14 warnings. Lab 0 errors and 13 warnings. Warnings concern pinned versions, extraction rules on older Android and the API 24 resize attribute. Automatic backups are disabled for both. |
| Android emulator | Local installed on a software-only API 30 x86_64 tablet emulator after a retry. The launch command timed out, but the activity resumed and the Settings screen rendered. An Android system process stopped responding. No timing or pen result is inferred. Lab was not installed. |
| Packaging | apksigner verified both debug signatures. Local has v1 and v2, Lab v2. Local's v1 verification warns about unsigned META-INF entries. Both APKs use the same temporary certificate. |
| Manifest | Local min 23 without Internet. Lab min 26 with Internet. Both target 36, have ARM64 code, no audio permission, disable automatic backup and disallow cleartext traffic. |
| Runtime licenses | 173 distinct resolved module versions across the two debug variants. All have declared or inherited license metadata. See THIRD_PARTY_LICENSES.md for scope. |
| PDF host tests | 6 synthetic fixtures and malformed-input check passed. See spikes/pdf/result.json for individual outcomes and DECISIONS.md for limitations. |
| AcroForm event test | Text, checkbox, radio and dropdown changes persisted with a vector overlay on the host. The reopened raster matched exactly. |
| Mockups | All seven HTML views rendered in a headless browser. Inspected tablet layouts and verified tab switching. Compose studies compiled. Android Studio preview rendering was not tested. |

## Remaining evidence

The target tablet is not connected. No hardware compatibility, pressure calibration, stylus p95, recognition score, real PDF corpus, Android PDF integration or Gemini Nano availability is certified. See DEVICE_TEST.md. The lab model may require Google Play services.

The test aid tools/device_smoke.py is intended for a dedicated unlocked Android test device with Local installed. It navigates through the actual UI using adb. It has been syntax checked only. The debug signing key and build environment are excluded from the source package. APK-SHA256.txt records the delivered bytes.
