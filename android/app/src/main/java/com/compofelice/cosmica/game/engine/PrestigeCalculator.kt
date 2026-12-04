package com.compofelice.cosmica.game.engine

import com.compofelice.cosmica.game.*

/**
 * Port of `Game/Engine/PrestigeCalculator.swift`: Big Bang (prestige) math.
 * Shards = floor(150 * sqrt(lifetime / threshold)), once lifetime crosses the unlock floor.
 */
object PrestigeCalculator {
    /** Scale of the shard curve (150 shards at exactly this lifetime) and the standard unlock floor. */
    const val threshold: Double = 1e12

    /** v3.0.4 — lifetime stardust needed to Big Bang right now (10B, 100B, then 1T in the first cosmos). */
    fun unlockFloor(prestigeCount: Int, cosmosCount: Int): Double {
        if (cosmosCount != 0) return threshold
        return when (prestigeCount) {
            0 -> 1e10
            1 -> 1e11
            else -> threshold
        }
    }

    fun shardsEarned(lifetimeStardust: Big, floor: Double = threshold): Big {
        if (!(lifetimeStardust >= floor)) return Big.ZERO
        return ((lifetimeStardust / threshold).squareRoot * 150).floored
    }

    // MARK: - v3.3 Kindling

    /** Big Bangs pay this many times the usual shards while Kindling lasts. */
    const val kindlingMultiplier: Double = 3.0
    /** Kindling ends once the player has earned this many lifetime shards. */
    const val kindlingCap: Double = 6_000.0

    fun kindlingActive(lifetimeShards: Big, cosmosCount: Int): Boolean =
        cosmosCount == 0 && lifetimeShards < kindlingCap

    /** `shards` with Kindling applied; only the part under the cap is tripled. */
    fun kindled(shards: Big, lifetimeShards: Big, cosmosCount: Int): Big {
        if (!(shards > 0 && kindlingActive(lifetimeShards, cosmosCount))) return shards
        val room = Big(kindlingCap) - lifetimeShards
        val tripled = shards * kindlingMultiplier
        if (tripled <= room) return tripled
        return room + (shards - room / kindlingMultiplier)
    }

    /** Lifetime stardust required to earn at least `forShards` shards. Swift: `lifetimeRequired(forShards:)`. */
    fun lifetimeRequired(forShards: Big): Big {
        val targetShards = forShards
        if (!(targetShards > 0)) return Big(threshold)
        return (targetShards / 150).raised(2.0) * threshold
    }

    /** Lifetime needed to earn the very next shard (the floor itself before the first). */
    fun nextShardThreshold(lifetimeStardust: Big, floor: Double = threshold): Big {
        val current = shardsEarned(lifetimeStardust, floor)
        if (!(current > 0)) return Big(floor)
        return lifetimeRequired(current + 1)
    }

    /** Progress in [0, 1] toward the next shard (toward unlock, before the first). */
    fun progressToNextShard(lifetimeStardust: Big, floor: Double = threshold): Double {
        val current = shardsEarned(lifetimeStardust, floor)
        if (!(current > 0)) {
            if (!(floor > 0)) return 0.0
            return minOf(maxOf((lifetimeStardust / floor).double, 0.0), 1.0)
        }
        val lower = lifetimeRequired(current)
        val upper = lifetimeRequired(current + 1)
        if (!(upper > lower)) return 0.0
        val p = ((lifetimeStardust - lower) / (upper - lower)).double
        return minOf(maxOf(p, 0.0), 1.0)
    }
}
