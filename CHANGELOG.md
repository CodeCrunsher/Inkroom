# Changes

## 0.5.1-dev · 21 December 2026

- Keep handwriting on the same page coordinates through scrolling, zooming, conversion, undo, backup and export. Each line stores searchable text and the original word rectangles.
- Recognize words with previous words as context. Preserve gaps, line breaks and spaces in equations.
- Start in pen-only mode. Drag with a finger and pinch in every tool. Enable Allow finger drawing for touch writing and two-finger navigation.
- In Lab, switch automatic conversion on or off in the tray. Set a note override and a 300–2000 ms pause in Settings. Keep ink on failure and tap to retry.
- Keep separate conversion jobs for visible pages, ignore stale results and cancel unfinished input during palm rejection. Stop speculative background passes over unrelated handwriting.
- Bound retained page histories, combine waiting saves, avoid unchanged search writes and skip offscreen strokes during drawing.
- Discover the Android SDK tools and handle license acceptance in Actions. Upload verified debug APKs before the remaining checks.

## 0.5.0-dev · 20 December 2026

- Open to a real editor, pinned notes and editable starter pages. Add a folder rail, split view, search, focus and a configurable writing tray.
- Store pages and assets privately, keep undo histories, import PDFs and images and export copies. Add form editing, visual signatures, stamps and ZIP restoration.
- Add automatic English handwriting conversion in Lab, OCR, optional gestures, recording and synchronized playback.
- Add device and cloud assistant paths, a local formula renderer, cards, translations and provider controls.
- Add app lock, quick capture, widget, explicit folder sync, private release tooling and tests. See PLAN.md for limitations.

## 0.0.1 · 20 December 2026 · Local review candidate

- Added a 13-module Kotlin/Compose Android project and local development workflow.
- Added an offline device and pressure pad probe plus a separate ML Kit Lab build.
- Added seven tablet design studies, a local HTML review and Material 3 tokens.
- Added large-file, form, encrypted and font fixtures for reproducible host PDFium export tests.
- Added a runtime dependency inventory, backup exclusions and a Lenovo test checklist.

Owner review, target measurements and CI evidence are outstanding. No milestone tag has been issued.
