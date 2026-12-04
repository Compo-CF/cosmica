package com.compofelice.cosmica

import com.compofelice.cosmica.game.*
import com.compofelice.cosmica.game.content.CosmicTree
import com.compofelice.cosmica.game.engine.PrestigeCalculator
import com.compofelice.cosmica.game.model.GameState
import com.compofelice.cosmica.game.model.GeneratorSpecCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

/** v3.3 "Depth": specialization trade-offs, Stellar ranks, Wonder levels. Port of DepthTests.swift. */
class DepthTests {

    // MARK: - Specializations

    @Test
    fun overcharged_triplesOutputAndDoublesCost() {
        val g = GameState().generators[0]
        g.count = 25
        val rate = g.unitRate(emptyList())
        val cost = g.nextCost
        g.specialization = "overcharged"
        assertEquals(rate * 3, g.unitRate(emptyList()), rate * 1e-9)
        assertEq(g.nextCost, cost * 2, accuracy = cost * 1e-9)
    }

    @Test
    fun thrifty_halvesCostAndBuysMore() {
        val g = GameState().generators[0]
        g.count = 25
        val cost = g.nextCost
        val affordable = g.maxAffordable(cost * 50)
        g.specialization = "thrifty"
        assertEq(g.nextCost, cost / 2, accuracy = cost * 1e-9)
        assertTrue(g.maxAffordable(cost * 50) > affordable)
    }

    @Test
    fun resonant_boostsEveryOtherGeneratorButNotItself() {
        val s = GameState()
        s.generators[0].count = 25
        s.generators[1].count = 10
        val r0 = s.generators[0].ratePerSecond(s.upgrades) * CosmicTree.generatorTierMultiplier(0, s.cosmicSkillLevels)
        val r1 = s.generators[1].ratePerSecond(s.upgrades) * CosmicTree.generatorTierMultiplier(1, s.cosmicSkillLevels)
        val plain = s.stardustPerSecond
        val k = plain / (r0 + r1)
        s.generators[0].specialization = "attuned"          // Resonant
        assertEq(s.stardustPerSecond, (r0 + r1 * 1.10) * k, accuracy = plain * 1e-9)
    }

    @Test
    fun nightShift_onlyCountsWhileAway() {
        val s = GameState()
        s.generators[0].count = 25
        val online = s.stardustPerSecond
        s.generators[0].specialization = "steady"           // Night Shift
        assertEq(s.stardustPerSecond, online, accuracy = online * 1e-9)
        assertEq(s.offlineStardustPerSecond, online * 4, accuracy = online * 1e-9)
    }

    @Test
    fun legacySpecIds_stillResolve() {
        for (id in listOf("overcharged", "attuned", "steady")) {
            assertNotNull(id, GeneratorSpecCatalog.spec(id))
        }
    }

    // MARK: - Stellar ranks

    @Test
    fun stellarRanks_continuePastMaxAndMultiply() {
        val focus = CosmicTree.skill("focus")!!
        assertTrue(focus.canLevel(12))
        assertEq(focus.cost(11), swiftRounded(3 * 1.6.pow(11.0)))
        assertEq(focus.cost(12), swiftRounded(3 * 1.6.pow(11.0) * 4))
        assertEq(focus.cost(13), swiftRounded(3 * 1.6.pow(11.0) * 16))
        assertEq(CosmicTree.focusMultiplier(mapOf("focus" to 14)), (1 + 0.08 * 12) * 1.1 * 1.1, accuracy = 1e-9)
    }

    @Test
    fun utilityNodes_stillCap() {
        val night = CosmicTree.skill("nightwatch")!!
        assertFalse(night.canLevel(night.maxLevel))
        assertEquals(2.0 * 3600 * night.maxLevel.toDouble(), CosmicTree.offlineCapBonus(mapOf("nightwatch" to 99)), 0.0)
    }

    @Test
    fun hugeRankCosts_areFiniteNotATrap() {
        val cost = CosmicTree.skill("focus")!!.cost(212)   // rank 200
        assertTrue(cost.isFiniteBig)
        assertGt(cost, 1e100)
    }

    @Test
    fun buyingARank_spendsShardsAndRaisesLevel() {
        val s = GameState()
        s.cosmicSkillLevels["focus"] = 12
        s.cosmicShards = Big(1e6)
        val e = engine(s)
        val cost = e.cosmicSkillCost("focus")!!
        assertTrue(e.buyCosmicSkill("focus"))
        assertEquals(13, e.state.cosmicSkillLevels["focus"])
        assertEq(e.state.cosmicShards, 1e6 - cost, accuracy = 1e-6)
    }

    // MARK: - Kindling

    @Test
    fun kindling_triplesEarlyBigBangs() {
        val s = GameState()
        s.lifetimeStardust = Big(1e12)                           // 150 base
        val e = engine(s)
        assertTrue(e.kindlingActive)
        assertEq(e.availableShards, 450.0)
        e.bigBang()
        assertEq(e.state.cosmicShards, 450.0)
        assertEq(e.state.lifetimeCosmicShards, 450.0)
    }

    @Test
    fun kindling_onlyTriplesUpToTheCap() {
        val cap = PrestigeCalculator.kindlingCap
        // 900 base with 5,700 earned: 300 fits under the cap (100 base x3), the rest is plain.
        assertEq(PrestigeCalculator.kindled(Big(900), lifetimeShards = Big(cap - 300), cosmosCount = 0), 300.0 + 800)
        // A giant first run is not a windfall.
        assertEq(PrestigeCalculator.kindled(Big(1e6), lifetimeShards = Big(0), cosmosCount = 0), 1e6 + cap * 2 / 3, accuracy = 1e-6)
        // Crossing the cap never pays less than staying just under it.
        val under = PrestigeCalculator.kindled(Big(99), lifetimeShards = Big(cap - 300), cosmosCount = 0)
        val over = PrestigeCalculator.kindled(Big(101), lifetimeShards = Big(cap - 300), cosmosCount = 0)
        assertGt(over, under)
    }

    @Test
    fun kindling_endsAtTheCapAndAfterTrueCosmos() {
        assertEq(PrestigeCalculator.kindled(Big(150), lifetimeShards = Big(PrestigeCalculator.kindlingCap), cosmosCount = 0), 150.0)
        assertEq(PrestigeCalculator.kindled(Big(150), lifetimeShards = Big(0), cosmosCount = 1), 150.0)
        val s = GameState()
        s.cosmosCount = 1
        s.lifetimeStardust = Big(1e12)
        assertFalse(engine(s).kindlingActive)
        assertEq(engine(s).availableShards, 150.0)
    }

    // MARK: - Wonder levels

    @Test
    fun wonder_buildsThenLevelsUpAtAHundredTimesTheCost() {
        val s = GameState()
        s.cosmosCount = 1
        s.cosmicShards = Big(1e6)
        val e = engine(s)
        assertEq(e.wonderCost("chronosphere"), 5_000.0)
        assertTrue(e.buildWonder("chronosphere"))
        assertEquals(1, e.state.wonderLevel("chronosphere"))
        assertEq(e.wonderCost("chronosphere"), 500_000.0)   // v3.4.1: x100 per level
        assertTrue(e.buildWonder("chronosphere"))
        assertEquals(2, e.state.wonderLevel("chronosphere"))
        assertEquals(24.0 * 3600, e.state.wonderOfflineCapBonus, 0.0)
        assertTrue(e.state.builtWonderIds.contains("chronosphere"))
    }

    @Test
    fun oneShotWonder_stopsAtOne() {
        val s = GameState()
        s.cosmosCount = 12
        s.cosmicShards = Big(1e9)
        val e = engine(s)
        assertTrue(e.buildWonder("time_lens"))
        assertNull(e.wonderCost("time_lens"))
        assertFalse(e.buildWonder("time_lens"))
    }

    @Test
    fun timeLens_doublesOfflineRate() {
        val s = GameState()
        s.generators[0].count = 25
        val online = s.stardustPerSecond
        s.wonderLevels["time_lens"] = 1
        assertEq(s.offlineStardustPerSecond, online * 2, accuracy = online * 1e-9)
    }

    @Test
    fun preDepthSave_treatsBuiltWondersAsLevelOne() {
        val s = GameState()
        s.builtWonderIds = mutableSetOf("voidkeeper")
        val old = GameState.fromJson(jsonWithout(s, "wonderLevels"))
        assertEquals(1, old.wonderLevel("voidkeeper"))
        assertEquals(1.5, old.wonderBigBangYieldMultiplier, 1e-12)
    }
}
