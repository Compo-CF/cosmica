package com.compofelice.cosmica.game.services

/**
 * The small preference store the pure services need (iOS used `UserDefaults`). The app backs it
 * with SharedPreferences; tests use [InMemoryKeyValueStore].
 */
interface KeyValueStore {
    fun getString(key: String): String?
    fun putString(key: String, value: String)
    fun remove(key: String)

    fun getDouble(key: String): Double? = getString(key)?.toDoubleOrNull()
    fun putDouble(key: String, value: Double) = putString(key, value.toString())
    fun getLong(key: String): Long? = getString(key)?.toLongOrNull()
    fun putLong(key: String, value: Long) = putString(key, value.toString())
}

class InMemoryKeyValueStore : KeyValueStore {
    private val map: MutableMap<String, String> = mutableMapOf()
    override fun getString(key: String): String? = map[key]
    override fun putString(key: String, value: String) { map[key] = value }
    override fun remove(key: String) { map.remove(key) }
    val keys: Set<String> get() = map.keys.toSet()
}
