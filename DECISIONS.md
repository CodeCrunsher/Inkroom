# Implementation decisions · 20 December 2026

## 0.5.1-dev · 21 December 2026

- Keep the existing pinned Ink and Digital Ink versions. The [authoring API](https://developer.android.com/reference/kotlin/androidx/ink/authoring/InProgressStrokesView) receives the current inverse transform. The saved points are already page coordinates.
- Lab uses [recognition context](https://developers.google.com/ml-kit/vision/digital-ink-recognition/android) for each successive word. The model receives only the new strokes. Converted word positions are optional metadata so older notes still open. Earlier app versions cannot preserve the new layout on resave.
- Automatic recognition starts off. Turning it off leaves writing as ink, including after a long idle period. Search indexes the converted text. Explicit lasso conversion remains available in Lab. No additional provider, permission or dependency was introduced.
- Per-window work is isolated by page. The default, pause and per-note overrides are private device preferences. They do not travel in the backup.

## 0.5 preview · historical

The owner's latest instruction authorizes coding across all five phases without waiting for the tablet. The GitHub project remains separate. Local test results do not establish CI or release acceptance. The Phase 0 record below is historical.

- **Interaction design.** Use the owner's Apple Notes references and [iPad drawing guidance](https://support.apple.com/guide/ipad/add-drawings-and-handwriting-ipada87a6078/ipados) as interaction references. Collapsible folders, a compact list, pinned rows, modest gold accents, white paper and an original floating tool tray replace the diagnostic home. The example illustration is made from editable marks. All icons and page art are project drawings. Caveat is bundled under the OFL.
- **Input.** The Android View version of [Ink](https://developer.android.com/develop/ui/views/touch-input/stylus-input/ink-api-modules) handles live strokes within Compose. A Canvas path also renders custom tips, thumbnails and software tests. The spatial grid and binary compressed sample codec are custom. They retain pressure, tilt and timestamps through erase, transform, recognition and provider export without serializing native handles. Adoption of Ink Storage and Ink Geometry throughout remains open.
- **Persistence.** Use an application-lifetime serialized disk queue, atomic revision manifests, retained content assets and a rebuildable AndroidX SQLite FTS5 index. The index is derived, so v1 uses the bundled driver directly with prepared statements. There is no Room migration yet. The ViewModel and variant bindings supply services explicitly. Koin remains a possible later step for a larger graph. Save happens after completed gestures. Pending writes can be lost on abrupt power loss.
- **PDF engine.** Platform PdfRenderer provides compatible page tiles. PDFBox Android handles the text layer, forms and export. Platform form API coverage varies by Android version. The host PDFium fixtures provide a separate engine check. Full native PDFium form-event integration is outstanding. Export preserves original selectable text where import permissions allow. It flattens ink paths and makes visual signatures. Pressure and texture can differ. Unsupported glyphs and handwriting-style text are drawn as images. No legal or cryptographic signature claim is made.
- **Handwriting.** [ML Kit digital ink](https://developers.google.com/ml-kit/vision/digital-ink-recognition/android) consumes strokes locally. A 650 ms idle interval starts recognition. New strokes reset it. Undo preserves a path back to the ink. Background indexing is delayed and limited to recent groups. Shape and gesture models are opt-in. The separate Local build preserves the strict no-network option.
- **Math and AI.** Lab can use a Nano prompt on supported devices or a directly selected provider. Enter exact model identifiers. No provider key is committed. Cloud is off by default. Text retrieval ranks indexed page excerpts by matching terms. Selected math can include an object-only rendering and a bounded coordinate sample. A local-only KaTeX WebView renders editable formula sources. The preview uses no app JavaScript bridge. Longer speech pipelines and embedding retrieval remain open.
- **Sharing.** Manual system-folder sync writes versioned single-note archives. On conflict it retains both versions. Deletion stays local. A full backup is separate and includes trash. The app lock gates access to the UI. It does not encrypt an entire library. A lock-screen launch uses a separate write-only surface where supported and where app lock is off. App lock takes priority.
- **Build.** Runtime and host SQLite artifacts are pinned to the same version. Robolectric loads the matching host native binary from a test-only Gradle task. Release credentials are supplied only to a separate signing script. The application ID and title continue to derive from productName.

---

## Historical Phase 0 research
# Engineering decisions · 20 December 2026

## Scope and delivery

The owner selected local delivery. The repository has no remote. Actions is configured but unrun. No phase tag until device evidence and design review are complete. Diagnostics are the only working screen flow. The other screens are review studies. The original request is preserved verbatim in SPEC.md.

## Platform and licensing

- Use Kotlin 2.2.21, Gradle 8.13, AGP 8.13.2, JDK 17, compile and target SDK 36 and the stable Ink 1.0.0 family. Stable artifacts keep the measurement baseline fixed while 1.1 APIs change. [AGP compatibility](https://developer.android.com/build/releases/agp-8-13-0-release-notes) and [Ink versions](https://developer.android.com/jetpack/androidx/releases/ink).
- **API 23 for Local** follows the pinned Ink authoring and authoring-compose AAR manifests and [Digital Ink 19.0.0](https://developers.google.com/ml-kit/vision/digital-ink-recognition/android). **API 26 for Lab** follows the published genai-prompt 1.0.0 AAR manifest. Never force a lower SDK using a manifest override. The Lenovo model and API are unverified.
- The user's network and telemetry requirements conflict with Google's [ML Kit terms](https://developers.google.com/ml-kit/terms), which describe metrics and model downloads. Local has no Internet permission or ML SDK. Lab deliberately includes both and can be installed separately. Its only GenAI operation is [checking Prompt availability](https://developers.google.com/android/reference/com/google/mlkit/genai/prompt/GenerativeModel). This does not predict other feature support. No cloud key required. No crash reporter, analytics integration or note upload. Before production decide how users opt into required Google SDK activity. Keep model installation explicit.
- Runtime license inventory comes from exact local and lab debug resolutions, including parent POM license inheritance. The generator rejects missing declarations and named copyleft matches. Manual inspection found Apache 2.0, MIT, Google Android SDK terms and ML Kit terms. Metadata alone cannot establish all bundled native obligations. Recheck new dependencies, embedded code and notices before shipment.
- Use Koin for the production object graph once editor repositories exist. Prefer its small Kotlin modules and flavor-specific bindings over Hilt annotation processing for this project. No DI dependency needed for a single diagnostic service passed by parameter. Use ViewModel and immutable state flows for persistent screens. The diagnostic pad deliberately uses composition-local temporary state.
- Build name and ID derive from one Gradle property. Module namespaces remain stable after rename. Disable automatic backup, cloud extraction and device transfer. Private export must be user-initiated. Document picker, PDF and signature storage, keys, AI network and recording are outside this build.

## Spike 1 · Ink

[InProgressStrokes](https://developer.android.com/reference/kotlin/androidx/ink/authoring/compose/InProgressStrokes.composable) displays the live pressure brush. Finished strokes are handed off to CanvasStrokeRenderer synchronously. The pad excludes finger input by default, caps the test at roughly 100 strokes and sends coordinates with relative point timing to the trial engine. The gap between strokes is approximated from completion time. No production filtering thresholds were chosen from emulator input.

The activity samples stylus type, pressure range, tilt, hover and side buttons. [FrameMetrics](https://developer.android.com/reference/android/view/FrameMetrics) samples the most recent 2,000 reported frames during pen contact on API 24+. Main-thread callbacks may miss short contacts. This proxy cannot measure physical pen-to-pixel latency or every low-latency surface update. The target p95 is below the active refresh interval. **No Lenovo latency or feel result yet.** Run DEVICE_TEST.md before tuning.

## Spike 2 · PDF engine

| Option | Evidence and decision |
|---|---|
| [Legere 2.0.3](https://repo.maven.apache.org/maven2/io/legere/pdfiumandroid/2.0.3/pdfiumandroid-2.0.3.pom) | Apache 2.0 binding. The POM describes API 24+. A viewer binding alone does not establish coverage of the form environment and vector editing. Avoid a second native engine. |
| [Hyntix KotlinPdfium](https://github.com/HyntixDev/KotlinPdfium#license) | Rejected. The current wrapper declares AGPL v3 and arm64 only. No code imported. |
| [PDFBox-Android](https://github.com/TomRoush/PdfBox-Android) | Apache 2.0 main code, 2.0.27.0. Avoid adding a second parser and writer when one engine preserved the fixture set. |
| [Upstream PDFium](https://pdfium.googlesource.com/pdfium/+/refs/heads/main/LICENSE) | Selected engine. Use its public C API for rendering, form fill and vector writing through an original narrow JNI adapter. Audit each native build, third-party notices, 16 KB alignment and supported ABIs before shipping. No Android PDF binary bundled yet. |

The host harness pins pypdfium2 5.13.0, reporting PDFium 153.0.7999.0. It generates PDF fixtures, initializes the [form environment](https://pdfium.googlesource.com/pdfium/+/refs/heads/main/public/fpdf_formfill.h), renders 256 × 256 crops, inserts a vector path, [regenerates page content](https://pdfium.googlesource.com/pdfium/+/refs/heads/main/public/fpdf_edit.h) and saves a new file. Six cases passed, covering 804 pages including 300 distinct 1530 × 1980 synthetic scans. The test checks the input digest, page count, selectable text, added path, existing field values, password rejection and retained encryption. Malformed input was rejected. The golden uses an independent raster stroke over each original render and permits edge variation only near that stroke. Actual discrepancies were 42–46 pixels. Peak process RSS was 116,724 KiB on this host, including generation and testing. See spikes/pdf/result.json.

A separate host test in spikes/pdf/forms.py entered text, toggled a checkbox, selected a different radio button and changed a dropdown through PDFium form events. It inserted a path, wrote a copy and validated the four values using an independent parser. The reopened render matched the pre-save render byte for byte and the input file stayed identical.

This is host evidence only. Distinct scans contain repeated line patterns, not photographic noise. No Android memory guarantee follows. Android field editing, native cancellation, rotated/cropped pages, malicious inputs, signed originals and real user PDFs still need verification. The Android implementation must bound bytes and time, isolate parsing and preserve immutable original assets. Visual signing is separate from PAdES.

## Spike 3 · Handwriting

Freeze ten prompts before data collection, including confusing digits and letters, punctuation, exponents, percentages, comparisons and plus/minus. Lab passes time-ordered point data directly to ML Kit. Score the top response exactly and separately after whitespace and symbol normalization. No guessing letters from digits. Unit tests exercise scoring only. The [English model](https://developers.google.com/ml-kit/vision/digital-ink-recognition/android) must be downloaded before offline use. **Zero real samples collected. Accuracy is unknown.** Record mismatches before selecting post-processing rules. Do not infer structured math support from this trial.

## Design review

No Stitch tool was connected. Use Compose previews for structure and a self-contained HTML review for fidelity and navigation. The Material 3 theme has paper, jade, ink, highlight, dark and optional dynamic colors. The tablet diagnostic view uses [adaptive window classes](https://developer.android.com/develop/ui/compose/layouts/adaptive/use-window-size-classes). The proposal keeps pen actions at the top and uses side panels for signing and explicit cloud consent. No editor implementation before owner review.
