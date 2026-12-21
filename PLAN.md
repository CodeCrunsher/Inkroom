# Private roadmap · 0.5.1-dev

A check means code exists in this branch. See VERIFICATION.md for actual execution. Each phase still has acceptance work. The Lenovo 0.5 feedback is the basis for this revision. Device acceptance and the first successful hosted workflow remain open.

## Lenovo follow-up

- [x] Replace each recognized line in the original page space, including variable word gaps, number and symbol positions and undo.
- [x] Default to stylus input and finger navigation. Track pen presence across both panes of a window.
- [x] Schedule new strokes after each pause. Provide per-note controls, cancellation, retry and lasso conversion.
- [x] Add synthetic pointer sequences, controlled recognition, search and PDF position checks.
- [ ] Run the physical checks in DEVICE_TEST.md. Record recognition accuracy and timing separately from the user-selected pause. Profile sustained writing on large pages.
- [ ] Verify both artifacts on the first GitHub Actions run with write access.

## Phase 1 · Editor

- [x] Collapsible folder and note lists, search, pin, tags, sort, restore, thumbnail previews, page navigator and focus mode.
- [x] Nine drawing styles, stroke and partial erasers, lasso transforms, stylus mode, pressure, tilt, hover, gestures, zoom, undo, eight papers and reusable starter pages.
- [x] Immutable page revisions, atomic manifest, compressed samples, SHA-256 assets, schema 1 backups and SQLite FTS5.
- [ ] Test real palm rejection, button mapping, hover, frame pacing, process termination mid-stroke and memory budgets on Lenovo. Further optimize large-note serialization.

## Phase 2 · Documents

- [x] PDF import, private overlays, lazy platform tiles, text extraction and selection, markup, supported links, basic outline, bookmarks, AcroForm editing, encrypted visual signature library, stamps, PDF and PNG export.
- [x] In-app split, per-pane transforms, draggable divider, remembered pair, multi-instance launches, inbound text/image/PDF drops, prepared page drags to other apps and share intents.
- [ ] Full native PDFium form event parity, nested destinations, uncommon form widgets, rotated page geometry, Android end-to-end golden and 300-page scan memory validation.
- [ ] Outbound cross-app drag testing and preserving every mid-stroke configuration change.

## Phase 3 · Smart ink

- [x] English digital ink model download, live pause conversion and undo, lasso conversion, optional math normalization, gesture and shape classifiers, indexing converted lines, PDF text index and manual OCR.
- [x] Typed blocks, headings, checklists, simple table text, links, images, sticky notes, shapes, cards, recording, tap-to-seek and scanner.
- [ ] Real pen corpus and scoring, mixed-script layout, pixel-accurate selection, rich text ranges, spreadsheet-style cells, unattended reindex after restart and hardware audio timing.

## Phase 4 · Assistance

- [x] Optional Nano prompt, Gemini, Claude and compatible streaming endpoints, encrypted key storage, key test, disclosure, cancel, timeout, retry, text actions, translation and excerpt retrieval. Gemini audio requests limited to 12 MB per recording.
- [x] Selection image and bounded stroke coordinates for math, local KaTeX preview, editable formula source and placed bitmap, quiz and flashcard prompts.
- [ ] Credentialed service verification, chunked long lectures, semantic retrieval, broader specialized on-device features, equation recognition accuracy and multi-line layout tests.

## Phase 5 · Portability and release

- [x] ZIP recovery, explicit two-way versioned sync through a system folder, conflict copies, biometric/device-credential gate, quick-note intent, home shortcut, widget, theme controls, keyboard commands, private release builds and privacy draft.
- [ ] Real provider sync races, audit lock behavior, foldable layouts, TalkBack and contrast, full cover packs, automatic background sync, migration fixtures, license notices and final data safety review.
- [ ] Optional PAdES signing. Current signatures are visual only.
- [ ] Publisher credentials, Play upload, device signoff and CI milestones. Nothing was published.
