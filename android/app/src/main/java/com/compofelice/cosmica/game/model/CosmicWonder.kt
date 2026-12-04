package com.compofelice.cosmica.game.model

import com.compofelice.cosmica.game.Big
import com.compofelice.cosmica.game.Formatter
import com.compofelice.cosmica.game.times

/**
 * Port of `Game/Model/CosmicWonder.swift`. A permanent unlock gated on a Cosmos count and a
 * Cosmic-Shard price; v3.3 Wonders level up. Survives every reset.
 */
data class CosmicWonder(
    val id: String,
    val title: String,
    val flavor: String,
    val effect: String,
    val symbol: String,
    /** Hex RGB, e.g. "4CE6FF". */
    val colorHex: String,
    val cosmosRequired: Int,
    /** Cost of level 1 (building it). Each further level costs `levelCostGrowth` × the last. */
    val shardCost: Double,
    /** v3.3 — highest level (0 = no limit). One-shot Wonders are 1. */
    val maxLevel: Int = 0,
) {
    companion object {
        /** Each level costs this many times the previous one. v3.4.1: 100 (was 10). */
        const val levelCostGrowth: Double = 100.0
    }

    /** v4.0 — `Big`: unlimited levels at ×100 each pass 1e308 around level 150. Swift: `cost(toReachLevel:)`. */
    fun cost(toReachLevel: Int): Big =
        Big.power(levelCostGrowth, maxOf(0, toReachLevel - 1).toDouble()) * shardCost

    /** What the Wonder does at `level` (level 0 describes level 1, for unbuilt rows). Swift: `effect(atLevel:)`. */
    fun effect(atLevel: Int): String {
        val l = maxOf(1, atLevel)
        return when (id) {
            "chronosphere" -> "+${12 * l} hours to offline earnings cap"
            "nexus_lattice" -> "×${1 + 2 * l} Stardust while any Cosmic Event is active"
            "voidkeeper" -> "+${50 * l}% Cosmic Shards from every Big Bang"
            "multiverse_engine" -> "Manual taps are worth ×${Formatter.count(Big.power(2.0, l.toDouble()))}"
            "absolute_aperture" -> "+${25 * l}% Reality Fragments per True Cosmos"
            "stellar_forge" -> "All generators ×${Formatter.count(Big.power(2.0, l.toDouble()))}"
            else -> effect
        }
    }
}

object WondersCatalog {
    /** Ordering here matches the on-screen order in `WondersView`. */
    val all: List<CosmicWonder> = listOf(
        CosmicWonder(
            id = "chronosphere",
            title = "Chronosphere",
            flavor = "A frozen bubble of stalled time drifting in orbit.",
            effect = "+12 hours to offline earnings cap",
            symbol = "hourglass.circle.fill",
            colorHex = "4CE6FF",
            cosmosRequired = 1,
            shardCost = 5_000.0,
        ),
        CosmicWonder(
            id = "nexus_lattice",
            title = "Nexus Lattice",
            flavor = "A crystalline scaffolding that reroutes cosmic tides toward you.",
            effect = "×3 Stardust while any Cosmic Event is active",
            symbol = "hexagon.righthalf.filled",
            colorHex = "B45AF5",
            cosmosRequired = 2,
            shardCost = 20_000.0,
        ),
        CosmicWonder(
            id = "voidkeeper",
            title = "The Voidkeeper",
            flavor = "A silent warden that catches shards before the reset consumes them.",
            effect = "+50% Cosmic Shards from every Big Bang",
            symbol = "seal.fill",
            colorHex = "FFA633",
            cosmosRequired = 4,
            shardCost = 100_000.0,
        ),
        CosmicWonder(
            id = "multiverse_engine",
            title = "Multiverse Engine",
            flavor = "Every tap ripples across a thousand adjacent realities.",
            effect = "Manual taps are worth ×2",
            symbol = "cpu.fill",
            colorHex = "FFDA4C",
            cosmosRequired = 7,
            shardCost = 500_000.0,
        ),
        CosmicWonder(
            id = "absolute_aperture",
            title = "Absolute Aperture",
            flavor = "An opening onto the outside of the ladder — light pouring in.",
            effect = "+25% Reality Fragments per True Cosmos",
            symbol = "circle.hexagongrid.circle.fill",
            colorHex = "FF8CE6",
            cosmosRequired = 10,
            shardCost = 2_500_000.0,
        ),
        // v3.3 — late Wonders that change how the game plays.
        CosmicWonder(
            id = "time_lens",
            title = "Time Lens",
            flavor = "Hold it up to the dark and the hours you were gone come back whole.",
            effect = "Offline earnings at your full online rate, not half",
            symbol = "camera.aperture",
            colorHex = "7CF5C8",
            cosmosRequired = 12,
            shardCost = 25_000_000.0,
            maxLevel = 1,
        ),
        CosmicWonder(
            id = "event_horizon",
            title = "Event Horizon",
            flavor = "Pinned to the edge of a black hole, where something is always happening.",
            effect = "A Cosmic Event is always running: no wait between them",
            symbol = "circle.circle.fill",
            colorHex = "FF6B6B",
            cosmosRequired = 15,
            shardCost = 100_000_000.0,
            maxLevel = 1,
        ),
        CosmicWonder(
            id = "stellar_forge",
            title = "Stellar Forge",
            flavor = "A furnace the size of a galaxy, beating out new stars on an anvil of light.",
            effect = "All generators ×2",
            symbol = "hammer.circle.fill",
            colorHex = "FFC24C",
            cosmosRequired = 20,
            shardCost = 10_000_000_000.0,
        ),
    )

    fun wonder(id: String): CosmicWonder? = all.firstOrNull { it.id == id }
}
