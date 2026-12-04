package com.compofelice.cosmica.game.services

import com.compofelice.cosmica.game.GameClock
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * Port of `Services/ShopStats.swift`, counting side only: anonymous per-UTC-day counts of Shop
 * opens / card views / taps / buys / ads, kept [keepDays] days. iOS uploads them to CloudKit;
 * the upload is not ported (the app can read [counts] / [dirtyDays] and send them anywhere).
 */
class ShopStats(private val defaults: KeyValueStore, private val clock: () -> Long = { GameClock.now() }) {
    companion object {
        const val enabledKey: String = "cosmica.shopstats.enabled"
        private const val countsKey: String = "cosmica.shopstats.days.v1"
        private const val dirtyKey: String = "cosmica.shopstats.dirty.v1"
        const val keepDays: Int = 14

        private val json: Json = Json { ignoreUnknownKeys = true }
        private val countsSerializer = MapSerializer(String.serializer(), MapSerializer(String.serializer(), Int.serializer()))
        private val listSerializer = ListSerializer(String.serializer())
        private val dayFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd").withZone(ZoneOffset.UTC)

        /** Strip the iOS product-id prefix (Play ids pass through unchanged). */
        fun key(productId: String): String = productId.replace("com.centricfiber.cosmica.", "")

        /** "yyyy-MM-dd" in UTC. */
        fun day(epochMs: Long): String = dayFormat.format(Instant.ofEpochMilli(epochMs))
    }

    var enabled: Boolean
        get() = defaults.getString(enabledKey)?.toBooleanStrictOrNull() ?: true
        set(value) = defaults.putString(enabledKey, value.toString())

    // MARK: - Events

    fun open() = record("open")
    fun view(card: String) = record("view.$card")
    fun tap(productId: String) = record("tap.${key(productId)}")
    fun buy(productId: String) = record("buy.${key(productId)}")
    fun ad(placement: String) = record("ad.$placement")
    fun reward(placement: String) = record("reward.$placement")

    fun record(event: String, now: Long = clock()) {
        if (!enabled) return
        val d = day(now)
        val all = counts.mapValues { it.value.toMutableMap() }.toMutableMap()
        val dayCounts = all.getOrPut(d) { mutableMapOf() }
        dayCounts[event] = (dayCounts[event] ?: 0) + 1
        counts = all
        dirtyDays = dirtyDays + d
    }

    fun clear() {
        defaults.remove(countsKey)
        defaults.remove(dirtyKey)
    }

    // MARK: - Storage

    var counts: Map<String, Map<String, Int>>
        get() = defaults.getString(countsKey)?.let {
            try { json.decodeFromString(countsSerializer, it) } catch (e: Exception) { null }
        } ?: emptyMap()
        private set(value) = defaults.putString(countsKey, json.encodeToString(countsSerializer, value))

    /** Days with counts not yet uploaded. */
    var dirtyDays: Set<String>
        get() = defaults.getString(dirtyKey)?.let {
            try { json.decodeFromString(listSerializer, it).toSet() } catch (e: Exception) { null }
        } ?: emptySet()
        set(value) = defaults.putString(dirtyKey, json.encodeToString(listSerializer, value.sorted()))

    fun prune(now: Long = clock()) {
        val cutoff = day(now - keepDays.toLong() * 86_400_000L)
        counts = counts.filterKeys { it >= cutoff }
        dirtyDays = dirtyDays.filter { it >= cutoff }.toSet()
    }
}
