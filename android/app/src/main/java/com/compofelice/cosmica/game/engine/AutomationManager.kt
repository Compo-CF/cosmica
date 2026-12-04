package com.compofelice.cosmica.game.engine

import com.compofelice.cosmica.game.*
import com.compofelice.cosmica.game.content.CosmicTree

/**
 * Port of `Services/AutomationManager.swift` (v3.0): answers "should automation be running right
 * now?" and runs the auto-buy / auto-Big-Bang / auto-tree steps from the engine tick.
 *
 * Active when Automation Core is owned ([automationCoreOwned], pushed in through
 * `GameEngine.applyEntitlements`) OR the rewarded-ad trial (`GameState.automationTrialExpiresAt`)
 * is running. Owned by the engine: `engine.automation`.
 */
class AutomationManager internal constructor(private val engine: GameEngine) {
    /** Billing is the source of truth; set via `GameEngine.applyEntitlements`. */
    var automationCoreOwned: Boolean = false
        internal set

    /** True when any Automation feature should be running. */
    val isActive: Boolean get() = automationCoreOwned || trialActive

    /** True while the rewarded-ad trial hasn't expired. */
    val trialActive: Boolean get() = engine.state.automationTrialActive

    /** Seconds remaining on the trial. Zero if no trial or expired. */
    val trialRemaining: Double
        get() {
            val exp = engine.state.automationTrialExpiresAt ?: return 0.0
            return maxOf(0.0, secondsBetween(exp, engine.clock()))
        }

    /** Grant N hours of trial, extending from max(now, existing expiry). */
    fun grantTrial(hours: Double) {
        engine.grantAutomationTrial(hours)
    }

    // MARK: - Phase 2: auto-buy step

    /**
     * Called every tick. Buys ONE cheapest-eligible generator per call, capped at 50% of current
     * stardust. Eligible: previous generator owned (or it's the first), toggled on, and its cluster
     * unlocked on the Cosmic Tree.
     */
    fun autoBuyStep() {
        if (!isActive || engine.state.inRift(RiftCatalog.loneHandId)) return   // v4.0 Lone Hand
        val state = engine.state
        val budgetCap = state.stardust * 0.5
        if (!(budgetCap > 0)) return

        var bestId: String? = null
        var bestCost: Big? = null
        for ((i, gen) in state.generators.withIndex()) {
            val unlocked = (i == 0) || (state.generators[i - 1].count >= 1)
            if (!unlocked) continue
            if (state.autoBuyEnabled[gen.id] != true) continue
            if (!CosmicTree.isGeneratorAutoBuyUnlocked(gen.index, state.cosmicSkillLevels)) continue
            val cost = gen.nextCost
            if (!(cost <= budgetCap)) continue
            val bc = bestCost
            if (bc == null || cost < bc) {
                bestId = gen.id
                bestCost = cost
            }
        }
        val hit = bestId
        if (hit != null) {
            engine.buy(hit, 1)
        }
    }

    // MARK: - Phase 3: auto-Big-Bang step

    /** Auto-fire cadence limit, seconds. */
    private val autoBigBangMinInterval: Double = 30.0

    /** Fires `engine.autoBigBang()` when the shard reward crosses the player's threshold (max once / 30 s). */
    fun autoBigBangStep() {
        if (!isActive || engine.state.inRift(RiftCatalog.loneHandId)) return
        if (!engine.state.autoBigBangEnabled) return
        // v3.1 — "Hold until Absolute": releases itself after ascending.
        if (engine.state.autoBigBangHoldForAbsolute) {
            if (!engine.state.hasAbsoluteAscended) return
            engine.setAutoBigBangHoldForAbsolute(false)
        }
        if (!engine.canPrestige) return
        if (!(engine.availableShards >= engine.state.autoBigBangThreshold)) return
        val last = engine.state.lastAutoBangAt
        if (last != null && secondsBetween(engine.clock(), last) < autoBigBangMinInterval) {
            return
        }
        engine.autoBigBang()
    }

    // MARK: - Phase 4: auto-buy Cosmic Tree upgrades

    /** Reserve (shards) the player keeps for their own planning. */
    private val autoTreeReserve: Double = 100.0

    /**
     * Spend freshly-earned shards on the tree after every Big Bang: cheapest regular level
     * (no Stellar ranks, no Autonomy nodes) that keeps the balance at or above the reserve.
     */
    fun autoBuyCosmicTreeStep() {
        if (!isActive || !engine.state.autoBuyCosmicTreeEnabled ||
            engine.state.inRift(RiftCatalog.loneHandId)) return

        var safety = 0
        while (safety < 100) {   // hard iteration cap
            safety += 1
            val candidates = CosmicTree.skills
                .filter { !it.id.startsWith("autonomy_") }
                .mapNotNull { skill ->
                    val lvl = engine.state.cosmicSkillLevels[skill.id] ?: 0
                    if (lvl < skill.maxLevel) Pair(skill.id, skill.cost(lvl)) else null
                }
                .filter { engine.state.cosmicShards - it.second >= autoTreeReserve }
                .sortedWith { a, b -> a.second.compareTo(b.second) }
            val hit = candidates.firstOrNull() ?: return
            if (!engine.buyCosmicSkill(hit.first)) return
        }
    }
}
