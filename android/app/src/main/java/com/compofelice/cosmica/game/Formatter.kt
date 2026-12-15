package com.compofelice.cosmica.game

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/**
 * Port of `Services/Formatter.swift`: compact formatter for cosmic-scale numbers.
 * 1.23K / 4.56M / 7.89B / 1.23T / 4.56Qa…, scientific from 1e66 ("4.82e71", "1.23e12,345").
 *
 * Fixed-point text uses C `printf` rounding (exact binary value, ties to even) so labels match iOS
 * digit for digit; Java's `String.format("%.2f")` rounds differently on some values.
 */
object Formatter {
    private data class Rung(val threshold: Double, val suffix: String)

    /** Suffix ladder (powers of 1000). Order: largest threshold first. */
    private val ladder: List<Rung> = listOf(
        Rung(1e63, "Vg"),  // Vigintillion (v3.2)
        Rung(1e60, "Nvd"), // Novemdecillion
        Rung(1e57, "Ocd"), // Octodecillion
        Rung(1e54, "Spd"), // Septendecillion
        Rung(1e51, "Sxd"), // Sexdecillion
        Rung(1e48, "Qid"), // Quindecillion
        Rung(1e45, "Qad"), // Quattuordecillion
        Rung(1e42, "Td"),  // Tredecillion
        Rung(1e39, "Dd"),  // Duodecillion
        Rung(1e36, "Ud"),  // Undecillion
        Rung(1e33, "Dc"),  // Decillion
        Rung(1e30, "No"),  // Nonillion
        Rung(1e27, "Oc"),  // Octillion
        Rung(1e24, "Sp"),  // Septillion
        Rung(1e21, "Sx"),  // Sextillion
        Rung(1e18, "Qi"),  // Quintillion
        Rung(1e15, "Qa"),  // Quadrillion
        Rung(1e12, "T"),
        Rung(1e9,  "B"),
        Rung(1e6,  "M"),
        Rung(1e3,  "K"),
    )

    /** First value shown in scientific notation (1000 × the top suffix). */
    const val scientificFrom: Double = 1e66

    /** C `%.<decimals>f`. */
    fun fixed(value: Double, decimals: Int): String =
        BigDecimal(value).setScale(decimals, RoundingMode.HALF_EVEN).toPlainString()

    /** Compact short form. Negative numbers preserved. */
    fun short(value: Double): String {
        if (!value.isFinite()) return "∞"
        val a = abs(value)
        val sign = if (value < 0) "-" else ""
        if (a < 1000) {
            return sign + swiftRounded(a).toLong().toString()
        }
        // v3.2 — past the named suffixes, scientific ("4.82e71").
        if (a >= scientificFrom) {
            var exponent = floor(log10(a)).toInt()
            var mantissa = a / 10.0.pow(exponent.toDouble())
            if (mantissa >= 9.995) { mantissa /= 10; exponent += 1 }
            return sign + fixed(mantissa, 2) + "e" + exponent
        }
        for (rung in ladder) {
            if (a >= rung.threshold) {
                val scaled = a / rung.threshold
                return when {
                    scaled >= 100 -> sign + fixed(scaled, 0) + rung.suffix
                    scaled >= 10 -> sign + fixed(scaled, 1) + rung.suffix
                    else -> sign + fixed(scaled, 2) + rung.suffix
                }
            }
        }
        return sign + fixed(a, 0)
    }

    /**
     * Earnings rates (Android vc4, PrimeTestLab M-01). `short` rounds everything under 1,000 to a
     * whole number, so a lone Backyard Telescope's 0.1/sec read as "+0 /sec" and "0/s each" while
     * Stardust kept rising. Small rates keep their decimals: "0.1", "0.05", "2.5", "12.3"; 100 and up
     * fall through to `short` ("128", "4.56K"). Trailing zeros are dropped ("1", not "1.0").
     */
    fun rate(value: Double): String {
        if (!value.isFinite()) return "∞"
        val a = abs(value)
        if (a == 0.0 || a >= 100) return short(value)
        val sign = if (value < 0) "-" else ""
        if (a < 0.01) return "$sign<0.01"
        val decimals = if (a < 1) 2 else 1
        return sign + BigDecimal(a).setScale(decimals, RoundingMode.HALF_EVEN).stripTrailingZeros().toPlainString()
    }

    fun rate(value: Big): String =
        if (value.magnitude < 100) rate(value.double) else short(value)

    /** "×1.25" for everyday multipliers; "×4.51Qa" once they get large. */
    fun multiplier(value: Double): String {
        if (!value.isFinite()) return "×∞"
        return if (value < 1000) "×" + fixed(value, 2) else "×" + short(value)
    }

    /** Whole-number count with grouping ("1,000"), switching to `short` at a million. */
    fun count(value: Double): String {
        if (!value.isFinite()) return "∞"
        if (abs(value) >= 1e6) return short(value)
        val f = NumberFormat.getNumberInstance(Locale.getDefault())
        f.maximumFractionDigits = 0
        f.isGroupingUsed = true
        return f.format(swiftRounded(value))
    }

    // MARK: - v4.0 Big

    /** `short` for any size: the Double ladder below 1e66, scientific with a grouped exponent past it. */
    fun short(value: Big): String {
        if (value.exponent < log10(scientificFrom)) return short(value.double)
        var mantissa = abs(value.mantissa)
        var exponent = value.exponent
        if (mantissa >= 9.995) { mantissa /= 10; exponent += 1 }
        val sign = if (value.sign < 0) "-" else ""
        return sign + fixed(mantissa, 2) + "e" + exponentText(exponent)
    }

    fun multiplier(value: Big): String =
        if (value < 1000) "×" + fixed(value.double, 2) else "×" + short(value)

    fun count(value: Big): String =
        if (value.magnitude < 1e6) count(value.double) else short(value)

    /** "71", "4567", then "12,345" from five digits up. */
    private fun exponentText(exponent: Double): String {
        if (abs(exponent) < 10_000) return fixed(exponent, 0)
        val f = NumberFormat.getNumberInstance(Locale.getDefault())
        f.maximumFractionDigits = 0
        f.isGroupingUsed = true
        return f.format(exponent)
    }

    /** Duration like "8h 23m" / "47m 12s" / "1d 4h". */
    fun duration(seconds: Double): String {
        val s = seconds.toLong()
        val days = s / 86_400
        val hours = (s % 86_400) / 3_600
        val mins = (s % 3_600) / 60
        val secs = s % 60
        if (days > 0) return "${days}d ${hours}h"
        if (hours > 0) return "${hours}h ${mins}m"
        if (mins > 0) return "${mins}m ${secs}s"
        return "${secs}s"
    }
}
