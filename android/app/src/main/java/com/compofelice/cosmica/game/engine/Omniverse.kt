package com.compofelice.cosmica.game.engine

import com.compofelice.cosmica.game.*

/**
 * Port of `Game/Engine/Omniverse.swift` (v4.0): the fourth prestige layer and dilation.
 * Past 1.8e308 every x10 of production counts at `strength` (0.5 to start, 0.62 max).
 */
object Dilation {
    /** 1.8e308 — Double's old limit. Dilation starts here and the Omniverse opens here. */
    val threshold: Big = Big(mantissa = 1.8, exponent = 308.0)
    const val baseStrength: Double = 0.5
    const val maxStrength: Double = 0.62

    /** `x` with every order of magnitude past the threshold counted at `strength`. */
    fun apply(x: Big, strength: Double, threshold: Big = Dilation.threshold): Big {
        if (!(x > threshold)) return x
        val t = threshold.log10Value
        return Big.fromLog10(t + strength * (x.log10Value - t))
    }
}

object OmniverseCalculator {
    /** One order of magnitude of Echoes per this many orders of magnitude of best run past 1.8e308. */
    const val echoScale: Double = 100.0

    /** Echoes an Omniverse collapse pays for the best run since the last one. */
    fun echoesEarned(bestRun: Big): Big {
        if (!(bestRun >= Dilation.threshold)) return Big.ZERO
        // +1e-9 in log space so a run exactly on a boundary isn't floored one short.
        return Big.fromLog10((bestRun.log10Value - Dilation.threshold.log10Value) / echoScale + 1e-9).floored
    }

    /** Best run needed for at least `forEchoes` Echoes. Swift: `bestRunRequired(forEchoes:)`. */
    fun bestRunRequired(forEchoes: Big): Big {
        val target = forEchoes
        if (!(target > 1)) return Dilation.threshold
        return Big.fromLog10(Dilation.threshold.log10Value + echoScale * target.log10Value)
    }

    /** 0...1 toward the next Echo, on a log scale. */
    fun progressToNextEcho(bestRun: Big): Double {
        val have = echoesEarned(bestRun)
        val lower = if (have > 0) bestRunRequired(have) else Big.ONE
        val upper = bestRunRequired(have + 1)
        val lo = lower.log10Value
        val hi = upper.log10Value
        val v = Big.larger(bestRun, Big.ONE).log10Value
        if (!(hi > lo)) return 0.0
        return minOf(maxOf((v - lo) / (hi - lo), 0.0), 1.0)
    }

    /** Unspent Echoes multiply production x(1 + Echoes), applied after dilation. */
    fun multiplier(echoes: Big): Big = Big.larger(echoes, Big.ZERO) + 1
}

/** A node in the Omniverse tree, bought with Echoes. Kept through every reset. */
data class OmniverseNode(
    val id: String,
    val title: String,
    val detail: String,
    val symbol: String,
    val baseCost: Double,
    val costGrowth: Double,
    /** 0 = no limit. */
    val maxLevel: Int,
) {
    /** Swift: `cost(toReachLevel:)`. */
    fun cost(toReachLevel: Int): Big =
        Big.power(costGrowth, maxOf(0, toReachLevel - 1).toDouble()) * baseCost
}

object OmniverseTree {
    const val veilId: String = "thin_the_veil"
    const val autoCosmosId: String = "cosmic_autopilot"
    const val autoCollapseId: String = "void_autopilot"
    const val sparkMemoryId: String = "spark_memory"

    /** Dilation strength each Thin the Veil level adds. */
    const val veilStep: Double = 0.01
    /** Share of Void Sparks each Spark Memory level keeps through an Omniverse collapse. */
    const val sparkMemoryPerLevel: Double = 0.10

    val all: List<OmniverseNode> = listOf(
        OmniverseNode(id = veilId, title = "Thin the Veil",
                      detail = "Past 1.8e308, each ×10 of production counts for 1% more",
                      symbol = "aqi.medium", baseCost = 5.0, costGrowth = 3.0, maxLevel = 12),
        OmniverseNode(id = autoCosmosId, title = "Cosmic Autopilot",
                      detail = "True Cosmos runs itself whenever it would at least double your Reality Fragments",
                      symbol = "infinity.circle", baseCost = 3.0, costGrowth = 1.0, maxLevel = 1),
        OmniverseNode(id = autoCollapseId, title = "Void Autopilot",
                      detail = "The Multiverse collapses itself whenever it would at least double your Void Sparks",
                      symbol = "circle.hexagongrid", baseCost = 10.0, costGrowth = 1.0, maxLevel = 1),
        OmniverseNode(id = sparkMemoryId, title = "Spark Memory",
                      detail = "Keep 10% of your Void Sparks through each Omniverse collapse per level",
                      symbol = "sparkle.magnifyingglass", baseCost = 20.0, costGrowth = 4.0, maxLevel = 5),
    )

    fun node(id: String): OmniverseNode? = all.firstOrNull { it.id == id }
}
