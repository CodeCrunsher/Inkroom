# Inkroom 0.5.1-dev · Private Android preview

The launcher opens an editable notebook. The included lemon study, writing guide, weekly planner and meeting page are editable local documents. Long-press a title in the library to duplicate or move a note. The archived Phase 0 mockups in design/ are historical.

## Choose one edition

**Lab** runs on Android 8 or newer. It adds live English handwriting, gesture and shape models, a document scanner, printed-text OCR, translation, optional on-device prompting and optional cloud tools. Tap **Text Off** on the pen tray to enable conversion and download English over Wi-Fi once. When the tray says **Text On**, write with a pen and pause for about 650 ms. Settings → Handwriting changes the default, note override and pause (300–2000 ms). The tray changes the default for notes that inherit it and changes only this note when an override is set. Tap the retry message to retry a failed batch. The recognition time comes after that pause. Undo restores the original strokes. Press Pan and tap a text object to edit it. A lasso also converts existing handwriting. Use short phrases. The Google SDKs can send metrics and download components. Review PRIVACY.md before installing.

**Local** runs on Android 6 or newer. Its manifest omits Internet permission and Google ML Kit. It supports handwriting as editable ink, typed notes, search, PDF tools, recording, exports and user-selected folder sync through the system file picker. For automatic handwriting recognition choose Lab.

The two packages have separate data. All four starter notes live on this device. They can be renamed, duplicated or moved to trash. Move a note with Export → Editable note and Import → Open an Inkroom ZIP. Export any existing work before uninstalling a build with a different debug certificate.

## Using the editor

- The folder icon reveals folders and tags. Search includes titles, typed notes, extracted PDF text, converted handwriting and OCR. Tap the title for pin, tags, folders, duplicate and trash. Tap a trashed note to restore it.
- Tap a pen twice for the complete collection and width settings. Drag with one finger to scroll and pinch with two to zoom in every tool. For touch writing, enable Settings → Pens & toolbar → Allow finger drawing and use two fingers to navigate. A stylus button or eraser end temporarily erases. Lasso then drag, recolor, rotate or duplicate.
- Open or append PDFs from Import. Use PDF text & forms to select source words, follow supported links and fill fields. The page count opens thumbnails, bookmarks and reordering. Export writes a separate PDF with flattened marks. Use Export → Drag a copy to prepare the page, then long-press and drag it to another app. Signatures are visual marks.
- Split view keeps two pages open with separate zoom. A tap changes the active page. The divider moves. Split view collapses below 690 dp.
- The microphone starts and stops recording. After stopping, tap a stroke with Pan to play from that point. Recording and transcription are separate actions.
- More → Assistant supports on-device translation and optionally a user-selected provider. Supply a model ID and your own key inside AI settings. Cloud requests require Send. A photo of a selection only contains the selected objects. For content printed on the PDF use a page image or extracted text. Open a saved formula with Pan to edit its LaTeX.
- Keyboard shortcuts include Ctrl+Z, Ctrl+Shift+Z, Ctrl+Y, Ctrl+N, Ctrl+P for pen, Ctrl+E for eraser, Ctrl+= and Ctrl+−.

## Apply the private update

First verify that the destination repository is private. A signed-out browser could see the original 0.5 files and history on 21 December 2026. Keep the ZIP and Git bundle out of your repository. Save the supplied patch beside a clean 0.5 clone. The patch contains the commit series, including the hidden workflow.

```sh
git switch main
git pull --ff-only
git am --3way ../Inkroom-0.5.1.patch
```

If your local branch has diverged, review conflicts before continuing. Use `git am --abort` to return to the pre-apply state. After verifying repository privacy and reviewing the applied commits, run `git push origin main`. In Actions open Android and download `inkroom-debug` after the APK upload step. The hosted build needs repository Actions enabled.

## Build

Use JDK 17, Android SDK Platform 36, build-tools 35.0.0 and ANDROID_HOME. The first build requires Google Maven and Maven Central. The Gradle 8.13 wrapper includes a checksum.

```sh
./gradlew ktlintCheck test :app:lintLocalDebug :app:lintLabDebug :app:assembleDebug :app:runtimeInventory
python3 tools/licenses.py
python3 tools/verify_apks.py
python3 -m pip install -r spikes/pdf/requirements.txt
python3 tools/check_pdf.py
./gradlew :app:bundleLabRelease :app:bundleLocalRelease
```

On Windows use gradlew.bat. Debug APKs appear in app/build/outputs/apk. Unsigned release bundles appear in app/build/outputs/bundle. See tools/sign_bundle.sh for optional offline signing with a private upload key. No signing credentials are included.

The private source archive includes a Git history bundle. To use the existing GitHub repository, extract the project and copy its contents into a local checkout, including .github, preserving the checkout's .git directory. Leave the history bundle outside the checkout. The project root contains gradlew and settings.gradle.kts. No remote was modified.

See PLAN.md for remaining gaps, VERIFICATION.md for measured results and DEVICE_TEST.md for the tablet checks.
