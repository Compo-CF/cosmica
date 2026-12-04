@file:Suppress("EnumEntryName")

package com.compofelice.cosmica.game.model

import com.compofelice.cosmica.game.*
import com.compofelice.cosmica.game.engine.*
import kotlin.math.log10

/**
 * Port of `Game/Model/Achievement.swift`. A permanent goal satisfied exactly once; every unlocked
 * Achievement adds a small flat bonus to `GameState.totalMultiplier`.
 */
data class Achievement(
    val id: String,
    val title: String,
    val detail: String,
    val symbol: String,
    val tier: AchievementTier,
    val goal: AchievementGoal,
)

/** Bronze / Silver / Gold / Platinum / Mythic. Bonuses stack additively. */
enum class AchievementTier {
    bronze, silver, gold, platinum,
    /** v3.2 — endgame goals for long-running saves. */
    mythic;

    val rawValue: String get() = name

    val bonus: Double
        get() = when (this) {
            bronze -> 0.005
            silver -> 0.010
            gold -> 0.020
            platinum -> 0.050
            mythic -> 0.100
        }

    val label: String
        get() = when (this) {
            bronze -> "Bronze"
            silver -> "Silver"
            gold -> "Gold"
            platinum -> "Platinum"
            mythic -> "Mythic"
        }
}

/**
 * The rule that decides when an Achievement is satisfied. Swift enum cases → subclasses
 * (`.taps(100)` → `AchievementGoal.Taps(100)`).
 */
sealed class AchievementGoal {
    data class Taps(val n: Int) : AchievementGoal()
    data class LifetimeStardust(val v: Double) : AchievementGoal()
    data class CosmicShards(val v: Double) : AchievementGoal()
    data class LifetimeCosmicShards(val v: Double) : AchievementGoal()
    data class PrestigeCount(val n: Int) : AchievementGoal()
    data class CosmosCount(val n: Int) : AchievementGoal()
    data class RealityFragments(val v: Double) : AchievementGoal()
    data class OwnGenerator(val index: Int, val count: Int) : AchievementGoal()
    data class OwnAllGenerators(val count: Int) : AchievementGoal()
    data class TreeLevelsTotal(val n: Int) : AchievementGoal()
    data class SpecializationsChosen(val n: Int) : AchievementGoal()
    // v3.2 — counted across every cosmos.
    data class TotalBigBangs(val n: Int) : AchievementGoal()
    data class ChallengeStars(val n: Int) : AchievementGoal()
    data class WondersBuilt(val n: Int) : AchievementGoal()
    // v4.0 — single-run goals in orders of magnitude (log10), and Omniverse counters.
    data class RunMagnitude(val m: Double) : AchievementGoal()
    data class OmniverseCount(val n: Int) : AchievementGoal()
    data class LifetimeEchoes(val v: Double) : AchievementGoal()
    data class OmniverseNodeLevel(val id: String, val level: Int) : AchievementGoal()

    fun isMet(state: GameState): Boolean = when (this) {
        is Taps -> state.totalTaps >= n
        is LifetimeStardust -> state.lifetimeStardust >= v
        is CosmicShards -> state.cosmicShards >= v
        is LifetimeCosmicShards -> state.lifetimeCosmicShards >= v
        is PrestigeCount -> state.prestigeCount >= n
        is CosmosCount -> state.cosmosCount >= n
        is RealityFragments -> state.realityFragments >= v
        is OwnGenerator -> index < state.generators.size && state.generators[index].count >= count
        is OwnAllGenerators -> state.generators.isNotEmpty() && state.generators.all { it.count >= count }
        is TreeLevelsTotal -> state.cosmicSkillLevels.values.fold(0) { x, y -> x + y } >= n
        is SpecializationsChosen -> state.generators.count { it.specialization != null } >= n
        is TotalBigBangs -> state.totalBigBangs >= n
        is ChallengeStars -> state.challengeStars >= n
        is WondersBuilt -> state.builtWonderIds.size >= n
        is RunMagnitude -> state.lifetimeStardust.log10Value >= m
        is OmniverseCount -> state.omniverseCount >= n
        is LifetimeEchoes -> state.lifetimeEchoes >= v
        is OmniverseNodeLevel -> state.omniverseLevel(id) >= level
    }

    /** 0…1 for progress bars. Read-only. */
    fun progress(state: GameState): Double = when (this) {
        is Taps -> clamped(state.totalTaps.toDouble(), n.toDouble())
        is LifetimeStardust -> scaled(state.lifetimeStardust, v)
        is CosmicShards -> scaled(state.cosmicShards, v)
        is LifetimeCosmicShards -> scaled(state.lifetimeCosmicShards, v)
        is PrestigeCount -> clamped(state.prestigeCount.toDouble(), n.toDouble())
        is CosmosCount -> clamped(state.cosmosCount.toDouble(), n.toDouble())
        is RealityFragments -> scaled(state.realityFragments, v)
        is TotalBigBangs -> clamped(state.totalBigBangs.toDouble(), n.toDouble())
        is ChallengeStars -> clamped(state.challengeStars.toDouble(), n.toDouble())
        is WondersBuilt -> clamped(state.builtWonderIds.size.toDouble(), n.toDouble())
        is RunMagnitude -> clamped(maxOf(0.0, state.lifetimeStardust.log10Value), m)
        is OmniverseCount -> clamped(state.omniverseCount.toDouble(), n.toDouble())
        is LifetimeEchoes -> scaled(state.lifetimeEchoes, v)
        is OmniverseNodeLevel -> clamped(state.omniverseLevel(id).toDouble(), level.toDouble())
        is OwnGenerator ->
            if (index < state.generators.size) clamped(state.generators[index].count.toDouble(), count.toDouble()) else 0.0
        is OwnAllGenerators -> {
            if (state.generators.isEmpty()) 0.0
            else {
                val per = state.generators.map { minOf(1.0, it.count.toDouble() / count.toDouble()) }
                per.fold(0.0) { x, y -> x + y } / per.size.toDouble()
            }
        }
        is TreeLevelsTotal -> clamped(state.cosmicSkillLevels.values.fold(0) { x, y -> x + y }.toDouble(), n.toDouble())
        is SpecializationsChosen ->
            clamped(state.generators.count { it.specialization != null }.toDouble(), n.toDouble())
    }

    private fun clamped(current: Double, target: Double): Double {
        if (target <= 0) return if (current > 0) 1.0 else 0.0
        return minOf(1.0, maxOf(0.0, current / target))
    }

    /** v3.2 — huge targets on a log scale; small targets stay linear. */
    private fun scaled(current: Big, target: Double): Double {
        if (target < 1e6) return clamped(current.double, target)
        return minOf(1.0, maxOf(0.0, Big.larger(current, Big.ONE).log10Value / log10(target)))
    }
}

/** The read-only catalog of every shipping achievement. Ordering drives `AchievementsView`. */
object AchievementCatalog {
    val all: List<Achievement> = listOf(
        // ─── Tap milestones ──────────────────────────────────────────
        Achievement(id = "tap_100",  title = "First Sparks", detail = "Tap 100 times",     symbol = "hand.tap.fill", tier = AchievementTier.bronze, goal = AchievementGoal.Taps(100)),
        Achievement(id = "tap_1k",   title = "Steady Hand",  detail = "Tap 1,000 times",   symbol = "hand.tap.fill", tier = AchievementTier.silver, goal = AchievementGoal.Taps(1_000)),
        Achievement(id = "tap_10k",  title = "Percussive",   detail = "Tap 10,000 times",  symbol = "hand.tap.fill", tier = AchievementTier.gold,   goal = AchievementGoal.Taps(10_000)),

        // ─── Lifetime Stardust milestones ────────────────────────────
        Achievement(id = "sd_1k",    title = "Small Nebula",  detail = "Reach 1K lifetime ✦",   symbol = "sparkles", tier = AchievementTier.bronze,   goal = AchievementGoal.LifetimeStardust(1_000.0)),
        Achievement(id = "sd_1m",    title = "Star Cluster",  detail = "Reach 1M lifetime ✦",   symbol = "sparkles", tier = AchievementTier.silver,   goal = AchievementGoal.LifetimeStardust(1_000_000.0)),
        Achievement(id = "sd_1b",    title = "Galactic",      detail = "Reach 1B lifetime ✦",   symbol = "sparkles", tier = AchievementTier.gold,     goal = AchievementGoal.LifetimeStardust(1_000_000_000.0)),
        Achievement(id = "sd_1qa",   title = "Supercluster",  detail = "Reach 1Qa lifetime ✦",  symbol = "sparkles", tier = AchievementTier.platinum, goal = AchievementGoal.LifetimeStardust(1e15)),

        // ─── Cosmic Shards ───────────────────────────────────────────
        Achievement(id = "cs_10",    title = "First Shards",    detail = "Hold 10 Cosmic Shards",  symbol = "diamond.fill", tier = AchievementTier.bronze,   goal = AchievementGoal.CosmicShards(10.0)),
        Achievement(id = "cs_500",   title = "Shard Collector", detail = "Hold 500 Cosmic Shards", symbol = "diamond.fill", tier = AchievementTier.gold,     goal = AchievementGoal.CosmicShards(500.0)),
        Achievement(id = "lcs_1k",   title = "Diamond Hoarder", detail = "Earn 1,000 lifetime ◈",  symbol = "diamond.fill", tier = AchievementTier.platinum, goal = AchievementGoal.LifetimeCosmicShards(1_000.0)),

        // ─── Prestige (Big Bang) ─────────────────────────────────────
        Achievement(id = "prestige_1",  title = "Big Bang!",        detail = "Prestige for the first time", symbol = "burst.fill", tier = AchievementTier.silver,   goal = AchievementGoal.PrestigeCount(1)),
        Achievement(id = "prestige_10", title = "Reborn Ten Times", detail = "Prestige 10 times",           symbol = "burst.fill", tier = AchievementTier.gold,     goal = AchievementGoal.PrestigeCount(10)),
        Achievement(id = "prestige_50", title = "Cyclic",           detail = "Prestige 50 times",           symbol = "burst.fill", tier = AchievementTier.platinum, goal = AchievementGoal.PrestigeCount(50)),

        // ─── Meta-prestige (True Cosmos) ─────────────────────────────
        Achievement(id = "cosmos_1",   title = "Realm-Walker",     detail = "Collapse one cosmos",  symbol = "infinity.circle.fill", tier = AchievementTier.platinum, goal = AchievementGoal.CosmosCount(1)),
        Achievement(id = "cosmos_5",   title = "Multiverse",       detail = "Collapse 5 cosmoi",    symbol = "infinity.circle.fill", tier = AchievementTier.platinum, goal = AchievementGoal.CosmosCount(5)),
        Achievement(id = "cosmos_20",  title = "Absolute Weaver",  detail = "Collapse 20 cosmoi",   symbol = "infinity.circle.fill", tier = AchievementTier.platinum, goal = AchievementGoal.CosmosCount(20)),

        // ─── Reality Fragments ───────────────────────────────────────
        Achievement(id = "rf_10",  title = "Ten Fragments",     detail = "Hold 10 Reality Fragments",  symbol = "sparkle", tier = AchievementTier.gold,     goal = AchievementGoal.RealityFragments(10.0)),
        Achievement(id = "rf_100", title = "A Hundred Slivers", detail = "Hold 100 Reality Fragments", symbol = "sparkle", tier = AchievementTier.platinum, goal = AchievementGoal.RealityFragments(100.0)),

        // ─── Generator breadth ───────────────────────────────────────
        Achievement(id = "gen1_10",      title = "Newborn Cluster", detail = "Own 10 of the first generator",     symbol = "scope", tier = AchievementTier.bronze,   goal = AchievementGoal.OwnGenerator(index = 0, count = 10)),
        Achievement(id = "all_gen_1",    title = "Every Tool",      detail = "Own at least 1 of every generator", symbol = "scope", tier = AchievementTier.silver,   goal = AchievementGoal.OwnAllGenerators(count = 1)),
        Achievement(id = "all_gen_25",   title = "Full Fleet",      detail = "Own 25 of every generator",         symbol = "scope", tier = AchievementTier.gold,     goal = AchievementGoal.OwnAllGenerators(count = 25)),
        Achievement(id = "all_gen_100",  title = "Overkill",        detail = "Own 100 of every generator",        symbol = "scope", tier = AchievementTier.platinum, goal = AchievementGoal.OwnAllGenerators(count = 100)),

        // ─── Cosmic Tree ─────────────────────────────────────────────
        Achievement(id = "tree_10", title = "Rooted", detail = "Buy 10 tree skill levels total", symbol = "leaf.fill", tier = AchievementTier.bronze, goal = AchievementGoal.TreeLevelsTotal(10)),
        Achievement(id = "tree_50", title = "Canopy", detail = "Buy 50 tree skill levels total", symbol = "leaf.fill", tier = AchievementTier.gold,   goal = AchievementGoal.TreeLevelsTotal(50)),

        // ─── Specializations ─────────────────────────────────────────
        Achievement(id = "spec_1", title = "Specialist",        detail = "Choose one generator specialization", symbol = "gearshape.2.fill", tier = AchievementTier.silver,   goal = AchievementGoal.SpecializationsChosen(1)),
        Achievement(id = "spec_5", title = "Master Specialist", detail = "Choose 5 generator specializations",  symbol = "gearshape.2.fill", tier = AchievementTier.platinum, goal = AchievementGoal.SpecializationsChosen(5)),

        // ═══ v3.2 — the long game ═══════════════════════════════════

        // ─── Weekly challenges ───────────────────────────────────────
        Achievement(id = "ch_1",  title = "Challenger",           detail = "Complete a weekly challenge", symbol = "star.circle.fill", tier = AchievementTier.silver, goal = AchievementGoal.ChallengeStars(1)),
        Achievement(id = "ch_10", title = "Ten Weeks Strong",     detail = "Earn 10 Challenge Stars",     symbol = "star.circle.fill", tier = AchievementTier.gold,   goal = AchievementGoal.ChallengeStars(10)),
        Achievement(id = "ch_52", title = "A Year of Challenges", detail = "Earn 52 Challenge Stars",     symbol = "star.circle.fill", tier = AchievementTier.mythic, goal = AchievementGoal.ChallengeStars(52)),

        // ─── Taps and Big Bangs, across every cosmos ─────────────────
        Achievement(id = "tap_100k",  title = "Tireless",         detail = "Tap 100,000 times",                         symbol = "hand.tap.fill", tier = AchievementTier.platinum, goal = AchievementGoal.Taps(100_000)),
        Achievement(id = "bb_250",    title = "Perpetual Motion", detail = "Big Bang 250 times, across every cosmos",   symbol = "burst.fill",    tier = AchievementTier.platinum, goal = AchievementGoal.TotalBigBangs(250)),
        Achievement(id = "bb_1000",   title = "A Thousand Dawns", detail = "Big Bang 1,000 times, across every cosmos", symbol = "burst.fill",    tier = AchievementTier.mythic,   goal = AchievementGoal.TotalBigBangs(1_000)),

        // ─── Single-run Stardust past Absolute ───────────────────────
        Achievement(id = "sd_1qad",   title = "Past the Ladder",   detail = "Reach 1Qad ✦ in a single run",             symbol = "sparkles", tier = AchievementTier.mythic, goal = AchievementGoal.LifetimeStardust(1e45)),
        Achievement(id = "sd_1nvd",   title = "Edge of the Names", detail = "Reach 1Nvd ✦ in a single run",             symbol = "sparkles", tier = AchievementTier.mythic, goal = AchievementGoal.LifetimeStardust(1e60)),
        Achievement(id = "sd_googol", title = "A Googol",          detail = "Reach a googol (10¹⁰⁰) ✦ in a single run", symbol = "sparkles", tier = AchievementTier.mythic, goal = AchievementGoal.LifetimeStardust(1e100)),

        // ─── Cosmic Shards earned ────────────────────────────────────
        Achievement(id = "lcs_1t",    title = "Shard Tycoon",      detail = "Earn 1T lifetime ◈",  symbol = "diamond.fill", tier = AchievementTier.platinum, goal = AchievementGoal.LifetimeCosmicShards(1e12)),
        Achievement(id = "lcs_1sp",   title = "Shard Singularity", detail = "Earn 1Sp lifetime ◈", symbol = "diamond.fill", tier = AchievementTier.mythic,   goal = AchievementGoal.LifetimeCosmicShards(1e24)),

        // ─── True Cosmos ─────────────────────────────────────────────
        Achievement(id = "cosmos_50",  title = "Cartographer of Cosmoi", detail = "Collapse 50 cosmoi",  symbol = "infinity.circle.fill", tier = AchievementTier.mythic, goal = AchievementGoal.CosmosCount(50)),
        Achievement(id = "cosmos_100", title = "Eternal Return",         detail = "Collapse 100 cosmoi", symbol = "infinity.circle.fill", tier = AchievementTier.mythic, goal = AchievementGoal.CosmosCount(100)),

        // ─── Reality Fragments ───────────────────────────────────────
        Achievement(id = "rf_1k",   title = "Fragment Storm",    detail = "Hold 1,000 Reality Fragments", symbol = "sparkle", tier = AchievementTier.platinum, goal = AchievementGoal.RealityFragments(1_000.0)),
        Achievement(id = "rf_100k", title = "Shattered Reality", detail = "Hold 100K Reality Fragments",  symbol = "sparkle", tier = AchievementTier.mythic,   goal = AchievementGoal.RealityFragments(1e5)),
        Achievement(id = "rf_10m",  title = "Reality Engine",    detail = "Hold 10M Reality Fragments",   symbol = "sparkle", tier = AchievementTier.mythic,   goal = AchievementGoal.RealityFragments(1e7)),
        Achievement(id = "rf_1b",   title = "Beyond Counting",   detail = "Hold 1B Reality Fragments",    symbol = "sparkle", tier = AchievementTier.mythic,   goal = AchievementGoal.RealityFragments(1e9)),

        // ─── Wonders ─────────────────────────────────────────────────
        Achievement(id = "wonders_all", title = "Wonder of Wonders", detail = "Build every Cosmic Wonder", symbol = "building.columns.fill", tier = AchievementTier.mythic, goal = AchievementGoal.WondersBuilt(WondersCatalog.all.size)),

        // ─── v4.0 Beyond the ceiling (single run, in orders of magnitude) ─
        Achievement(id = "sd_door",    title = "Beyond the Ceiling", detail = "Pass 1.8e308 ✦ in a single run",   symbol = "circle.hexagonpath.fill", tier = AchievementTier.mythic, goal = AchievementGoal.RunMagnitude(Dilation.threshold.log10Value)),
        Achievement(id = "sd_1e500",   title = "Five Hundred Zeros", detail = "Reach 1e500 ✦ in a single run",    symbol = "sparkles", tier = AchievementTier.mythic, goal = AchievementGoal.RunMagnitude(500.0)),
        Achievement(id = "sd_1e1000",  title = "The Thousandfold",   detail = "Reach 1e1000 ✦ in a single run",   symbol = "sparkles", tier = AchievementTier.mythic, goal = AchievementGoal.RunMagnitude(1_000.0)),
        Achievement(id = "sd_1e10000", title = "Ten Thousand Zeros", detail = "Reach 1e10,000 ✦ in a single run", symbol = "sparkles", tier = AchievementTier.mythic, goal = AchievementGoal.RunMagnitude(10_000.0)),

        // ─── v4.0 Omniverse ──────────────────────────────────────────
        Achievement(id = "omni_1",     title = "Echo of Everything", detail = "Collapse the Omniverse",          symbol = "circle.hexagonpath.fill", tier = AchievementTier.mythic, goal = AchievementGoal.OmniverseCount(1)),
        Achievement(id = "omni_10",    title = "A Choir of Echoes",  detail = "Collapse the Omniverse 10 times", symbol = "circle.hexagonpath.fill", tier = AchievementTier.mythic, goal = AchievementGoal.OmniverseCount(10)),
        Achievement(id = "echo_1k",    title = "Resonance",          detail = "Earn 1,000 lifetime Echoes",      symbol = "waveform",   tier = AchievementTier.mythic, goal = AchievementGoal.LifetimeEchoes(1_000.0)),
        Achievement(id = "veil_max",   title = "Through the Veil",   detail = "Thin the Veil all the way",       symbol = "aqi.medium", tier = AchievementTier.mythic, goal = AchievementGoal.OmniverseNodeLevel(id = OmniverseTree.veilId, level = 12)),
    )

    fun achievement(id: String): Achievement? = all.firstOrNull { it.id == id }

    /** Achievements newly satisfied by `state` that are not yet in `unlocked`. */
    fun newlyMet(state: GameState, unlocked: Set<String>): List<Achievement> =
        all.filter { !unlocked.contains(it.id) && it.goal.isMet(state) }

    /** Cumulative +earnings multiplier from every unlocked achievement (1.0 with none). */
    fun multiplier(unlocked: Set<String>): Double =
        1.0 + unlocked.mapNotNull { achievement(it)?.tier?.bonus }.fold(0.0) { a, b -> a + b }
}
