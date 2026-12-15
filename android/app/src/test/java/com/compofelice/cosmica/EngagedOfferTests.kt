package com.compofelice.cosmica

import com.compofelice.cosmica.game.epochMs
import com.compofelice.cosmica.game.services.EngagedOffer
import com.compofelice.cosmica.game.services.InMemoryKeyValueStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Port of EngagedOfferTests.swift (iOS v4.1). */
class EngagedOfferTests {
    private val now: Long = epochMs(1_800_000_000.0)

    private fun show(
        removeAds: Boolean = false,
        automation: Boolean = false,
        premium: Boolean = false,
        bigBangs: Long = 8,
        age: Double = 3 * 86_400.0,
        trialEndedAgo: Double? = null,   // seconds; negative = still running
        timesShown: Int = 0,
        lastShownAgo: Double? = null,
        trialOfferAgo: Double? = null,
    ): Boolean = EngagedOffer.shouldShow(
        EngagedOffer.Context(
            removeAdsOwned = removeAds, automationOwned = automation, premiumOwned = premium,
            totalBigBangs = bigBangs, firstLaunch = now - ms(age),
            trialExpiresAt = trialEndedAgo?.let { now - ms(it) },
            timesShown = timesShown, lastShownAt = lastShownAgo?.let { now - ms(it) },
            lastTrialOfferShownAt = trialOfferAgo?.let { now - ms(it) }, now = now,
        ),
    )

    @Test
    fun settledPlayer_withNoPurchases_getsTheOffer() {
        assertTrue(show())
    }

    @Test
    fun owners_areNeverPitched() {
        assertFalse(show(removeAds = true))
        assertFalse(show(automation = true))
        assertFalse(show(premium = true))
    }

    @Test
    fun needsFiveBigBangsAndTwoDays() {
        assertFalse(show(bigBangs = 4))
        assertFalse(show(age = 47 * 3600.0))
        assertTrue(show(bigBangs = 5, age = 48 * 3600.0))
    }

    @Test
    fun leavesTheTrialMomentToTheTrialOffer() {
        assertFalse(show(trialEndedAgo = -600.0))            // trial still running
        assertFalse(show(trialEndedAgo = 71 * 3600.0))       // just ended
        assertTrue(show(trialEndedAgo = 73 * 3600.0))
        assertFalse(show(trialOfferAgo = 23 * 3600.0))
    }

    @Test
    fun atMostTwice_fourteenDaysApart() {
        assertFalse(show(timesShown = 2))
        assertFalse(show(timesShown = 1, lastShownAgo = 13 * 86_400.0))
        assertTrue(show(timesShown = 1, lastShownAgo = 15 * 86_400.0))
    }

    @Test
    fun recordShown_roundTrips() {
        val d = InMemoryKeyValueStore()
        assertEquals(0, EngagedOffer.timesShown(d))
        assertNull(EngagedOffer.lastShownAt(d))
        EngagedOffer.recordShown(now, d)
        EngagedOffer.recordShown(now + ms(1), d)
        assertEquals(2, EngagedOffer.timesShown(d))
        assertEquals(now + ms(1), EngagedOffer.lastShownAt(d))
    }
}
