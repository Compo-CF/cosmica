package com.compofelice.cosmica

import com.compofelice.cosmica.game.*
import com.compofelice.cosmica.game.engine.CosmosCalculator
import com.compofelice.cosmica.game.engine.GameEngine
import com.compofelice.cosmica.game.engine.MultiverseCalculator
import com.compofelice.cosmica.game.model.*
import com.compofelice.cosmica.game.services.InMemoryKeyValueStore
import com.compofelice.cosmica.game.services.ShopStats
import com.compofelice.cosmica.store.Entitlements
import com.compofelice.cosmica.store.Offers
import com.compofelice.cosmica.store.PremiumOffer
import com.compofelice.cosmica.store.ProductId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v3.4 — Multiverse Collapse, Void Wonders, premium bundles, shard packs, the free daily Time Warp
 * and the anonymous Shop counter. Port of V34Tests.swift (bundle tests run against the store package).
 */
class V34Tests {

    // MARK: Multiverse math

    @Test
    fun sparks_needAThousandFragments_thenGrowWithTheSquareRoot() {
        assertEq(MultiverseCalculator.sparksEarned(Big(999)), 0.0)
        assertEq(MultiverseCalculator.sparksEarned(Big(1_000)), 5.0)
        assertEq(MultiverseCalculator.sparksEarned(Big(4_000)), 10.0)
        assertEq(MultiverseCalculator.sparksEarned(Big(1e6)), 158.0)
        assertEq(MultiverseCalculator.nextSparkThreshold(Big(0)), 1_000.0)
        assertEq(MultiverseCalculator.nextSparkThreshold(Big(1_000)), 1_440.0, accuracy = 1e-6)
        assertEquals(0.5, MultiverseCalculator.progressToNextSpark(Big(500)), 1e-9)
    }

    /** v3.4.1: still a dip, not a trap, but a deeper one. */
    @Test
    fun collapse_isADipNotATrap() {
        for (f in listOf(1_000.0, 10_000.0, 100_000.0, 1_000_000.0)) {
            val s = MultiverseCalculator.sparksEarned(Big(f))
            val before = CosmosCalculator.multiplier(Big(f))
            val firstCosmos = 50 * MultiverseCalculator.fragmentMultiplier(s)
            val after = CosmosCalculator.multiplier(firstCosmos) * MultiverseCalculator.stardustMultiplier(s)
            assertGt(after, before * 0.05, "F=$f")
            if (f == 1_000.0) assertGt(after, before)
        }
    }

    @Test
    fun multiverseCollapse_tradesFragmentsForSparks_keepsWhatShouldSurvive() {
        val s = GameState()
        s.cosmosCount = 10
        s.realityFragments = Big(4_000)
        s.lifetimeRealityFragments = Big(4_000)
        s.cosmicShards = Big(5e6)
        s.absoluteAscendedAt = nowMs()
        s.wonderLevels = mutableMapOf("chronosphere" to 2)
        s.builtWonderIds = mutableSetOf("chronosphere")
        s.challengeStars = 3
        s.cosmicSkillLevels = mutableMapOf("focus" to 3, "autonomy_nexus" to 1)
        val e = engine(s)
        assertTrue(e.canCollapseMultiverse)
        assertEq(e.multiverseCollapse(), 10.0)
        assertEq(e.state.voidSparks, 10.0)
        assertEq(e.state.lifetimeVoidSparks, 10.0)
        assertEquals(1, e.state.multiverseCount)
        assertEq(e.state.realityFragments, 0.0)
        assertEq(e.state.lifetimeRealityFragments, 4_000.0)
        assertEq(e.state.cosmicShards, 0.0)
        assertEquals(10, e.state.cosmosCount)
        assertEquals(2, e.state.wonderLevel("chronosphere"))
        assertEquals(3, e.state.challengeStars)
        assertTrue(e.state.hasAbsoluteAscended)
        assertEquals(mapOf("autonomy_nexus" to 1), e.state.cosmicSkillLevels.toMap())
        // Nothing left to collapse until fragments are earned again.
        assertFalse(e.canCollapseMultiverse)
        assertEq(e.multiverseCollapse(), 0.0)
    }

    @Test
    fun multiverse_locksBelowTenCosmoi() {
        val s = GameState()
        s.cosmosCount = 9
        s.realityFragments = Big(50_000)
        assertFalse(engine(s).canCollapseMultiverse)
    }

    @Test
    fun sparks_multiplyStardustAndFragments() {
        val s = GameState()
        s.generators[0].count = 25
        val base = s.stardustPerSecond
        s.voidSparks = Big(4)
        assertEq(s.stardustPerSecond, base * 11, accuracy = base * 1e-9)   // 1 + 2.5*4

        val t = GameState()
        t.absoluteAscendedAt = nowMs()
        t.cosmicShards = Big(1e6)                  // 50 fragments before bonuses
        assertEq(engine(t).availableFragments, 50.0)
        t.voidSparks = Big(4)                      // v3.4.1: x(1 + 0.25*sqrt(4)) = x1.5
        assertEq(engine(t).availableFragments, 75.0)
    }

    // MARK: Void Wonders

    @Test
    fun voidWonders_costSparks_andApplyTheirEffects() {
        val s = GameState()
        s.multiverseCount = 1
        s.voidSparks = Big(10)
        s.absoluteAscendedAt = nowMs()
        val e = engine(s)
        assertEq(e.voidWonderCost(VoidWonderCatalog.seedId), 2.0)
        assertTrue(e.buildVoidWonder(VoidWonderCatalog.seedId))
        assertEq(e.state.voidSparks, 8.0)
        assertEq(e.voidWonderCost(VoidWonderCatalog.seedId), 4.0)
        assertFalse(e.state.builtWonderIds.contains(VoidWonderCatalog.seedId))
        // Prism needs a second multiverse.
        assertFalse(e.buildVoidWonder(VoidWonderCatalog.prismId))

        // Null Seed level 1 keeps 10% of shards through a True Cosmos.
        e.state.cosmicShards = Big(4e6)
        assertGt(e.trueCosmos(), 0.0)
        assertEq(e.state.cosmicShards, 4e5)
    }

    @Test
    fun nullSeed_capsAtFiftyPercent() {
        val s = GameState()
        s.wonderLevels[VoidWonderCatalog.seedId] = 9
        assertEquals(0.5, s.voidShardCarryFraction, 1e-12)
    }

    @Test
    fun sparkFurnace_doublesBigBangShardsPerLevel() {
        val s = GameState()
        s.lifetimeStardust = Big(1e12)
        s.cosmosCount = 1                     // past Kindling
        val base = engine(s).availableShards
        assertGt(base, 0.0)
        s.wonderLevels[VoidWonderCatalog.furnaceId] = 2
        assertEq(engine(s).availableShards, base * 4, accuracy = 4.0)   // floor() before vs after x4
    }

    @Test
    fun oldSaves_loadWithNoMultiverseFields() {
        val old = GameState.fromJson(
            jsonWithout(GameState(), "voidSparks", "lifetimeVoidSparks", "multiverseCount", "lastFreeWarpAt"),
        )
        assertEq(old.voidSparks, 0.0)
        assertEquals(0, old.multiverseCount)
        assertNull(old.lastFreeWarpAt)
    }

    @Test
    fun progressRank_aCollapsedSaveBeatsAnUncollapsedOne() {
        val veteran = GameState()
        veteran.lifetimeRealityFragments = Big(5_000)
        val collapsed = GameState()
        collapsed.lifetimeRealityFragments = Big(4_000)
        collapsed.lifetimeVoidSparks = Big(10)
        assertTrue(collapsed.isAhead(veteran))
    }

    // MARK: Premium bundles (store package)

    @Test
    fun premiumOffer_neverSellsWhatYouOwn() {
        assertEquals(PremiumOffer.ULTIMATE, Offers.premiumOffer(Entitlements()))
        assertEquals(PremiumOffer.DELUXE, Offers.premiumOffer(Entitlements(removeAds = true, automation = true)))
        // v3.4.2 — partial owners get Complete Your Set instead of nothing.
        assertEquals(PremiumOffer.COMPLETE_SET, Offers.premiumOffer(Entitlements(removeAds = true)))
        assertEquals(PremiumOffer.COMPLETE_SET, Offers.premiumOffer(Entitlements(removeAds = true, automation = true, doubler = true)))
        assertEquals(PremiumOffer.COMPLETE_SET, Offers.premiumOffer(Entitlements(supporter = true)))
        assertEquals(PremiumOffer.NONE, Offers.premiumOffer(Entitlements(removeAds = true, automation = true, supporter = true, doubler = true)))
        assertEquals(PremiumOffer.NONE, Offers.premiumOffer(Entitlements(premium = true)))
    }

    @Test
    fun bundles_grantEveryEntitlementTheyName() {
        val all = Entitlements(removeAds = true, automation = true, supporter = true, doubler = true, premium = true)
        assertEquals(all, Entitlements().grant(ProductId.ULTIMATE_BUNDLE))
        assertEquals(all, Entitlements(removeAds = true, automation = true).grant(ProductId.DELUXE_UPGRADE))
        assertEquals(Entitlements(removeAds = true, automation = true), Entitlements().grant(ProductId.EVERYTHING_BUNDLE))
    }

    @Test
    fun singularityOrb_onlyWithAPremiumBundle() {
        val s = GameState()
        assertFalse(OrbSkin.singularity.isUnlocked(s, supporter = true))
        assertTrue(OrbSkin.singularity.isUnlocked(s, supporter = false, premium = true))
        assertEquals(OrbSkin.tier, OrbSkin.resolve(picked = "singularity", legacyGolden = true, state = s, supporter = true))
    }

    // MARK: Shard packs

    @Test
    fun shardPacks_areThreeAndThirtyBigBangs() {
        val s = GameState()
        s.lastBigBangShards = Big(1_000)
        val e = engine(s)
        val small = GameEngine.smallShardPack
        val large = GameEngine.largeShardPack
        assertEq(e.shardPackAmount(base = small.base, multiple = small.bigBangs), 3_000.0)
        assertEq(e.shardPackAmount(base = large.base, multiple = large.bigBangs), 30_000.0)
        // Never below the floor for a brand-new player.
        assertEq(engine(GameState()).shardPackAmount(base = small.base, multiple = small.bigBangs), 500.0)
    }

    @Test
    fun shardPackTarget_namesTheBiggestThingNewlyInReach() {
        val e = engine(GameState())
        assertNull(e.shardPackTarget(Big(0)))
        val t = e.shardPackTarget(Big(1e9))
        assertNotNull(t)
        assertLte(t!!.cost, 1e9)
        assertGt(t.cost, 0.0)
    }

    // MARK: Free daily Time Warp

    @Test
    fun freeWarp_oncePerDay_andNotWastedWithNoProduction() {
        val empty = engine(GameState())
        assertEq(empty.claimFreeWarp(), 0.0)
        assertTrue(empty.freeWarpAvailable())      // the day wasn't used up

        val s = GameState()
        s.generators[0].count = 25
        val e = engine(s)
        val rate = e.state.stardustPerSecond
        val now = nowMs()
        assertEq(e.claimFreeWarp(now), rate * 1800, accuracy = rate * 1e-6)
        assertFalse(e.freeWarpAvailable(now))
        assertEq(e.claimFreeWarp(now), 0.0)
        assertTrue(e.freeWarpAvailable(now + ms(86_400 * 1.5)))
    }

    // MARK: Shop counter

    @Test
    fun shopStats_countsPerDay_andStopsWhenOff() {
        val defaults = InMemoryKeyValueStore()
        val stats = ShopStats(defaults)
        stats.open()
        stats.view("timewarp")
        stats.view("timewarp")
        stats.tap("com.centricfiber.cosmica.timewarp_8h")
        stats.buy("com.centricfiber.cosmica.timewarp_8h")
        val today = ShopStats.day(nowMs())
        assertEquals(
            mapOf("open" to 1, "view.timewarp" to 2, "tap.timewarp_8h" to 1, "buy.timewarp_8h" to 1),
            stats.counts[today],
        )

        stats.enabled = false
        stats.clear()
        stats.open()
        assertTrue(stats.counts.isEmpty())
    }

    @Test
    fun shopStats_dropsDaysOlderThanTwoWeeks() {
        val defaults = InMemoryKeyValueStore()
        val stats = ShopStats(defaults)
        val old = nowMs() - ms(20 * 86_400)
        stats.record("open", now = old)
        stats.record("open")
        stats.prune()
        assertNull(stats.counts[ShopStats.day(old)])
        assertEquals(1, stats.counts[ShopStats.day(nowMs())]?.get("open"))
    }
}
