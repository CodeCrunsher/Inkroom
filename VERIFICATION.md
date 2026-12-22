# Inkroom 0.5.1-dev · 21 December 2026

The baseline was compared against CodeCrunsher/Inkroom main at fec655aebb6d899a7b51ff89fd9bb275a19cb78f. The commits are local. The connected repository grants read access and rejected workflow writes with HTTP 403. GitHub exposed the 0.5 source and history to a signed-out browser. Verify the destination is private before pushing. A clean checkout can apply the supplied series with git am. There is no hosted run result.

## What changed after the Lenovo report

- **Placement.** The earlier code already used page coordinates for the first point, then clamped the whole paragraph to a 23–48 unit nominal font and drew the baseline one font size below that point. That displaced the visible glyphs. Conversion now stores each word's page rectangle relative to the line. The editor measures the glyph bounds including descenders. The saved layout remains independent of the viewport.
- **Spacing.** A whole paragraph used to go through one recognition request. Math normalization stripped all spaces. Row clustering now separates lines, then the word pass uses median height, letter width, gaps and elapsed time. Each request receives recent text as context. The result stores actual spaces and individual horizontal offsets. The heuristic targets left-to-right English. Unusual cursive joins, dot placement and closely stacked lines need real samples.
- **Touch.** The previous stylus preference defaulted to false. Input now starts with pen-only drawing, tracks the actual pointer ID and separates finger navigation from ink. Allow finger drawing opts into touch writing. The eraser end and either stylus barrel button can temporarily erase.
- **Repeated recognition.** The old trigger accepted only Scribble. It created and closed clients per request, also ran an independent idle pass, and could leave the reading status visible after a timeout. There was no unconditional once-only flag. Without a Lenovo event trace the exact sequence that produced the original symptom remains uncertain. The new code keeps an app-lifetime Lab client, debounces the current page's unconverted IDs and cleans up only the job that owns them. Switching off stops automatic requests. Previously converted text remains searchable and manual lasso conversion is explicit. A cancelled SDK task may finish internally. Its result cannot replace newer work.

## Related findings

| Severity | Finding | Disposition |
| --- | --- | --- |
| High | The input inverse could lag a scroll or zoom until the next draw. Pinching around a moving midpoint could also shift the writing origin. | Fixed in the transform and event paths. |
| High | A finger entering or leaving during a stroke could steal the gesture. A cancelled palm could commit a stray stroke. | Fixed with pen priority, pointer IDs, flag checks and shared per-window pen presence. |
| High | A late result could target a hidden page or a stroke edited in another window. Recognition and history state could outlive a page change. | Fixed with cancellation, job identity, content guards and undo/redo invalidation. |
| Medium | The old text format did not retain individual word offsets through backup or export. | Added optional run metadata, searchable line text and per-word PDF rendering. Unsupported PDF glyphs use an image fallback. |
| Medium | Split focus and one shared reading indicator could expose feedback on the wrong page. | Each visible page now owns its retry state. Opening a second pane preserves the first pending batch. |
| Medium | A view reference could retain the previous activity. Page histories and waiting saves grew as more pages and strokes were edited. | The view reference is weak. Up to 24 recently edited page histories and one waiting snapshot per book are retained. |
| Medium | Each stroke rebuilt the full search index for the book and drew offscreen ink. | Skip unchanged index entries and cull offscreen strokes. Large pages still require a full changed-page save. Sustained memory use and latency are unmeasured. |
| Medium | A stroke was eligible for background model inference even with automatic conversion effectively disabled. | Removed the second idle pass. Converted text and prior saved index entries are searchable. Unconverted writing stays ink until explicitly converted. |

## Local evidence

- Both debug editions compiled and ktlintCheck passed. The runtime license inventory was unchanged across 191 module versions. ML Kit appeared only on the Lab runtime classpath.
- The Lab debug run passed all 21 tests, including six Android event and timing tests, four word-layout tests and eleven existing application tests. Fixtures include a nonzero page scroll and 2× zoom, a viewport change during inference, undo, redo, restore, math spacing, multiple lines, cancellation and a second workspace. Android event tests run at API 34 with native Robolectric graphics.
- Independent PDFium comparison passed for both positioned words. The fixture compares the specified rectangles with the Android canvas and the exported PDF. It also checks ordinary searchable text and the vector rule.
- The workflow SDK setup was exercised against a simulated sdkmanager success and failure. Actual runner installation still needs a hosted run.

## Device and service limits

The timing tests use a deterministic recognizer. They do not run the downloaded English model. Robolectric does not run native Jetpack Ink's low-latency layer. Test real pen feel, hover availability, touch cancellation, OEM eraser mapping, handwriting accuracy, offline model availability, multi-window lifecycle and long-session performance on the Lenovo using DEVICE_TEST.md. A hardware or emulator launch and an Actions run have not been verified for this revision.

---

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
