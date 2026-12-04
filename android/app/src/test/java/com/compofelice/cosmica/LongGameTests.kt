package com.compofelice.cosmica

import com.compofelice.cosmica.game.*
import com.compofelice.cosmica.game.engine.GameEngine
import com.compofelice.cosmica.game.model.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v3.2 — the long game: huge-number safety, endgame achievements, the weekly challenge, and orb
 * skins. Port of LongGameTests.swift.
 */
class LongGameTests {

    /** A moment inside week `w` (an hour after it starts). */
    private fun date(inWeek: Int): Long =
        WeeklyChallenge.epoch + ms(inWeek.toDouble() * WeeklyChallenge.weekLength + 3600)

    // MARK: - Crash fix

    @Test
    fun fragments_pastInt64_doNotTrap() {
        val s = GameState()
        s.absoluteAscendedAt = nowMs()
        s.cosmicShards = Big(1e45)            // ~5e20 fragments: past Int64.max
        val e = engine(s)
        val f = e.availableFragments
        assertTrue(f > 0)
        assertGt(f, 9.3e18)
        assertTrue(e.canTrueCosmos)
        assertEquals(f, e.trueCosmos())
        assertEquals(f, e.state.realityFragments)
    }

    @Test
    fun stardust_neverBecomesInfinite() {
        val s = GameState()
        s.generators[0].count = 25
        s.realityFragments = Big(1e300)
        s.cosmicShards = Big(1e300)
        val e = engine(s)
        // v4.0 — Big: the tap lands in full, far past the old 1e300 cap.
        val tap = e.state.tapValue
        assertGt(tap, 1e300)
        e.manualTap()
        assertEq(e.state.stardust, tap, accuracy = tap * 1e-9)
        assertEq(e.state.lifetimeStardust, tap, accuracy = tap * 1e-9)
    }

    @Test
    fun formatter_bigNumbers() {
        assertEquals("1.50Vg", Formatter.short(1.5e63))
        assertEquals("4.82e71", Formatter.short(4.82e71))
        assertEquals("1.00e71", Formatter.short(9.999e70))
        assertEquals("1.00e300", Formatter.short(1e300))
        assertEquals("×1.25", Formatter.multiplier(1.25))
        assertEquals("×2.00Qa", Formatter.multiplier(2e15))
        assertEquals("2.00M", Formatter.count(2e6))
    }

    // MARK: - Lifetime counters

    @Test
    fun bigBang_countsAndRecordsBestRun() {
        val s = GameState()
        s.lifetimeStardust = Big(1e12)
        val e = engine(s)
        e.bigBang()
        assertEquals(1L, e.state.totalBigBangs)
        assertEq(e.state.bestRunStardust, 1e12)
    }

    @Test
    fun oldSave_seedsBigBangCountFromPrestiges() {
        val s = GameState()
        s.prestigeCount = 7
        val decoded = GameState.fromJson(jsonWithout(s, "totalBigBangs"))
        assertEquals(7L, decoded.totalBigBangs)
        assertEquals(-1, decoded.challengeWeek)
        assertEquals(0, decoded.challengeStars)
    }

    // MARK: - Weekly challenge

    @Test
    fun weeks_runMondayToMondayUTC() {
        assertEquals(0, WeeklyChallenge.week(WeeklyChallenge.epoch))
        assertEquals(0, WeeklyChallenge.week(WeeklyChallenge.epoch + ms(WeeklyChallenge.weekLength - 1)))
        assertEquals(1, WeeklyChallenge.week(WeeklyChallenge.epoch + ms(WeeklyChallenge.weekLength)))
    }

    @Test
    fun refresh_setsThisWeeksChallengeFromTheRotation() {
        val e = engine(GameState())
        e.refreshChallenge(date(inWeek = 41))
        val pool = WeeklyChallenge.pool(e.state)
        assertEquals(41, e.challenge?.week)
        assertEquals(pool[41 % pool.size], e.challenge?.kind)
        assertFalse(e.state.challengeCompleted)
    }

    /** Sets the first week in the rotation that asks for taps; returns it. */
    private fun tapWeek(e: GameEngine): Int {
        val pool = WeeklyChallenge.pool(e.state)
        val w = (40..60).first { pool[it % pool.size] == ChallengeKind.taps }
        e.refreshChallenge(date(inWeek = w))
        return w
    }

    @Test
    fun tapChallenge_completesAndClaimsAStar() {
        val e = engine(GameState())
        tapWeek(e)
        assertEquals(ChallengeKind.taps, e.challenge?.kind)
        repeat(1_000) { e.manualTap() }
        e.checkChallenge()
        assertTrue(e.challengeClaimable)
        val shards = e.claimChallenge()
        assertGte(shards, 25.0)
        assertEquals(1, e.state.challengeStars)
        assertEquals(1.1, e.state.challengeMultiplier, 1e-9)
        assertFalse(e.challengeClaimable)
        assertEq(e.claimChallenge(), 0.0, "can't claim twice")
    }

    @Test
    fun unclaimedReward_isGrantedWhenTheWeekRollsOver() {
        val e = engine(GameState())
        val w = tapWeek(e)
        repeat(1_000) { e.manualTap() }
        e.checkChallenge()
        e.refreshChallenge(date(inWeek = w + 1))
        assertEquals(1, e.state.challengeStars)
        assertEquals(w + 1, e.challenge?.week)
        assertFalse(e.state.challengeCompleted)
    }

    @Test
    fun streak_countsConsecutiveWeeks() {
        val e = engine(GameState())
        val w = tapWeek(e)
        repeat(1_000) { e.manualTap() }
        e.checkChallenge()
        e.claimChallenge()
        e.refreshChallenge(date(inWeek = w + 1))
        // Meet whatever next week asks by pushing every counter past it.
        e.state.totalBigBangs += 100
        e.state.totalTaps += 100_000
        e.state.totalGeneratorsBought += 100_000
        e.state.totalDailyClaims += 10
        e.state.lifetimeStardust = Big(1e200)
        e.checkChallenge()
        e.claimChallenge()
        assertEquals(2, e.state.challengeStars)
        assertEquals(2, e.state.challengeStreak)
    }

    @Test
    fun bestRunChallenge_latchesBeforeABigBangResetsTheRun() {
        val s = GameState()
        s.bestRunStardust = Big(1e11)
        val e = engine(s)
        val pool = WeeklyChallenge.pool(e.state)
        val w = (40..60).first { pool[it % pool.size] == ChallengeKind.beatBestRun }
        e.refreshChallenge(date(inWeek = w))
        assertEq(e.challenge?.target, 1e12)
        e.state.lifetimeStardust = Big(2e12)
        e.bigBang()                       // resets the run; must not lose the goal
        assertEq(e.state.lifetimeStardust, 0.0)
        assertTrue(e.state.challengeCompleted)
    }

    @Test
    fun dailyChallenge_neverAsksForMoreDaysThanAreLeft() {
        val s = GameState()
        val pool = WeeklyChallenge.pool(s)
        val w = (40..60).first { pool[it % pool.size] == ChallengeKind.dailyRewards }
        // Saturday afternoon of that week: under two days left.
        val saturday = WeeklyChallenge.epoch + ms(w.toDouble() * WeeklyChallenge.weekLength + 5.5 * 86_400)
        val c = WeeklyChallenge.make(w, s, saturday)
        assertEq(c.goalAmount, 2.0)
    }

    // MARK: - Achievements

    @Test
    fun newGoals() {
        val s = GameState()
        s.challengeStars = 1
        assertTrue(AchievementGoal.ChallengeStars(1).isMet(s))
        assertFalse(AchievementGoal.ChallengeStars(10).isMet(s))
        s.builtWonderIds = WondersCatalog.all.map { it.id }.toMutableSet()
        assertTrue(AchievementGoal.WondersBuilt(WondersCatalog.all.size).isMet(s))
        s.totalBigBangs = 250
        assertTrue(AchievementGoal.TotalBigBangs(250).isMet(s))
    }

    @Test
    fun hugeTargets_progressOnALogScale() {
        val s = GameState()
        s.lifetimeStardust = Big(1e50)
        assertEquals(0.5, AchievementGoal.LifetimeStardust(1e100).progress(s), 1e-9)
    }

    @Test
    fun achievementIds_areUnique() {
        val ids = AchievementCatalog.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }

    // MARK: - Orb skins

    @Test
    fun orbSkin_resolve() {
        val s = GameState()
        assertEquals("3.1 supporters keep their golden orb", OrbSkin.golden,
            OrbSkin.resolve(picked = "", legacyGolden = true, state = s, supporter = true))
        assertEquals(OrbSkin.tier, OrbSkin.resolve(picked = "", legacyGolden = false, state = s, supporter = true))
        assertEquals("a locked pick falls back", OrbSkin.tier,
            OrbSkin.resolve(picked = "void", legacyGolden = true, state = s, supporter = false))
        s.cosmosCount = 1
        assertEquals(OrbSkin.nebula, OrbSkin.resolve(picked = "nebula", legacyGolden = true, state = s, supporter = false))
        s.challengeStars = 5
        assertTrue(OrbSkin.pulsar.isUnlocked(s, supporter = false))
    }
}
