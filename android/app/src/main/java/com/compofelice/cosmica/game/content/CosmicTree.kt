package com.compofelice.cosmica.game.content

import com.compofelice.cosmica.game.*
import kotlin.math.pow

/**
 * Port of `CosmicSkill` (Game/Content/CosmicTree.swift): one permanent, level-able node in the
 * Cosmic tree, bought with Cosmic Shards. Production nodes keep going past [maxLevel] as Stellar
 * ranks (each x[rankMultiplier] effect, x[rankCostGrowth] cost).
 */
data class CosmicSkill(
    val id: String,
    val name: String,
    val detail: String,
    val symbol: String,
    val baseCost: Int,
    val growth: Double,
    val maxLevel: Int,
    /** Effect multiplier per Stellar rank past `maxLevel`; null = no ranks. */
    val rankMultiplier: Double? = null,
) {
    companion object {
        /** Each Stellar rank costs this many times the previous one. */
        const val rankCostGrowth: Double = 4.0
    }

    val hasRanks: Boolean get() = rankMultiplier != null

    /** Cosmic Shard cost to buy the level above `level`. Swift: `cost(atLevel:)`. */
    fun cost(atLevel: Int): Big {
        val level = atLevel
        if (level < maxLevel) {
            return Big(swiftRounded(baseCost.toDouble() * growth.pow(level.toDouble())))
        }
        val lastRegular = baseCost.toDouble() * growth.pow((maxLevel - 1).toDouble())
        val ranked = Big.power(rankCostGrowth, (level - maxLevel + 1).toDouble()) * lastRegular
        return if (ranked.fitsInDouble) Big(swiftRounded(ranked.double)) else ranked
    }

    /** Whether another level (regular or Stellar rank) can be bought. Swift: `canLevel(from:)`. */
    fun canLevel(from: Int): Boolean = from < maxLevel || hasRanks
}

/** Regular levels (capped at maxLevel) and Stellar ranks above them (Swift tuple). */
data class SkillSplit(val regular: Int, val ranks: Int)

/** Port of `CosmicTree` (Game/Content/CosmicTree.swift). Level maps are `Map<String, Int>`. */
object CosmicTree {
    val skills: List<CosmicSkill> = listOf(
        CosmicSkill(id = "focus",         name = "Cosmic Focus",         detail = "+8% ✦/sec per level",                symbol = "sparkles",           baseCost = 3, growth = 1.6, maxLevel = 12, rankMultiplier = 1.10),
        CosmicSkill(id = "harvest",       name = "Harvest Moon",         detail = "+10% Stardust from all sources / lvl", symbol = "moon.stars",         baseCost = 2, growth = 1.6, maxLevel = 12, rankMultiplier = 1.10),
        CosmicSkill(id = "deep_field",    name = "Deep Field",           detail = "+12% from Backyard→Orbital gens / lvl", symbol = "scope",              baseCost = 4, growth = 1.7, maxLevel = 8, rankMultiplier = 1.15),
        CosmicSkill(id = "wormhole",      name = "Wormhole Resonance",   detail = "+12% from Solar→Wormhole gens / lvl",  symbol = "tornado",            baseCost = 4, growth = 1.7, maxLevel = 8, rankMultiplier = 1.15),
        CosmicSkill(id = "multiverse",    name = "Multiverse Weave",     detail = "+12% from Dyson→Demiurge gens / lvl", symbol = "circle.dotted.and.circle", baseCost = 4, growth = 1.7, maxLevel = 8, rankMultiplier = 1.15),
        CosmicSkill(id = "chronal",       name = "Chronal Resonance",    detail = "+12% from Chrono→Primordial gens / lvl", symbol = "clock.arrow.circlepath", baseCost = 5, growth = 1.7, maxLevel = 8, rankMultiplier = 1.15),
        CosmicSkill(id = "big_bang",      name = "Big Bang Yield",       detail = "+15% Cosmic Shards on Big Bang / lvl", symbol = "burst.fill",         baseCost = 5, growth = 1.8, maxLevel = 6, rankMultiplier = 1.10),
        CosmicSkill(id = "tap_mastery",   name = "Tap Mastery",          detail = "+25% tap value per level",           symbol = "hand.tap.fill",       baseCost = 3, growth = 1.6, maxLevel = 8, rankMultiplier = 1.25),
        CosmicSkill(id = "nightwatch",    name = "Nightwatch",           detail = "+2h offline cap per level",          symbol = "moon.zzz.fill",      baseCost = 4, growth = 1.7, maxLevel = 8),
        CosmicSkill(id = "vanguard",      name = "Vanguard",             detail = "Start each Big Bang with more ✦",     symbol = "shippingbox.fill",   baseCost = 5, growth = 1.8, maxLevel = 6),
        CosmicSkill(id = "boost_extend",  name = "Boost Extension",      detail = "+5 min on every 2× boost / lvl",     symbol = "bolt.badge.clock.fill", baseCost = 4, growth = 1.7, maxLevel = 8),

        // v3.0 — Autonomy branch: one-shot unlocks widening auto-buy (gated by Automation Core).
        // v3.0.4 — the first cluster needs no node; the old Autonomous Reactor is refunded.
        CosmicSkill(id = "autonomy_nexus",    name = "Autonomous Nexus",    detail = "Extend auto-buy through the Wormhole cluster",     symbol = "gearshape.arrow.triangle.2.circlepath",  baseCost = 100, growth = 1.0, maxLevel = 1),
        CosmicSkill(id = "autonomy_absolute", name = "Autonomous Absolute", detail = "Auto-buy on every generator — Multiverse + Chronal", symbol = "infinity",                            baseCost = 500, growth = 1.0, maxLevel = 1),
    )

    fun skill(id: String): CosmicSkill? = skills.firstOrNull { it.id == id }
    fun level(id: String, l: Map<String, Int>): Int = l[id] ?: 0

    /** Regular levels (capped at maxLevel) and Stellar ranks above them. */
    fun split(id: String, l: Map<String, Int>): SkillSplit {
        val lvl = level(id, l)
        val cap = skill(id)?.maxLevel ?: return SkillSplit(lvl, 0)
        return SkillSplit(minOf(lvl, cap), maxOf(0, lvl - cap))
    }

    /** Effect of a node: `perLevel` per regular level, then x its rank multiplier per rank. */
    fun effect(id: String, l: Map<String, Int>, perLevel: Double): Big {
        val s = split(id, l)
        val rank = skill(id)?.rankMultiplier ?: 1.0
        return Big.power(rank, s.ranks.toDouble()) * (1 + perLevel * s.regular.toDouble())
    }

    // MARK: - Effect accessors

    fun focusMultiplier(l: Map<String, Int>): Big = effect("focus", l, perLevel = 0.08)
    fun harvestMultiplier(l: Map<String, Int>): Big = effect("harvest", l, perLevel = 0.10)
    fun bigBangYieldMultiplier(l: Map<String, Int>): Big = effect("big_bang", l, perLevel = 0.15)
    fun tapMultiplier(l: Map<String, Int>): Big = effect("tap_mastery", l, perLevel = 0.25)
    /** Seconds. */
    fun boostExtensionSeconds(l: Map<String, Int>): Double = 300 * split("boost_extend", l).regular.toDouble()
    /** Seconds. */
    fun offlineCapBonus(l: Map<String, Int>): Double = 2 * 3600 * split("nightwatch", l).regular.toDouble()

    fun startingStardust(l: Map<String, Int>): Big {
        val lvl = split("vanguard", l).regular
        if (!(lvl > 0)) return Big.ZERO
        return Big(100 * 10.0.pow(lvl.toDouble()))   // 1K, 10K, 100K...
    }

    /** Per-cluster generator multiplier: 0-3 Deep Field, 4-7 Wormhole, 8-11 Multiverse, 12-15 Chronal. */
    fun generatorTierMultiplier(generatorIndex: Int, l: Map<String, Int>): Big {
        val skillId: String = when (generatorIndex) {
            in 0..3 -> "deep_field"
            in 4..7 -> "wormhole"
            in 8..11 -> "multiverse"
            else -> "chronal"
        }
        return effect(skillId, l, perLevel = 0.12)
    }

    /** v3.0 — is auto-buy unlocked for this generator's cluster? (Tier gate only.) */
    fun isGeneratorAutoBuyUnlocked(index: Int, levels: Map<String, Int>): Boolean = when (index) {
        in 0..3 -> true
        in 4..7 -> level("autonomy_nexus", levels) >= 1
        else -> level("autonomy_absolute", levels) >= 1
    }

    /** v3.0.4 — retired node. Kept only so saves that bought it can be refunded. */
    const val reactorSkillId: String = "autonomy_reactor"
    const val reactorRefund: Double = 25.0
}
