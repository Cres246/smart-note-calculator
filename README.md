<div align="center">

# Smart Note Calculator

**pretty useful smart note calculator**

[![v2.0](https://img.shields.io/badge/v2.0-2E7D32?style=flat-square)](https://github.com/Cres246/smart-note-calculator/releases/tag/v2.0)
[![Android 7.0+](https://img.shields.io/badge/Android-7.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white)](https://github.com/Cres246/smart-note-calculator/releases/tag/v2.0)
[![100% Offline](https://img.shields.io/badge/100%25-Offline-1976D2?style=flat-square)](https://github.com/Cres246/smart-note-calculator/releases/tag/v2.0)

<br/>

<a href="https://github.com/Cres246/smart-note-calculator/releases/download/v2.0/SmartNoteCalculator-v2.0-release.apk">
  <img src="https://img.shields.io/badge/DOWNLOAD_APK_v2.0-Android_Release-2E7D32?style=for-the-badge&logo=android&logoColor=white" alt="Download APK v2.0" height="48" />
</a>

<br/>

<sub><a href="https://github.com/Cres246/smart-note-calculator/releases/tag/v2.0">Release v2.0 (Signed APK &amp; Source Code ZIP)</a></sub>

</div>

---

## Screenshots

| Calculator & Notes | Scientific Mode | Math Notebook | History Ledger |
| :---: | :---: | :---: | :---: |
| *Coming soon* | *Coming soon* | *Coming soon* | *Coming soon* |

---

## Highlights

- **Inline Notes:** Attach titles and details directly to numbers; tap any digit to edit in place.
- **Auto-Categories:** Offline `<1 ms` TR/EN auto-tagging across 19 categories (27,000+ terms) with custom overrides.
- **Permanent History:** Soft-delete ledger, custom groups with `Σ` totals, date/text search, and zero-permission `Documents/` text sync.
- **Tactile Calculator & Scientific Mode:** 2D desk navigation, 3D coin-flip scientific keypad, and `DSEG14 Classic` solar status LED.
- **Math Notebook:** Bidirectional Ratio/Proportion, Download Speed & ETA, and Unit Price Comparator.

## Tech Highlights

- **Math:** Hybrid exact `BigRational` + 64-digit `BigDecimal` · zero rounding drift · `10^(±9999)` transcendentals
- **Performance:** 120Hz zero-recomposition Compose · `drawWithCache` GPU pipeline · off-thread haptics
- **Architecture:** Kotlin · Jetpack Compose · Room (no SQL `DELETE`) · Scoped Storage `MediaStore`
- **Build & Privacy:** R8 Full Mode · Resource Shrinking · 16 KB page alignment · 0 network/storage permissions

---

## Build

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleRelease
```

[Architecture](docs/ARCHITECTURE.md) · [Release & Signing](docs/RELEASE_BUILD.md)
