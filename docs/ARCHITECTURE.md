# Architecture Overview

## 1. Hybrid Exact Math Engine (`domain/math/`)
- **Exact Rational Core (`BigRational`):** Arithmetic operations (`+`, `−`, `×`, `÷`, `%`, integer powers, exact modulo) run on reduced `BigInteger/BigInteger` fractions up to 2048 bits for zero rounding drift (e.g., `(1 ÷ 3) × 3 − 1 = 0`, `(1 ÷ 3)² × 9 − 1 = 0`).
- **64-Digit `BigDecimal` & Transcendentals (`MathEngine`):** High-precision 64-digit `BigDecimal` handles `sqrt`, `cbrt`, `^0.5`, `^(1/3)`, `2π` radian range reduction, and fallback arithmetic up to `|exp| ≤ 9999`, with overflow/underflow-free decomposition for `ln`, `log₁₀`, `log₂`, `eˣ`, `xʸ`, and hyperbolic functions.
- **Pure Input Reducer (`CalculatorInputReducer`):** Deterministic, Android-free state machine handling keypad input, cursor-aware mid-number editing, scientific functions/constants, implicit multiplication, and canonical number preservation (`12500.75`, dot-decimal invariant).

## 2. Offline Bilingual Categorizer (`domain/categorizer/`, `assets/categorizer/`)
- Dynamically loads and merges `categories.json` and modular `packs/*.json` dictionaries on `Dispatchers.Default`.
- Uses zero-reflection JSON parsing (`BackupJsonCodec.parseRawJson`), Turkish ASCII folding, 3-level O(1) lookup (phrases → exact → 3-char bucketed prefix with per-token longest-stem priority), and a persistent Room override table (`user_category_overrides`).

## 3. 120Hz Rendering & Device Compatibility (`ui/`, `MainActivity.kt`)
- Pins highest display refresh rate at native resolution (`preferredDisplayModeId` + `preferredRefreshRate`).
- Single unified multi-touch pointer router and `drawWithCache` GPU rendering keep hot keypad and desk-panning paths allocation-free and recomposition-free.
- Locks physical chassis aspect ratio in both width and height across 16:9–22:9 phones, foldables, and tablets, scales engraved hardware labels proportionally to chassis width (immune to large system font scaling), disables OEM Force-Dark inversion, and supports display cutouts (`shortEdges`) and predictive back (`enableOnBackInvokedCallback`).

## 4. Persistent Zero-Permission Local Storage (`data/`)
- Room database (`AppDatabase`) uses soft-delete timestamps (no SQL `DELETE` queries) across history, label archive, groups, and category overrides.
- Continuously syncs a readable text backup (`Documents/NotluHesap_Gecmis.txt`) via Scoped Storage `MediaStore.Files` (API 29+) / app-scoped Documents (API 24–28) and SAF export without requesting storage permissions.
