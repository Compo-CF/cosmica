package com.compofelice.cosmica

import com.compofelice.cosmica.game.*
import com.compofelice.cosmica.game.model.GameState
import org.junit.Test

/**
 * v3.1 — Time Warp and progress-scaled Cosmic Shard packs. Port of MonetizationTests.swift.
 * Skipped: `test_priceLabel_unloadedProductIsLoadingNotAFakePrice` (StoreKit `IAPManager`; Play
 * Billing price labels live in the store package).
 */
class MonetizationTests {

    @Test
    fun shardPack_neverBelowItsOriginalAmount() {
        val e = engine(GameState())
        assertEq(e.shardPackAmount(base = 250.0, multiple = 1.0), 250.0)
        assertEq(e.shardPackAmount(base = 2500.0, multiple = 10.0), 2500.0)
    }

    @Test
    fun shardPack_scalesWithTheLastBigBang() {
        val s = GameState()
        s.lastBigBangShards = Big(25e12)          // the Reddit player's late game
        val e = engine(s)
        assertEq(e.shardPackAmount(base = 250.0, multiple = 1.0), 25e12)
        assertEq(e.shardPackAmount(base = 2500.0, multiple = 10.0), 25e13)
    }

    @Test
    fun bigBang_recordsItsPayout() {
        val s = GameState()
        s.lifetimeStardust = Big(1e12)            // first cosmos, first Big Bang: 150, x3 Kindling
        val e = engine(s)
        val paid = e.bigBang()
        assertEq(paid, 450.0)
        assertEq(e.state.lastBigBangShards, 450.0)
    }

    @Test
    fun timeWarp_isHoursOfProductionAtTheFullRate() {
        val s = GameState()
        s.generators[0].count = 25
        val e = engine(s)
        val rate = e.state.stardustPerSecond
        assertGt(rate, 0.0)
        assertEq(e.timeWarpAmount(8.0), rate * 8 * 3600, accuracy = (rate * 1e-6).double)

        val before = e.state.lifetimeStardust
        val added = e.applyTimeWarp(8.0)
        assertEq(added, rate * 8 * 3600, accuracy = (rate * 1e-6).double)
        assertEq(e.state.lifetimeStardust - before, added, accuracy = (added * 1e-9).double)
    }

    @Test
    fun timeWarp_withNoProduction_grantsNothing() {
        val e = engine(GameState())
        assertEq(e.applyTimeWarp(24.0), 0.0)
    }
}
