package com.compofelice.cosmica.game.model

import com.compofelice.cosmica.game.Big
import com.compofelice.cosmica.game.engine.CostCurve
import kotlinx.serialization.Serializable

/**
 * Port of `Game/Model/Generator.swift`. A Stardust-producing generator, owned in stacks.
 * `count` and `specialization` are mutable (they live in `GameState.generators`).
 * `count` is a Long (Swift Int is 64-bit).
 */
@Serializable
data class Generator(
    val id: String,
    val name: String,
    val index: Int,
    val baseCost: Double,
    /** Stardust per second per unit owned. */
    val baseRate: Double,
    /** Geometric growth factor (~1.07–1.19). */
    val costGrowth: Double,
    /** SF Symbol name on iOS. */
    val symbol: String,
    var count: Long = 0,
    /** The id of the chosen `GeneratorSpecialization`, or null if not yet specialized. */
    var specialization: String? = null,
) {
    /** v3.3 — Overcharged doubles the price, Thrifty halves it. */
    val costMultiplier: Double get() = specializationDetail?.costMultiplier ?: 1.0

    /** v4.0 — `Big`: a generator owned thousands of times costs more than a Double holds. */
    val nextCost: Big get() = CostCurve.cost(baseCost, costGrowth, count) * costMultiplier

    fun bulkCost(amount: Int): Big =
        CostCurve.bulkCost(baseCost, costGrowth, count, amount) * costMultiplier

    fun maxAffordable(budget: Big): Int =
        CostCurve.maxAffordable(baseCost, costGrowth, count, budget / costMultiplier)

    // MARK: - Specialization

    val specializationDetail: GeneratorSpecialization?
        get() {
            val sid = specialization ?: return null
            return GeneratorSpecCatalog.spec(sid)
        }

    /** True when the player can commit this generator to a specialization right now. */
    val isSpecializable: Boolean
        get() = count >= GeneratorSpecCatalog.ownershipRequirement && specialization == null

    /** Multiplier on this generator's own output from its specialization (1.0 if none). */
    fun specializationMultiplier(offline: Boolean = false): Double {
        val spec = specializationDetail ?: return 1.0
        return if (offline) spec.offlineMultiplier else spec.onlineMultiplier
    }

    /** Bonus this generator gives every other generator (Resonant). */
    val resonance: Double get() = specializationDetail?.resonance ?: 0.0

    // MARK: - Rate

    /** Per-unit rate after applying purchased upgrades and any specialization. Swift: `unitRate(with:offline:)`. */
    fun unitRate(upgrades: List<Upgrade>, offline: Boolean = false): Double {
        val upgradeMult = upgrades
            .filter { it.purchased && it.targetGeneratorId == id }
            .fold(1.0) { acc, u -> acc * u.multiplier }
        return baseRate * upgradeMult * specializationMultiplier(offline)
    }

    /** Total contribution per second from this generator (all units). Swift: `ratePerSecond(with:offline:)`. */
    fun ratePerSecond(upgrades: List<Upgrade>, offline: Boolean = false): Double =
        unitRate(upgrades, offline) * count.toDouble()
}

/** Port of `Game/Model/Upgrade.swift`. */
@Serializable
data class Upgrade(
    val id: String,
    val name: String,
    val cost: Double,
    val multiplier: Double,
    /** Generator this upgrade buffs. Empty string means global (applies to all generators). */
    val targetGeneratorId: String,
    /** Owned count of the target generator required before this upgrade is purchasable. */
    val unlockOwnedCount: Int,
    var purchased: Boolean = false,
) {
    val isGlobal: Boolean get() = targetGeneratorId.isEmpty()

    /** Whether the upgrade is visible/affordable in the shop given current state. */
    fun isUnlocked(generators: List<Generator>): Boolean {
        if (isGlobal) return true
        val g = generators.firstOrNull { it.id == targetGeneratorId } ?: return false
        return g.count >= unlockOwnedCount
    }
}
