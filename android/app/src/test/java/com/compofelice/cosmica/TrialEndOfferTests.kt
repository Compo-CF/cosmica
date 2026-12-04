package com.compofelice.cosmica

import com.compofelice.cosmica.game.*
import com.compofelice.cosmica.game.services.InMemoryKeyValueStore
import com.compofelice.cosmica.game.services.TrialEndOffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Port of TrialEndOfferTests.swift. */
class TrialEndOfferTests {
    private val now: Long = epochMs(1_800_000_000.0)

    private fun show(expiry: Long?, owned: Boolean = false, offered: Long? = null, shown: Long? = null): Boolean =
        TrialEndOffer.shouldShow(
            trialExpiresAt = expiry, automationOwned = owned,
            lastOfferedExpiry = offered, lastShownAt = shown, now = now,
        )

    @Test
    fun showsRightAfterATrialEnds() {
        assertTrue(show(expiry = now - ms(60)))
    }

    @Test
    fun notWhileTrialRunning_orWithoutOne() {
        assertFalse(show(expiry = now + ms(600)))
        assertFalse(show(expiry = null))
    }

    @Test
    fun notForOwners() {
        assertFalse(show(expiry = now - ms(60), owned = true))
    }

    @Test
    fun notForStaleTrials() {
        assertFalse(show(expiry = now - ms(TrialEndOffer.staleAfter + 60)))
    }

    @Test
    fun oncePerTrial() {
        val expiry = now - ms(60)
        assertFalse(show(expiry = expiry, offered = expiry, shown = now - ms(2 * 86_400)))
    }

    @Test
    fun newTrial_waitsOutTheDailyGap() {
        val expiry = now - ms(60)
        val oldExpiry = now - ms(30 * 3600)
        assertFalse(show(expiry = expiry, offered = oldExpiry, shown = now - ms(3600)))
        assertTrue(show(expiry = expiry, offered = oldExpiry, shown = now - ms(25 * 3600)))
    }

    @Test
    fun recordShown_roundTrips() {
        val d = InMemoryKeyValueStore()
        val expiry = now - ms(60)
        TrialEndOffer.recordShown(forExpiry = expiry, at = now, d = d)
        assertEquals(expiry, TrialEndOffer.lastOfferedExpiry(d))
        assertEquals(now, TrialEndOffer.lastShownAt(d))
    }
}
