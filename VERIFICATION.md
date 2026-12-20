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
