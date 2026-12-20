# Inkroom · Privacy notice for private testing

20 December 2026

Inkroom has no account or developer-operated note server. Both editions store documents, page images, audio, text and searchable content in the app's private storage. The library and exported files are not encrypted by Inkroom. Device unlock can gate the interface on Android 11 and later. Android Keystore protects keys used to encrypt saved signature samples and provider credentials. A signature placed on a page is ordinary document content.

Only record with permission. The microphone is used when you start an audio note. Stop recording in the app or with its ongoing notification. Scans, audio and source documents may contain personal information. Use test material in this build.

The Local package has no Internet permission. A system file provider you select can independently upload files. Exports, manual sync snapshots and backups can contain source documents, notes, handwriting and sound. A full backup includes trash. ZIP exports omit saved signature samples and API keys. Sync preserves older copies in your chosen folder. Disconnecting does not erase them.

Lab uses Google SDKs for on-device recognition, scanning, translation and model management. Downloads and usage or diagnostic metrics can involve Google. See [Google ML Kit terms](https://developers.google.com/ml-kit/terms) and [data disclosure guidance](https://developers.google.com/ml-kit/android-data-disclosure). Lab does not require a cloud AI key to recognize English handwriting.

Cloud AI starts disabled. A cloud request sends the prompt, indicated text and any selected image, math coordinates or recording to your configured provider using HTTPS. The test-key action sends a short greeting. The endpoint controls retention, training and charges under its terms. Review the recipient before sending. Select Off to disable future requests. Use Remove saved key for each configured provider to clear its credentials. No analytics or crash-reporting service is added by the developer.

Moving a note to trash keeps it recoverable. Clear app storage to remove the local library, keys, saved signature samples and cached files. Remove copies from chosen folders and external providers separately. Clearing app storage is irreversible.

## Publisher review before any public release

This is a draft for private evaluation. The publisher still needs contact information, a retention policy, an audited SDK inventory and a hosted notice. Review the Android data safety declarations for both editions separately.

- Documents, photos, audio, OCR and user-provided writing stay local during ordinary editing. Check cloud transfer and any applicable user-directed transfer exceptions against the actual release configuration.
- In Lab review Google SDK diagnostics, device information and identifiers for each feature. Do not declare zero collection without confirming each SDK configuration.
- Review optional prompts, images and audio sent to external providers, each recipient's purpose and retention, and processor agreements. Transport to configured AI endpoints is HTTPS. File-provider behavior is independent.
- There are no Inkroom user accounts, advertising SDKs or developer analytics endpoints. A final privacy and legal review is pending.
