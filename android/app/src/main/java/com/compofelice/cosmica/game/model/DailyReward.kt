package com.compofelice.cosmica.game.model

import com.compofelice.cosmica.game.Big
import com.compofelice.cosmica.game.Formatter
import com.compofelice.cosmica.game.swiftRounded

/** Port of `Game/Model/DailyReward.swift`: the reward granted (or previewed) for a daily login claim. */
data class DailyReward(
    /** 1…7 position in the reward cycle. */
    val day: Int,
    /** Consecutive-day streak. */
    val streak: Int,
    val stardust: Big,
    val cosmicShards: Int,
    val boostHours: Double,
) {
    val summary: String
        get() {
            val parts = mutableListOf<String>()
            if (stardust > 0) parts.add("+${Formatter.short(stardust)} ✦")
            if (cosmicShards > 0) parts.add("+$cosmicShards ◈")
            if (boostHours > 0) parts.add("2× boost ${boostHours.toInt()}h")
            return parts.joinToString("  ·  ")
        }

    /** v3.4.1 — the same reward with every part multiplied (the ×2 ad claim). */
    fun scaled(m: Double): DailyReward {
        if (m == 1.0) return this
        return DailyReward(
            day = day, streak = streak, stardust = stardust * m,
            cosmicShards = swiftRounded(cosmicShards.toDouble() * m).toInt(),
            boostHours = boostHours * m,
        )
    }
}
