@file:Suppress("EnumEntryName")

package com.compofelice.cosmica.game.model

import com.compofelice.cosmica.game.*

/**
 * Port of `Game/Model/SeasonalTrail.swift` (v4.0.4 / v4.0.5): time-limited events matching the
 * store In-App Events. Fixed UTC windows (epoch ms), five goals sized to the player when the game
 * first runs inside the window. Save keys `solstice*` hold whichever trail is running.
 */
enum class TrailStep {
    dailies, taps, bigBangs, generators, weeklies, bestRun;

    val id: String get() = name
    val rawValue: String get() = name

    val symbol: String
        get() = when (this) {
            dailies -> "calendar"
            taps -> "hand.tap.fill"
            bigBangs -> "burst.fill"
            generators -> "scope"
            weeklies -> "star.circle.fill"
            bestRun -> "chart.line.uptrend.xyaxis"
        }

    companion object {
        fun fromRaw(raw: String): TrailStep? = entries.firstOrNull { it.name == raw }
    }
}

data class TrailRGB(val r: Double, val g: Double, val b: Double)

/** How big each goal is (see `SeasonalTrails.make`). */
data class TrailSizes(
    val dailies: Double = 5.0,
    val taps: Double = 2_500.0,
    val bigBangsFirst: Double = 1.0,
    val bigBangsManual: Double = 10.0,
    val bigBangsAuto: Double = 50.0,
    val generatorsManual: Double = 1_000.0,
    val generatorsAuto: Double = 25_000.0,
    val weeklies: Double = 2.0,
    /** The single-run goal: × this the best run so far, min 1e9. */
    val bestRunFactor: Double = 100.0,
)

data class TrailEvent(
    val id: String,
    val title: String,
    val symbol: String,
    val tint: TrailRGB,
    /** Sheet header while the trail is open, and the one-line pitch under it. */
    val openHeadline: String,
    val pitch: String,
    /** Preview header before it opens, e.g. "Coming December 13". */
    val comingHeadline: String,
    /** "runs to January 10." */
    val runsTo: String,
    /** Epoch ms. */
    val start: Long,
    /** Epoch ms. */
    val end: Long,
    val steps: List<TrailStep>,
    val sizes: TrailSizes,
    /** `OrbSkin` raw value and display name of the reward orb. */
    val orbId: String,
    val orbName: String,
) {
    fun isOpen(now: Long): Boolean = now >= start && now < end
}

/** A goal's baseline and target (Swift tuple `(base:, target:)`). */
data class TrailGoal(val base: Big, val target: Big)

object SeasonalTrails {
    const val solsticeId = "solstice_2026"
    const val binaryStarsId = "binary_stars_2027"

    /** 13 Dec 2026 16:00 UTC → 10 Jan 2027 16:00 UTC (In-App Event 6838322984). */
    val solstice = TrailEvent(
        id = solsticeId, title = "Winter Solstice Trail", symbol = "snowflake",
        tint = TrailRGB(r = 0.55, g = 0.85, b = 1.0),
        openHeadline = "The longest night is here",
        pitch = "Five winter goals. Each pays a Big Bang's worth of Cosmic Shards. Finish all five for a Challenge Star and the Frost orb, which can only be earned during the event.",
        comingHeadline = "Coming December 13", runsTo = "runs to January 10.",
        start = epochMs(1_797_177_600.0),
        end = epochMs(1_799_596_800.0),
        steps = listOf(TrailStep.dailies, TrailStep.taps, TrailStep.bigBangs, TrailStep.generators, TrailStep.bestRun),
        sizes = TrailSizes(),
        orbId = "frost", orbName = "Frost",
    )

    /** 15 Jan 2027 08:00 UTC → 15 Feb 2027 07:00 UTC. Twin stars: every goal comes in twos. */
    val binaryStars = TrailEvent(
        id = binaryStarsId, title = "Binary Stars", symbol = "circle.circle.fill",
        tint = TrailRGB(r = 1.0, g = 0.55, b = 0.78),
        openHeadline = "Two stars, one orbit",
        pitch = "Five twin-star goals, each in twos. Each pays a Big Bang's worth of Cosmic Shards. Finish all five for a Challenge Star and the Binary orb, which can only be earned during the event.",
        comingHeadline = "Coming January 15", runsTo = "runs to February 14.",
        start = epochMs(1_800_000_000.0),
        end = epochMs(1_802_674_800.0),
        steps = listOf(TrailStep.dailies, TrailStep.taps, TrailStep.weeklies, TrailStep.bigBangs, TrailStep.bestRun),
        sizes = TrailSizes(dailies = 7.0, taps = 2_000.0, bigBangsFirst = 2.0, bigBangsManual = 20.0, bigBangsAuto = 100.0,
                           generatorsManual = 2_000.0, generatorsAuto = 50_000.0, weeklies = 2.0, bestRunFactor = 100.0),
        orbId = "binary", orbName = "Binary",
    )

    val all: List<TrailEvent> = listOf(solstice, binaryStars)

    fun event(id: String): TrailEvent? = all.firstOrNull { it.id == id }
    fun open(now: Long): TrailEvent? = all.firstOrNull { it.isOpen(now) }
    /** The next trail that hasn't started yet. */
    fun upcoming(now: Long): TrailEvent? = all.filter { it.start > now }.minByOrNull { it.start }
    /** What the Observatory banner shows: the open trail, else a preview of the next one. */
    fun featured(now: Long): TrailEvent? = open(now) ?: upcoming(now)

    // Shards per claimed goal, in Big Bangs.
    const val shardsPerStepBigBangs: Double = 1.0
    const val shardsPerStepFloor: Double = 50.0

    /** The never-reset counter a goal reads. */
    fun current(step: TrailStep, s: GameState): Big = when (step) {
        TrailStep.dailies -> Big(s.totalDailyClaims)
        TrailStep.taps -> Big(s.totalTaps)
        TrailStep.bigBangs -> Big(s.totalBigBangs)
        TrailStep.generators -> Big(s.totalGeneratorsBought)
        TrailStep.weeklies -> Big(s.challengeStars)
        TrailStep.bestRun -> s.lifetimeStardust
    }

    /** (baseline, target) for each of the event's goals, sized to this player now. */
    fun make(ev: TrailEvent, s: GameState): Map<TrailStep, TrailGoal> {
        val z = ev.sizes
        val out = LinkedHashMap<TrailStep, TrailGoal>()
        for (step in ev.steps) {
            if (step == TrailStep.bestRun) {
                out[step] = TrailGoal(Big.ZERO, Big.larger(Big(1e9), s.bestRunSoFar * z.bestRunFactor))
                continue
            }
            val base = current(step, s)
            val amount: Double = when (step) {
                TrailStep.dailies -> z.dailies
                TrailStep.taps -> z.taps
                TrailStep.weeklies -> z.weeklies
                TrailStep.generators ->
                    if (s.autoBuyEnabled.values.contains(true)) z.generatorsAuto else z.generatorsManual
                TrailStep.bigBangs -> {
                    val never = s.totalBigBangs == 0L && s.prestigeCount == 0 && s.cosmosCount == 0
                    if (never) z.bigBangsFirst else (if (s.autoBigBangEnabled) z.bigBangsAuto else z.bigBangsManual)
                }
                TrailStep.bestRun -> 0.0
            }
            // Integer counters: add in Double (exact below 2^53). `base + Big(amount)` goes through
            // Big's base-10 mantissa and can land a hair above the counter.
            out[step] = TrailGoal(base, Big(base.double + amount))
        }
        return out
    }

    /** Has the running trail's goal been reached? Counter goals allow half a unit of slack. */
    fun reached(step: TrailStep, s: GameState): Boolean {
        val cur = current(step, s)
        val goal = target(step, s)
        if (step == TrailStep.bestRun) return cur >= goal
        return cur.double >= goal.double - 0.5
    }

    // MARK: - Reading a save (the running trail)

    fun target(step: TrailStep, s: GameState): Big = s.solsticeTargets[step.rawValue] ?: Big.ZERO
    fun baseline(step: TrailStep, s: GameState): Big = s.solsticeBaselines[step.rawValue] ?: Big.ZERO
    fun isMet(step: TrailStep, s: GameState): Boolean = s.solsticeMet.contains(step.rawValue)
    fun isClaimed(step: TrailStep, s: GameState): Boolean = s.solsticeClaimed.contains(step.rawValue)

    fun goalAmount(step: TrailStep, s: GameState): Big =
        if (step == TrailStep.bestRun) target(step, s) else target(step, s) - baseline(step, s)

    fun doneAmount(step: TrailStep, s: GameState): Big {
        if (isMet(step, s)) return goalAmount(step, s)
        return if (step == TrailStep.bestRun) current(step, s)
        else Big.larger(current(step, s) - baseline(step, s), Big.ZERO)
    }

    /** 0…1. The single-run goal is on a log scale. */
    fun progress(step: TrailStep, s: GameState): Double {
        if (isMet(step, s)) return 1.0
        if (step == TrailStep.bestRun) {
            val cur = Big.larger(current(step, s), Big.ONE)
            val goal = Big.larger(target(step, s), Big(10))
            return minOf(1.0, maxOf(0.0, cur.log10Value / goal.log10Value))
        }
        val span = goalAmount(step, s)
        if (span <= 0) return 1.0
        return minOf(1.0, maxOf(0.0, (doneAmount(step, s) / span).double))
    }

    fun claimedCount(ev: TrailEvent, s: GameState): Int = ev.steps.count { isClaimed(it, s) }

    // MARK: - Copy

    fun title(step: TrailStep, s: GameState): String {
        val n = goalAmount(step, s)
        return when (step) {
            TrailStep.dailies -> "Claim ${Formatter.count(n)} daily rewards"
            TrailStep.taps -> "Tap the orb ${Formatter.count(n)} times"
            TrailStep.bigBangs -> if (n == Big(1)) "Your first Big Bang" else "Big Bang ${Formatter.count(n)} times"
            TrailStep.generators -> "Buy ${Formatter.count(n)} generators"
            TrailStep.weeklies -> "Complete ${Formatter.count(n)} Weekly Challenges"
            TrailStep.bestRun -> "Reach ${Formatter.short(n)} ✦ in one run"
        }
    }

    /** Preview line before the trail opens (sizes not set yet). */
    fun previewTitle(step: TrailStep, ev: TrailEvent): String {
        val z = ev.sizes
        return when (step) {
            TrailStep.dailies -> "Claim daily rewards on ${z.dailies.toInt()} days"
            TrailStep.taps -> "Tap the orb ${Formatter.count(z.taps)} times"
            TrailStep.bigBangs -> "Big Bang, sized to how you play"
            TrailStep.generators -> "Buy generators, sized to how you play"
            TrailStep.weeklies -> "Complete ${z.weeklies.toInt()} Weekly Challenges"
            TrailStep.bestRun -> "Beat your best run by ×${z.bestRunFactor.toInt()}"
        }
    }
}
