package com.compofelice.cosmica

import com.compofelice.cosmica.game.*
import com.compofelice.cosmica.game.engine.GameEngine
import com.compofelice.cosmica.game.model.GameState
import com.compofelice.cosmica.game.model.OrbSkin
import com.compofelice.cosmica.game.model.SeasonalTrails
import com.compofelice.cosmica.game.model.TrailStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset

/**
 * v4.0.5 — Binary Stars (15 Jan - 15 Feb 2027), the second Seasonal Trail, and the hand-off from
 * the Winter Solstice Trail (including saves written by 4.0.4). Port of V405Tests.swift.
 */
class V405Tests {
    private fun engine(): GameEngine = GameEngine(GameState(), null)

    private val solstice = SeasonalTrails.solstice
    private val binary = SeasonalTrails.binaryStars
    private val during: Long get() = binary.start + ms(86_400)

    private fun ymdh(t: Long): List<Int> {
        val z = Instant.ofEpochMilli(t).atZone(ZoneOffset.UTC)
        return listOf(z.year, z.monthValue, z.dayOfMonth, z.hour)
    }

    @Test
    fun window_matchesTheInAppEvent_andCoversValentines() {
        assertEquals(listOf(2027, 1, 15, 8), ymdh(binary.start))
        assertEquals(listOf(2027, 2, 15, 7), ymdh(binary.end))
        assertTrue("Apple's 31-day limit", secondsBetween(binary.end, binary.start) < 31.0 * 86_400)
        assertTrue("trails never overlap", binary.start >= solstice.end)
    }

    @Test
    fun banner_previewsBinaryStars_betweenTheTrails() {
        val gap = solstice.end + ms(3600)
        assertNull(SeasonalTrails.open(gap))
        assertEquals(binary.id, SeasonalTrails.featured(gap)?.id)
        assertEquals(binary.id, SeasonalTrails.featured(during)?.id)
        assertNull(SeasonalTrails.featured(binary.end + ms(60)))
    }

    @Test
    fun goals_areTwinSized() {
        val e = engine()
        e.state.totalDailyClaims = 30
        e.refreshTrail(during)
        assertEquals(binary.id, e.trailEvent?.id)
        assertEquals(7.0, SeasonalTrails.goalAmount(TrailStep.dailies, e.state).double, 1e-9)
        assertEquals("exact, not 30 + 7 through Big", Big(37), SeasonalTrails.target(TrailStep.dailies, e.state))
        assertEquals(Big(2), SeasonalTrails.goalAmount(TrailStep.weeklies, e.state))
        assertEquals("a new player's first two Big Bangs", Big(2), SeasonalTrails.goalAmount(TrailStep.bigBangs, e.state))
        assertNull("Binary Stars has no generator goal", e.state.solsticeTargets[TrailStep.generators.rawValue])
    }

    @Test
    fun weeklyGoal_countsChallengeStars() {
        val e = engine()
        e.state.challengeStars = 4
        e.refreshTrail(during)
        e.state.challengeStars = 6
        e.checkTrail(during)
        assertTrue(SeasonalTrails.isMet(TrailStep.weeklies, e.state))
    }

    /** Exactly N more must complete a goal, for every starting count (Big's base-10 mantissa). */
    @Test
    fun exactlyEnough_completesTheGoal() {
        for (start in listOf(0, 3, 7, 13, 29, 30, 99, 101, 999, 12_345)) {
            val e = engine()
            e.state.challengeStars = start
            e.state.totalDailyClaims = start
            e.refreshTrail(during)
            e.state.challengeStars = start + 2
            e.state.totalDailyClaims = start + 7
            e.checkTrail(during)
            assertTrue("weeklies from $start", SeasonalTrails.isMet(TrailStep.weeklies, e.state))
            assertTrue("dailies from $start", SeasonalTrails.isMet(TrailStep.dailies, e.state))
        }
    }

    /** A 4.0.4-style target built with Big addition still completes. */
    @Test
    fun bigAddedTarget_stillReached() {
        val e = engine()
        e.refreshTrail(during)
        e.state.solsticeTargets[TrailStep.dailies.rawValue] = Big(30) + Big(7)
        e.state.totalDailyClaims = 37
        assertTrue(SeasonalTrails.reached(TrailStep.dailies, e.state))
    }

    @Test
    fun allFive_payBinaryOrb() {
        val e = engine()
        e.refreshTrail(during)
        for (step in binary.steps) e.state.solsticeMet.add(step.rawValue)
        for (step in binary.steps) e.claimTrail(step)
        assertTrue(OrbSkin.binary.isUnlocked(e.state, supporter = false))
        assertFalse(OrbSkin.frost.isUnlocked(e.state, supporter = false))
    }

    @Test
    fun solsticeHandsOffToBinaryStars_keepingTheFrostOrb() {
        val e = engine()
        e.refreshTrail(solstice.start + ms(60))
        for (step in solstice.steps) e.state.solsticeMet.add(step.rawValue)
        for (step in solstice.steps.dropLast(1)) e.claimTrail(step)   // last one left unclaimed
        e.refreshTrail(during)   // app opened for the first time after Solstice ended
        assertTrue("unclaimed goal paid at close, orb earned", e.state.trailOrbsEarned.contains(solstice.id))
        assertEquals(binary.id, e.trailEvent?.id)
        assertTrue("fresh goals", e.state.solsticeMet.isEmpty() && e.state.solsticeClaimed.isEmpty())
        assertTrue(OrbSkin.frost.isUnlocked(e.state, supporter = false))
    }

    /** A save written by 4.0.4 mid-Solstice: no `trailEventId` / `trailOrbsEarned` keys. */
    @Test
    fun save404_migratesToTheSolsticeTrail() {
        val e = engine()
        e.refreshTrail(solstice.start + ms(60))
        e.state.solsticeOrbEarned = true
        val s = GameState.fromJson(jsonWithout(e.state, "trailEventId", "trailOrbsEarned"))
        assertEquals(solstice.id, s.trailEventId)
        assertEquals(listOf(solstice.id), s.trailOrbsEarned)
    }
}
