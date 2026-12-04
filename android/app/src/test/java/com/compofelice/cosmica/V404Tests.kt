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
 * v4.0.4 — Winter Solstice Trail (13 Dec 2026 - 10 Jan 2027), on the Seasonal Trails API since
 * v4.0.5. Port of V404Tests.swift.
 */
class V404Tests {
    private fun engine(): GameEngine = GameEngine(GameState(), null)

    private val ev = SeasonalTrails.solstice
    private val before: Long get() = ev.start - ms(3600)
    private val during: Long get() = ev.start + ms(86_400)
    private val after: Long get() = ev.end + ms(60)

    private fun ymdh(t: Long): List<Int> {
        val z = Instant.ofEpochMilli(t).atZone(ZoneOffset.UTC)
        return listOf(z.year, z.monthValue, z.dayOfMonth, z.hour)
    }

    @Test
    fun window_matchesTheInAppEvent() {
        assertEquals(listOf(2026, 12, 13, 16), ymdh(ev.start))
        assertEquals(listOf(2027, 1, 10, 16), ymdh(ev.end))
        assertTrue(secondsBetween(ev.end, ev.start) <= 31.0 * 86_400)
    }

    @Test
    fun notStarted_beforeTheWindow_butPreviewed() {
        val e = engine()
        e.refreshTrail(before)
        assertNull(e.trailEvent)
        assertEquals(ev.id, SeasonalTrails.featured(before)?.id)
    }

    @Test
    fun goalsSet_onceInsideTheWindow_sizedToThePlayer() {
        val e = engine()
        e.state.totalTaps = 400
        e.refreshTrail(during)
        assertEquals(ev.id, e.trailEvent?.id)
        assertEquals(Big(2_500), SeasonalTrails.goalAmount(TrailStep.taps, e.state))
        assertEquals("a new player's first Big Bang", Big(1), SeasonalTrails.goalAmount(TrailStep.bigBangs, e.state))
        assertEquals(Big(1e9), SeasonalTrails.target(TrailStep.bestRun, e.state))
        e.state.totalTaps = 10_000
        e.refreshTrail(during)
        assertEquals("goals don't move once set", Big(400), SeasonalTrails.baseline(TrailStep.taps, e.state))
    }

    @Test
    fun veteranGoals_scaleUp() {
        val e = engine()
        e.state.totalBigBangs = 300
        e.state.autoBigBangEnabled = true
        e.state.bestRunStardust = Big.fromLog10(500.0)
        e.refreshTrail(during)
        assertEquals(Big(50), SeasonalTrails.goalAmount(TrailStep.bigBangs, e.state))
        assertEquals(502.0, SeasonalTrails.target(TrailStep.bestRun, e.state).log10Value, 0.01)
    }

    @Test
    fun tapGoal_latches_claimPaysShards_once() {
        val e = engine()
        e.refreshTrail(during)
        e.state.totalTaps += 2_500
        e.checkTrail(during)
        assertTrue(SeasonalTrails.isMet(TrailStep.taps, e.state))
        val shardsBefore = e.state.cosmicShards
        assertGt(e.claimTrail(TrailStep.taps), Big.ZERO)
        assertGt(e.state.cosmicShards, shardsBefore)
        assertEq(e.claimTrail(TrailStep.taps), 0.0, "can't claim twice")
    }

    @Test
    fun allFive_payStarAndFrostOrb() {
        val e = engine()
        e.refreshTrail(during)
        val stars = e.state.challengeStars
        for (step in ev.steps) e.state.solsticeMet.add(step.rawValue)
        for (step in ev.steps) e.claimTrail(step)
        assertTrue(e.state.trailOrbsEarned.contains(ev.id))
        assertEquals(stars + 1, e.state.challengeStars)
        assertTrue(OrbSkin.frost.isUnlocked(e.state, supporter = false))
        assertFalse(OrbSkin.binary.isUnlocked(e.state, supporter = false))
    }

    @Test
    fun noProgress_afterTheWindowCloses() {
        val e = engine()
        e.refreshTrail(during)
        e.state.totalTaps += 99_999
        e.checkTrail(after)
        assertFalse(SeasonalTrails.isMet(TrailStep.taps, e.state))
    }

    @Test
    fun metButUnclaimed_isPaidWhenTheEventEnds() {
        val e = engine()
        e.refreshTrail(during)
        e.state.totalDailyClaims += 5
        e.checkTrail(during)
        val shardsBefore = e.state.cosmicShards
        e.refreshTrail(after)
        assertGt(e.state.cosmicShards, shardsBefore, "the met goal was paid")
        assertNull("the finished trail is cleared", e.trailEvent)
        assertFalse(e.state.trailOrbsEarned.contains(ev.id))
    }

    @Test
    fun saveRoundTrip_keepsTrail() {
        val e = engine()
        e.refreshTrail(during)
        e.state.solsticeMet = mutableListOf("taps")
        e.state.trailOrbsEarned = mutableListOf(ev.id)
        val back = GameState.fromJson(e.state.toJson())
        assertEquals(listOf("taps"), back.solsticeMet)
        assertEquals(ev.id, back.trailEventId)
        assertEquals(listOf(ev.id), back.trailOrbsEarned)
        assertEquals(ev.steps.size, back.solsticeTargets.size)
    }

    @Test
    fun oldSave_decodesWithNoTrail() {
        val s = GameState.fromJson(
            jsonWithout(
                GameState(),
                "solsticeBaselines", "solsticeTargets", "solsticeMet", "solsticeClaimed", "solsticeOrbEarned",
                "trailEventId", "trailOrbsEarned",
            ),
        )
        assertTrue(s.solsticeTargets.isEmpty())
        assertEquals("", s.trailEventId)
        assertTrue(s.trailOrbsEarned.isEmpty())
    }
}
