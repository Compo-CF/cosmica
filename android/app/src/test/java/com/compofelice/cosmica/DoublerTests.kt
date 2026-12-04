package com.compofelice.cosmica

import com.compofelice.cosmica.game.*
import com.compofelice.cosmica.game.model.GameState
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v3.3 — Stardust Doubler: permanent x2 on all Stardust earnings. Port of DoublerTests.swift. */
class DoublerTests {
    @Test
    fun doubler_doublesEarningsAndTaps() {
        val s = GameState()
        s.generators[0].count = 25
        s.cosmicShards = Big(1e6)            // big enough that a tap isn't stuck at its 1 floor
        val base = s.stardustPerSecond
        val baseTap = s.tapValue
        assertGt(baseTap, 1.0)
        assertGt(base, 0.0)
        s.doublerOwned = true
        assertEq(s.stardustPerSecond, base * 2, accuracy = base * 1e-9)
        assertEq(s.tapValue, baseTap * 2, accuracy = baseTap * 1e-9)
    }

    @Test
    fun doubler_stacksWithTheTimedBoost() {
        val s = GameState()
        s.generators[0].count = 25
        val base = s.stardustPerSecond
        s.doublerOwned = true
        s.adBoostExpiresAt = nowMs() + ms(3600)
        assertEq(s.stardustPerSecond, base * 4, accuracy = base * 1e-9)
    }

    @Test
    fun doubler_survivesBigBangAndOldSavesDefaultToOff() {
        val s = GameState()
        s.lifetimeStardust = Big(1e12)
        s.doublerOwned = true
        val e = engine(s)
        e.bigBang()
        assertTrue(e.state.doublerOwned)

        val old = GameState.fromJson(jsonWithout(GameState(), "doublerOwned"))
        assertFalse(old.doublerOwned)
    }
}
