package com.compofelice.cosmica

import com.compofelice.cosmica.game.*
import com.compofelice.cosmica.game.content.CosmicTree
import com.compofelice.cosmica.game.engine.PrestigeCalculator
import com.compofelice.cosmica.game.model.GameState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Port of PrestigeTests.swift. */
class PrestigeTests {

    @Test
    fun belowThreshold_yieldsZeroShards() {
        assertEq(PrestigeCalculator.shardsEarned(Big.ZERO), 0.0)
        assertEq(PrestigeCalculator.shardsEarned(Big(1e11)), 0.0)
        assertEq(PrestigeCalculator.shardsEarned(Big(PrestigeCalculator.threshold - 1)), 0.0)
    }

    @Test
    fun atThreshold_yields150Shards() {
        assertEq(PrestigeCalculator.shardsEarned(Big(PrestigeCalculator.threshold)), 150.0)
    }

    @Test
    fun at4xThreshold_yields300Shards() {
        assertEq(PrestigeCalculator.shardsEarned(Big(4 * PrestigeCalculator.threshold)), 300.0)
    }

    @Test
    fun at100xThreshold_yields1500Shards() {
        assertEq(PrestigeCalculator.shardsEarned(Big(100 * PrestigeCalculator.threshold)), 1500.0)
    }

    @Test
    fun lifetimeRequired_inverts_shardsEarned() {
        for (target in listOf(10.0, 50.0, 150.0, 300.0, 1500.0, 10_000.0)) {
            val req = PrestigeCalculator.lifetimeRequired(Big(target))
            // floor 0: this checks the curve itself, not the unlock gate.
            val actual = PrestigeCalculator.shardsEarned(req, floor = 0.0)
            assertTrue(
                "Expected ${target - 1} or $target, got $actual for required=$req",
                actual == Big(target - 1) || actual == Big(target),
            )
        }
    }

    @Test
    fun progress_isMonotonic() {
        val base = PrestigeCalculator.lifetimeRequired(Big(200))
        val next = PrestigeCalculator.lifetimeRequired(Big(201))
        val mid = (base + next) / 2
        val p0 = PrestigeCalculator.progressToNextShard(base)
        val pMid = PrestigeCalculator.progressToNextShard(mid)
        val p1 = PrestigeCalculator.progressToNextShard(next - 1)
        assertTrue(p0 <= pMid)
        assertTrue(pMid <= p1)
        assertTrue(p0 >= 0)
        assertTrue(p1 <= 1)
    }

    /** Review 2026-09-26: at 5B lifetime the Big Bang tab said "next shard 44.44M". */
    @Test
    fun beforeUnlock_nextThresholdIsTheUnlockFloor() {
        assertEq(PrestigeCalculator.nextShardThreshold(Big(5e9)), PrestigeCalculator.threshold)
        assertEq(PrestigeCalculator.nextShardThreshold(Big.ZERO), PrestigeCalculator.threshold)
        assertEquals(5e9 / PrestigeCalculator.threshold, PrestigeCalculator.progressToNextShard(Big(5e9)), 1e-12)
        assertEquals(0.0, PrestigeCalculator.progressToNextShard(Big.ZERO), 0.0)
    }

    @Test
    fun afterUnlock_nextThresholdIsAboveCurrent() {
        val lifetime = Big(PrestigeCalculator.threshold)
        assertGt(PrestigeCalculator.nextShardThreshold(lifetime), lifetime)
    }

    // MARK: - v3.0.4 first-cosmos ramp

    @Test
    fun unlockFloor_rampsInFirstCosmosOnly() {
        assertEquals(1e10, PrestigeCalculator.unlockFloor(0, 0), 0.0)
        assertEquals(1e11, PrestigeCalculator.unlockFloor(1, 0), 0.0)
        assertEquals(PrestigeCalculator.threshold, PrestigeCalculator.unlockFloor(2, 0), 0.0)
        assertEquals(PrestigeCalculator.threshold, PrestigeCalculator.unlockFloor(40, 0), 0.0)
        // prestigeCount resets on True Cosmos; the ramp must not come back.
        assertEquals(PrestigeCalculator.threshold, PrestigeCalculator.unlockFloor(0, 1), 0.0)
    }

    @Test
    fun earlyBigBang_paysFromTheSameCurve() {
        assertEq(PrestigeCalculator.shardsEarned(Big(1e10), floor = 1e10), 15.0)
        assertEq(PrestigeCalculator.shardsEarned(Big(1e11), floor = 1e11), 47.0)
        assertEq(PrestigeCalculator.shardsEarned(Big(5e9), floor = 1e10), 0.0)
        // Waiting past the floor still pays more.
        assertGt(PrestigeCalculator.shardsEarned(Big(4e10), floor = 1e10), 15.0)
    }

    @Test
    fun earlyFloor_progressAndNextTarget() {
        assertEq(PrestigeCalculator.nextShardThreshold(Big(5e9), floor = 1e10), 1e10)
        assertEquals(0.5, PrestigeCalculator.progressToNextShard(Big(5e9), floor = 1e10), 1e-12)
        assertGt(PrestigeCalculator.nextShardThreshold(Big(1e10), floor = 1e10), 1e10)
    }

    // MARK: - v3.1 tier bar in powers of ten

    @Test
    fun tierBar_isLogarithmic() {
        assertEquals(0.75, Progress.logProgress(1e35, from = 1e32, to = 1e36), 1e-9)
        assertEquals(0.0, Progress.logProgress(1e32, from = 1e32, to = 1e36), 1e-9)
        assertEquals(1.0, Progress.logProgress(5e36, from = 1e32, to = 1e36), 1e-9)
        // Stargazer starts at 0: no log of zero, no NaN.
        assertEquals(0.0, Progress.logProgress(0.0, from = 0.0, to = 1e5), 1e-9)
        assertFalse(Progress.logProgress(Double.POSITIVE_INFINITY, from = 0.0, to = 1e5).isNaN())
    }

    // MARK: - v3.0.4 Autonomous Reactor retired

    @Test
    fun firstClusterAutoBuy_needsNoNode() {
        for (i in 0..3) {
            assertTrue(CosmicTree.isGeneratorAutoBuyUnlocked(i, emptyMap()))
        }
        assertFalse(CosmicTree.isGeneratorAutoBuyUnlocked(4, emptyMap()))
        assertFalse(CosmicTree.isGeneratorAutoBuyUnlocked(8, emptyMap()))
        assertNull(CosmicTree.skill(CosmicTree.reactorSkillId))
    }

    @Test
    fun savedReactor_isRefundedOnce() {
        val state = GameState()
        state.cosmicShards = Big(10)
        state.lifetimeCosmicShards = Big(200)
        state.cosmicSkillLevels = mutableMapOf(CosmicTree.reactorSkillId to 1, "focus" to 2)
        val data = state.toJson()

        val loaded = GameState.fromJson(data)
        assertEq(loaded.cosmicShards, 35.0)
        assertEq(loaded.lifetimeCosmicShards, 200.0)   // a refund isn't progress
        assertNull(loaded.cosmicSkillLevels[CosmicTree.reactorSkillId])
        assertEquals(2, loaded.cosmicSkillLevels["focus"])

        // Re-saving and loading again must not refund a second time.
        val again = GameState.fromJson(loaded.toJson())
        assertEq(again.cosmicShards, 35.0)
    }
}
