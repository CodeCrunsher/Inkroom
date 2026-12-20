You are a senior Android engineer. Build a complete, production-quality, **closed-source** Android note-taking and PDF app from scratch, working phase by phase. Everything you need is in this prompt. Do not ask for clarification on things already decided here; make a sensible choice, note it in `DECISIONS.md`, and keep going. Stop and ask only for things that need credentials or a human (a real device test, an API key).

## 0. Product in one paragraph

Working title: **Inkroom** (a placeholder; keep the app name and application ID in ONE place, such as a Gradle property plus a string resource, so renaming is a one-line change). It is a free, tablet-first handwriting and PDF app that matches what Goodnotes, Notability, Samsung Notes, Squid, Flexcil, Xodo and Nebo do well, with no paywall on core tools. Priority order: **(1) documents** (import PDFs, mark up, fill forms, sign, export), **(2) stylus handwriting**, **(3) split-screen/multi-window**, **(4) smart ink** (handwriting to text, numbers, symbols, math), **(5) AI**.

## 1. Fixed decisions (do not reopen)

- **Platform**: native Android, Kotlin, Jetpack Compose, Material 3 (+ Material3 Adaptive for tablet/foldable layouts). Single app, multiple Gradle modules.
- **Target device**: a recently bought **Lenovo Tab with the bundled stylus, on the latest Android**. Exact model and API level unknown. **First task: write a small diagnostics screen** (Settings > About device) that prints Android version, API level, screen size/density/refresh rate, stylus detection (`MotionEvent.TOOL_TYPE_STYLUS`, pressure, tilt, hover, barrel-button state), and whether ML Kit GenAI/Gemini Nano is available. Use it to set `minSdk` (choose the lowest API that Jetpack Ink and ML Kit allow, verified from current docs, and not above the device) and to tune input handling. Lenovo tablets are most likely **not** on Google's Gemini Nano device list, so treat the **cloud-key AI path as the primary path** and on-device AI as an optional bonus.
- **Release model**: **closed source / proprietary.** Every dependency must be compatible with that. **Do NOT use GPL/AGPL/LGPL-static code (e.g. MuPDF is AGPL: forbidden).** Maintain `THIRD_PARTY_LICENSES.md`, generated from the dependency list, and verify each licence before adding a library. Prefer Apache-2.0/MIT/BSD.
- **AI backend**: on-device where available **plus cloud with the user's own API key** (bring-your-own-key). No server of our own. Keys live in the Android Keystore (EncryptedSharedPreferences/Keystore-backed), never in the repo, logs, backups or crash reports.
- **Offline-first**: every core feature (ink, PDF, signing, export, handwriting-to-text, search) works without network. Only cloud AI needs a connection.
- **No telemetry** by default. Crash reporting only if opt-in.
- **Privacy**: notes never leave the device unless the user triggers a cloud AI action or an export/share. Say so in the UI when a cloud call will be made.

## 2. Hard requirements (what "done" means)

### 2.1 Stylus ink

- Pens (ballpoint, fountain with pressure width, pencil with tilt/texture, brush), highlighter (multiply blend), pressure/tilt, **palm rejection**, "stylus only" mode (finger scrolls/zooms), pinch-zoom and pan with smooth 60-120 Hz rendering.
- **Stylus barrel button** = temporary eraser; stylus eraser end/tool type `TOOL_TYPE_ERASER` supported. Hover preview where supported.
- Eraser (whole-stroke and pixel/partial), **lasso** (select, move, resize, rotate, copy/paste, duplicate, recolor, delete), undo/redo (per page, deep history), color and pen presets, favorites bar, customizable and dockable toolbar.
- Page templates: blank, ruled (narrow/wide), grid, dot, graph, Cornell, music staff; custom template from an image or a PDF page.
- Use **Jetpack Ink API** (`androidx.ink:ink-*`, stable 1.0.0 as of Dec 2025; modules: authoring, authoring-compose, brush, brush-compose, geometry, geometry-compose, nativeloader, rendering, storage, strokes). Use `InProgressStrokes` for low-latency live ink and the Ink stroke renderer for finished strokes. Use `ink-geometry` for hit testing (eraser, lasso). Use `ink-storage` for compact stroke serialization. Check the current docs (Context7 or developer.android.com) before writing code, because the API is evolving (1.1 alphas exist).

### 2.2 PDF (documents first)

- Import PDF from the system file picker, "Open with"/share intents, and drag-and-drop. Handle large files (500+ pages) with lazy page loading and tiled bitmap rendering with an LRU cache; no OOM on a 300-page scanned PDF.
- **Non-destructive**: the original PDF is never modified. Ink/objects are stored separately per page and drawn over the PDF render. Export creates a new file.
- Page management: reorder, insert blank/template page, delete, rotate, extract, merge PDFs, thumbnails sidebar, outline/bookmarks, go-to-page, text search with highlighted results.
- Text markup: select real PDF text, then highlight/underline/strikethrough; link tapping (internal/external).
- **Forms**: fill AcroForm fields (text, checkbox, radio, dropdown) using PDFium's form-fill environment.
- **Signing**: draw and save multiple signatures and initials (stored encrypted), place/resize/recolor, add date/text/checkmark/"X" stamps, "sign anywhere" tool, insert signature from image. Export flattened. v1 is a **visual** signature (like Adobe Fill & Sign). Do not claim legal certification. Cryptographic (PAdES) signing is Phase 5 only.
- **Export**: PDF with strokes written as **vector** content (text stays selectable, small files), flattened or with real annotations where reasonable; also PNG per page, and the app's own bundle format. Golden-image tests compare exported pages to expected renders.
- **Library choice (decide in the Phase 0 spike, record in DECISIONS.md)**: `androidx.pdf` is a viewer only and still beta (1.0.0-beta01), so it cannot be the engine. Evaluate PDFium wrappers: `io.legere:pdfiumandroid` (2.0.3, Kotlin, coroutines, based on barteksc's Apache-2.0 binding; confirm its licence), and `HyntixHQ/KotlinPdfium` (full PDFium C API, arm64-v8a only). For writing vector content: PDFium page-object APIs or PDFBox-Android (Apache-2.0). Reject anything AGPL/GPL.

### 2.3 Split screen and multi-window

- **System multi-window**: activity resizable, supports multiple instances so two documents can be open side by side in two windows. Handle configuration changes without losing the document or stroke in progress. **Drag-and-drop** of images/text/PDF pages in and out of the app.
- **In-app split view**: reference PDF on one side and a notebook on the other, or two pages of the same document; draggable divider; independent zoom/scroll; remember layout per document. Use window size classes and Material3 Adaptive (list-detail, supporting pane). Works on tablet, foldable and desktop-windowing sizes; collapses gracefully on phones.

### 2.4 Handwriting to text, numbers, symbols, math

Implement as a `HandwritingRecognizer` interface with these tiers:

1. **Text + digits + punctuation**: ML Kit Digital Ink Recognition (`com.google.mlkit:digital-ink-recognition`, offline, models downloaded on demand; make the download state visible in the UI). Use stroke data, not images. Use its gesture classifiers (scratch-out to erase) and shape classifiers (snap hand-drawn shapes).
2. **Linear math and symbols** (e.g. `12+7=19`, `x^2`, `%`, `<=`, `+/-`): ML Kit plus a post-processing layer. **Write a test set of real handwritten samples first** and measure. ML Kit docs list text, gesture, emoji and shape models, but no structured-math model, so do not assume symbol coverage.
3. **Structured math** (fractions, exponents, roots, integrals, matrices, Greek letters) to **LaTeX**: render selected strokes to an image and send the image plus stroke JSON to a vision-capable model through the AI layer, get LaTeX, render it with a LaTeX renderer (e.g. a Compose/WebView KaTeX renderer, license-checked), and let the user accept it as an editable math object. Cache results.

- Lasso a region, then actions: **Convert to text**, **Convert to math**, **Copy as text/LaTeX**. Live conversion is optional later.
- **Handwriting search**: recognize in the background (idle/charging, throttled), index into SQLite **FTS5** together with typed text, PDF text and OCR text, one search box for everything.
- Do not try to ship a homemade on-device math model in v1. (Open research models such as BTTR/ICAL exist, but the CROHME data is non-commercial and quality is below commercial engines.)

### 2.5 AI layer

- `AiProvider` interface with backends: (a) **on-device Gemini Nano** via ML Kit GenAI (summarization, proofreading, rewriting, image description, Prompt API, speech recognition, embeddings), feature-detected at runtime; (b) **cloud BYO key** (support Google Gemini, Anthropic Claude, OpenAI-compatible endpoints; user picks provider/model in Settings, tests the key, sees which actions send data); (c) none. Add timeouts, retries with backoff, streaming, cancel, and clear error messages. Never hard-code a key.
- Features: summarize page/selection/notebook, clean up and reflow handwriting, explain/solve math with steps, flashcards and quizzes from notes, Q&A over a notebook or PDF (chunk, embed locally or via provider, retrieve), "ask about my lasso selection", lecture audio to transcript to summary, translate (ML Kit Translate on-device).
- Show a visible "data will be sent to \<provider>" indicator for cloud calls and let the user disable cloud AI entirely.

### 2.6 Everything else

- Library: notebooks and folders/subfolders, favorites, tags, recents, trash with restore, sort/filter, rename/duplicate/move, covers, thumbnails.
- Objects: text boxes (rich text, checklists), images (crop/rotate), shapes, stickers, sticky notes, tables, hyperlinks (page to page, document to document, URL) for planner-style notebooks.
- **Audio**: record while writing; timestamp strokes so tapping writing replays the audio at that moment; transcript and summary via AI layer. Needs `RECORD_AUDIO` runtime permission and a foreground service for background recording.
- **Document scanner** (ML Kit Document Scanner) and **OCR** (ML Kit Text Recognition) so scanned PDFs become searchable.
- Backup/restore: export/import the whole library as an open `.zip`; later, optional sync to a user-chosen folder or Google Drive. App lock (biometric). Register as a **notes app** (`Intent.ACTION_CREATE_NOTE` / `RoleManager.ROLE_NOTES`) for the stylus-on-lock-screen quick note, plus a home-screen shortcut/widget.
- Accessibility: TalkBack labels, scalable text, contrast, keyboard shortcuts for hardware keyboard (undo, redo, pen switch, zoom). Light/dark theme, dynamic color.

## 3. Architecture

Modules: `app`, `core:ink`, `core:pdf`, `core:data`, `core:recognition`, `core:ai`, `core:ui` (design system), `feature:library`, `feature:editor`, `feature:signing`, `feature:audio`, `feature:search`, `feature:settings`.

**Document model**: `Notebook` -> ordered `Page`s. A page = background (blank | template | reference to `pdfDocumentId + pageIndex`) + ink layer (Ink API strokes) + object layer (text, image, shape, sticker, math, signature, link) + audio markers. All objects have id, z-order, transform, created/modified.

**Storage**: Room (SQLite, FTS5) for index, metadata, search. Each notebook is also a **bundle** on disk: `manifest.json` (versioned schema), `pages/<n>.ink` (serialized strokes), `pages/<n>.json` (objects), `assets/` (images, audio, imported PDFs by content hash). Write atomically (temp file then rename) with an autosave journal so a crash never loses more than a few seconds. **Schema versioning + migrations from day one**; never break an existing user's notebooks.

**Rendering**: page canvas in Compose; `InProgressStrokes` for live ink; finished strokes via Ink renderer; PDF page tiles from PDFium rendered on a background dispatcher with an LRU bitmap cache keyed by (page, zoom bucket); spatial index (grid or R-tree) for hit-testing so eraser/lasso stay fast with thousands of strokes. Avoid recomposing the canvas on every pointer event.

**Concurrency**: Kotlin coroutines/Flow; unidirectional data flow (ViewModel + state holder); Hilt or Koin for DI (pick one, justify in DECISIONS.md).

**Quality bars**: no jank in ink (target the device's refresh rate, p95 frame time < refresh interval during writing), cold start < 2 s, memory stays bounded on big PDFs, zero data loss on process death.

## 4. Design

- Material 3, **tablet-first**, calm paper-like look, minimal chrome around the page, dockable/customizable toolbar, large touch targets for fingers with precise ones for stylus, haptics, dark mode, edge-to-edge.
- **Before implementing screens, produce mockups** (library, editor, PDF markup, signing, split view, AI panel, settings). If a Google Stitch tool is available, use it. Otherwise build a Compose-preview style guide. Create a design system module (colors, type, shapes, spacing, icons, components) and keep screens consistent with it. Get the mockups reviewed before building them.
- No clutter in the writing area. Never put a modal over the page while the user is writing.

## 5. Roadmap: build in this order, finish and verify each phase before the next

**Phase 0: Foundation** Gradle multi-module project (version catalog, Kotlin DSL), CI (GitHub Actions: build, lint, unit tests, assemble debug APK, upload artifact), code style (ktlint/detekt), `README`, `DECISIONS.md`, `THIRD_PARTY_LICENSES.md`, diagnostics screen (see section 1), design system + mockups, and **three spikes** whose results go in `DECISIONS.md`: (1) Ink API feel/latency on the target device, (2) PDFium render + vector-stroke export round trip on a nasty PDF set (scanned, huge, forms, encrypted, odd fonts), (3) ML Kit on messy real handwriting incl. digits/symbols. Pick final PDF libraries here.

**Phase 1: Core editor** Library, notebooks, ink canvas, pens/highlighter/eraser/lasso/undo, templates, zoom/pan, palm rejection, autosave and crash-safe storage, bundle format v1, page thumbnails.

**Phase 2: PDF + signing + split-screen** (the "documents first" milestone) Import/annotate/export PDFs, page management, text markup, links, outline, forms, signatures and stamps, flattened vector export, system multi-window plus in-app dual pane, drag-and-drop.

**Phase 3: Smart ink** Handwriting to text (+ digits/symbols), handwriting + PDF + OCR full-text search, gestures (scribble-to-erase, circle-to-lasso), shape snapping, text boxes/images/stickers/tables/links, audio recording synced to strokes, document scanner, OCR, flashcards.

**Phase 4: Math + AI** Structured math to LaTeX (cloud vision), solve/explain with steps, AI provider layer (on-device + BYO key), summaries, Q&A over notebook/PDF, transcripts and summaries, translation.

**Phase 5: Sync and polish** Backup/sync, app lock, quick-note from lock screen, widgets, template/cover packs, PAdES cryptographic signatures (optional), performance pass, accessibility pass, Play Store readiness (privacy policy text, data-safety answers, signing config, App Bundle).

## 6. How you must work

1. **Verify against current docs before using any library API**, because versions move fast (Ink 1.1 alphas, ML Kit GenAI changes, PDFium wrapper forks). Pin exact versions in the version catalog. If a library I named is gone or changed licence, pick an alternative and log it.
2. Keep a living `DECISIONS.md` (decision, options, why, date) and a `CHANGELOG.md`. Keep `PLAN.md` (this roadmap) updated with checkboxes.
3. Small, reviewable commits with clear messages. One phase = one milestone tag. Every milestone must produce an installable debug APK from CI.
4. **Tests**: unit tests for the document model, serialization, migrations, search, signing placement math; golden-image tests for PDF export; Compose UI tests for the editor toolbar and library; a large-PDF stress test; a "kill the process mid-write" crash-safety test. Run them in CI.
5. **Be honest in status reports**: say what is verified (ran, tested), what is implemented but untested, and what is not done. You cannot judge pen feel or latency without the real tablet. Prepare a short **device test checklist** after each phase for the human owner to run (what to try, what "good" feels like, how to report a problem) and wait for their feedback before polishing ink feel.
6. Security: no secrets in the repo; `android:allowBackup` set deliberately; file access through the Storage Access Framework / scoped storage; validate imported PDFs (size limits, timeouts) and never crash on a malformed file; no WebView with remote content (only bundled assets for the LaTeX renderer); network only to the AI provider the user configured.
7. Do not copy proprietary assets, templates, icons or text from other apps. Match features, not branding.
8. If a requirement here turns out to be impossible or very costly, say so, propose the cheapest acceptable alternative, record it in `DECISIONS.md`, and continue.

## 7. Start now

1. Create the project skeleton, CI, docs files and diagnostics screen (Phase 0).
2. Produce the design system and mockups for review.
3. Run the three spikes and report findings.
4. Then proceed phase by phase. After each phase, give me: what works, what was tested, known issues, the APK location, and the device test checklist.

Begin with Phase 0 and report back when it is complete.
