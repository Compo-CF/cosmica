package com.compofelice.cosmica

import com.compofelice.cosmica.game.*
import org.junit.Assert.assertEquals
import org.junit.Test

/** Android vc4 — PrimeTestLab M-01: small earnings rates showed "+0 /sec" and "0/s each". */
class RateFormatTests {
    @Test fun smallRatesKeepDecimals() {
        assertEquals("0.1", Formatter.rate(0.1))      // one Backyard Telescope
        assertEquals("0.05", Formatter.rate(0.05))
        assertEquals("0.3", Formatter.rate(0.30000000000000004))
        assertEquals("2.5", Formatter.rate(2.5))
        assertEquals("12.3", Formatter.rate(12.34))
        assertEquals("1", Formatter.rate(1.0))
        assertEquals("10", Formatter.rate(10.0))
        assertEquals("<0.01", Formatter.rate(0.004))
    }

    @Test fun zeroAndLargeRatesMatchShort() {
        assertEquals("0", Formatter.rate(0.0))
        assertEquals(Formatter.short(128.0), Formatter.rate(128.0))
        assertEquals(Formatter.short(4560.0), Formatter.rate(4560.0))
    }

    @Test fun bigOverloadAgrees() {
        assertEquals("0.1", Formatter.rate(Big(0.1)))
        assertEquals(Formatter.short(Big(5e70)), Formatter.rate(Big(5e70)))
    }
}
