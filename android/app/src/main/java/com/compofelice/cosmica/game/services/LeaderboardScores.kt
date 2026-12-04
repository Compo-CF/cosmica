package com.compofelice.cosmica.game.services

import com.compofelice.cosmica.game.model.GameState
import kotlin.math.floor

/**
 * The scores iOS `GameCenterManager.report(state:)` submits, as plain numbers for Play Games
 * leaderboards. Ids are the iOS leaderboard ids (map them to Play ids in the app).
 */
object LeaderboardScores {
    const val leaderboardLifetimeStardust: String = "cosmica.lifetime_stardust"
    const val leaderboardPrestigeCount: String = "cosmica.prestige_count"
    const val leaderboardTier: String = "cosmica.tier"
    const val leaderboardMagnitude: String = "cosmica.highest_magnitude"

    /** Swift `Double(Int.max).nextDown`. */
    private val leaderboardSafeMax: Double = Math.nextDown(Long.MAX_VALUE.toDouble())

    /** 0 for NaN / infinite / non-positive values, clamped below Long.MAX_VALUE. */
    fun clampedScore(d: Double): Long {
        if (!(d.isFinite() && d > 0)) return 0
        return minOf(d, leaderboardSafeMax).toLong()
    }

    /** leaderboard id -> score, in the order iOS submits them. */
    fun scores(state: GameState): Map<String, Long> {
        val out = LinkedHashMap<String, Long>()
        out[leaderboardLifetimeStardust] = clampedScore(state.lifetimeStardust.double)
        out[leaderboardPrestigeCount] = state.prestigeCount.toLong()
        val magnitude = state.bestRunSoFar.log10Value
        if (magnitude.isFinite() && magnitude >= 0) {
            out[leaderboardMagnitude] = floor(minOf(magnitude, 1e15)).toLong()
        }
        out[leaderboardTier] = state.currentTier.rawValue.toLong()
        return out
    }
}
