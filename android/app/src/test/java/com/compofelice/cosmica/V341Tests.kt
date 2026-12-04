package com.compofelice.cosmica

import com.compofelice.cosmica.game.*
import com.compofelice.cosmica.game.engine.CosmosCalculator
import com.compofelice.cosmica.game.engine.MultiverseCalculator
import com.compofelice.cosmica.game.engine.OfflineAccrual
import com.compofelice.cosmica.game.model.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v3.4.1 — endgame pacing, the Offline Catch-Up fix, and the daily x2. Port of V341Tests.swift.
 */
class V341Tests {

    // MARK: Cosmos Goal

    @Test
    fun goal_isAbsoluteGatedFirst_thenTenThousandTimesPerCosmos_cappedAtTheCeiling() {
        assertEq(CosmosCalculator.goal(0), 0.0)
        assertEq(CosmosCalculator.goal(1), 1e40, accuracy = 1e26)
        assertEq(CosmosCalculator.goal(5), 1e56, accuracy = 1e42)
        assertEq(CosmosCalculator.goal(66), 1e300, accuracy = 1e286)
        // v4.0 — no ceiling: the ladder keeps climbing (it restarts per Omniverse instead).
        assertEquals(2_036.0, CosmosCalculator.goal(500).log10Value, 1e-9)
        assertEquals(40_036.0, CosmosCalculator.goal(10_000).log10Value, 1e-9)
    }

    @Test
    fun trueCosmos_waitsForTheGoal_andABigBangRemembersTheRun() {
        val s = GameState()
        s.absoluteAscendedAt = nowMs()
        s.cosmosCount = 3                       // goal 1e48
        s.cosmosSinceOmniverse = 3
        s.cosmicShards = Big(1e8)
        s.lifetimeStardust = Big(1e47)
        val e = engine(s)
        assertGt(e.availableFragments, 0.0)
        assertFalse(e.cosmosGoalMet)
        assertFalse(e.canTrueCosmos)
        assertEq(e.trueCosmos(), 0.0)

        e.state.lifetimeStardust = Big(2e48)
        assertTrue(e.canTrueCosmos)
        // A Big Bang resets the run, but the cosmos remembers it reached the goal.
        assertGt(e.bigBang(), 0.0)
        assertEq(e.state.lifetimeStardust, 0.0)
        assertTrue(e.cosmosGoalMet)

        assertGt(e.trueCosmos(), 0.0)
        assertEquals(4, e.state.cosmosCount)
        assertEq(e.state.cosmosBestRun, 0.0)  // the next cosmos starts over
        assertFalse(e.cosmosGoalMet)
    }

    @Test
    fun preUpdateSave_keepsItsBestRunTowardTheGoal() {
        val s = GameState()
        s.bestRunStardust = Big(3e60)
        val old = GameState.fromJson(jsonWithout(s, "cosmosBestRun", "lastAwaySeconds", "lastAwayPaidSeconds"))
        assertEq(old.cosmosBestRun, 3e60)
        assertEquals(0.0, old.lastAwaySeconds, 0.0)
    }

    // MARK: Softer late curves

    @Test
    fun fragments_unchangedBelowABillionShards_gentlerAbove_andContinuous() {
        assertEq(CosmosCalculator.fragmentsEarned(Big(1e6)), 50.0)
        assertEq(CosmosCalculator.fragmentsEarned(Big(1e8)), 500.0)
        val atKnee = CosmosCalculator.rawFragments(Big(1e9))
        assertEq(CosmosCalculator.rawFragments(Big(1e9 * 1.000001)), atKnee, accuracy = atKnee.double * 1e-5)
        // 1e19 shards: sqrt would pay 5e9; the gentler curve pays ~5e7.
        val late = CosmosCalculator.fragmentsEarned(Big(1e19))
        assertLt(late, 1e8)
        assertGt(late, 1e7)
        // The inverse agrees on both sides of the knee.
        for (f in listOf(400.0, 1_581.0, 5_000.0, 1e7)) {
            val need = CosmosCalculator.shardsRequired(Big(f))
            assertGte(CosmosCalculator.rawFragments(need * 1.0000001), f * 0.99999, "f=$f")
        }
    }

    @Test
    fun sparkFragmentBonus_growsWithTheSquareRoot() {
        assertEq(MultiverseCalculator.fragmentMultiplier(Big(0)), 1.0)
        assertEq(MultiverseCalculator.fragmentMultiplier(Big(1)), 1.25, accuracy = 1e-12)
        assertEq(MultiverseCalculator.fragmentMultiplier(Big(100)), 3.5, accuracy = 1e-12)
    }

    @Test
    fun newWonderLevels_costMore_builtLevelsKeepTheirEffect() {
        val s = GameState()
        s.wonderLevels = mutableMapOf("stellar_forge" to 5)
        assertEq(s.wonderForgeMultiplier, 32.0)          // unchanged: x2 per level
        val forge = WondersCatalog.wonder("stellar_forge")!!
        assertEq(forge.cost(6), 1e10 * 1e10, accuracy = 1e6)
        val furnace = VoidWonderCatalog.wonder(VoidWonderCatalog.furnaceId)!!
        assertEq(furnace.cost(3), 3.0 * 81)
        val prism = VoidWonderCatalog.wonder(VoidWonderCatalog.prismId)!!
        assertEq(prism.cost(2), 80.0)
    }

    // MARK: Offline Catch-Up

    private fun awayState(): GameState {
        val s = GameState()
        s.generators[0].count = 50
        s.lastSeen = nowMs() - ms(30 * 3600)   // 30 hours away
        return s
    }

    @Test
    fun catchUp_paysWhatTheCapCutOff_once() {
        val e = engine(awayState())
        val welcome = e.applyOffline()
        assertTrue(welcome.wasCapped)
        assertEquals(OfflineAccrual.baseCap, e.state.lastAwayPaidSeconds, 1.0)

        // A save in between (lastSeen moves) must not shrink what's owed.
        e.save()
        val rate = e.state.offlineStardustPerSecond * OfflineAccrual.offlineRate
        val expected = rate * (OfflineAccrual.extendedCap - OfflineAccrual.baseCap)
        assertEq(e.offlineCatchUpAmount(e.adCatchUpCap), expected, accuracy = expected * 1e-3)

        val before = e.state.stardust
        val r = e.applyOfflineCatchUp(e.adCatchUpCap)
        assertEq(r.stardustEarned, expected, accuracy = expected * 1e-3)
        assertEq(e.state.stardust - before, r.stardustEarned, accuracy = expected * 1e-3)
        // Claimed: the ad has nothing left; the 7-day IAP still covers the last 6 hours.
        assertEq(e.offlineCatchUpAmount(e.adCatchUpCap), 0.0)
        // At today's rate: the 16 hours just paid lifted the run a tier (x1.25).
        val rateNow = e.state.offlineStardustPerSecond * OfflineAccrual.offlineRate
        assertEq(e.offlineCatchUpAmount(e.iapCatchUpCap), rateNow * 6 * 3600, accuracy = rateNow * 10)
    }

    @Test
    fun shortAbsence_leavesNothingToSell_andAQuickSwitchKeepsTheClaim() {
        val s = GameState()
        s.generators[0].count = 50
        s.lastSeen = nowMs() - ms(3600)
        val e = engine(s)
        e.applyOffline()
        assertEq(e.offlineCatchUpAmount(e.iapCatchUpCap), 0.0)

        val long = engine(awayState())
        long.applyOffline()
        val owed = long.offlineCatchUpAmount(long.adCatchUpCap)
        long.state.lastSeen = nowMs() - ms(20)    // back after a 20 s app switch
        long.applyOffline()
        assertEq(long.offlineCatchUpAmount(long.adCatchUpCap), owed, accuracy = owed * 1e-3)
    }

    // MARK: Daily x2

    @Test
    fun dailyDouble_doublesEveryPart() {
        val s = GameState()
        s.generators[0].count = 50
        val e = engine(s)
        val plain = e.previewDailyReward()
        val doubled = e.claimDaily(multiplier = 2.0)
        assertEq(doubled.stardust, plain.stardust * 2, accuracy = 1e-6)
        assertEquals(plain.cosmicShards * 2, doubled.cosmicShards)
        assertEquals(plain.boostHours * 2, doubled.boostHours, 0.0)
        assertFalse(e.dailyRewardAvailable)
    }
}
