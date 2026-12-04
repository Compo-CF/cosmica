package com.compofelice.cosmica

import com.compofelice.cosmica.game.*
import com.compofelice.cosmica.game.engine.Dilation
import com.compofelice.cosmica.game.engine.GameEngine
import com.compofelice.cosmica.game.engine.OmniverseCalculator
import com.compofelice.cosmica.game.engine.OmniverseTree
import com.compofelice.cosmica.game.engine.RiftCatalog
import com.compofelice.cosmica.game.model.*
import com.compofelice.cosmica.game.services.DemoState
import com.compofelice.cosmica.game.services.ReviewPrompter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v4.0 — rating-prompt rules, save compatibility with Big, the Omniverse and Rifts. Port of V40Tests.swift. */
class V40Tests {
    private val day: Double = 86_400.0
    private val now: Long = epochMs(1_800_000_000.0)

    private fun ago(days: Double): Long = now + ms(days * day)

    // MARK: Rating prompt

    @Test
    fun review_waitsForAnInvestedPlayer() {
        val installedYesterday = ago(-1.0)
        val installedLastWeek = ago(-7.0)
        assertFalse(ReviewPrompter.isEligible(now = now, installedAt = installedYesterday, bigBangs = 50L, previousAsks = emptyList()))
        assertFalse(ReviewPrompter.isEligible(now = now, installedAt = installedLastWeek, bigBangs = 2L, previousAsks = emptyList()))
        assertTrue(ReviewPrompter.isEligible(now = now, installedAt = installedLastWeek, bigBangs = 3L, previousAsks = emptyList()))
    }

    @Test
    fun review_atMostThreeAYear_ninetyDaysApart() {
        val installed = ago(-400.0)
        val ok = { asks: List<Long> -> ReviewPrompter.isEligible(now = now, installedAt = installed, bigBangs = 10L, previousAsks = asks) }
        assertFalse(ok(listOf(ago(-30.0))))                                      // too soon
        assertTrue(ok(listOf(ago(-91.0))))
        assertFalse(ok(listOf(-300.0, -200.0, -100.0).map { ago(it) }))          // three this year
        assertTrue(ok(listOf(-500.0, -200.0, -100.0).map { ago(it) }))           // one fell out of the year
    }

    // MARK: Save compatibility

    /** A pre-4.0 save (plain JSON numbers) loads into Big fields unchanged. */
    @Test
    fun pre40Save_decodesIntoBig() {
        val old = GameState()
        old.stardust = Big(1.5e40)
        old.cosmicShards = Big(12_345)
        old.voidSparks = Big(7)
        val text = old.toJson()
        assertTrue("still a plain number on disk", text.contains("\"cosmicShards\":12345"))
        val loaded = GameState.fromJson(text)
        assertEquals(Big(1.5e40), loaded.stardust)
        assertEq(loaded.cosmicShards, 12_345.0)
        assertEq(loaded.voidSparks, 7.0)
    }

    /** Past Double's range the save round-trips through a string. */
    @Test
    fun hugeValues_roundTripThroughTheSave() {
        val s = GameState()
        s.realityFragments = Big(mantissa = 2.5, exponent = 1_234.0)
        val loaded = GameState.fromJson(s.toJson())
        assertEquals(Big(mantissa = 2.5, exponent = 1_234.0), loaded.realityFragments)
    }

    // MARK: Omniverse

    @Test
    fun dilation_onlyBitesPastTheDoor() {
        assertEquals(Big(1e300), Dilation.apply(Big(1e300), strength = 0.5))
        val t = Dilation.threshold.log10Value
        val x = Big.fromLog10(t + 200)                       // 200 orders past the door
        assertEquals(t + 100, Dilation.apply(x, strength = 0.5).log10Value, 1e-9)
        assertEquals(t + 124, Dilation.apply(x, strength = 0.62).log10Value, 1e-9)
    }

    @Test
    fun echoes_oneAtTheDoor_tenfoldPerHundredOrders() {
        assertEq(OmniverseCalculator.echoesEarned(bestRun = Big(1e300)), 0.0)
        assertEq(OmniverseCalculator.echoesEarned(bestRun = Dilation.threshold), 1.0)
        val t = Dilation.threshold.log10Value
        assertEq(OmniverseCalculator.echoesEarned(bestRun = Big.fromLog10(t + 100)), 10.0)
        assertEq(OmniverseCalculator.echoesEarned(bestRun = Big.fromLog10(t + 300)), 1_000.0)
        assertGt(OmniverseCalculator.bestRunRequired(forEchoes = Big(10)), Dilation.threshold)
    }

    @Test
    fun ceilingIsGone_andTheDoorOpensPastIt() {
        val s = GameState()
        s.generators[0].count = 25
        s.realityFragments = Big(1e300)
        s.cosmicShards = Big(1e300)
        val e = engine(s)
        assertFalse(e.omniverseUnlocked)
        e.manualTap()
        assertTrue(e.state.lifetimeStardust > Dilation.threshold)
        e.applyTimeWarp(hours = 0.01)                          // any gain path checks the door
        assertTrue(e.omniverseUnlocked)
        assertTrue(e.showOmniverseDoor)
    }

    @Test
    fun omniverseCollapse_resetsTheMultiverse_keepsWondersAndRestartsTheGoal() {
        val s = GameState()
        s.omniverseDoorOpen = true
        s.lifetimeStardust = Big.fromLog10(Dilation.threshold.log10Value + 100)   // 10 Echoes
        s.voidSparks = Big(1_000)
        s.realityFragments = Big(1e9)
        s.cosmosCount = 40
        s.cosmosSinceOmniverse = 40
        s.multiverseCount = 12
        s.wonderLevels = mutableMapOf("stellar_forge" to 3, VoidWonderCatalog.furnaceId to 4)
        s.builtWonderIds = mutableSetOf("stellar_forge")
        s.omniverseLevels = mutableMapOf(OmniverseTree.sparkMemoryId to 2)  // keep 20% of sparks
        val e = engine(s)
        assertEq(e.availableEchoes, 10.0)
        assertEq(e.omniverseCollapse(), 10.0)
        assertEq(e.state.echoes, 10.0)
        assertEquals(1, e.state.omniverseCount)
        assertEq(e.state.voidSparks, 200.0)
        assertEq(e.state.realityFragments, 0.0)
        assertEquals(0, e.state.cosmosSinceOmniverse)
        assertEquals(40, e.state.cosmosCount)                  // unlocks keep working
        assertEquals(12, e.state.multiverseCount)
        assertEquals(3, e.state.wonderLevel("stellar_forge"))  // Cosmic Wonders kept
        assertEquals(0, e.state.wonderLevel(VoidWonderCatalog.furnaceId))
        assertEq(e.state.lifetimeStardust, 0.0)
        assertEq(e.cosmosGoal, 0.0)                            // first cosmos of the new ladder
        assertEq(e.omniverseCollapse(), 0.0)                   // nothing left to claim
    }

    @Test
    fun echoes_multiplyProduction_andVeilRaisesDilation() {
        val s = GameState()
        s.generators[0].count = 25
        val base = s.stardustPerSecond
        s.echoes = Big(9)
        assertEq(s.stardustPerSecond, base * 10, accuracy = base * 1e-9)
        s.omniverseLevels = mutableMapOf(OmniverseTree.veilId to 40)        // capped at 12 levels' worth
        assertEquals(Dilation.maxStrength, s.dilationStrength, 1e-12)
    }

    @Test
    fun buyOmniverseNode_spendsEchoes_andStopsAtMax() {
        val s = GameState()
        s.echoes = Big(100)
        val e = engine(s)
        assertEq(e.omniverseNodeCost(OmniverseTree.veilId), 5.0)
        assertTrue(e.buyOmniverseNode(id = OmniverseTree.veilId))
        assertEq(e.state.echoes, 95.0)
        assertEq(e.omniverseNodeCost(OmniverseTree.veilId), 15.0)
        assertTrue(e.buyOmniverseNode(id = OmniverseTree.autoCosmosId))
        assertNull(e.omniverseNodeCost(OmniverseTree.autoCosmosId))         // one level only
        assertFalse(e.buyOmniverseNode(id = OmniverseTree.autoCosmosId))
    }

    @Test
    fun cosmicAutopilot_trueCosmosesOnlyWhenItDoubles() {
        val s = GameState()
        s.absoluteAscendedAt = nowMs()
        s.cosmicShards = Big(1e8)                              // 500 fragments
        s.realityFragments = Big(1_000)                        // would not double
        s.omniverseLevels = mutableMapOf(OmniverseTree.autoCosmosId to 1)
        val e = engine(s)
        e.omniverseAutomationStep(now = nowMs())
        assertEquals(0, e.state.cosmosCount)
        e.state.realityFragments = Big(100)
        e.omniverseAutomationStep(now = nowMs() + ms(60))
        assertEquals(1, e.state.cosmosCount)
    }

    // MARK: Rifts

    private fun riftReady(): GameEngine {
        val s = GameState()
        s.omniverseCount = 1
        s.generators[0].count = 25
        s.bestRunStardust = Big.fromLog10(400.0)   // (a 1e400 literal is +inf as a Double)
        return engine(s)
    }

    @Test
    fun rift_goalFollowsYourBest_andEnteringResetsTheRun() {
        val e = riftReady()
        assertEquals(240.0, e.riftGoalLog(RiftCatalog.dimStarsId)!!, 1e-9)       // 60% of 1e400
        e.state.stardust = Big(1e50)
        assertTrue(e.enterRift(RiftCatalog.dimStarsId))
        assertEquals(RiftCatalog.dimStarsId, e.state.activeRiftId)
        assertEquals(240.0, e.state.riftGoalLog, 1e-9)
        assertTrue(e.state.stardust < 1e50)
        assertFalse(e.enterRift(RiftCatalog.loneHandId))                          // one at a time
    }

    @Test
    fun rift_completesATier_andThenAsksMore() {
        val e = riftReady()
        e.enterRift(RiftCatalog.loneHandId)
        e.state.lifetimeStardust = Big.fromLog10(241.0)
        e.applyOffline()                                                          // runs the checks even at zero production
        assertNull(e.state.activeRiftId)
        assertEquals(1, e.state.riftTier(RiftCatalog.loneHandId))
        assertEquals(RiftCatalog.loneHandId, e.completedRiftId)
        assertEquals(320.0, e.riftGoalLog(RiftCatalog.loneHandId)!!, 1e-9)       // 80% of the 1e400 best
    }

    @Test
    fun rift_rules() {
        val s = GameState()
        s.generators[0].count = 25
        s.generators[9].count = 25
        s.realityFragments = Big(1e6)
        val free = s.stardustPerSecond
        s.activeRiftId = RiftCatalog.dimStarsId
        assertTrue(s.stardustPerSecond < free)                                    // generator 10 is dark
        s.activeRiftId = RiftCatalog.silentVoidId
        assertEq(s.realityFragmentMultiplier, 1.0)
        s.activeRiftId = RiftCatalog.shortNightId
        assertEq(s.offlineStardustPerSecond, 0.0)
        s.activeRiftId = RiftCatalog.loneHandId
        val tapRift = s.tapValue
        s.activeRiftId = null
        assertEq(tapRift, s.tapValue * 100, accuracy = tapRift * 1e-9)
    }

    @Test
    fun rift_rewards() {
        val s = GameState()
        s.riftTiers = mutableMapOf(RiftCatalog.heavyVeilId to 3, RiftCatalog.loneHandId to 2)
        s.omniverseLevels = mutableMapOf(OmniverseTree.veilId to 12)
        assertEquals(0.641, s.dilationStrength, 1e-12)
        assertTrue(s.dilationStrength < 0.65)                                     // the runaway line
        s.generators[0].count = 25
        val tap = s.tapValue
        s.riftTiers[RiftCatalog.loneHandId] = 0
        assertEq(tap, s.tapValue * 25, accuracy = tap * 1e-9)
    }

    /** The CI screenshot save must survive the engine's tick paths and every formatter. */
    @Test
    fun demoSave_runsTheEngineWithoutTrapping() {
        val e = engine(DemoState.state())
        e.state.stardustPerSecond
        e.state.tapValue
        e.availableShards; e.availableFragments; e.availableSparks; e.availableEchoes
        e.manualTap()
        e.applyTimeWarp(hours = 1.0)          // runs the door / achievement / challenge checks
        assertTrue(e.state.lifetimeStardust > Dilation.threshold)
        e.omniverseAutomationStep(now = nowMs())   // the demo owns no autopilot: nothing resets
        assertEquals(64, e.state.cosmosCount)
        e.state.omniverseLevels[OmniverseTree.autoCosmosId] = 1
        e.omniverseAutomationStep(now = nowMs() + ms(60))
        assertEquals(65, e.state.cosmosCount)                 // with it, a True Cosmos runs
        for (g in e.state.generators) {
            Formatter.short(g.nextCost)
            g.maxAffordable(e.state.stardust)
        }
        for (v in listOf(e.state.stardust, e.state.cosmicShards, e.state.realityFragments, e.state.stardustPerSecond)) {
            Formatter.short(v); Formatter.count(v); Formatter.multiplier(v)
        }
        for (a in AchievementCatalog.all) a.goal.progress(e.state)
    }

    @Test
    fun formatter_pastDouble() {
        assertEquals("1.50K", Formatter.short(Big(1_500)))
        assertEquals("4.82e71", Formatter.short(Big(mantissa = 4.82, exponent = 71.0)))
        assertEquals("1.23e4567", Formatter.short(Big(mantissa = 1.234, exponent = 4_567.0)))
        assertEquals("1.23e12,345", Formatter.short(Big(mantissa = 1.234, exponent = 12_345.0)))
    }
}
