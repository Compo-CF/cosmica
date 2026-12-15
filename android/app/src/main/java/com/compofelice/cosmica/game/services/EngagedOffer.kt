package com.compofelice.cosmica.game.services

import com.compofelice.cosmica.game.secondsBetween

/**
 * Port of `Services/EngagedOffer.swift` (iOS v4.1): a quiet, rare Everything Bundle offer for players who
 * have settled in and never started an automation trial (the trial-end offer only reaches players who did).
 * Times are epoch ms; the intervals are seconds.
 *
 * Rules (all required):
 *  - owns neither Remove Ads, Automation Core nor a premium bundle
 *  - at least 5 Big Bangs and at least 48 h since install
 *  - no automation trial running, and none ended in the last 72 h (TrialEndOffer owns that moment)
 *  - shown at most twice ever, at least 14 days apart
 *  - not within 24 h of the trial-end offer
 * RootScreen adds the "nothing else on screen" checks.
 */
object EngagedOffer {
    const val minBigBangs: Int = 5
    const val minAge: Double = 48.0 * 3600
    const val trialQuiet: Double = 72.0 * 3600
    const val maxShows: Int = 2
    const val minGap: Double = 14.0 * 86_400
    const val afterTrialOfferGap: Double = 24.0 * 3600

    data class Context(
        val removeAdsOwned: Boolean,
        val automationOwned: Boolean,
        val premiumOwned: Boolean,
        val totalBigBangs: Long,
        val firstLaunch: Long,
        val trialExpiresAt: Long?,
        val timesShown: Int,
        val lastShownAt: Long?,
        val lastTrialOfferShownAt: Long?,
        val now: Long,
    )

    fun shouldShow(c: Context): Boolean {
        if (c.removeAdsOwned || c.automationOwned || c.premiumOwned) return false
        if (c.totalBigBangs < minBigBangs || secondsBetween(c.now, c.firstLaunch) < minAge) return false
        c.trialExpiresAt?.let { if (secondsBetween(c.now, it) < trialQuiet) return false }
        if (c.timesShown >= maxShows) return false
        c.lastShownAt?.let { if (secondsBetween(c.now, it) < minGap) return false }
        c.lastTrialOfferShownAt?.let { if (secondsBetween(c.now, it) < afterTrialOfferGap) return false }
        return true
    }

    // Per-device memory (same keys as iOS)

    private const val countKey = "cosmica.engagedOffer.count"
    private const val shownAtKey = "cosmica.engagedOffer.shownAt"

    fun timesShown(d: KeyValueStore): Int = d.getLong(countKey)?.toInt() ?: 0

    fun lastShownAt(d: KeyValueStore): Long? = d.getLong(shownAtKey)

    fun recordShown(now: Long, d: KeyValueStore) {
        d.putLong(countKey, (timesShown(d) + 1).toLong())
        d.putLong(shownAtKey, now)
    }
}
