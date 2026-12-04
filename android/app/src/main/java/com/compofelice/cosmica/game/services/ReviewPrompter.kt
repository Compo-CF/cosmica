package com.compofelice.cosmica.game.services

import com.compofelice.cosmica.game.GameClock
import com.compofelice.cosmica.game.model.GameState
import com.compofelice.cosmica.game.secondsBetween

/**
 * Port of `Services/ReviewPrompter.swift` (trigger rules only). The app supplies [requestReview]
 * (Play In-App Review). Call [maybePrompt] at the same moments iOS does:
 *  - "big_bang": a MANUAL Big Bang that paid at least 10 shards
 *  - "absolute_ascension": the Absolute celebration
 *  - "true_cosmos": a True Cosmos that wasn't the first
 *  - "wonder_built": building a Wonder
 *  - "purchase_<product id>": a completed purchase
 * Ask dates persist in [store] (epoch seconds, comma separated, as iOS stores them).
 */
class ReviewPrompter(
    private val store: KeyValueStore,
    private val shopStats: ShopStats? = null,
    private val clock: () -> Long = { GameClock.now() },
    private val requestReview: () -> Unit,
) {
    companion object {
        const val minDaysInstalled: Double = 2.0
        const val minBigBangs: Int = 3
        const val maxAsksPerYear: Int = 3
        const val minDaysBetween: Double = 90.0

        const val askDatesKey: String = "review.askDates"
        const val legacyLastPromptedKey: String = "review.lastPromptedAt"

        /** Swift: `isEligible(now:installedAt:bigBangs:previousAsks:)`. Times epoch ms. */
        fun isEligible(now: Long, installedAt: Long, bigBangs: Long, previousAsks: List<Long>): Boolean {
            val day = 86_400.0
            if (!(secondsBetween(now, installedAt) >= minDaysInstalled * day)) return false
            if (bigBangs < minBigBangs) return false
            val lastYear = previousAsks.filter { secondsBetween(now, it) < 365 * day }
            if (lastYear.size >= maxAsksPerYear) return false
            val last = previousAsks.maxOrNull()
            if (last != null && secondsBetween(now, last) < minDaysBetween * day) return false
            return true
        }
    }

    /** Epoch ms of earlier asks. */
    var askDates: List<Long>
        get() {
            val raw = store.getString(askDatesKey) ?: ""
            var dates = raw.split(",").mapNotNull { it.trim().toDoubleOrNull() }.map { (it * 1000.0).toLong() }
            val legacy = store.getDouble(legacyLastPromptedKey) ?: 0.0
            if (dates.isEmpty() && legacy > 0) dates = listOf((legacy * 1000.0).toLong())
            return dates
        }
        private set(value) {
            store.putString(askDatesKey, value.joinToString(",") { (it / 1000L).toString() })
        }

    fun maybePrompt(reason: String, state: GameState) {
        val now = clock()
        val previous = askDates
        if (!isEligible(now, state.firstLaunch, state.totalBigBangs, previous)) return
        requestReview()
        // Recorded even when Play suppresses the sheet, so we never spam the call.
        askDates = (previous + now).takeLast(10)
        shopStats?.record("review.ask.${ShopStats.key(reason)}")
    }
}
