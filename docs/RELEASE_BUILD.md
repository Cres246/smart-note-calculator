# Release Build & Signing Guide

## Configuration
- **Application ID:** `com.notecalculator` (`namespace = "com.example"`)
- **Min / Target SDK:** `24` / `36`
- **R8 Full Mode:** Enabled (`android.enableR8.fullMode=true`, `isMinifyEnabled = true`, `isShrinkResources = true`, `isCrunchPngs = true`).
- **Device Compatibility:** 16 KB page-size alignment (`jniLibs.useLegacyPackaging = false`), TR/EN locales bundled.
- **ProGuard (`app/proguard-rules.pro`):** Preserves `AndroidViewModel`, Room generated `*_Impl` classes, and math/state enums.

## Signing Secrets
Configure these GitHub Actions Secrets (or local environment variables) with your permanent upload keystore (`alias = upload`):
- `KEYSTORE_BASE64` (CI) / `KEYSTORE_PATH` (local)
- `STORE_PASSWORD`
- `KEY_PASSWORD`

## Commands

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleRelease
```
