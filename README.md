<div align="center">

# Smart Note Calculator

**A tactile, sunlit-desk calculator where every number carries its story.**

[![v2.0.9](https://img.shields.io/badge/v2.0.9-2E7D32?style=flat-square)](https://github.com/Cres246/smart-note-calculator/releases/tag/v2.0.9)
[![Android 7.0+](https://img.shields.io/badge/Android-7.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white)](https://github.com/Cres246/smart-note-calculator/releases/tag/v2.0.9)
[![100% Offline](https://img.shields.io/badge/100%25-Offline-1976D2?style=flat-square)](https://github.com/Cres246/smart-note-calculator/releases/tag/v2.0.9)
[![License: Apache 2.0](https://img.shields.io/badge/License-Apache_2.0-5C6BC0?style=flat-square)](LICENSE)

<br/>

<a href="https://github.com/Cres246/smart-note-calculator/releases/download/v2.0.9/SmartNoteCalculator-v2.0.9-release.apk">
  <img src="https://img.shields.io/badge/DOWNLOAD_APK_(v2.0.9)-Android_Release-2E7D32?style=for-the-badge&logo=android&logoColor=white" alt="Download APK v2.0.9" height="64" />
</a>

<br/>
<br/>

<sub><a href="https://github.com/Cres246/smart-note-calculator/releases/tag/v2.0.9">Release v2.0.9 (Signed APK &amp; Source Code ZIP)</a></sub>

</div>

---

## Screenshots

<p align="center">
  <a href="https://raw.githubusercontent.com/Cres246/smart-note-calculator/main/docs/screenshots/calculator-notes.jpg"><img src="docs/screenshots/calculator-notes.jpg" width="32%" alt="Calculator — Write notes on numbers" /></a>
  <a href="https://raw.githubusercontent.com/Cres246/smart-note-calculator/main/docs/screenshots/history-ledger.jpg"><img src="docs/screenshots/history-ledger.jpg" width="32%" alt="History Ledger — Every calculation, saved" /></a>
  <a href="https://raw.githubusercontent.com/Cres246/smart-note-calculator/main/docs/screenshots/math-notebook.jpg"><img src="docs/screenshots/math-notebook.jpg" width="32%" alt="Math Notebook — Solve ratios in seconds" /></a>
</p>

<p align="center">
  <sub>Click any screenshot to open full resolution and zoom.</sub>
</p>

---

✅ **Label numbers as you calculate** — long-press any figure to attach a note, so you never wonder what a total was for.<br/>
✅ **Instant offline sorting** — groceries, rent, dining, bills, and 19 categories auto-sort in `<1 ms` in English and Turkish, and remember your manual picks.<br/>
✅ **A ledger that never forgets** — swipe down to a ruled notebook with search, date filters, custom groups, soft-delete recovery, and auto-synced `.txt` backups in `Documents/`.<br/>
✅ **Sunlit desk craft** — pearl-ivory hardware, archival cotton paper, and natural oak wood built to feel like a real desk.<br/>
✅ **Everyday math, one swipe right** — graph-paper tools for direct &amp; inverse ratios, download ETAs, and unit-price comparisons.<br/>
✅ **Scientific mode on flip** — swipe the keypad for a 3D coin-flip into scientific functions and a retro solar LED strip.

## Tech Highlights

- **Exact Arithmetic:** Hybrid `BigRational` + 64-digit `BigDecimal` engine—zero rounding drift across fractions, percentages, powers, and scientific functions.
- **120Hz Smoothness:** Zero-recomposition Jetpack Compose keypad, pre-warmed full-res `drawable-nodpi` WebP assets, off-main-thread haptics, SQL-windowed pagination + 4,096-entry LRU cache for 10,000+ notes, and a `<1 ms` O(1) offline categorizer.
- **Hardened &amp; Offline:** Atomic Room transactions, 10 JVM unit test suites, R8 Full Mode, zero network permissions, and Android 15/16 16 KB page-size alignment.

---

## Build

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleRelease
```

[Architecture](docs/ARCHITECTURE.md) · [Design System](docs/DESIGN_SYSTEM.md) · [Release &amp; Signing](docs/RELEASE_BUILD.md) · [Changelog](docs/CHANGELOG.md) · [Contributing](CONTRIBUTING.md) · [License (Apache 2.0)](LICENSE)
