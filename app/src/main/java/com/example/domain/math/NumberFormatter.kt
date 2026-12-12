package com.example.domain.math

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.abs

/**
 * Unambiguous number formatter and parser.
 *
 * Design invariants preventing comma/dot confusion and precision bugs:
 * - Internal canonical format ALWAYS uses '.' as decimal separator and NO thousands separators.
 * - Display format uses narrow no-break space ('\u202F') as thousands separator and '.' as decimal point,
 *   matching the '.' keypad key directly so digits, thousands, and decimals can never be confused.
 * - Scientific notation bounds are checked BEFORE decimal-scale rounding so tiny values (< 1E-8)
 *   never silently collapse to zero and huge values (>= 1E15) never allocate giant unscaled BigIntegers.
 * - Guard-digit noise from 40-digit internal arithmetic (e.g. 1/3 * 3 = 0.9999...9999) is stripped
 *   at 30 significant digits so exact rational/integer results round cleanly.
 * - User keyboard inputs (in Ratio & Download notebooks) validate thousands-grouping structure so
 *   malformed inputs like "12.5.3" are rejected instead of silently turning into "1253".
 */
object NumberFormatter {

    const val THOUSANDS_SEP = '\u202F'
    const val DECIMAL_POINT = '.'
    const val MAX_ABS_EXPONENT = 9999L

    private val SCIENTIFIC_HIGH = BigDecimal("1E15")
    private val SCIENTIFIC_LOW = BigDecimal("1E-8")
    private val GUARD_STRIP_MC = MathContext(30, RoundingMode.HALF_UP)
    private val SCIENTIFIC_MC = MathContext(10, RoundingMode.HALF_UP)

    private val THOUSANDS_DOT_REGEX = Regex("^[+-]?\\d{1,3}(\\.\\d{3})+$")
    private val THOUSANDS_COMMA_REGEX = Regex("^[+-]?\\d{1,3}(,\\d{3})+$")
    private val MIXED_DOT_THOUSANDS_COMMA_DEC = Regex("^[+-]?\\d{1,3}(\\.\\d{3})+,\\d+$")
    private val MIXED_COMMA_THOUSANDS_DOT_DEC = Regex("^[+-]?\\d{1,3}(,\\d{3})+\\.\\d+$")
    private val STRICT_CANONICAL_TOKEN_REGEX = Regex("^-?(?:\\d+(?:\\.\\d*)?|\\.\\d+)(?:[Ee][+-]?\\d+)?$|^-$")

    /**
     * Returns the base-10 scientific exponent of a non-zero BigDecimal without risk of Int overflow.
     */
    fun scientificExponent(value: BigDecimal): Long {
        if (value.compareTo(BigDecimal.ZERO) == 0) return 0L
        return value.precision().toLong() - value.scale().toLong() - 1L
    }

    /**
     * Checks that a BigDecimal's magnitude is within safe finite calculator bounds (|exp| <= 9999).
     */
    fun isWithinExponentBounds(value: BigDecimal): Boolean {
        if (value.compareTo(BigDecimal.ZERO) == 0) return true
        return abs(scientificExponent(value)) <= MAX_ABS_EXPONENT
    }

    /**
     * Converts a BigDecimal to a clean canonical string (no trailing zeros, no thousands separators).
     */
    fun toCanonical(value: BigDecimal, maxDisplayScale: Int = 12): String {
        if (value.compareTo(BigDecimal.ZERO) == 0) return "0"

        // Strip 40-digit internal guard noise (e.g., 0.9999999999999999999999999999999999999999 -> 1)
        val normalized = if (value.precision() > 30) {
            value.round(GUARD_STRIP_MC).stripTrailingZeros()
        } else {
            value.stripTrailingZeros()
        }

        if (normalized.compareTo(BigDecimal.ZERO) == 0) return "0"

        val exp = scientificExponent(normalized)
        if (exp >= 15L || exp < -8L) {
            val sci = normalized.round(SCIENTIFIC_MC).stripTrailingZeros()
            if (sci.compareTo(BigDecimal.ZERO) == 0) return "0"
            val sciAbs = sci.abs()
            // If rounding a boundary value like 9.9999999999E-9 bumped it to 1E-8, emit plain string
            return if (sciAbs >= SCIENTIFIC_LOW && sciAbs < SCIENTIFIC_HIGH) {
                val plain = sci.toPlainString()
                if (plain == "-0") "0" else plain
            } else {
                sci.toString()
            }
        }

        val rounded = normalized.setScale(maxDisplayScale, RoundingMode.HALF_UP)
            .stripTrailingZeros()

        if (rounded.compareTo(BigDecimal.ZERO) == 0) return "0"

        if (rounded.abs() >= SCIENTIFIC_HIGH) {
            return rounded.round(SCIENTIFIC_MC).stripTrailingZeros().toString()
        }

        val plain = rounded.toPlainString()
        return if (plain == "-0") "0" else plain
    }

    /**
     * Formats a canonical number string (e.g. "12500.75", "12500.", "-0.05") for crisp display
     * using narrow spaces for thousands grouping: "12 500.75".
     */
    fun formatCanonicalForDisplay(canonical: String): String {
        if (canonical.isEmpty()) return ""
        if (canonical == "-" || canonical == "−") return "−"

        val normalized = canonical.replace('−', '-').trim()
        if (normalized.contains('E') || normalized.contains('e')) {
            return normalized.replace('-', '−')
        }

        val isNegative = normalized.startsWith("-")
        val unsigned = if (isNegative) normalized.substring(1) else normalized

        val dotIndex = unsigned.indexOf('.')
        val integerPart = if (dotIndex >= 0) unsigned.substring(0, dotIndex) else unsigned
        val hasDot = dotIndex >= 0
        val fractionalPart = if (dotIndex >= 0) unsigned.substring(dotIndex + 1) else ""

        val groupedInt = groupThousands(integerPart)
        val prefix = if (isNegative) "−" else ""

        return buildString {
            append(prefix)
            append(groupedInt)
            if (hasDot) {
                append(DECIMAL_POINT)
                append(fractionalPart)
            }
        }
    }

    private fun groupThousands(digits: String): String {
        if (digits.length <= 3) return digits
        val sb = StringBuilder(digits.length + digits.length / 3)
        val firstGroupLen = digits.length % 3
        var idx = 0
        if (firstGroupLen > 0) {
            sb.append(digits, 0, firstGroupLen)
            idx = firstGroupLen
        }
        while (idx < digits.length) {
            if (sb.isNotEmpty()) sb.append(THOUSANDS_SEP)
            sb.append(digits, idx, idx + 3)
            idx += 3
        }
        return sb.toString()
    }

    /**
     * Returns true if [raw] is already a strict canonical NumberToken string (including in-progress
     * keypad drafts like "12.", "-0.", "-", or full 16–20 digit integers) that requires no
     * reformatting or rounding when persisted/reloaded from JSON.
     */
    fun isStrictCanonicalToken(raw: String): Boolean {
        if (raw.isEmpty() || !STRICT_CANONICAL_TOKEN_REGEX.matches(raw)) return false
        if (raw == "-") return true
        val cleaned = if (raw.endsWith(".")) raw.dropLast(1) else raw
        if (cleaned.isEmpty() || cleaned == "-") return true
        val bd = cleaned.toBigDecimalOrNull() ?: return false
        return isWithinExponentBounds(bd)
    }

    /**
     * Sanitizes any canonical/external numeric string strictly to pure canonical form
     * ("-12345.67") before inserting into a NumberToken. Preserves up to 20 decimal places
     * for high-precision user/backup numbers. Returns null if invalid or out of bounds.
     */
    fun sanitizeToCanonical(input: String): String? {
        val bd = parseUserDecimal(input) ?: return null
        if (!isWithinExponentBounds(bd)) return null
        if (bd.compareTo(BigDecimal.ZERO) == 0) return "0"
        if (!input.contains('E', ignoreCase = true)) {
            val stripped = bd.stripTrailingZeros()
            val exp = scientificExponent(stripped)
            if (exp in 0L..19L && stripped.scale() <= 20 && stripped.precision() <= 20) {
                val plain = stripped.toPlainString()
                return if (plain == "-0") "0" else plain
            }
        }
        val desiredScale = bd.scale().coerceIn(12, 20)
        return toCanonical(bd, maxDisplayScale = desiredScale)
    }

    /**
     * Smart, locale-safe parser for free-text numeric fields (Ratio & Download Speed).
     * Handles:
     * - "1250.5" -> 1250.5
     * - "1250,5" -> 1250.5
     * - "1.250,75" -> 1250.75
     * - "1,250.75" -> 1250.75
     * - "1 250.75" or "1\u202F250,75" -> 1250.75
     * - "1.250.000" -> 1250000
     * Rejects malformed multi-separator typos such as "12.5.3" or "1.2,34".
     */
    fun parseUserDecimal(rawInput: String): BigDecimal? {
        val cleaned = rawInput
            .trim()
            .replace("\u202F", "")
            .replace("\u00A0", "")
            .replace(" ", "")
            .replace("_", "")
            .replace('−', '-')

        if (cleaned.isEmpty() || cleaned == "-" || cleaned == "+" || cleaned == "." || cleaned == ",") {
            return null
        }

        // Handle scientific notation directly if present
        if (cleaned.contains('E') || cleaned.contains('e')) {
            val dotCount = cleaned.count { it == '.' }
            val commaCount = cleaned.count { it == ',' }
            if (dotCount + commaCount > 1) return null
            val bd = cleaned.replace(',', '.').toBigDecimalOrNull() ?: return null
            if (bd.compareTo(BigDecimal.ZERO) == 0) return BigDecimal.ZERO
            return if (isWithinExponentBounds(bd)) bd else null
        }

        val dotCount = cleaned.count { it == '.' }
        val commaCount = cleaned.count { it == ',' }

        val canonical = when {
            dotCount > 0 && commaCount > 0 -> {
                when {
                    MIXED_DOT_THOUSANDS_COMMA_DEC.matches(cleaned) ->
                        cleaned.replace(".", "").replace(',', '.')
                    MIXED_COMMA_THOUSANDS_DOT_DEC.matches(cleaned) ->
                        cleaned.replace(",", "")
                    else -> return null
                }
            }
            commaCount > 1 -> {
                if (!THOUSANDS_COMMA_REGEX.matches(cleaned)) return null
                cleaned.replace(",", "")
            }
            dotCount > 1 -> {
                if (!THOUSANDS_DOT_REGEX.matches(cleaned)) return null
                cleaned.replace(".", "")
            }
            commaCount == 1 -> {
                cleaned.replace(',', '.')
            }
            else -> cleaned
        }

        val bd = canonical.toBigDecimalOrNull() ?: return null
        if (bd.compareTo(BigDecimal.ZERO) == 0) return BigDecimal.ZERO
        return if (isWithinExponentBounds(bd)) bd else null
    }
}
