package com.compofelice.cosmica.game.engine

import com.compofelice.cosmica.game.*

/**
 * Port of `Game/Engine/MultiverseCalculator.swift` (v3.4): Multiverse Collapse, the third
 * prestige layer. Trade every Reality Fragment for Void Sparks, which never reset.
 */
object MultiverseCalculator {
    /** True Cosmoi the player must have collapsed before the layer opens. */
    const val cosmosRequired: Int = 10
    /** Reality Fragments held before a collapse yields any Void Sparks. */
    const val firstFragments: Double = 1_000.0
    private const val scale: Double = 5.0

    /** Each unspent Void Spark: +250% Stardust (additive, like fragments). */
    const val stardustPerSpark: Double = 2.5
    /** Each unspent Void Spark: +25% Reality Fragments per True Cosmos. */
    const val fragmentBonusPerSpark: Double = 0.25

    /** floor(5 * sqrt(fragments / 1000)), nothing below 1,000. Swift: `sparksEarned(realityFragments:)`. */
    fun sparksEarned(realityFragments: Big): Big {
        val fragments = realityFragments
        if (!(fragments >= firstFragments)) return Big.ZERO
        return ((fragments / firstFragments).squareRoot * scale).floored
    }

    /** Reality Fragments needed for at least `forSparks` sparks. */
    fun fragmentsRequired(forSparks: Big): Big {
        val target = forSparks
        if (!(target > 0)) return Big(firstFragments)
        return Big.larger(Big(firstFragments), (target / scale).raised(2.0) * firstFragments)
    }

    fun nextSparkThreshold(realityFragments: Big): Big =
        fragmentsRequired(sparksEarned(realityFragments) + 1)

    /** Progress in [0, 1] toward the next spark (toward the first one below 1,000). */
    fun progressToNextSpark(realityFragments: Big): Double {
        val f = realityFragments
        val current = sparksEarned(f)
        val lower = if (current > 0) fragmentsRequired(current) else Big.ZERO
        val upper = fragmentsRequired(current + 1)
        if (!(upper > lower)) return 0.0
        return minOf(maxOf(((f - lower) / (upper - lower)).double, 0.0), 1.0)
    }

    /** v4.0 — `Big`. Swift: `stardustMultiplier(sparks:)`. */
    fun stardustMultiplier(sparks: Big): Big = Big.larger(sparks, Big.ZERO) * stardustPerSpark + 1
    /** v3.4.1: grows with sqrt(sparks). Swift: `fragmentMultiplier(sparks:)`. */
    fun fragmentMultiplier(sparks: Big): Big = Big.larger(sparks, Big.ZERO).squareRoot * fragmentBonusPerSpark + 1
}
