package com.compofelice.cosmica.game.services

import com.compofelice.cosmica.game.secondsBetween
import java.time.Instant
import java.time.ZoneId

/**
 * Port of `Services/AdPacing.swift` (iOS v4.1): when a forced (interstitial) ad may appear. Pure rules.
 * Times are epoch ms; the intervals below are seconds.
 *
 * Why: ads earn about 8% of Cosmica's revenue while IAP earns about 92%. An ad that annoys a new player
 * costs far more in lost buyers than the ad earns, so interstitials are held back for new and paying
 * players and capped for everyone else. Player-started rewarded ads are NOT limited here.
 *
 * Rules (all must pass):
 *  - not in the first 24 h after install, and not before the 3rd Big Bang
 *  - not for players who have bought anything
 *  - at least 5 min since the last interstitial
 *  - at most 4 a day and 3 per app session
 *  - not within 10 min of a rewarded ad the player chose to watch
 */
object AdPacing {
    const val newPlayerGrace: Double = 24.0 * 3600
    const val minBigBangs: Int = 3
    const val minInterval: Double = 5.0 * 60
    const val dailyCap: Int = 4
    const val sessionCap: Int = 3
    const val quietAfterRewarded: Double = 10.0 * 60

    data class Context(
        val firstLaunch: Long,
        val totalBigBangs: Long,
        val payingPlayer: Boolean,
        val lastInterstitialAt: Long?,
        val lastRewardedAt: Long?,
        val shownToday: Int,
        val shownThisSession: Int,
        val now: Long,
    )

    fun allowsInterstitial(c: Context): Boolean {
        if (c.payingPlayer) return false
        if (secondsBetween(c.now, c.firstLaunch) < newPlayerGrace) return false
        if (c.totalBigBangs < minBigBangs) return false
        c.lastInterstitialAt?.let { if (secondsBetween(c.now, it) < minInterval) return false }
        c.lastRewardedAt?.let { if (secondsBetween(c.now, it) < quietAfterRewarded) return false }
        return c.shownToday < dailyCap && c.shownThisSession < sessionCap
    }

    // Per-device daily count (same keys as iOS)

    private const val dayKey = "cosmica.adpacing.day"
    private const val countKey = "cosmica.adpacing.count"

    fun dayStamp(now: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val d = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        return "${d.year}-${d.monthValue}-${d.dayOfMonth}"
    }

    /** Interstitials shown on [now]'s local day (0 once the day has changed). */
    fun shownToday(now: Long, d: KeyValueStore, zone: ZoneId = ZoneId.systemDefault()): Int =
        if (d.getString(dayKey) == dayStamp(now, zone)) d.getLong(countKey)?.toInt() ?: 0 else 0

    fun recordShown(now: Long, d: KeyValueStore, zone: ZoneId = ZoneId.systemDefault()) {
        val n = shownToday(now, d, zone) + 1
        d.putString(dayKey, dayStamp(now, zone))
        d.putLong(countKey, n.toLong())
    }
}
