package com.example.domain.math

import androidx.compose.runtime.Immutable
import com.example.util.AppLocale
import java.math.BigDecimal
import java.math.BigInteger
import java.math.MathContext
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ProportionMode(val title: String, val subtitle: String) {
    DIRECT("Doğru Orantı", "Biri artarken diğeri de artar"),
    INVERSE("Ters Orantı", "Biri artarken diğeri azalır")
}

enum class ProportionSolveTarget {
    SOLVE_X,
    SOLVE_C
}

enum class ProportionErrorCode {
    A_ZERO,
    B_ZERO,
    C_ZERO,
    RESULT_ZERO,
    OVERFLOW
}

@Immutable
data class ProportionCalculation(
    val isValid: Boolean,
    val canonicalX: String = "",
    val formattedX: String = "",
    val formulaStep: String = "",
    val errorMessage: String? = null,
    val errorCode: ProportionErrorCode? = null
)

enum class FileSizeUnit(val label: String, val bytesPerUnit: BigDecimal) {
    KB("KB", BigDecimal("1024")),
    MB("MB", BigDecimal("1048576")),
    GB("GB", BigDecimal("1073741824")),
    TB("TB", BigDecimal("1099511627776"))
}

enum class SpeedUnit(val label: String, val bytesPerSecond: BigDecimal) {
    KBPS_BYTE("KB/s", BigDecimal("1024")),
    MBPS_BYTE("MB/s", BigDecimal("1048576")),
    MBPS_BIT("Mbps", BigDecimal("131072")),      // 1 MB/s = 8 Mbps (1048576 / 8 = 131072 B/s)
    GBPS_BIT("Gbps", BigDecimal("131072000"))    // 1000 Mbps
}

enum class DownloadTransferUnit {
    SECONDS,
    MINUTES,
    HOURS
}

enum class DownloadErrorCode {
    SIZE_NEGATIVE,
    SPEED_NON_POSITIVE,
    DOWNLOADED_INVALID,
    DOWNLOADED_NEGATIVE,
    OVERFLOW
}

enum class UnitPriceCategory {
    WEIGHT,
    VOLUME,
    COUNT;

    fun availableUnits(): List<UnitPriceUnit> = when (this) {
        WEIGHT -> listOf(UnitPriceUnit.GRAM, UnitPriceUnit.KILOGRAM)
        VOLUME -> listOf(UnitPriceUnit.MILLILITER, UnitPriceUnit.LITER)
        COUNT -> listOf(UnitPriceUnit.PIECE)
    }

    fun defaultUnit(): UnitPriceUnit = when (this) {
        WEIGHT -> UnitPriceUnit.GRAM
        VOLUME -> UnitPriceUnit.MILLILITER
        COUNT -> UnitPriceUnit.PIECE
    }

    fun baseUnitLabel(isTurkish: Boolean): String = when (this) {
        WEIGHT -> "kg"
        VOLUME -> "L"
        COUNT -> if (isTurkish) "adet" else "pc"
    }
}

enum class UnitPriceUnit(
    val category: UnitPriceCategory,
    val factorToBase: BigDecimal
) {
    GRAM(UnitPriceCategory.WEIGHT, BigDecimal("0.001")),
    KILOGRAM(UnitPriceCategory.WEIGHT, BigDecimal.ONE),
    MILLILITER(UnitPriceCategory.VOLUME, BigDecimal("0.001")),
    LITER(UnitPriceCategory.VOLUME, BigDecimal.ONE),
    PIECE(UnitPriceCategory.COUNT, BigDecimal.ONE);

    fun shortLabel(isTurkish: Boolean): String = when (this) {
        GRAM -> if (isTurkish) "gr" else "g"
        KILOGRAM -> "kg"
        MILLILITER -> "ml"
        LITER -> "L"
        PIECE -> if (isTurkish) "adet" else "pc"
    }
}

enum class UnitPriceWinner {
    PRODUCT_A,
    PRODUCT_B,
    EQUAL
}

enum class UnitPriceErrorCode {
    QUANTITY_NON_POSITIVE,
    PRICE_NEGATIVE,
    OVERFLOW
}

@Immutable
data class UnitPriceComparison(
    val isValid: Boolean,
    val category: UnitPriceCategory = UnitPriceCategory.WEIGHT,
    val winner: UnitPriceWinner = UnitPriceWinner.EQUAL,
    val baseUnitLabel: String = "kg",
    val unitPriceACanonical: String = "",
    val unitPriceBCanonical: String = "",
    val unitPriceAFormatted: String = "",
    val unitPriceBFormatted: String = "",
    val diffPerBaseUnitCanonical: String = "",
    val diffPerBaseUnitFormatted: String = "",
    val savingsPercentCanonical: String = "",
    val savingsPercentFormatted: String = "",
    val cheaperUnitPriceCanonical: String = "",
    val errorMessage: String? = null,
    val errorCode: UnitPriceErrorCode? = null
)

@Immutable
data class DownloadCalculation(
    val isValid: Boolean,
    val totalSeconds: BigDecimal = BigDecimal.ZERO,
    val transferCanonicalValue: String = "",
    val transferUnitLabel: String = "",
    val transferUnit: DownloadTransferUnit = DownloadTransferUnit.SECONDS,
    val canonicalSpeedMBps: String = "",
    val formattedDuration: String = "",
    val speedMBpsFormatted: String = "",
    val speedMbpsFormatted: String = "",
    val remainingSizeFormatted: String = "",
    val etaClockFormatted: String = "",
    val errorMessage: String? = null,
    val errorCode: DownloadErrorCode? = null
)

object DeskMathCalculators {

    private val MC = MathContext(64, RoundingMode.HALF_UP)
    private val SECONDS_PER_MINUTE_BD = BigDecimal("60")
    private val SECONDS_PER_HOUR_BD = BigDecimal("3600")
    private val SECONDS_PER_DAY_BD = BigDecimal("86400")
    private val SECONDS_PER_YEAR_BD = BigDecimal("31536000") // 365 days
    private val MAX_ETA_SECONDS_BD = SECONDS_PER_YEAR_BD
    private val MIN_DISPLAY_SECONDS_BD = BigDecimal("0.0095")
    private val SUB_MINUTE_CUTOFF = BigDecimal("59.95")
    private val THOUSAND_YEARS_SECONDS = BigInteger.valueOf(31_536_000_000L) // 1000 * 365 days
    private val THOUSAND_YEARS_SECONDS_BD = BigDecimal("31536000000")
    private val BI_86400 = BigInteger.valueOf(86400L)
    private val BI_3600 = BigInteger.valueOf(3600L)
    private val BI_60 = BigInteger.valueOf(60L)
    private val BI_365 = BigInteger.valueOf(365L)
    private val BD_100 = BigDecimal("100")
    private val BD_1000 = BigDecimal("1000")
    private val PERCENT_SMALL_THRESHOLD = BigDecimal("0.1")
    private val METRIC_SCALE_2_MIN = BigDecimal("0.01")
    private val METRIC_SCALE_4_MIN = BigDecimal("0.0001")
    private val METRIC_SCALE_6_MIN = BigDecimal("0.000001")

    private val etaDateFormatTr = ThreadLocal.withInitial {
        SimpleDateFormat("dd MMM HH:mm", AppLocale.TURKISH)
    }
    private val etaDateFormatEn = ThreadLocal.withInitial {
        SimpleDateFormat("dd MMM HH:mm", AppLocale.ENGLISH)
    }
    private val etaClockFormat = ThreadLocal.withInitial {
        SimpleDateFormat("HH:mm", Locale.US)
    }

    private fun exactMulDiv(num1: BigDecimal, num2: BigDecimal, denom: BigDecimal): BigDecimal {
        val r1 = BigRational.fromBigDecimalOrNull(num1)
        val r2 = BigRational.fromBigDecimalOrNull(num2)
        val rd = BigRational.fromBigDecimalOrNull(denom)
        if (r1 != null && r2 != null && rd != null && !rd.isZero) {
            val exact = r1.multiply(r2)?.divide(rd)
            if (exact != null) return exact.toBigDecimal(MC)
        }
        return num1.multiply(num2, MC).divide(denom, MC)
    }

    private fun exactUnitPrice(
        price: BigDecimal,
        qty: BigDecimal,
        factorToBase: BigDecimal
    ): Pair<BigRational?, BigDecimal> {
        val rPrice = BigRational.fromBigDecimalOrNull(price)
        val rQty = BigRational.fromBigDecimalOrNull(qty)
        val rFactor = BigRational.fromBigDecimalOrNull(factorToBase)
        if (rPrice != null && rQty != null && rFactor != null) {
            val baseQty = rQty.multiply(rFactor)
            if (baseQty != null && !baseQty.isZero) {
                val rUnit = rPrice.divide(baseQty)
                if (rUnit != null) {
                    return rUnit to rUnit.toBigDecimal(MC)
                }
            }
        }
        val baseQtyDec = qty.multiply(factorToBase, MC)
        return null to price.divide(baseQtyDec, MC)
    }

    /**
     * Compares two products' unit prices (per 1 kg, 1 L, or 1 piece) using exact BigRational
     * + 64-digit BigDecimal arithmetic so repeating fractions and equal ratios are 100% exact.
     */
    fun compareUnitPrices(
        category: UnitPriceCategory,
        rawQtyA: String,
        unitA: UnitPriceUnit,
        rawPriceA: String,
        rawQtyB: String,
        unitB: UnitPriceUnit,
        rawPriceB: String,
        isTurkish: Boolean = true
    ): UnitPriceComparison {
        val safeUnitA = if (unitA.category == category) unitA else category.defaultUnit()
        val safeUnitB = if (unitB.category == category) unitB else category.defaultUnit()
        val baseUnit = category.baseUnitLabel(isTurkish)

        val qtyA = NumberFormatter.parseUserDecimal(rawQtyA)
        val priceA = NumberFormatter.parseUserDecimal(rawPriceA)
        val qtyB = NumberFormatter.parseUserDecimal(rawQtyB)
        val priceB = NumberFormatter.parseUserDecimal(rawPriceB)

        if (qtyA == null || priceA == null || qtyB == null || priceB == null) {
            return UnitPriceComparison(
                isValid = false,
                category = category,
                baseUnitLabel = baseUnit
            )
        }

        if (qtyA <= BigDecimal.ZERO || qtyB <= BigDecimal.ZERO) {
            return UnitPriceComparison(
                isValid = false,
                category = category,
                baseUnitLabel = baseUnit,
                errorMessage = if (isTurkish) "Miktar 0'dan büyük olmalı" else "Quantity must be > 0",
                errorCode = UnitPriceErrorCode.QUANTITY_NON_POSITIVE
            )
        }

        if (priceA < BigDecimal.ZERO || priceB < BigDecimal.ZERO) {
            return UnitPriceComparison(
                isValid = false,
                category = category,
                baseUnitLabel = baseUnit,
                errorMessage = if (isTurkish) "Fiyat negatif olamaz" else "Price cannot be negative",
                errorCode = UnitPriceErrorCode.PRICE_NEGATIVE
            )
        }

        return try {
            val baseQtyADec = qtyA.multiply(safeUnitA.factorToBase, MC)
            val baseQtyBDec = qtyB.multiply(safeUnitB.factorToBase, MC)
            if (baseQtyADec.compareTo(BigDecimal.ZERO) <= 0 ||
                baseQtyBDec.compareTo(BigDecimal.ZERO) <= 0 ||
                !NumberFormatter.isWithinExponentBounds(baseQtyADec) ||
                !NumberFormatter.isWithinExponentBounds(baseQtyBDec)
            ) {
                return UnitPriceComparison(
                    isValid = false,
                    category = category,
                    baseUnitLabel = baseUnit,
                    errorMessage = if (isTurkish) "Sayı sınırı aşıldı" else "Number limit exceeded",
                    errorCode = UnitPriceErrorCode.OVERFLOW
                )
            }

            val (ratA, decA) = exactUnitPrice(priceA, qtyA, safeUnitA.factorToBase)
            val (ratB, decB) = exactUnitPrice(priceB, qtyB, safeUnitB.factorToBase)

            if (!NumberFormatter.isWithinExponentBounds(decA) ||
                !NumberFormatter.isWithinExponentBounds(decB)
            ) {
                return UnitPriceComparison(
                    isValid = false,
                    category = category,
                    baseUnitLabel = baseUnit,
                    errorMessage = if (isTurkish) "Sayı sınırı aşıldı" else "Number limit exceeded",
                    errorCode = UnitPriceErrorCode.OVERFLOW
                )
            }

            val cmp = if (ratA != null && ratB != null) {
                ratA.compareTo(ratB)
            } else {
                decA.compareTo(decB)
            }

            val winner = when {
                cmp < 0 -> UnitPriceWinner.PRODUCT_A
                cmp > 0 -> UnitPriceWinner.PRODUCT_B
                else -> UnitPriceWinner.EQUAL
            }

            val ratDiff = if (ratA != null && ratB != null) ratA.subtract(ratB)?.abs() else null
            val diffDec = ratDiff?.toBigDecimal(MC) ?: decA.subtract(decB, MC).abs()

            val pctDec = if (winner == UnitPriceWinner.EQUAL) {
                BigDecimal.ZERO
            } else {
                val expensiveRat = if (winner == UnitPriceWinner.PRODUCT_A) ratB else ratA
                val expensiveDec = if (winner == UnitPriceWinner.PRODUCT_A) decB else decA
                val exactPct = if (ratDiff != null && expensiveRat != null && !expensiveRat.isZero) {
                    ratDiff.divide(expensiveRat)?.multiply(BigRational.HUNDRED)
                } else {
                    null
                }
                exactPct?.toBigDecimal(MC)
                    ?: diffDec.divide(expensiveDec, MC).multiply(BD_100, MC)
            }

            if (!NumberFormatter.isWithinExponentBounds(diffDec) ||
                !NumberFormatter.isWithinExponentBounds(pctDec)
            ) {
                return UnitPriceComparison(
                    isValid = false,
                    category = category,
                    baseUnitLabel = baseUnit,
                    errorMessage = if (isTurkish) "Sayı sınırı aşıldı" else "Number limit exceeded",
                    errorCode = UnitPriceErrorCode.OVERFLOW
                )
            }

            val canonicalA = NumberFormatter.toCanonical(decA, 4)
            val canonicalB = NumberFormatter.toCanonical(decB, 4)
            val canonicalDiff = NumberFormatter.toCanonical(diffDec, 4)
            val canonicalPct = NumberFormatter.toCanonical(pctDec, 2)
            val cheaperCanonical = if (winner == UnitPriceWinner.PRODUCT_B) canonicalB else canonicalA

            val formattedPct = when {
                pctDec.compareTo(BigDecimal.ZERO) == 0 -> "0"
                pctDec < PERCENT_SMALL_THRESHOLD -> formatAdaptiveMetric(pctDec, defaultScale = 2)
                else -> NumberFormatter.formatCanonicalForDisplay(NumberFormatter.toCanonical(pctDec, 1))
            }

            UnitPriceComparison(
                isValid = true,
                category = category,
                winner = winner,
                baseUnitLabel = baseUnit,
                unitPriceACanonical = canonicalA,
                unitPriceBCanonical = canonicalB,
                unitPriceAFormatted = formatAdaptiveMetric(decA, defaultScale = 2),
                unitPriceBFormatted = formatAdaptiveMetric(decB, defaultScale = 2),
                diffPerBaseUnitCanonical = canonicalDiff,
                diffPerBaseUnitFormatted = formatAdaptiveMetric(diffDec, defaultScale = 2),
                savingsPercentCanonical = canonicalPct,
                savingsPercentFormatted = formattedPct,
                cheaperUnitPriceCanonical = cheaperCanonical
            )
        } catch (_: ArithmeticException) {
            UnitPriceComparison(
                isValid = false,
                category = category,
                baseUnitLabel = baseUnit,
                errorMessage = if (isTurkish) "Sayı sınırı aşıldı" else "Number limit exceeded",
                errorCode = UnitPriceErrorCode.OVERFLOW
            )
        }
    }

    /**
     * Solves A -> B, C -> X for Direct or Inverse Proportion using exact BigDecimal math.
     */
    fun solveProportion(
        mode: ProportionMode,
        rawA: String,
        rawB: String,
        rawC: String,
        isTurkish: Boolean = true
    ): ProportionCalculation {
        val a = NumberFormatter.parseUserDecimal(rawA)
        val b = NumberFormatter.parseUserDecimal(rawB)
        val c = NumberFormatter.parseUserDecimal(rawC)

        if (a == null || b == null || c == null) {
            return ProportionCalculation(isValid = false)
        }

        return try {
            when (mode) {
                ProportionMode.DIRECT -> {
                    if (a.compareTo(BigDecimal.ZERO) == 0) {
                        return ProportionCalculation(
                            isValid = false,
                            errorMessage = if (isTurkish) "A değeri 0 olamaz" else "A cannot be 0",
                            errorCode = ProportionErrorCode.A_ZERO
                        )
                    }
                    val x = exactMulDiv(b, c, a)
                    if (!NumberFormatter.isWithinExponentBounds(x)) {
                        return ProportionCalculation(
                            isValid = false,
                            errorMessage = if (isTurkish) "Sayı sınırı aşıldı" else "Number limit exceeded",
                            errorCode = ProportionErrorCode.OVERFLOW
                        )
                    }
                    val canonical = NumberFormatter.toCanonical(x, maxDisplayScale = 8)
                    val formatted = NumberFormatter.formatCanonicalForDisplay(canonical)
                    val step = "X = (${NumberFormatter.formatCanonicalForDisplay(NumberFormatter.toCanonical(b))} × ${
                        NumberFormatter.formatCanonicalForDisplay(NumberFormatter.toCanonical(c))
                    }) ÷ ${NumberFormatter.formatCanonicalForDisplay(NumberFormatter.toCanonical(a))}"
                    ProportionCalculation(
                        isValid = true,
                        canonicalX = canonical,
                        formattedX = formatted,
                        formulaStep = step
                    )
                }
                ProportionMode.INVERSE -> {
                    if (c.compareTo(BigDecimal.ZERO) == 0) {
                        return ProportionCalculation(
                            isValid = false,
                            errorMessage = if (isTurkish) "C değeri 0 olamaz" else "C cannot be 0",
                            errorCode = ProportionErrorCode.C_ZERO
                        )
                    }
                    val x = exactMulDiv(a, b, c)
                    if (!NumberFormatter.isWithinExponentBounds(x)) {
                        return ProportionCalculation(
                            isValid = false,
                            errorMessage = if (isTurkish) "Sayı sınırı aşıldı" else "Number limit exceeded",
                            errorCode = ProportionErrorCode.OVERFLOW
                        )
                    }
                    val canonical = NumberFormatter.toCanonical(x, maxDisplayScale = 8)
                    val formatted = NumberFormatter.formatCanonicalForDisplay(canonical)
                    val step = "X = (${NumberFormatter.formatCanonicalForDisplay(NumberFormatter.toCanonical(a))} × ${
                        NumberFormatter.formatCanonicalForDisplay(NumberFormatter.toCanonical(b))
                    }) ÷ ${NumberFormatter.formatCanonicalForDisplay(NumberFormatter.toCanonical(c))}"
                    ProportionCalculation(
                        isValid = true,
                        canonicalX = canonical,
                        formattedX = formatted,
                        formulaStep = step
                    )
                }
            }
        } catch (_: ArithmeticException) {
            ProportionCalculation(
                isValid = false,
                errorMessage = if (isTurkish) "Sayı sınırı aşıldı" else "Number limit exceeded",
                errorCode = ProportionErrorCode.OVERFLOW
            )
        }
    }

    /**
     * Reverse-solves A -> B, C -> X for C given A, B, and desired result X.
     * - Direct:  A / B = C / X  =>  C = (A × X) / B
     * - Inverse: A × B = C × X  =>  C = (A × B) / X
     */
    fun solveProportionForC(
        mode: ProportionMode,
        rawA: String,
        rawB: String,
        rawX: String,
        isTurkish: Boolean = true
    ): ProportionCalculation {
        val a = NumberFormatter.parseUserDecimal(rawA)
        val b = NumberFormatter.parseUserDecimal(rawB)
        val x = NumberFormatter.parseUserDecimal(rawX)

        if (a == null || b == null || x == null) {
            return ProportionCalculation(isValid = false)
        }

        return try {
            when (mode) {
                ProportionMode.DIRECT -> {
                    if (b.compareTo(BigDecimal.ZERO) == 0) {
                        return ProportionCalculation(
                            isValid = false,
                            errorMessage = if (isTurkish) "B değeri 0 olamaz" else "B cannot be 0",
                            errorCode = ProportionErrorCode.B_ZERO
                        )
                    }
                    val c = exactMulDiv(a, x, b)
                    if (!NumberFormatter.isWithinExponentBounds(c)) {
                        return ProportionCalculation(
                            isValid = false,
                            errorMessage = if (isTurkish) "Sayı sınırı aşıldı" else "Number limit exceeded",
                            errorCode = ProportionErrorCode.OVERFLOW
                        )
                    }
                    val canonical = NumberFormatter.toCanonical(c, maxDisplayScale = 8)
                    val formatted = NumberFormatter.formatCanonicalForDisplay(canonical)
                    val step = "C = (${NumberFormatter.formatCanonicalForDisplay(NumberFormatter.toCanonical(a))} × ${
                        NumberFormatter.formatCanonicalForDisplay(NumberFormatter.toCanonical(x))
                    }) ÷ ${NumberFormatter.formatCanonicalForDisplay(NumberFormatter.toCanonical(b))}"
                    ProportionCalculation(
                        isValid = true,
                        canonicalX = canonical,
                        formattedX = formatted,
                        formulaStep = step
                    )
                }
                ProportionMode.INVERSE -> {
                    if (x.compareTo(BigDecimal.ZERO) == 0) {
                        return ProportionCalculation(
                            isValid = false,
                            errorMessage = if (isTurkish) "Sonuç 0 olamaz" else "Result cannot be 0",
                            errorCode = ProportionErrorCode.RESULT_ZERO
                        )
                    }
                    val c = exactMulDiv(a, b, x)
                    if (!NumberFormatter.isWithinExponentBounds(c)) {
                        return ProportionCalculation(
                            isValid = false,
                            errorMessage = if (isTurkish) "Sayı sınırı aşıldı" else "Number limit exceeded",
                            errorCode = ProportionErrorCode.OVERFLOW
                        )
                    }
                    val canonical = NumberFormatter.toCanonical(c, maxDisplayScale = 8)
                    val formatted = NumberFormatter.formatCanonicalForDisplay(canonical)
                    val step = "C = (${NumberFormatter.formatCanonicalForDisplay(NumberFormatter.toCanonical(a))} × ${
                        NumberFormatter.formatCanonicalForDisplay(NumberFormatter.toCanonical(b))
                    }) ÷ ${NumberFormatter.formatCanonicalForDisplay(NumberFormatter.toCanonical(x))}"
                    ProportionCalculation(
                        isValid = true,
                        canonicalX = canonical,
                        formattedX = formatted,
                        formulaStep = step
                    )
                }
            }
        } catch (_: ArithmeticException) {
            ProportionCalculation(
                isValid = false,
                errorMessage = if (isTurkish) "Sayı sınırı aşıldı" else "Number limit exceeded",
                errorCode = ProportionErrorCode.OVERFLOW
            )
        }
    }

    /**
     * Computes remaining download time, MB/s <-> Mbps equivalence, and ETA clock time.
     */
    fun calculateDownload(
        rawTotalSize: String,
        sizeUnit: FileSizeUnit,
        rawDownloaded: String,
        rawSpeed: String,
        speedUnit: SpeedUnit,
        nowMillis: Long = System.currentTimeMillis(),
        isTurkish: Boolean = true
    ): DownloadCalculation {
        val totalSize = NumberFormatter.parseUserDecimal(rawTotalSize)
        val speed = NumberFormatter.parseUserDecimal(rawSpeed)

        if (totalSize == null || speed == null) {
            return DownloadCalculation(isValid = false)
        }
        if (totalSize < BigDecimal.ZERO) {
            return DownloadCalculation(
                isValid = false,
                errorMessage = if (isTurkish) "Dosya boyutu negatif olamaz" else "File size cannot be negative",
                errorCode = DownloadErrorCode.SIZE_NEGATIVE
            )
        }
        if (speed <= BigDecimal.ZERO) {
            return DownloadCalculation(
                isValid = false,
                errorMessage = if (isTurkish) "İndirme hızı 0'dan büyük olmalı" else "Download speed must be > 0",
                errorCode = DownloadErrorCode.SPEED_NON_POSITIVE
            )
        }

        val downloaded = if (rawDownloaded.isBlank()) {
            BigDecimal.ZERO
        } else {
            NumberFormatter.parseUserDecimal(rawDownloaded)
                ?: return DownloadCalculation(
                    isValid = false,
                    errorMessage = if (isTurkish) "Geçersiz indirilen miktar" else "Invalid downloaded amount",
                    errorCode = DownloadErrorCode.DOWNLOADED_INVALID
                )
        }

        if (downloaded < BigDecimal.ZERO) {
            return DownloadCalculation(
                isValid = false,
                errorMessage = if (isTurkish) "İndirilen miktar negatif olamaz" else "Downloaded amount cannot be negative",
                errorCode = DownloadErrorCode.DOWNLOADED_NEGATIVE
            )
        }

        return try {
            val remainingUnitAmount = totalSize.subtract(downloaded, MC).max(BigDecimal.ZERO)
            val remainingBytes = remainingUnitAmount.multiply(sizeUnit.bytesPerUnit, MC)
            val bytesPerSecond = speed.multiply(speedUnit.bytesPerSecond, MC)

            val totalSeconds = if (remainingBytes.compareTo(BigDecimal.ZERO) == 0) {
                BigDecimal.ZERO
            } else {
                remainingBytes.divide(bytesPerSecond, MC)
            }

            if (!NumberFormatter.isWithinExponentBounds(totalSeconds) ||
                !NumberFormatter.isWithinExponentBounds(bytesPerSecond) ||
                !NumberFormatter.isWithinExponentBounds(remainingBytes)
            ) {
                return DownloadCalculation(
                    isValid = false,
                    errorMessage = if (isTurkish) "Sayı sınırı aşıldı" else "Number limit exceeded",
                    errorCode = DownloadErrorCode.OVERFLOW
                )
            }

            val mbPerSec = bytesPerSecond.divide(SpeedUnit.MBPS_BYTE.bytesPerSecond, MC)
            val mbpsBit = bytesPerSecond.divide(SpeedUnit.MBPS_BIT.bytesPerSecond, MC)

            val transferCanonical: String
            val transferLabel: String
            val transferUnit: DownloadTransferUnit
            when {
                totalSeconds < SECONDS_PER_MINUTE_BD -> {
                    transferCanonical = NumberFormatter.toCanonical(totalSeconds, 2)
                    transferLabel = if (isTurkish) "İndirme (sn)" else "Download (sec)"
                    transferUnit = DownloadTransferUnit.SECONDS
                }
                totalSeconds < SECONDS_PER_HOUR_BD -> {
                    transferCanonical = NumberFormatter.toCanonical(totalSeconds.divide(SECONDS_PER_MINUTE_BD, MC), 2)
                    transferLabel = if (isTurkish) "İndirme (dk)" else "Download (min)"
                    transferUnit = DownloadTransferUnit.MINUTES
                }
                else -> {
                    transferCanonical = NumberFormatter.toCanonical(totalSeconds.divide(SECONDS_PER_HOUR_BD, MC), 2)
                    transferLabel = if (isTurkish) "İndirme (sa)" else "Download (hr)"
                    transferUnit = DownloadTransferUnit.HOURS
                }
            }

            val etaText = if (totalSeconds > MAX_ETA_SECONDS_BD) {
                if (isTurkish) "> 1 yıl" else "> 1 yr"
            } else {
                // Safe: totalSeconds <= 31_536_000, so millis <= 31_536_000_000 (well within Long range)
                val deltaMillis = totalSeconds.multiply(BD_1000, MC)
                    .setScale(0, RoundingMode.HALF_UP)
                    .longValueExact()
                val etaMillis = nowMillis + deltaMillis
                if (totalSeconds >= SECONDS_PER_DAY_BD) {
                    val fmt = if (isTurkish) etaDateFormatTr.get()!! else etaDateFormatEn.get()!!
                    fmt.format(Date(etaMillis))
                } else {
                    etaClockFormat.get()!!.format(Date(etaMillis))
                }
            }

            DownloadCalculation(
                isValid = true,
                totalSeconds = totalSeconds,
                transferCanonicalValue = transferCanonical,
                transferUnitLabel = transferLabel,
                transferUnit = transferUnit,
                canonicalSpeedMBps = NumberFormatter.toCanonical(mbPerSec, 4),
                formattedDuration = formatDuration(totalSeconds, isTurkish = isTurkish),
                speedMBpsFormatted = "${formatAdaptiveMetric(mbPerSec)} MB/s",
                speedMbpsFormatted = "${formatAdaptiveMetric(mbpsBit)} Mbps",
                remainingSizeFormatted = "${formatAdaptiveMetric(remainingUnitAmount, defaultScale = 4)} ${sizeUnit.label}",
                etaClockFormatted = etaText
            )
        } catch (_: ArithmeticException) {
            DownloadCalculation(
                isValid = false,
                errorMessage = if (isTurkish) "Sayı sınırı aşıldı" else "Number limit exceeded",
                errorCode = DownloadErrorCode.OVERFLOW
            )
        }
    }

    /**
     * Formats positive metrics without collapsing small non-zero values (like 1 KB/s = 0.00098 MB/s)
     * to a misleading "0".
     */
    private fun formatAdaptiveMetric(value: BigDecimal, defaultScale: Int = 2): String {
        if (value.compareTo(BigDecimal.ZERO) == 0) return "0"
        val absVal = value.abs()
        val scale = when {
            absVal >= METRIC_SCALE_2_MIN -> defaultScale
            absVal >= METRIC_SCALE_4_MIN -> maxOf(defaultScale, 4)
            absVal >= METRIC_SCALE_6_MIN -> maxOf(defaultScale, 6)
            else -> maxOf(defaultScale, 8)
        }
        return NumberFormatter.formatCanonicalForDisplay(NumberFormatter.toCanonical(value, scale))
    }

    fun formatDurationTurkish(secondsDecimal: BigDecimal): String =
        formatDuration(secondsDecimal, isTurkish = true)

    fun formatDuration(secondsDecimal: BigDecimal, isTurkish: Boolean): String {
        if (secondsDecimal.compareTo(BigDecimal.ZERO) <= 0) {
            return if (isTurkish) "Tamamlandı" else "Done"
        }

        val secUnit = if (isTurkish) "sn" else "s"
        val minUnit = if (isTurkish) "dk" else "m"
        val hourUnit = if (isTurkish) "sa" else "h"
        val dayUnit = if (isTurkish) "gün" else "d"
        val yearUnit = if (isTurkish) "yıl" else "yr"
        val sp = if (isTurkish) " " else ""

        if (secondsDecimal < BigDecimal.ONE) {
            // O(1) guard prevents huge setScale allocations on extreme sub-second durations (e.g. 1E-9000 s)
            return if (secondsDecimal < MIN_DISPLAY_SECONDS_BD) {
                "< 0.01$sp$secUnit"
            } else {
                "${NumberFormatter.toCanonical(secondsDecimal, 2)}$sp$secUnit"
            }
        }

        // Prevent 59.95..59.999 from rounding to "60 sn"/"60s" instead of "1 dk"/"1m"
        if (secondsDecimal < SUB_MINUTE_CUTOFF) {
            return "${NumberFormatter.toCanonical(secondsDecimal, 1)}$sp$secUnit"
        }

        // Guard against allocating giant BigIntegers for astronomical durations like 1E9000 seconds
        if (secondsDecimal >= THOUSAND_YEARS_SECONDS_BD) {
            return "> 1\u202F000 $yearUnit"
        }

        // Use BigInteger arithmetic so multi-century durations can never overflow Long
        val totalWholeSeconds = secondsDecimal.setScale(0, RoundingMode.HALF_UP).toBigInteger()
        if (totalWholeSeconds >= THOUSAND_YEARS_SECONDS) {
            return "> 1\u202F000 $yearUnit"
        }

        val totalDays = totalWholeSeconds.divide(BI_86400)
        val remAfterDays = totalWholeSeconds.remainder(BI_86400)
        val hours = remAfterDays.divide(BI_3600).toLong()
        val remAfterHours = remAfterDays.remainder(BI_3600)
        val minutes = remAfterHours.divide(BI_60).toLong()
        val seconds = remAfterHours.remainder(BI_60).toLong()

        val parts = mutableListOf<String>()
        if (totalDays >= BI_365) {
            val years = totalDays.divide(BI_365)
            val days = totalDays.remainder(BI_365).toLong()
            parts.add("${NumberFormatter.formatCanonicalForDisplay(years.toString())} $yearUnit")
            if (days > 0L) parts.add("$days$sp$dayUnit")
            if (hours > 0L) parts.add("$hours$sp$hourUnit")
        } else {
            val days = totalDays.toLong()
            if (days > 0L) parts.add("$days$sp$dayUnit")
            if (hours > 0L) parts.add("$hours$sp$hourUnit")
            if (minutes > 0L) parts.add("$minutes$sp$minUnit")
            if (seconds > 0L && days == 0L) parts.add("$seconds$sp$secUnit")
        }
        return parts.joinToString(" ").ifEmpty { "0$sp$secUnit" }
    }
}
