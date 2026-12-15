package com.compofelice.cosmica

import com.compofelice.cosmica.game.epochMs
import com.compofelice.cosmica.game.services.AdPacing
import com.compofelice.cosmica.game.services.InMemoryKeyValueStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

/** Port of AdPacingTests.swift (iOS v4.1). */
class AdPacingTests {
    private val now: Long = epochMs(1_800_000_000.0)

    private fun ctx(
        age: Double = 3 * 86_400.0,
        bigBangs: Long = 10,
        paying: Boolean = false,
        lastInterstitial: Double? = null,   // seconds ago
        lastRewarded: Double? = null,       // seconds ago
        today: Int = 0,
        session: Int = 0,
    ) = AdPacing.Context(
        firstLaunch = now - ms(age), totalBigBangs = bigBangs, payingPlayer = paying,
        lastInterstitialAt = lastInterstitial?.let { now - ms(it) },
        lastRewardedAt = lastRewarded?.let { now - ms(it) },
        shownToday = today, shownThisSession = session, now = now,
    )

    @Test
    fun settledFreePlayer_mayGetOne() {
        assertTrue(AdPacing.allowsInterstitial(ctx()))
    }

    @Test
    fun newPlayer_isLeftAlone_untilDayOneAndThreeBigBangs() {
        assertFalse(AdPacing.allowsInterstitial(ctx(age = 23 * 3600.0)))
        assertFalse(AdPacing.allowsInterstitial(ctx(bigBangs = 2)))
        assertTrue(AdPacing.allowsInterstitial(ctx(age = 24 * 3600.0, bigBangs = 3)))
    }

    @Test
    fun payingPlayer_neverGetsOne() {
        assertFalse(AdPacing.allowsInterstitial(ctx(paying = true)))
    }

    @Test
    fun fiveMinuteFloor() {
        assertFalse(AdPacing.allowsInterstitial(ctx(lastInterstitial = 4 * 60.0)))
        assertTrue(AdPacing.allowsInterstitial(ctx(lastInterstitial = 5 * 60.0)))
    }

    @Test
    fun quietAfterAChosenRewardedAd() {
        assertFalse(AdPacing.allowsInterstitial(ctx(lastRewarded = 9 * 60.0)))
        assertTrue(AdPacing.allowsInterstitial(ctx(lastRewarded = 10 * 60.0)))
    }

    @Test
    fun dailyAndSessionCaps() {
        assertTrue(AdPacing.allowsInterstitial(ctx(today = 3, session = 2)))
        assertFalse(AdPacing.allowsInterstitial(ctx(today = 4)))
        assertFalse(AdPacing.allowsInterstitial(ctx(session = 3)))
    }

    @Test
    fun dailyCount_countsAndResetsOnANewDay() {
        val d = InMemoryKeyValueStore()
        val utc = ZoneOffset.UTC
        assertEquals(0, AdPacing.shownToday(now, d, utc))
        AdPacing.recordShown(now, d, utc)
        AdPacing.recordShown(now, d, utc)
        assertEquals(2, AdPacing.shownToday(now, d, utc))
        assertEquals(0, AdPacing.shownToday(now + ms(2 * 86_400), d, utc))
    }
}
