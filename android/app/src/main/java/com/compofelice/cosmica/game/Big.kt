package com.compofelice.cosmica.game

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonPrimitive
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/**
 * Port of `Shared/Big.swift` (v4.0): a number that keeps going past Double's ~1.8e308.
 *
 * Stored as `mantissa × 10^exponent` with |mantissa| in [1, 10) (or exactly 0) and an
 * integer-valued `exponent` held in a Double, so values reach about 1e(9e15).
 * Non-finite inputs never leak in: NaN becomes 0 and ±∞ becomes ±[MAX].
 *
 * Construct with the top-level factory functions `Big(1e12)`, `Big(5)`, `Big(5L)`,
 * `Big(mantissa, exponent)`, or [Big.parse] for text. Immutable; `==` compares
 * mantissa and exponent (like Swift's synthesized Hashable).
 *
 * Save format: a JSON number while |exponent| < 300, a string ("1.2345e456") past it.
 */
@Serializable(with = BigSerializer::class)
class Big private constructor(
    mantissa: Double,
    exponent: Double,
    @Suppress("UNUSED_PARAMETER") tag: Unit,
) : Comparable<Big> {
    val mantissa: Double = mantissa
    val exponent: Double = exponent

    companion object {
        const val maxExponent: Double = 9e15

        /** Exponent at which a value no longer fits in a Double. */
        private const val doubleExponentLimit: Double = 308.0
        /** Adding a value this many orders of magnitude smaller changes nothing. */
        private const val precisionDigits: Double = 17.0

        val ZERO: Big = Big(0.0, 0.0, Unit)
        val ONE: Big = Big(1.0, 0.0, Unit)
        /** Largest value, about 1e(9e15). Stands in for +∞. */
        val MAX: Big = Big(9.99999999999999, maxExponent, Unit)
        private val NEG_MAX: Big = Big(-9.99999999999999, maxExponent, Unit)

        // Swift-style aliases (`Big.zero`, `Big.one`, `Big.max`).
        val zero: Big get() = ZERO
        val one: Big get() = ONE
        val max: Big get() = MAX

        /** Exact conversion from a Double (NaN → 0, ±∞ → ±max). */
        fun of(value: Double): Big {
            if (value.isNaN() || value == 0.0) return ZERO
            if (value.isInfinite()) return if (value > 0) MAX else NEG_MAX
            return of(value, 0.0)
        }

        /** Any mantissa/exponent pair; normalizes so |mantissa| is in [1, 10). */
        fun of(mantissa: Double, exponent: Double): Big {
            if (mantissa.isNaN() || exponent.isNaN() || mantissa == 0.0) return ZERO
            if (mantissa.isInfinite()) return if (mantissa > 0) MAX else NEG_MAX
            if (exponent.isInfinite()) {
                return if (exponent < 0) ZERO else (if (mantissa > 0) MAX else NEG_MAX)
            }
            var m = mantissa
            var e = floor(exponent)
            // Fold a fractional exponent into the mantissa.
            val frac = exponent - e
            if (frac != 0.0) m *= 10.0.pow(frac)
            if (isNormal(abs(m))) {
                val shift = floor(log10(abs(m)))
                if (shift != 0.0) {
                    m /= 10.0.pow(shift)
                    e += shift
                }
            }
            // log10 rounding can leave the mantissa a hair outside [1, 10).
            if (abs(m) >= 10.0) { m /= 10.0; e += 1.0 }
            if (abs(m) < 1.0) { m *= 10.0; e -= 1.0 }
            return when {
                e > maxExponent -> if (m > 0) MAX else NEG_MAX
                e < -maxExponent -> ZERO
                else -> Big(m, e, Unit)
            }
        }

        /** 10^l for any real l. */
        fun fromLog10(l: Double): Big {
            if (l.isNaN()) return ZERO
            if (l > maxExponent) return MAX
            if (l < -maxExponent) return ZERO
            val e = floor(l)
            return of(10.0.pow(l - e), e)
        }

        /** base^p for a Double base, without overflowing (e.g. a cost curve 1.15^5000). */
        fun power(base: Double, p: Double): Big = of(base).raised(p)

        /** Larger / smaller of two values. */
        fun larger(a: Big, b: Big): Big = if (a < b) b else a
        fun smaller(a: Big, b: Big): Big = if (a < b) a else b

        /** Parses "1.23e456", "1.23E456", "12345" or "1e+20"; null when it isn't a number. */
        fun parse(text: String): Big? {
            val t = text.trim()
            // Plain numbers go through Double. Anything with an exponent is split, since
            // "9.99e-400" quietly underflows to 0 and "1e400" to ∞ as a Double.
            val lower = t.lowercase()
            if (!lower.contains('e')) {
                val d = t.toDoubleOrNull()
                if (d != null && d.isFinite()) return of(d)
            }
            val parts = lower.split("e", limit = 2)
            if (parts.size != 2) return null
            val m = parts[0].toDoubleOrNull() ?: return null
            if (!m.isFinite()) return null
            val e = parts[1].replace("+", "").toDoubleOrNull() ?: return null
            if (!e.isFinite()) return null
            return of(m, e)
        }

        /** Swift's `Double.isNormal`: finite, non-zero and not subnormal. */
        private fun isNormal(x: Double): Boolean =
            x.isFinite() && x != 0.0 && abs(x) >= java.lang.Double.MIN_NORMAL
    }

    // MARK: Properties

    val isZero: Boolean get() = mantissa == 0.0
    val sign: Int get() = if (mantissa > 0) 1 else if (mantissa < 0) -1 else 0
    val magnitude: Big get() = if (mantissa < 0) -this else this

    /** The value as a Double, clamped to ±Double.MAX_VALUE (never ∞/NaN). */
    val double: Double
        get() {
            if (isZero) return 0.0
            if (exponent > doubleExponentLimit) {
                return if (mantissa > 0) Double.MAX_VALUE else -Double.MAX_VALUE
            }
            if (exponent < -323) return 0.0
            val v = mantissa * 10.0.pow(exponent)
            if (v.isFinite()) return v
            return if (mantissa > 0) Double.MAX_VALUE else -Double.MAX_VALUE
        }

    /** Whether `double` is exact (no clamping). */
    val fitsInDouble: Boolean get() = exponent < doubleExponentLimit

    /** log10 of the absolute value (−∞ for zero). Works at any size. */
    val log10Value: Double
        get() = if (isZero) Double.NEGATIVE_INFINITY else exponent + log10(abs(mantissa))

    /** Rounded toward −∞. Values ≥ 1e16 are already whole at Double precision. */
    val floored: Big get() = if (exponent >= 16) this else of(floor(double))

    /** |self|^p, computed in log space so it never overflows. */
    fun raised(p: Double): Big {
        if (isZero) return if (p > 0) ZERO else ONE
        if (p == 0.0) return ONE
        val l = log10Value * p
        if (l.isNaN()) return ZERO
        return fromLog10(l)
    }

    val squareRoot: Big get() = raised(0.5)

    // MARK: Arithmetic

    operator fun plus(b: Big): Big {
        if (isZero) return b
        if (b.isZero) return this
        val hi: Big
        val lo: Big
        if (exponent >= b.exponent) { hi = this; lo = b } else { hi = b; lo = this }
        val diff = hi.exponent - lo.exponent
        if (diff > precisionDigits) return hi
        return of(hi.mantissa + lo.mantissa * 10.0.pow(-diff), hi.exponent)
    }

    operator fun unaryMinus(): Big = Big(-mantissa, exponent, Unit)

    operator fun minus(b: Big): Big = this + (-b)

    operator fun times(b: Big): Big {
        if (isZero || b.isZero) return ZERO
        return of(mantissa * b.mantissa, exponent + b.exponent)
    }

    /** Division by zero gives ±max (0/0 gives 0), never ∞ or NaN. */
    operator fun div(b: Big): Big {
        if (isZero) return ZERO
        if (b.isZero) return if (mantissa > 0) MAX else NEG_MAX
        return of(mantissa / b.mantissa, exponent - b.exponent)
    }

    // Mixed with Double / Int / Long, so call sites can write `stardust * 2` or `cost / 1.5`.
    operator fun plus(b: Double): Big = this + of(b)
    operator fun minus(b: Double): Big = this - of(b)
    operator fun times(b: Double): Big = this * of(b)
    operator fun div(b: Double): Big = this / of(b)
    operator fun plus(b: Int): Big = this + of(b.toDouble())
    operator fun minus(b: Int): Big = this - of(b.toDouble())
    operator fun times(b: Int): Big = this * of(b.toDouble())
    operator fun div(b: Int): Big = this / of(b.toDouble())
    operator fun plus(b: Long): Big = this + of(b.toDouble())
    operator fun minus(b: Long): Big = this - of(b.toDouble())
    operator fun times(b: Long): Big = this * of(b.toDouble())
    operator fun div(b: Long): Big = this / of(b.toDouble())

    // MARK: Comparison

    private fun lessThan(b: Big): Boolean {
        if (sign != b.sign) return sign < b.sign
        if (isZero) return false   // both zero
        if (exponent != b.exponent) {
            // Positive: bigger exponent is bigger. Negative: the reverse.
            return if (sign > 0) exponent < b.exponent else exponent > b.exponent
        }
        return mantissa < b.mantissa
    }

    override fun compareTo(other: Big): Int = when {
        lessThan(other) -> -1
        other.lessThan(this) -> 1
        else -> 0
    }

    operator fun compareTo(other: Double): Int = compareTo(of(other))
    operator fun compareTo(other: Int): Int = compareTo(of(other.toDouble()))
    operator fun compareTo(other: Long): Int = compareTo(of(other.toDouble()))

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Big) return false
        return mantissa == other.mantissa && exponent == other.exponent
    }

    override fun hashCode(): Int {
        val m = if (mantissa == 0.0) 0.0 else mantissa   // -0.0 and 0.0 are equal
        val e = if (exponent == 0.0) 0.0 else exponent
        return 31 * m.hashCode() + e.hashCode()
    }

    // MARK: Text

    /** "1.23456789012345e456" (round-trips through [parse]). Same text as Swift's `%.15ge%.0f`. */
    override fun toString(): String {
        if (isZero) return "0"
        return formatG15(mantissa) + "e" + exponent.toLong().toString()
    }

    val description: String get() = toString()
}

/** C's `%.15g` for a mantissa in [1, 10): 15 significant digits, trailing zeros removed. */
private fun formatG15(m: Double): String =
    BigDecimal(m).round(MathContext(15, RoundingMode.HALF_EVEN)).stripTrailingZeros().toPlainString()

// MARK: - Factories (read like the Swift initializers)

fun Big(value: Double): Big = Big.of(value)
fun Big(value: Int): Big = Big.of(value.toDouble())
fun Big(value: Long): Big = Big.of(value.toDouble())
fun Big(mantissa: Double, exponent: Double): Big = Big.of(mantissa, exponent)

// MARK: - Double/Int on the left

operator fun Double.plus(b: Big): Big = Big.of(this) + b
operator fun Double.minus(b: Big): Big = Big.of(this) - b
operator fun Double.times(b: Big): Big = Big.of(this) * b
operator fun Double.div(b: Big): Big = Big.of(this) / b
operator fun Int.plus(b: Big): Big = Big.of(this.toDouble()) + b
operator fun Int.minus(b: Big): Big = Big.of(this.toDouble()) - b
operator fun Int.times(b: Big): Big = Big.of(this.toDouble()) * b
operator fun Int.div(b: Big): Big = Big.of(this.toDouble()) / b
operator fun Double.compareTo(b: Big): Int = Big.of(this).compareTo(b)
operator fun Int.compareTo(b: Big): Int = Big.of(this.toDouble()).compareTo(b)

// MARK: - Serialization

/**
 * Writes a JSON number while |exponent| < 300 (so saves stay readable as plain numbers),
 * a string ("1.25e456") past it. Reads either.
 */
object BigSerializer : KSerializer<Big> {
    /** 2^53: every whole Double below this is an exact Long. */
    private const val MAX_EXACT_LONG: Double = 9_007_199_254_740_992.0

    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("com.compofelice.cosmica.game.Big", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: Big) {
        if (abs(value.exponent) < 300) {
            val d = value.double
            // Swift's JSONEncoder writes whole numbers without ".0" (e.g. 12345); match it.
            if (encoder is JsonEncoder && d == floor(d) && abs(d) < MAX_EXACT_LONG) {
                encoder.encodeJsonElement(JsonPrimitive(d.toLong()))
            } else {
                encoder.encodeDouble(d)
            }
        } else {
            encoder.encodeString(value.toString())
        }
    }

    override fun deserialize(decoder: Decoder): Big {
        if (decoder is JsonDecoder) {
            val element = decoder.decodeJsonElement()
            val p = element as? JsonPrimitive ?: throw SerializationException("Not a number: $element")
            if (!p.isString) {
                val d = p.content.toDoubleOrNull() ?: throw SerializationException("Not a number: ${p.content}")
                return Big.of(d)
            }
            return Big.parse(p.content) ?: throw SerializationException("Not a number: ${p.content}")
        }
        val s = decoder.decodeString()
        return Big.parse(s) ?: throw SerializationException("Not a number: $s")
    }
}
