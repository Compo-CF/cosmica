package com.compofelice.cosmica.game.engine

import com.compofelice.cosmica.game.*

/**
 * Port of `Game/Engine/OfflineAccrual.swift`: catch-up earnings based on `lastSeen`.
 * Capped (8h default; 24h extended) and earned at 50% of the online rate.
 * Times are epoch ms; all durations are seconds.
 */
object OfflineAccrual {
    const val baseCap: Double = 8.0 * 3600          // 8 hours
    const val extendedCap: Double = 24.0 * 3600     // 24 hours with rewarded ad
    const val offlineRate: Double = 0.5             // 50% of online rate

    data class Result(
        val stardustEarned: Big,
        val secondsElapsed: Double,
        val secondsCounted: Double,
        val capUsed: Double,
        val wasCapped: Boolean,
    )

    fun compute(
        now: Long,
        lastSeen: Long,
        ratePerSecond: Big,
        extended: Boolean = false,
        extraCap: Double = 0.0,
    ): Result {
        val elapsed = maxOf(0.0, secondsBetween(now, lastSeen))
        val baseline = if (extended) extendedCap else baseCap
        val cap = baseline + maxOf(0.0, extraCap)
        val counted = minOf(elapsed, cap)
        val earned = Big.larger(ratePerSecond, Big.ZERO) * (counted * offlineRate)
        return Result(
            stardustEarned = earned,
            secondsElapsed = elapsed,
            secondsCounted = counted,
            capUsed = cap,
            wasCapped = elapsed > cap,
        )
    }
}
