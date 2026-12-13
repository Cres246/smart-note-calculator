<div align="center">

# Smart Note Calculator

**A tactile, sunlit-desk calculator where every number carries its story.**

[![v2.0.9](https://img.shields.io/badge/v2.0.9-2E7D32?style=flat-square)](https://github.com/Cres246/smart-note-calculator/releases/tag/v2.0.9)
[![Android 7.0+](https://img.shields.io/badge/Android-7.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white)](https://github.com/Cres246/smart-note-calculator/releases/tag/v2.0.9)
[![100% Offline](https://img.shields.io/badge/100%25-Offline-1976D2?style=flat-square)](https://github.com/Cres246/smart-note-calculator/releases/tag/v2.0.9)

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
  <a href="https://raw.githubusercontent.com/Cres246/smart-note-calculator/main/JPEG%20file.jpg"><img src="JPEG%20file.jpg" width="32%" alt="Calculator — Write notes on numbers" /></a>
  <a href="https://raw.githubusercontent.com/Cres246/smart-note-calculator/main/JPEG%20file%20(1).jpg"><img src="JPEG%20file%20(1).jpg" width="32%" alt="History Ledger — Every calculation, saved" /></a>
  <a href="https://raw.githubusercontent.com/Cres246/smart-note-calculator/main/JPEG%20file%20(2).jpg"><img src="JPEG%20file%20(2).jpg" width="32%" alt="Math Notebook — Solve ratios in seconds" /></a>
</p>

<p align="center">
  <sub>Click any screenshot to open full resolution and zoom.</sub>
</p>

---

✅ **Write notes right on your numbers** — label every figure as you go, so you never have to guess what a total was for later.<br/>
✅ **Automatic, offline sorting** — groceries, rent, dining, bills, and 19 categories organize themselves in under a millisecond as you type—in both English and Turkish.<br/>
✅ **A ledger that never forgets** — swipe down into a permanent ruled notebook with instant search, date filters, custom groups, soft-delete recovery, and auto-synced text backups in `Documents/`.<br/>
✅ **Warm, sunlit desk feel** — a tactile pearl-ivory calculator, archival cotton paper, and natural oak wood crafted to feel like working at a real desk on a bright afternoon.<br/>
✅ **Everyday math tools, one swipe away** — swipe right onto graph paper for direct &amp; inverse ratios, download-time ETAs, and side-by-side unit-price comparisons.<br/>
✅ **Scientific power on demand** — swipe across the keypad for a 3D coin-flip into full scientific mode with a retro solar LED status strip.

## About

Smart Note Calculator is an offline-first Android app (`com.notecalculator`, Android 7.0+ / API 24–36) built around a continuous 2D oak-desk workspace with three physical surfaces:

- **Physical Calculator (Center):** Switch between **Smart Flow** (compact labeled chips) and **Ledger List** (itemized rows) from the bezel, tap anywhere in an expression for cursor-aware editing, recover cleared work with **Undo-Clear**, or reuse saved tags from the **Label Archive**. Long-press (`150 ms`) any number to add a label or detail note, and long-press (`150 ms`) the category icon inside the note editor to override its category permanently. Swiping horizontally across the keypad flips all 20 keys into **Scientific Mode** (`DEG`/`RAD`, `2nd`, `hyp`, `Ans` memory, trigonometry, logarithms, roots, powers, factorials, and `DSEG14 Classic` solar LED status indicators).
- **History Ledger (Swipe Down):** A lined archival notebook with **All Notes**, **Categories**, and **Groups** tabs, instant search, and date-range filters (including inside **Deleted Notes**). Tap any saved entry to transfer it straight back to the calculator, or long-press (`150 ms`) to inspect full multi-line details.
- **Math Notebook (Swipe Right):** A 24 dp graph-paper sheet housing three exact everyday calculators—**Download Speed &amp; ETA** (`KB`–`TB`, `KB/s`–`Gbps`), **Direct &amp; Inverse Proportion** (bidirectional exact solver), and **Unit Price Comparator** (`g`/`kg`, `mL`/`L`, `pc` with cross-unit conversion and savings percentage).
- **Bilingual &amp; Private by Design:** Ships with full **English and Turkish** localization (`values` / `values-tr`) and 12 offline dictionary packs covering **19 categories** (~27,500+ indexed terms &amp; brands). Requires **zero runtime permissions** (no internet, no storage permission prompts—only `VIBRATE` for off-main-thread haptics). Records live in a soft-delete **Room** database (`AppDatabase` v6) and continuously auto-sync to human-readable UTF-8 files (`Documents/NoteCalculator_History.txt` in English, `Documents/NotluHesap_Gecmis.txt` in Turkish) with one-tap Backup and Restore.

## Under the Hood

- **Exact Arithmetic:** Hybrid `BigRational` + 64-digit `BigDecimal` engine with zero rounding drift on fractions, powers, commercial percentages, and scientific functions.
- **120Hz Fluidity:** Zero-recomposition Jetpack Compose keypad, off-main-thread haptics, `drawable-nodpi` WebP assets, SQL-windowed pagination + 4,096-entry LRU cache for 10,000+ records, and a `<1 ms` O(1) offline categorizer.
- **Verified &amp; Hardened:** 10 JVM unit test suites (115 tests), atomic Room transactions, R8 Full Mode, and Android 15/16 16 KB page-size alignment.

---

## Build

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleRelease
```

[Architecture](docs/ARCHITECTURE.md) · [Design System](docs/DESIGN_SYSTEM.md) · [Release &amp; Signing](docs/RELEASE_BUILD.md) · [Changelog](docs/CHANGELOG.md)
