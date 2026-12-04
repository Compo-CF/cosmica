package com.compofelice.cosmica

import com.compofelice.cosmica.game.*
import com.compofelice.cosmica.game.engine.GameEngine
import com.compofelice.cosmica.game.model.GameState
import com.compofelice.cosmica.store.ProductId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v4.0.3 — the rewarded-ad boost banks at most 8h; Shards Huge; the paid 3x boost on its own timer.
 * Port of V403Tests.swift. The widget-snapshot test is not ported (no widget on Android yet).
 */
class V403Tests {
    private fun engine(): GameEngine = GameEngine(GameState(), null)

    private fun left(e: GameEngine, now: Long): Double = secondsBetween(e.state.adBoostExpiresAt ?: now, now)

    @Test
    fun oneAd_addsOneGrant() {
        val e = engine()
        val now = nowMs()
        assertFalse(e.adBoostFull(now))
        e.grantAdBoost(now)
        assertEquals(e.adBoostGrant, left(e, now), 1.0)
    }

    @Test
    fun adsStack_untilTheBankIsFull_thenStop() {
        val e = engine()
        val now = nowMs()
        val fits = (GameEngine.adBoostBankCap / e.adBoostGrant).toInt()
        repeat(fits) { e.grantAdBoost(now) }
        assertEquals(fits.toDouble() * e.adBoostGrant, left(e, now), 1.0)
        assertTrue(e.adBoostFull(now))
        repeat(200) { e.grantAdBoost(now) }   // the 15 Nov device
        assertTrue(left(e, now) <= GameEngine.adBoostBankCap + 1)
    }

    @Test
    fun bankDrains_andTheButtonComesBack() {
        val e = engine()
        val now = nowMs()
        repeat(20) { e.grantAdBoost(now) }
        assertTrue(e.adBoostFull(now))
        assertFalse(e.adBoostFull(now + ms(e.adBoostGrant + 60)))
    }

    // MARK: Shards Huge

    private fun packs(e: GameEngine): List<Big> =
        listOf(GameEngine.smallShardPack, GameEngine.largeShardPack, GameEngine.hugeShardPack)
            .map { e.shardPackAmount(base = it.base, multiple = it.bigBangs) }

    @Test
    fun shardPacks_growSmallLargeHuge_atEveryStage() {
        for (lastBang in listOf(Big(0), Big(1e6), Big(1e40))) {
            val e = engine()
            e.state.lastBigBangShards = lastBang
            val p = packs(e)
            assertLt(p[0], p[1], "small < large at $lastBang")
            assertLt(p[1], p[2], "large < huge at $lastBang")
        }
    }

    @Test
    fun shardsPerDollar_riseWithEachTier() {
        val e = engine()
        e.state.lastBigBangShards = Big(1e6)
        val p = packs(e)
        val prices = listOf(1.99, 9.99, 14.99)   // Huge $19.99 -> $14.99 on 2026-11-23
        val perDollar = p.zip(prices).map { (amount, price) -> amount / price }
        assertLt(perDollar[0], perDollar[1])
        assertLt(perDollar[1], perDollar[2])
        assertTrue(ProductId.SHARDS_HUGE.consumable)
        assertTrue(ProductId.entries.contains(ProductId.SHARDS_HUGE))
    }

    @Test
    fun aLongDailyRewardBoostIsNeverShortened_andReadsAsFull() {
        val e = engine()
        e.grantBoost(duration = 24.0 * 3600)   // uncapped grant on the ad timer (daily reward path)
        val before = e.state.adBoostExpiresAt
        val now = nowMs()
        assertTrue(e.adBoostFull(now))
        e.grantAdBoost(now)
        assertEquals(before, e.state.adBoostExpiresAt)
    }

    // MARK: Paid 3x boost (own timer, multiplies with the ad boost)

    @Test
    fun boostMultiplier_none_ad_paid_both() {
        val e = engine()
        assertEquals(1.0, e.state.boostMultiplier, 0.0)
        e.grantAdBoost()
        assertEquals(2.0, e.state.boostMultiplier, 0.0)
        e.state.adBoostExpiresAt = null
        e.grantPaidBoost(duration = 24.0 * 3600)
        assertEquals(3.0, e.state.boostMultiplier, 0.0)
        e.grantAdBoost()
        assertEquals(6.0, e.state.boostMultiplier, 0.0)
        assertEquals("6×", GameState.boostText(e.state.boostMultiplier))
    }

    @Test
    fun paidBoost_stacksOnItsOwnTimer_andLeavesAdsWatchable() {
        val e = engine()
        e.grantPaidBoost(duration = 24.0 * 3600)
        e.grantPaidBoost(duration = 24.0 * 3600)
        assertEquals(48.0 * 3600, secondsBetween(e.state.paidBoostExpiresAt!!, nowMs()), 5.0)
        assertNull(e.state.adBoostExpiresAt)
        assertFalse("buying the boost must not switch off the ad button", e.adBoostFull())
    }

    @Test
    fun paidBoost_raisesProduction_threefold() {
        val e = engine()
        e.state.generators[0].count = 50
        val before = e.state.totalMultiplier
        e.grantPaidBoost(duration = 3600.0)
        assertEquals(3.0, (e.state.totalMultiplier / before).double, 1e-9)
    }

    @Test
    fun oldSaveWithoutThePaidTimer_decodes() {
        val s = GameState()
        s.paidBoostExpiresAt = nowMs() + ms(3600)
        assertTrue(s.toJson().contains("\"paidBoostExpiresAt\""))
        val old = GameState.fromJson(jsonWithout(s, "paidBoostExpiresAt"))
        assertNull(old.paidBoostExpiresAt)
        assertEquals(1.0, old.paidBoostMultiplier, 0.0)
        assertNotNull(old)
    }
}
