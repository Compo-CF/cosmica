package com.compofelice.cosmica

import com.compofelice.cosmica.game.*
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.pow
import kotlin.random.Random

/** v4.0 — the number type that replaces the 1e300 ceiling. Port of BigTests.swift. */
class BigTests {

    private fun close(a: Double, b: Double, rel: Double = 1e-12) {
        val scale = maxOf(abs(a), abs(b))
        assertTrue("$a vs $b", abs(a - b) <= rel * maxOf(scale, 1e-300))
    }

    // MARK: Normalization & conversion

    @Test
    fun normalizes_mantissaIntoOneToTen() {
        for (v in listOf(1.0, 9.99, 10.0, 0.5, 123_456.789, 1e-5, -42.0, 3e200)) {
            val b = Big(v)
            assertTrue("$v -> ${b.mantissa}", abs(b.mantissa) >= 1 && abs(b.mantissa) < 10)
            close(b.double, v)
        }
        close(Big(mantissa = 1.0, exponent = 2.5).double, 10.0.pow(2.5))
        close(Big(mantissa = 250.0, exponent = 3.0).double, 250_000.0)
    }

    @Test
    fun nonFiniteInputs_neverLeakIn() {
        assertEquals(Big.ZERO, Big(Double.NaN))
        assertEquals(Big.MAX, Big(Double.POSITIVE_INFINITY))
        assertEquals(-Big.MAX, Big(Double.NEGATIVE_INFINITY))
        assertTrue(Big.MAX.double.isFinite())
        assertEquals(Big.MAX, Big(5) / Big.ZERO)
        assertEquals(Big.ZERO, Big.ZERO / Big.ZERO)
    }

    // MARK: Arithmetic matches Double in Double's range

    @Test
    fun arithmetic_matchesDouble() {
        val rnd = Random(42)
        repeat(5_000) {
            val x = (if (rnd.nextBoolean()) 1.0 else -1.0) * 10.0.pow(rnd.nextDouble(-20.0, 40.0))
            val y = (if (rnd.nextBoolean()) 1.0 else -1.0) * 10.0.pow(rnd.nextDouble(-20.0, 40.0))
            val bx = Big(x)
            val by = Big(y)
            close((bx + by).double, x + y, rel = 1e-9)
            close((bx * by).double, x * y)
            close((bx / by).double, x / y)
            assertEquals(x < y, bx < by)
            assertEquals(x > y, bx > y)
        }
    }

    @Test
    fun exactCancellation_isZero() {
        assertEquals(Big.ZERO, Big(5) - Big(5))
        val huge = Big(mantissa = 1.0, exponent = 400.0)
        assertTrue((huge - huge).isZero)
    }

    @Test
    fun tinyAddend_isAbsorbed_likeDouble() {
        val huge = Big(mantissa = 1.0, exponent = 500.0)
        assertEquals(huge, huge + Big(1))
    }

    // MARK: Past Double

    @Test
    fun goesPastDouble() {
        val a = Big(1e300) * Big(1e300)
        assertEquals(600.0, a.exponent, 0.0)
        assertFalse(a.fitsInDouble)
        assertEquals(Double.MAX_VALUE, a.double, 0.0)    // clamped, not infinity
        close(a.log10Value, 600.0)
        assertGt(a, Big(1e300))
        assertTrue(a > 1e308)
        close((a / Big(1e300)).double, 1e300)
    }

    @Test
    fun powersAndRoots_inLogSpace() {
        close(Big(4).squareRoot.double, 2.0)
        close(Big.power(1.15, 100.0).double, 1.15.pow(100.0), rel = 1e-10)
        val cost = Big.power(1.15, 10_000.0)                     // ~1e607, a late generator price
        close(cost.log10Value, 10_000 * log10(1.15), rel = 1e-12)
        close(Big(mantissa = 1.0, exponent = 1000.0).squareRoot.log10Value, 500.0)
        close(Big.fromLog10(1234.5).log10Value, 1234.5)
        assertEquals(Big.ZERO, Big.ZERO.raised(2.0))
        assertEquals(Big.ONE, Big(7).raised(0.0))
    }

    @Test
    fun floored() {
        assertEquals(Big(12), Big(12.9).floored)
        val huge = Big(mantissa = 1.5, exponent = 40.0)
        assertEquals(huge, huge.floored)
    }

    // MARK: Ordering

    @Test
    fun ordering_acrossSignsAndExponents() {
        val values: List<Big> = listOf(
            -Big.MAX, Big(-1e50), Big(-3), Big(-2), Big.ZERO, Big(1e-10), Big.ONE,
            Big(9.99), Big(10), Big(1e300), Big(mantissa = 1.0, exponent = 900.0), Big.MAX,
        )
        for (i in values.indices) {
            for (j in values.indices) {
                assertEquals("${values[i]} vs ${values[j]}", i < j, values[i] < values[j])
            }
        }
        assertEquals(Big(7), Big.larger(Big(3), Big(7)))
        assertEquals(Big(3), Big.smaller(Big(3), Big(7)))
    }

    // MARK: Save format

    private val json = Json { }

    @Test
    fun decodes_preV4SaveNumbers() {
        val text = """{"a": 123.5, "b": 1e300, "c": 0}"""
        val d = json.decodeFromString(MapSerializer(String.serializer(), BigSerializer), text)
        assertEquals(Big(123.5), d["a"])
        assertEquals(Big(1e300), d["b"])
        assertEquals(Big.ZERO, d["c"])
    }

    @Test
    fun encodes_asNumberWhileItFits_stringPastIt() {
        // Fits: a bare JSON number, so an older build can still read the save.
        val smallText = json.encodeToString(ListSerializer(BigSerializer), listOf(Big(4.5e12)))
        assertFalse(smallText, smallText.contains("\""))
        assertEquals(listOf(4.5e12), json.decodeFromString(ListSerializer(Double.serializer()), smallText))

        val huge = Big(mantissa = 1.25, exponent = 456.0)
        val data = json.encodeToString(ListSerializer(BigSerializer), listOf(huge))
        assertEquals("""["1.25e456"]""", data)
        assertEquals(listOf(huge), json.decodeFromString(ListSerializer(BigSerializer), data))
    }

    @Test
    fun stringRoundTrip() {
        for (b in listOf(Big(mantissa = 3.14159265358979, exponent = 12_345.0), Big(-2.5), Big(mantissa = 9.99, exponent = -400.0))) {
            assertEquals(b, Big.parse(b.description))
        }
        assertEquals(Big(1e20), Big.parse("1e+20"))
        assertNull(Big.parse("stardust"))
    }
}
