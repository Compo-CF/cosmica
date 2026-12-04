package com.compofelice.cosmica.game.model

import com.compofelice.cosmica.game.epochSeconds
import com.compofelice.cosmica.game.secondsBetween

/**
 * Port of `Game/Model/CosmicEvent.swift`. A short buff window; only one runs at a time.
 * `duration` is seconds.
 */
data class CosmicEvent(
    val id: String,
    val name: String,
    val detail: String,
    val symbol: String,
    val duration: Double,
    val effect: CosmicEventEffect,
)

/** What an event boosts. Swift enum cases → subclasses (`.stardustPerSecond(multiplier:)` → `StardustPerSecond`). */
sealed class CosmicEventEffect {
    /** A flat multiplier on stardustPerSecond for the window's duration. */
    data class StardustPerSecond(val multiplier: Double) : CosmicEventEffect()
    /** A flat multiplier on tap value. */
    data class TapValue(val multiplier: Double) : CosmicEventEffect()
    /** A flat multiplier on the Cosmic Shard yield of the next Big Bang while active. */
    data class BigBangYield(val multiplier: Double) : CosmicEventEffect()
    /** A flat multiplier on any `grantShards` call while active. */
    data class ShardGrantMultiplier(val multiplier: Double) : CosmicEventEffect()
}

object CosmicEventCatalog {
    val events: List<CosmicEvent> = listOf(
        CosmicEvent(id = "supernova",   name = "Supernova",     detail = "2× Stardust per second",              symbol = "sparkles",                duration = 300.0, effect = CosmicEventEffect.StardustPerSecond(2.0)),
        CosmicEvent(id = "meteor",      name = "Meteor Shower", detail = "3× tap value",                        symbol = "sparkle.magnifyingglass", duration = 180.0, effect = CosmicEventEffect.TapValue(3.0)),
        CosmicEvent(id = "gravity",     name = "Gravity Well",  detail = "1.5× ✦/s and 1.5× taps",              symbol = "circle.hexagongrid.fill", duration = 240.0, effect = CosmicEventEffect.StardustPerSecond(1.5)),
        CosmicEvent(id = "wormhole",    name = "Wormhole",      detail = "2× Cosmic Shards from any source",    symbol = "tornado",                 duration = 300.0, effect = CosmicEventEffect.ShardGrantMultiplier(2.0)),
        CosmicEvent(id = "big_bang",    name = "Big Bang Echo", detail = "+50% Cosmic Shards on next Big Bang", symbol = "burst.fill",              duration = 600.0, effect = CosmicEventEffect.BigBangYield(1.5)),
    )

    fun event(id: String): CosmicEvent? = events.firstOrNull { it.id == id }
}

/** Pure functions for event scheduling. Times are epoch milliseconds; durations seconds. */
object CosmicEventScheduler {
    /** Minimum wait (seconds) between events after one ends. */
    const val cooldown: Double = 15.0 * 60

    /** Extra jitter (seconds) on top of the cooldown. */
    const val maxJitter: Double = 30.0 * 60

    fun canRoll(now: Long, lastEventEnd: Long?): Boolean {
        val last = lastEventEnd ?: return true
        return secondsBetween(now, last) >= cooldown
    }

    /** Pick an event deterministically from `now` (one bucket per minute). */
    fun rollEvent(now: Long): CosmicEvent {
        val events = CosmicEventCatalog.events
        val bucket = epochSeconds(now).toLong() / 60
        val n = events.size.toLong()
        val idx = (((bucket % n) + n) % n).toInt()
        return events[idx]
    }

    fun stardustPerSecondMultiplier(active: CosmicEvent?): Double {
        val e = active?.effect ?: return 1.0
        return if (e is CosmicEventEffect.StardustPerSecond) e.multiplier else 1.0
    }

    fun tapMultiplier(active: CosmicEvent?): Double {
        val e = active?.effect ?: return 1.0
        return if (e is CosmicEventEffect.TapValue) e.multiplier else 1.0
    }

    fun shardGrantMultiplier(active: CosmicEvent?): Double {
        val e = active?.effect ?: return 1.0
        return if (e is CosmicEventEffect.ShardGrantMultiplier) e.multiplier else 1.0
    }

    fun bigBangYieldMultiplier(active: CosmicEvent?): Double {
        val e = active?.effect ?: return 1.0
        return if (e is CosmicEventEffect.BigBangYield) e.multiplier else 1.0
    }
}
