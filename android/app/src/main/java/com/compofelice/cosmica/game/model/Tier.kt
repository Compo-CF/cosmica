@file:Suppress("EnumEntryName")

package com.compofelice.cosmica.game.model

import com.compofelice.cosmica.game.Big

/** Swift `case stargazer = 0`: raw values count up from here. */
private const val firstTierRawValue: Int = 0

/**
 * Port of `Game/Model/Tier.swift`. The permanent progression track, derived from
 * `lifetimeStardust`; gates a baseline earnings multiplier. Case names are the Swift ones.
 */
enum class Tier {
    stargazer,
    astronomer,
    astrophysicist,
    cosmologist,
    galacticCartographer,
    architectOfTheVoid,
    demiurge,
    // v1.3 — post-Demiurge frontier
    cosmocrat,
    omniscient,
    primordial,
    transcendent,
    absolute;

    val rawValue: Int get() = firstTierRawValue + ordinal

    val title: String
        get() = when (this) {
            stargazer -> "Stargazer"
            astronomer -> "Astronomer"
            astrophysicist -> "Astrophysicist"
            cosmologist -> "Cosmologist"
            galacticCartographer -> "Galactic Cartographer"
            architectOfTheVoid -> "Architect of the Void"
            demiurge -> "Demiurge"
            cosmocrat -> "Cosmocrat"
            omniscient -> "Omniscient"
            primordial -> "Primordial"
            transcendent -> "Transcendent"
            absolute -> "Absolute"
        }

    val threshold: Double
        get() = when (this) {
            stargazer -> 0.0
            astronomer -> 1e5
            astrophysicist -> 1e8
            cosmologist -> 1e11
            galacticCartographer -> 1e14
            architectOfTheVoid -> 1e17
            demiurge -> 1e20
            // v1.3 — each rung is ~1000× harder; Absolute jumps 10000×.
            cosmocrat -> 1e23
            omniscient -> 1e26
            primordial -> 1e29
            transcendent -> 1e32
            absolute -> 1e36
        }

    val multiplier: Double
        get() = when (this) {
            stargazer -> 1.0
            astronomer -> 1.25
            astrophysicist -> 1.6
            cosmologist -> 2.0
            galacticCartographer -> 2.75
            architectOfTheVoid -> 4.0
            demiurge -> 6.0
            cosmocrat -> 8.5
            omniscient -> 12.0
            primordial -> 18.0
            transcendent -> 28.0
            absolute -> 45.0
        }

    /** SF Symbol name on iOS (UI maps it to a Material icon). */
    val symbol: String
        get() = when (this) {
            stargazer -> "binoculars"
            astronomer -> "moon.stars"
            astrophysicist -> "atom"
            cosmologist -> "globe.europe.africa.fill"
            galacticCartographer -> "map"
            architectOfTheVoid -> "circle.dotted.and.circle"
            demiurge -> "sparkles"
            cosmocrat -> "crown.fill"
            omniscient -> "eye.fill"
            primordial -> "flame.fill"
            transcendent -> "seal.fill"
            absolute -> "infinity.circle.fill"
        }

    /** Accent colour (UI tint) per tier. */
    val color: Rgb
        get() = when (this) {
            stargazer -> Rgb(0.45, 0.50, 0.85)
            astronomer -> Rgb(0.65, 0.75, 0.90)
            astrophysicist -> Rgb(0.95, 0.80, 0.30)
            cosmologist -> Rgb(0.75, 0.40, 0.90)
            galacticCartographer -> Rgb(0.20, 0.85, 0.80)
            architectOfTheVoid -> Rgb(0.95, 0.75, 0.20)
            demiurge -> Rgb(1.00, 0.85, 0.55)
            cosmocrat -> Rgb(1.00, 0.72, 0.20)
            omniscient -> Rgb(0.55, 0.20, 0.95)
            primordial -> Rgb(1.00, 0.35, 0.18)
            transcendent -> Rgb(0.30, 0.90, 1.00)
            absolute -> Rgb(1.00, 0.55, 0.90)
        }

    fun next(): Tier? = entries.getOrNull(ordinal + 1)

    companion object {
        fun current(forLifetime: Big): Tier =
            entries.lastOrNull { forLifetime >= it.threshold } ?: stargazer

        fun fromRaw(raw: Int): Tier? = entries.getOrNull(raw)
    }
}
