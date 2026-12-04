package com.compofelice.cosmica.game

import kotlin.math.abs
import kotlin.math.roundToLong
import kotlin.math.truncate

/**
 * Wall clock for the game (epoch milliseconds). Swift reads `Date()` inside `GameState`'s computed
 * properties (boost timers, the active event, the automation trial); the Kotlin port reads this
 * instead, so tests can pin time with [nowProvider].
 */
object GameClock {
    @Volatile
    var nowProvider: () -> Long = { System.currentTimeMillis() }

    fun now(): Long = nowProvider()
}

/** Swift `Double.rounded()`: to nearest, ties away from zero (kotlin.math.round is ties-to-even). */
fun swiftRounded(x: Double): Double {
    if (!x.isFinite()) return x
    val t = truncate(x)
    val frac = abs(x - t)
    return when {
        frac > 0.5 -> t + (if (x > 0) 1.0 else -1.0)
        frac == 0.5 -> t + (if (x > 0) 1.0 else -1.0)
        else -> t
    }
}

/** Seconds (Swift `TimeInterval`) to whole milliseconds. */
fun secondsToMs(seconds: Double): Long = (seconds * 1000.0).roundToLong()

/** Milliseconds between two instants as seconds (Swift `a.timeIntervalSince(b)`). */
fun secondsBetween(a: Long, b: Long): Double = (a - b) / 1000.0

/** Epoch milliseconds as epoch seconds (Swift `timeIntervalSince1970`). */
fun epochSeconds(ms: Long): Double = ms / 1000.0

/** Epoch seconds (Swift `Date(timeIntervalSince1970:)`) as epoch milliseconds. */
fun epochMs(seconds: Double): Long = secondsToMs(seconds)
