package com.example.domain.math

import androidx.compose.runtime.Immutable
import java.math.BigDecimal
import java.math.BigInteger
import java.math.MathContext
import kotlin.math.abs

/**
 * Exact reduced arbitrary-precision rational number (`num / den`, `den > 0`, `gcd(|num|, den) == 1`).
 *
 * Used by [MathEngine] and [DeskMathCalculators] alongside 64-digit [BigDecimal] so all rational
 * calculator operations (`+`, `−`, `×`, `÷`, `%`, unary `−`) remain 100% free of repeating-decimal
 * drift and catastrophic cancellation (e.g. `(1 ÷ 3) × 3 − 1 == 0`, `((1 ÷ 3) + 1E30) − 1E30 == 1/3`).
 *
 * Strictly bounded by [MAX_BIT_LENGTH] (2048 bits ≈ 616 decimal digits) so extreme chains or huge
 * exponents seamlessly and instantaneously fall back to 64-digit [BigDecimal] without memory or CPU spikes.
 */
@Immutable
class BigRational private constructor(
    val num: BigInteger,
    val den: BigInteger
) {
    val isZero: Boolean get() = num.signum() == 0

    operator fun compareTo(other: BigRational): Int {
        if (this === other) return 0
        val s1 = num.signum()
        val s2 = other.num.signum()
        if (s1 != s2) return s1.compareTo(s2)
        if (s1 == 0) return 0
        if (den == other.den) return num.compareTo(other.num)
        return num.multiply(other.den).compareTo(other.num.multiply(den))
    }

    fun abs(): BigRational = if (num.signum() < 0) negate() else this

    fun negate(): BigRational = if (isZero) ZERO else BigRational(num.negate(), den)

    fun add(other: BigRational): BigRational? {
        if (isZero) return other
        if (other.isZero) return this
        val g = den.gcd(other.den)
        val den1 = den.divide(g)
        val den2 = other.den.divide(g)
        if (num.bitLength() + den2.bitLength() > MAX_INTERMEDIATE_BITS ||
            other.num.bitLength() + den1.bitLength() > MAX_INTERMEDIATE_BITS ||
            den1.bitLength() + other.den.bitLength() > MAX_INTERMEDIATE_BITS
        ) {
            return null
        }
        val newNum = num.multiply(den2).add(other.num.multiply(den1))
        val newDen = den1.multiply(other.den)
        return of(newNum, newDen)
    }

    fun subtract(other: BigRational): BigRational? {
        if (other.isZero) return this
        if (isZero) return other.negate()
        val g = den.gcd(other.den)
        val den1 = den.divide(g)
        val den2 = other.den.divide(g)
        if (num.bitLength() + den2.bitLength() > MAX_INTERMEDIATE_BITS ||
            other.num.bitLength() + den1.bitLength() > MAX_INTERMEDIATE_BITS ||
            den1.bitLength() + other.den.bitLength() > MAX_INTERMEDIATE_BITS
        ) {
            return null
        }
        val newNum = num.multiply(den2).subtract(other.num.multiply(den1))
        val newDen = den1.multiply(other.den)
        return of(newNum, newDen)
    }

    fun multiply(other: BigRational): BigRational? {
        if (isZero || other.isZero) return ZERO
        // Cross-cancel first: because gcd(num, den) == 1 and gcd(other.num, other.den) == 1,
        // the resulting numerator and denominator are guaranteed coprime with zero extra GCD.
        val g1 = num.abs().gcd(other.den)
        val g2 = other.num.abs().gcd(den)
        val a = num.divide(g1)
        val b = den.divide(g2)
        val c = other.num.divide(g2)
        val d = other.den.divide(g1)
        if (a.bitLength() + c.bitLength() > MAX_BIT_LENGTH + 2 ||
            b.bitLength() + d.bitLength() > MAX_BIT_LENGTH + 2
        ) {
            return null
        }
        val newNum = a.multiply(c)
        val newDen = b.multiply(d)
        if (newNum.bitLength() > MAX_BIT_LENGTH || newDen.bitLength() > MAX_BIT_LENGTH) {
            return null
        }
        return BigRational(newNum, newDen)
    }

    fun divide(other: BigRational): BigRational? {
        if (other.isZero) throw ArithmeticException("Division by zero")
        if (isZero) return ZERO
        val recipNum = if (other.num.signum() < 0) other.den.negate() else other.den
        val recipDen = other.num.abs()
        return multiply(BigRational(recipNum, recipDen))
    }

    fun divideByHundred(): BigRational? = divide(HUNDRED)

    fun toBigDecimal(mc: MathContext): BigDecimal {
        if (isZero) return BigDecimal.ZERO
        if (den == BigInteger.ONE) return BigDecimal(num).round(mc)
        return BigDecimal(num).divide(BigDecimal(den), mc)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is BigRational) return false
        return num == other.num && den == other.den
    }

    override fun hashCode(): Int = 31 * num.hashCode() + den.hashCode()

    override fun toString(): String = if (den == BigInteger.ONE) num.toString() else "$num/$den"

    companion object {
        const val MAX_BIT_LENGTH = 2048
        private const val MAX_INTERMEDIATE_BITS = MAX_BIT_LENGTH + 128
        private const val MAX_LITERAL_EXPONENT = 200L

        val ZERO = BigRational(BigInteger.ZERO, BigInteger.ONE)
        val ONE = BigRational(BigInteger.ONE, BigInteger.ONE)
        val HUNDRED = BigRational(BigInteger.valueOf(100L), BigInteger.ONE)

        fun of(numerator: BigInteger, denominator: BigInteger = BigInteger.ONE): BigRational? {
            val denSign = denominator.signum()
            if (denSign == 0) throw ArithmeticException("Division by zero")
            if (numerator.signum() == 0) return ZERO

            val signedNum = if (denSign < 0) numerator.negate() else numerator
            val posDen = if (denSign < 0) denominator.negate() else denominator
            val g = signedNum.abs().gcd(posDen)
            val rn = if (g == BigInteger.ONE) signedNum else signedNum.divide(g)
            val rd = if (g == BigInteger.ONE) posDen else posDen.divide(g)

            if (rn.bitLength() > MAX_BIT_LENGTH || rd.bitLength() > MAX_BIT_LENGTH) {
                return null
            }
            return BigRational(rn, rd)
        }

        fun fromBigDecimalOrNull(value: BigDecimal): BigRational? {
            if (value.compareTo(BigDecimal.ZERO) == 0) return ZERO
            val clean = value.stripTrailingZeros()
            val exp = NumberFormatter.scientificExponent(clean)
            if (abs(exp) > MAX_LITERAL_EXPONENT) return null
            val scale = clean.scale()
            if (abs(scale.toLong()) > MAX_LITERAL_EXPONENT) return null
            val unscaled = clean.unscaledValue()
            if (unscaled.bitLength() > MAX_BIT_LENGTH) return null
            return when {
                scale == 0 -> of(unscaled, BigInteger.ONE)
                scale > 0 -> of(unscaled, BigInteger.TEN.pow(scale))
                else -> {
                    val shift = -scale
                    // 10^shift has ~3.322 * shift bits
                    if (unscaled.bitLength() + shift * 4 > MAX_BIT_LENGTH + 64) return null
                    of(unscaled.multiply(BigInteger.TEN.pow(shift)), BigInteger.ONE)
                }
            }
        }
    }
}
