package com.compofelice.cosmica.game.model

/**
 * Port of `Game/Model/GeneratorSpecialization.swift`. Every option is a trade-off (v3.3).
 * The ids of the first three are the pre-3.3 ones, so a mid-run save keeps its picks.
 */
data class GeneratorSpecialization(
    val id: String,
    val name: String,
    val detail: String,
    val symbol: String,
    val flavor: String,
    /** Multiplier on this generator's output while the game is open. */
    val onlineMultiplier: Double,
    /** Multiplier on this generator's output while the player is away. */
    val offlineMultiplier: Double,
    /** Multiplier on this generator's purchase price. */
    val costMultiplier: Double,
    /** Bonus this generator gives every *other* generator (additive, stacks per Resonant). */
    val resonance: Double,
)

object GeneratorSpecCatalog {
    /** A generator must be owned in at least this quantity before it can be specialized. */
    const val ownershipRequirement: Int = 25

    val specs: List<GeneratorSpecialization> = listOf(
        GeneratorSpecialization(
            id = "overcharged",
            name = "Overcharged",
            detail = "×3 output from this generator. Each one costs twice as much.",
            symbol = "flame.fill",
            flavor = "Runs the instrument past its rated tolerance — bright, hot and expensive.",
            onlineMultiplier = 3.0, offlineMultiplier = 3.0, costMultiplier = 2.0, resonance = 0.0,
        ),
        GeneratorSpecialization(
            id = "attuned",
            name = "Resonant",
            detail = "+10% output to every other generator. No bonus to this one.",
            symbol = "waveform.path.ecg",
            flavor = "Tuned to the whole array, so everything around it sings a little louder.",
            onlineMultiplier = 1.0, offlineMultiplier = 1.0, costMultiplier = 1.0, resonance = 0.10,
        ),
        GeneratorSpecialization(
            id = "steady",
            name = "Night Shift",
            detail = "×4 output from this generator while you're away. Normal while you play.",
            symbol = "moon.stars.fill",
            flavor = "Does its best work when nobody is watching.",
            onlineMultiplier = 1.0, offlineMultiplier = 4.0, costMultiplier = 1.0, resonance = 0.0,
        ),
        GeneratorSpecialization(
            id = "thrifty",
            name = "Thrifty",
            detail = "This generator costs half as much. Output unchanged.",
            symbol = "tag.fill",
            flavor = "Built from spare parts. Nobody can tell the difference.",
            onlineMultiplier = 1.0, offlineMultiplier = 1.0, costMultiplier = 0.5, resonance = 0.0,
        ),
    )

    fun spec(id: String): GeneratorSpecialization? = specs.firstOrNull { it.id == id }
}
