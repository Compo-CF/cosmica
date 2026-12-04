package com.compofelice.cosmica.game.engine

import com.compofelice.cosmica.game.*
import kotlin.math.sqrt

/** Port of `Game/Engine/CosmosCalculator.swift`: True Cosmos (meta-prestige) math. */
object CosmosCalculator {
    /** Minimum Cosmic Shard balance before True Cosmos yields fragments. */
    const val firstCosmosThreshold: Double = 1_000_000.0

    /** Scale factor for the sqrt yield curve (1M shards = 50 fragments). */
    private const val scaleFactor: Double = 50.0

    /** Reality Fragments a player would earn from a True Cosmos right now. */
    fun fragmentsEarned(cosmicShards: Big): Big {
        if (!(cosmicShards >= firstCosmosThreshold)) return Big.ZERO
        return rawFragments(cosmicShards).floored
    }

    // MARK: - v3.4.1 softer curve past a billion shards

    /** Past this many shards the payout grows with `lateExponent` instead of sqrt. */
    const val lateKnee: Double = 1e9
    const val lateExponent: Double = 0.45

    private val kneeFragments: Double get() = scaleFactor * sqrt(lateKnee / firstCosmosThreshold)

    /** Unrounded fragments for `shards` (continuous at the knee). */
    fun rawFragments(shards: Big): Big {
        if (!(shards > 0)) return Big.ZERO
        if (shards <= lateKnee) return (shards / firstCosmosThreshold).squareRoot * scaleFactor
        return (shards / lateKnee).raised(lateExponent) * kneeFragments
    }

    /** Cosmic Shards required to earn at least `forFragments` fragments. Swift: `shardsRequired(forFragments:)`. */
    fun shardsRequired(forFragments: Big): Big {
        val target = forFragments
        if (!(target > 0)) return Big(firstCosmosThreshold)
        if (target <= kneeFragments) {
            return (target / scaleFactor).raised(2.0) * firstCosmosThreshold
        }
        return (target / kneeFragments).raised(1 / lateExponent) * lateKnee
    }

    /** Shard threshold at which the next fragment would be earned. */
    fun nextFragmentThreshold(cosmicShards: Big): Big {
        val current = fragmentsEarned(cosmicShards)
        return shardsRequired(current + 1)
    }

    /** Progress in [0, 1] toward the next fragment. */
    fun progressToNextFragment(cosmicShards: Big): Double {
        val current = fragmentsEarned(cosmicShards)
        val lower = shardsRequired(current)
        val upper = shardsRequired(current + 1)
        if (!(upper > lower)) return 0.0
        val p = ((cosmicShards - lower) / (upper - lower)).double
        return minOf(maxOf(p, 0.0), 1.0)
    }

    /** Permanent multiplier from accumulated Reality Fragments (+5% each, additive). */
    fun multiplier(fragments: Big): Big = fragments * 0.05 + 1

    // MARK: - v3.4.1 Cosmos Goal

    /** Orders of magnitude each cosmos adds to its goal. */
    const val goalStep: Double = 4.0

    /** Lifetime Stardust one run in the current cosmos must reach before it can collapse (1e40, 1e44...). */
    fun goal(cosmosCount: Int): Big {
        val n = cosmosCount
        if (!(n > 0)) return Big.ZERO
        return Big.fromLog10(36 + goalStep * n.toDouble())
    }
}
