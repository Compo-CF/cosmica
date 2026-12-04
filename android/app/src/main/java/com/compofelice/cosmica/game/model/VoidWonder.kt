package com.compofelice.cosmica.game.model

import com.compofelice.cosmica.game.Big
import com.compofelice.cosmica.game.Formatter
import com.compofelice.cosmica.game.times

/**
 * Port of `Game/Model/VoidWonder.swift` (v3.4). Wonders bought with Void Sparks. Levels live in
 * `GameState.wonderLevels` under their `void_` ids, kept out of `builtWonderIds`.
 */
data class VoidWonder(
    val id: String,
    val title: String,
    val flavor: String,
    val symbol: String,
    val colorHex: String,
    val multiverseRequired: Int,
    /** Spark cost of level 1; each later level costs `costGrowth` × the last. */
    val sparkCost: Double,
    val costGrowth: Double,
    /** 0 = no limit. */
    val maxLevel: Int,
) {
    /** v4.0 — `Big` (unlimited levels). Swift: `cost(toReachLevel:)`. */
    fun cost(toReachLevel: Int): Big =
        Big.power(costGrowth, maxOf(0, toReachLevel - 1).toDouble()) * sparkCost

    /** Swift: `effect(atLevel:)`. */
    fun effect(atLevel: Int): String {
        val l = maxOf(1, atLevel)
        return when (id) {
            VoidWonderCatalog.seedId ->
                "Keep ${(VoidWonderCatalog.carryPerLevel * 100 * minOf(l, maxLevel).toDouble()).toInt()}% of your Cosmic Shards through every True Cosmos"
            VoidWonderCatalog.furnaceId ->
                "Big Bangs pay ×${Formatter.count(Big.power(2.0, l.toDouble()))} Cosmic Shards"
            VoidWonderCatalog.prismId ->
                "True Cosmos pays ×${Formatter.count(Big.power(2.0, l.toDouble()))} Reality Fragments"
            else -> ""
        }
    }
}

object VoidWonderCatalog {
    const val seedId = "void_seed"
    const val furnaceId = "void_furnace"
    const val prismId = "void_prism"

    /** Null Seed: share of Cosmic Shards kept through True Cosmos, per level. */
    const val carryPerLevel: Double = 0.10

    val all: List<VoidWonder> = listOf(
        VoidWonder(id = seedId, title = "Null Seed",
                   flavor = "A grain of nothing that remembers what the last universe held.",
                   symbol = "leaf.circle.fill", colorHex = "8C7CFF",
                   multiverseRequired = 1, sparkCost = 2.0, costGrowth = 2.0, maxLevel = 5),
        VoidWonder(id = furnaceId, title = "Spark Furnace",
                   flavor = "It burns the space between universes and leaves shards in the ash.",
                   symbol = "flame.circle.fill", colorHex = "FF7A45",
                   // v3.4.1: each level ×9 the last (was ×3).
                   multiverseRequired = 1, sparkCost = 3.0, costGrowth = 9.0, maxLevel = 0),
        VoidWonder(id = prismId, title = "Fragment Prism",
                   flavor = "Split one collapsing cosmos and it falls into many.",
                   symbol = "rhombus.fill", colorHex = "5CE1E6",
                   // v3.4.1: ×16 per level (was ×4).
                   multiverseRequired = 2, sparkCost = 5.0, costGrowth = 16.0, maxLevel = 0),
    )

    fun wonder(id: String): VoidWonder? = all.firstOrNull { it.id == id }
}
