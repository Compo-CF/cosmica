package com.compofelice.cosmica.game.services

import com.compofelice.cosmica.game.secondsBetween
import kotlin.math.abs

/**
 * Port of `Services/TrialEndOffer.swift`: when to offer Automation Core right after a rewarded-ad
 * trial ends. Times are epoch ms; [staleAfter] / [minGap] are seconds.
 */
object TrialEndOffer {
    /** Don't offer for a trial that ended longer ago than this. */
    const val staleAfter: Double = 72.0 * 3600
    /** At most one offer per this long. */
    const val minGap: Double = 24.0 * 3600

    fun shouldShow(
        trialExpiresAt: Long?,
        automationOwned: Boolean,
        lastOfferedExpiry: Long?,
        lastShownAt: Long?,
        now: Long,
    ): Boolean {
        if (automationOwned) return false
        val expiry = trialExpiresAt ?: return false
        if (expiry > now) return false
        if (!(secondsBetween(now, expiry) <= staleAfter)) return false
        if (lastOfferedExpiry != null && abs(secondsBetween(lastOfferedExpiry, expiry)) < 1) return false
        if (lastShownAt != null && secondsBetween(now, lastShownAt) < minGap) return false
        return true
    }

    // MARK: - Per-device memory

    const val offeredExpiryKey: String = "cosmica.trialOffer.offeredExpiry"
    const val shownAtKey: String = "cosmica.trialOffer.shownAt"

    fun lastOfferedExpiry(d: KeyValueStore): Long? = d.getLong(offeredExpiryKey)

    fun lastShownAt(d: KeyValueStore): Long? = d.getLong(shownAtKey)

    /** Swift: `recordShown(forExpiry:at:_:)`. */
    fun recordShown(forExpiry: Long, at: Long, d: KeyValueStore) {
        d.putLong(offeredExpiryKey, forExpiry)
        d.putLong(shownAtKey, at)
    }
}
