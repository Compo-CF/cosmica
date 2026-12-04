@file:Suppress("EnumEntryName")

package com.compofelice.cosmica.game.model

import com.compofelice.cosmica.game.*
import kotlin.math.ceil
import kotlin.math.floor

/**
 * Port of `Game/Model/WeeklyChallenge.swift` (v3.2): one goal per week, rotating by week number,
 * sized to the player's own progress. Dates are epoch milliseconds.
 */
enum class ChallengeKind {
    bigBangs, beatBestRun, taps, generators, dailyRewards, trueCosmos;

    val rawValue: String get() = name

    companion object {
        fun fromRaw(raw: String): ChallengeKind? = entries.firstOrNull { it.name == raw }
    }
}

data class WeeklyChallenge(
    val week: Int,
    val kind: ChallengeKind,
    /** Counter value when the week began (0 for single-run goals). */
    val baseline: Big,
    /** Counter value that completes the goal. */
    val target: Big,
) {
    companion object {
        /** Permanent earnings per Challenge Star, additive (10 stars = ×2). */
        const val starBonus: Double = 0.10

        /** Monday 5 Jan 2026 00:00 UTC, epoch ms. Weeks run Monday to Monday UTC. */
        val epoch: Long = epochMs(1_767_571_200.0)
        /** Seconds in a week. */
        const val weekLength: Double = 7.0 * 86_400

        /** Swift: `week(for:)`. */
        fun week(date: Long): Int = floor(secondsBetween(date, epoch) / weekLength).toInt()

        fun weekEnd(week: Int): Long = epoch + secondsToMs((week + 1).toDouble() * weekLength)

        /** Goals that make sense for this player. True Cosmos joins once they've collapsed a cosmos. */
        fun pool(state: GameState): List<ChallengeKind> {
            val kinds = mutableListOf(
                ChallengeKind.bigBangs, ChallengeKind.beatBestRun, ChallengeKind.taps,
                ChallengeKind.generators, ChallengeKind.dailyRewards,
            )
            if (state.cosmosCount >= 1) kinds.add(ChallengeKind.trueCosmos)
            return kinds
        }

        /** This week's challenge for this player, sized to where they are now. */
        fun make(week: Int, state: GameState, now: Long): WeeklyChallenge {
            val kinds = pool(state)
            val n = kinds.size
            val kind = kinds[((week % n) + n) % n]
            return when (kind) {
                ChallengeKind.bigBangs -> {
                    val neverBanged = state.totalBigBangs == 0L && state.prestigeCount == 0 && state.cosmosCount == 0
                    val count: Double = if (neverBanged) 1.0 else (if (state.autoBigBangEnabled) 25.0 else 5.0)
                    val base = Big(state.totalBigBangs)
                    WeeklyChallenge(week, kind, base, base + count)
                }
                ChallengeKind.beatBestRun -> {
                    val target = Big.larger(Big(1e9), state.bestRunSoFar * 10)
                    WeeklyChallenge(week, kind, Big.ZERO, target)
                }
                ChallengeKind.taps -> {
                    val base = Big(state.totalTaps)
                    WeeklyChallenge(week, kind, base, base + 1_000)
                }
                ChallengeKind.generators -> {
                    val auto = state.autoBuyEnabled.values.contains(true)
                    val base = Big(state.totalGeneratorsBought)
                    WeeklyChallenge(week, kind, base, base + (if (auto) 10_000.0 else 500.0))
                }
                ChallengeKind.dailyRewards -> {
                    // Never ask for more days than the week has left.
                    val daysLeft = maxOf(1, ceil(secondsBetween(weekEnd(week), now) / 86_400).toInt())
                    val base = Big(state.totalDailyClaims)
                    WeeklyChallenge(week, kind, base, base + minOf(5, daysLeft).toDouble())
                }
                ChallengeKind.trueCosmos -> {
                    val base = Big(state.cosmosCount)
                    WeeklyChallenge(week, kind, base, base + 1)
                }
            }
        }

        /** Rebuild the stored challenge from the save, or null if none is set. */
        fun stored(state: GameState): WeeklyChallenge? {
            if (state.challengeWeek < 0) return null
            val kind = ChallengeKind.fromRaw(state.challengeKindRaw) ?: return null
            return WeeklyChallenge(state.challengeWeek, kind, state.challengeBaseline, state.challengeTarget)
        }
    }

    // MARK: - Measuring

    /** The counter this goal reads. */
    fun current(state: GameState): Big = when (kind) {
        ChallengeKind.bigBangs -> Big(state.totalBigBangs)
        ChallengeKind.beatBestRun -> state.lifetimeStardust
        ChallengeKind.taps -> Big(state.totalTaps)
        ChallengeKind.generators -> Big(state.totalGeneratorsBought)
        ChallengeKind.dailyRewards -> Big(state.totalDailyClaims)
        ChallengeKind.trueCosmos -> Big(state.cosmosCount)
    }

    fun isMet(state: GameState): Boolean = current(state) >= target

    /** 0…1 for the progress bar. The single-run goal uses a log scale. */
    fun progress(state: GameState): Double {
        if (kind == ChallengeKind.beatBestRun) {
            val cur = Big.larger(current(state), Big.ONE)
            val goal = Big.larger(target, Big(10))
            return minOf(1.0, maxOf(0.0, cur.log10Value / goal.log10Value))
        }
        val span = target - baseline
        if (span <= 0) return 1.0
        return minOf(1.0, maxOf(0.0, ((current(state) - baseline) / span).double))
    }

    /** How much of the goal is done, in the goal's own units. */
    fun doneAmount(state: GameState): Big =
        if (kind == ChallengeKind.beatBestRun) current(state) else Big.larger(current(state) - baseline, Big.ZERO)

    val goalAmount: Big get() = if (kind == ChallengeKind.beatBestRun) target else target - baseline

    // MARK: - Copy

    val title: String
        get() = when (kind) {
            ChallengeKind.bigBangs -> if (goalAmount == Big(1)) "Your first Big Bang" else "Big Bang ${Formatter.count(goalAmount)} times"
            ChallengeKind.beatBestRun -> "Beat your best run"
            ChallengeKind.taps -> "Tap the orb ${Formatter.count(goalAmount)} times"
            ChallengeKind.generators -> "Buy ${Formatter.count(goalAmount)} generators"
            ChallengeKind.dailyRewards -> "Claim ${Formatter.count(goalAmount)} daily rewards"
            ChallengeKind.trueCosmos -> "Collapse a cosmos"
        }

    val detail: String
        get() = when (kind) {
            ChallengeKind.bigBangs -> "Any Big Bang counts, manual or automatic."
            ChallengeKind.beatBestRun -> "Reach ${Formatter.short(target)} ✦ in a single run."
            ChallengeKind.taps -> "Every tap on the Observatory orb counts."
            ChallengeKind.generators -> "Auto-buy counts too."
            ChallengeKind.dailyRewards -> "Come back on different days this week."
            ChallengeKind.trueCosmos -> "Complete a True Cosmos before the week ends."
        }

    val symbol: String
        get() = when (kind) {
            ChallengeKind.bigBangs -> "burst.fill"
            ChallengeKind.beatBestRun -> "chart.line.uptrend.xyaxis"
            ChallengeKind.taps -> "hand.tap.fill"
            ChallengeKind.generators -> "scope"
            ChallengeKind.dailyRewards -> "calendar"
            ChallengeKind.trueCosmos -> "infinity.circle.fill"
        }
}
