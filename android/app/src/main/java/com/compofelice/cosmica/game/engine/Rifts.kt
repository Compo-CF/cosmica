package com.compofelice.cosmica.game.engine

import com.compofelice.cosmica.game.*
import kotlin.math.ceil

/**
 * Port of `Game/Engine/Rifts.swift` (v4.0): challenge runs inside the Omniverse. Entering a Rift
 * starts a fresh run under one rule; reaching the goal completes the next tier (3 per Rift).
 */
data class Rift(
    val id: String,
    val title: String,
    val rule: String,
    val reward: String,
    val symbol: String,
)

object RiftCatalog {
    const val dimStarsId: String = "dim_stars"
    const val silentVoidId: String = "silent_void"
    const val heavyVeilId: String = "heavy_veil"
    const val loneHandId: String = "lone_hand"
    const val shortNightId: String = "short_night"

    const val maxTier: Int = 3
    val goalShares: List<Double> = listOf(0.6, 0.8, 1.0)
    const val minGoalLog: Double = 100.0

    // Rule numbers
    val heavyVeilThreshold: Big = Big(1e100)
    const val heavyVeilStrength: Double = 0.4
    const val loneHandTapBoost: Double = 100.0
    const val shortNightProductionBoost: Double = 3.0
    // Reward numbers (per completed tier)
    const val dimStarsRewardPerTier: Double = 10.0        // generators 1-8
    const val silentVoidRewardPerTier: Double = 1.5       // fragment and spark yield
    const val heavyVeilRewardPerTier: Double = 0.007      // dilation strength, past the Veil cap
    const val loneHandRewardPerTier: Double = 5.0         // taps
    /** Seconds. */
    const val shortNightRewardPerTier: Double = 12.0 * 3600

    val all: List<Rift> = listOf(
        Rift(id = dimStarsId, title = "Dim Stars",
             rule = "Generators 9–16 produce nothing.",
             reward = "Generators 1–8 ×10, per tier.", symbol = "moon.stars"),
        Rift(id = silentVoidId, title = "Silent Void",
             rule = "Void Sparks and Reality Fragments give no bonus.",
             reward = "True Cosmos and Multiverse yields ×1.5, per tier.", symbol = "speaker.slash"),
        Rift(id = heavyVeilId, title = "Heavy Veil",
             rule = "Dilation starts at 1e100 and counts each ×10 at 40%.",
             reward = "+0.7% dilation per tier, past Thin the Veil's cap.", symbol = "cloud.fog"),
        Rift(id = loneHandId, title = "Lone Hand",
             rule = "No automation of any kind. Taps are worth ×100.",
             reward = "Taps ×5, per tier.", symbol = "hand.raised"),
        Rift(id = shortNightId, title = "Short Night",
             rule = "No offline earnings. Production ×3.",
             reward = "+12 hours of offline cap, per tier.", symbol = "sunrise"),
    )

    fun rift(id: String): Rift? = all.firstOrNull { it.id == id }

    /** log10 goal for the next tier of `id` given the best run ever. */
    fun goalLog(tierIndex: Int, bestRunLog: Double): Double {
        val share = goalShares[minOf(maxOf(tierIndex, 0), goalShares.size - 1)]
        return maxOf(minGoalLog, ceil(share * bestRunLog))
    }
}
