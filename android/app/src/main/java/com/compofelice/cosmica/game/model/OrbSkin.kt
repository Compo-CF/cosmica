@file:Suppress("EnumEntryName")

package com.compofelice.cosmica.game.model

import com.compofelice.cosmica.game.GameClock

/**
 * Port of `Game/Model/OrbSkin.swift` (v3.2). Looks for the Observatory tap orb. Unlocks are derived
 * from the save (and Supporter / premium ownership) every time; only the pick is persisted
 * (UI stores it under [storageKey]).
 */
enum class OrbSkin {
    // v3.4 — singularity: exclusive to the Ultimate Bundle / Deluxe Upgrade.
    tier, golden, singularity, aurora, nebula, pulsar, void,
    // v4.0.4 — frost: earned only during the Winter Solstice Trail.
    frost,
    // v4.0.5 — binary: earned only during Binary Stars.
    binary;

    val id: String get() = name
    val rawValue: String get() = name

    val title: String
        get() = when (this) {
            tier -> "Tier color"
            golden -> "Golden"
            singularity -> "Singularity"
            aurora -> "Aurora"
            nebula -> "Nebula"
            pulsar -> "Pulsar"
            void -> "Void"
            frost -> "Frost"
            binary -> "Binary"
        }

    /** How to unlock it, shown while locked. */
    val requirement: String
        get() = when (this) {
            tier -> "Changes as you climb the tiers"
            golden -> "Supporter Pack"
            singularity -> "Ultimate Bundle or Deluxe Upgrade"
            aurora -> "Reach Absolute"
            nebula -> "Complete a True Cosmos"
            pulsar -> "Earn 5 Challenge Stars"
            void -> "Complete 10 True Cosmoi"
            frost -> if (GameClock.now() < SeasonalTrails.solstice.end)
                "Finish the Winter Solstice Trail (until Jan 10)"
            else "Winter Solstice Trail 2026 (event ended)"
            binary -> if (GameClock.now() < SeasonalTrails.binaryStars.end)
                "Finish Binary Stars (Jan 15 – Feb 14)"
            else "Binary Stars 2027 (event ended)"
        }

    /** Core colour of the orb (null = follow the current tier). */
    val core: Rgb?
        get() = when (this) {
            tier -> null
            golden -> Rgb(1.00, 0.80, 0.32)
            singularity -> Rgb(0.10, 0.05, 0.20)
            aurora -> Rgb(0.35, 1.00, 0.75)
            nebula -> Rgb(1.00, 0.45, 0.85)
            pulsar -> Rgb(0.40, 0.75, 1.00)
            void -> Rgb(0.45, 0.20, 0.95)
            frost -> Rgb(0.86, 0.96, 1.00)
            binary -> Rgb(1.00, 0.50, 0.74)
        }

    /** Second colour for the sparkle gradient and glow. */
    val accent: Rgb
        get() = when (this) {
            tier -> Rgb.white
            golden -> Rgb(1.00, 0.80, 0.32)
            // A dark core with a hot accretion-disc rim.
            singularity -> Rgb(1.00, 0.55, 0.20)
            aurora -> Rgb(0.55, 0.80, 1.00)
            nebula -> Rgb(0.70, 0.45, 1.00)
            pulsar -> Rgb.white
            void -> Rgb(0.85, 0.75, 1.00)
            frost -> Rgb(0.45, 0.80, 1.00)
            binary -> Rgb(0.50, 0.75, 1.00)
        }

    fun isUnlocked(state: GameState, supporter: Boolean, premium: Boolean = false): Boolean = when (this) {
        tier -> true
        golden -> supporter
        singularity -> premium
        aurora -> state.hasAbsoluteAscended
        nebula -> state.cosmosCount >= 1
        pulsar -> state.challengeStars >= 5
        void -> state.cosmosCount >= 10
        frost -> state.trailOrbsEarned.contains(SeasonalTrails.solsticeId) || state.solsticeOrbEarned
        binary -> state.trailOrbsEarned.contains(SeasonalTrails.binaryStarsId)
    }

    companion object {
        /** Preference key for the player's pick (iOS AppStorage key). */
        const val storageKey = "cosmica.orbSkin"
        /** 3.1's golden-orb switch (default on). */
        const val legacyGoldenKey = "cosmica.supporter.goldenOrb"

        fun fromRaw(raw: String): OrbSkin? = entries.firstOrNull { it.name == raw }

        /**
         * The skin to draw. An empty pick means "never chosen": supporters keep the golden orb
         * unless they'd switched it off. A pick that isn't unlocked falls back to tier colour.
         */
        fun resolve(picked: String, legacyGolden: Boolean, state: GameState, supporter: Boolean,
                    premium: Boolean = false): OrbSkin {
            if (picked.isEmpty()) {
                return if (supporter && legacyGolden) golden else tier
            }
            val skin = fromRaw(picked) ?: return tier
            if (!skin.isUnlocked(state, supporter, premium)) return tier
            return skin
        }
    }
}
