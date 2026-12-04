package com.compofelice.cosmica

import com.compofelice.cosmica.game.*
import com.compofelice.cosmica.game.engine.OfflineAccrual
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Port of OfflineAccrualTests.swift. */
class OfflineAccrualTests {

    @Test
    fun zeroElapsed_yieldsZeroEarnings() {
        val now = nowMs()
        val r = OfflineAccrual.compute(now = now, lastSeen = now, ratePerSecond = Big(100))
        assertEq(r.stardustEarned, 0.0)
        assertEquals(0.0, r.secondsElapsed, 0.0)
        assertFalse(r.wasCapped)
    }

    @Test
    fun underCap_uncapped_50PercentRate() {
        val now = nowMs()
        val lastSeen = now - ms(3600) // 1h
        val r = OfflineAccrual.compute(now = now, lastSeen = lastSeen, ratePerSecond = Big(10))
        // 10/s * 3600s * 0.5 = 18,000
        assertEq(r.stardustEarned, 18_000.0, accuracy = 1e-6)
        assertFalse(r.wasCapped)
    }

    @Test
    fun overCap_baseCap_caps8h() {
        val now = nowMs()
        val lastSeen = now - ms(12 * 3600) // 12h away
        val r = OfflineAccrual.compute(now = now, lastSeen = lastSeen, ratePerSecond = Big(10))
        assertEq(r.stardustEarned, 8.0 * 3600 * 10 * 0.5, accuracy = 1e-6)
        assertTrue(r.wasCapped)
        assertEquals(8.0 * 3600, r.capUsed, 0.0)
    }

    @Test
    fun overCap_extended_caps24h() {
        val now = nowMs()
        val lastSeen = now - ms(48 * 3600)
        val r = OfflineAccrual.compute(now = now, lastSeen = lastSeen, ratePerSecond = Big(10), extended = true)
        assertEq(r.stardustEarned, 24.0 * 3600 * 10 * 0.5, accuracy = 1e-6)
        assertTrue(r.wasCapped)
        assertEquals(24.0 * 3600, r.capUsed, 0.0)
    }

    @Test
    fun negativeElapsed_clampedToZero() {
        // Clock skew — lastSeen in the future
        val now = nowMs()
        val lastSeen = now + ms(3600)
        val r = OfflineAccrual.compute(now = now, lastSeen = lastSeen, ratePerSecond = Big(10))
        assertEq(r.stardustEarned, 0.0)
    }

    @Test
    fun negativeRate_clampedToZero() {
        val now = nowMs()
        val lastSeen = now - ms(3600)
        val r = OfflineAccrual.compute(now = now, lastSeen = lastSeen, ratePerSecond = Big(-10))
        assertEq(r.stardustEarned, 0.0)
    }
}
