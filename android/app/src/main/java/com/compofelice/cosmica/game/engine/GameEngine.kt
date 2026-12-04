package com.compofelice.cosmica.game.engine

import com.compofelice.cosmica.game.*
import com.compofelice.cosmica.game.content.*
import com.compofelice.cosmica.game.model.*
import com.compofelice.cosmica.game.services.Persistence
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.pow

/**
 * Port of `Game/Engine/GameEngine.swift`: the single source of truth for the running game.
 *
 * Plain Kotlin: no Android imports and no timer. Drive it with [tick] (or [tickFromClock]) from a
 * coroutine (see `GameSession.runTickLoop`). Every mutation bumps [version]; Compose can collect it
 * and re-read [state]. Times are epoch ms from [clock]; durations are seconds (Swift TimeInterval).
 *
 * `GameState`'s computed properties (boost timers, active event, trial) read [GameClock.now]; the
 * default [clock] delegates to it, so tests pin time with `GameClock.nowProvider`.
 */
class GameEngine(
    state: GameState,
    private val persistence: Persistence?,
    val clock: () -> Long = { GameClock.now() },
) {
    private val _version = MutableStateFlow(0L)
    /** Bumped after every mutation and tick. Collect it to recompose. */
    val version: StateFlow<Long> = _version.asStateFlow()

    /** Replace the whole save (iCloud/cloud adopt). Setting it notifies observers. */
    var state: GameState = state
        set(value) {
            field = value
            changed()
        }

    /** Side effects (sounds, analytics, review prompts). */
    var hooks: EngineHooks = NoEngineHooks

    /** v3.0 automation (auto-buy, auto-Big-Bang, auto-tree). */
    val automation: AutomationManager = AutomationManager(this)

    /** Time zone for the calendar-day rules (daily reward, free warp). Swift: `Calendar.current`. */
    var zone: ZoneId = ZoneId.systemDefault()

    private var lastTickAt: Long = clock()
    /** True between [start] and [stop]; [tickFromClock] is a no-op while stopped. */
    var running: Boolean = false
        private set

    private fun changed() {
        _version.value = _version.value + 1
    }

    /** Bump [version] after mutating [state] directly from outside (tests, dev tools). */
    fun notifyChanged() = changed()

    // MARK: - Entitlements (pushed in by billing)

    /** Supporter Pack owned (golden orb, badge). UI reads it. */
    var supporterOwned: Boolean = false
        private set
    /** Ultimate Bundle or Deluxe Upgrade owned (Singularity orb). UI reads it. */
    var premiumOwned: Boolean = false
        private set
    val removeAdsOwned: Boolean get() = state.removeAdsOwned
    val automationCoreOwned: Boolean get() = automation.automationCoreOwned

    /**
     * Copy billing's non-consumable entitlements in. Call before [GameSession.launch]'s offline
     * settle (the Doubler changes the offline rate) and again whenever billing reports a change.
     * Saves when the Doubler flips (iOS `onChange(of: iap.doublerOwned)`).
     */
    fun applyEntitlements(
        removeAds: Boolean,
        automationCore: Boolean,
        doubler: Boolean,
        supporter: Boolean,
        premium: Boolean,
    ) {
        state.removeAdsOwned = removeAds
        automation.automationCoreOwned = automationCore
        supporterOwned = supporter
        premiumOwned = premium
        val doublerChanged = state.doublerOwned != doubler
        state.doublerOwned = doubler
        if (doublerChanged) save() else changed()
    }

    // MARK: - Consumables (pushed in by billing)

    /** Shards Small / Large / Huge. Returns the shards granted (before the event multiplier). */
    fun grantShardPack(pack: ShardPack): Big {
        val amount = shardPackAmount(pack.base, pack.bigBangs)
        grantShards(amount)
        return amount
    }

    /** Time Warp 8h / 24h. */
    fun grantTimeWarp(hours: Double): Big = applyTimeWarp(hours)

    /** Offline Catch-Up (7 days) IAP. */
    fun grantOfflineCatchUp(): OfflineAccrual.Result = applyOfflineCatchUp(iapCatchUpCap)

    /**
     * Grant a consumable by its Play product id (`store.ProductId.id`). Returns true when the id
     * is a known consumable (tips grant nothing and return true). `quantity` repeats the grant.
     */
    fun grantConsumable(productId: String, quantity: Int = 1): Boolean {
        val n = maxOf(1, quantity)
        val known = when (productId) {
            "boost_2x_24hr", "offline_7day", "shards_pack_small", "shards_pack_large", "shards_pack_huge",
            "timewarp_8h", "timewarp_24h", "tip_small", "tip_medium", "tip_large" -> true
            else -> false
        }
        if (!known) return false
        repeat(n) {
            when (productId) {
                "boost_2x_24hr" -> grantPaidBoost(24.0 * 3600)   // v4.0.3 — own 3x timer
                "offline_7day" -> grantOfflineCatchUp()
                "shards_pack_small" -> grantShardPack(smallShardPack)
                "shards_pack_large" -> grantShardPack(largeShardPack)
                "shards_pack_huge" -> grantShardPack(hugeShardPack)
                "timewarp_8h" -> grantTimeWarp(8.0)
                "timewarp_24h" -> grantTimeWarp(24.0)
                else -> Unit   // tips: thank-you only
            }
        }
        return true
    }

    // MARK: - Loop

    /** Swift `start()` minus the timer: resets the tick clock and refreshes challenge / trail. */
    fun start() {
        lastTickAt = clock()
        running = true
        refreshChallenge(lastTickAt)
        refreshTrail(lastTickAt)
        changed()
    }

    fun stop() {
        running = false
    }

    /** One timer tick using the wall clock since the previous one (no-op while stopped). */
    fun tickFromClock() {
        if (!running) return
        val now = clock()
        val dt = secondsBetween(now, lastTickAt)
        lastTickAt = now
        tick(dt, now)
    }

    /** Swift `tickFromTimer()` with an explicit step: earn `dtSeconds` of production and run every check. */
    fun tick(dtSeconds: Double, now: Long = clock()) {
        if (!(dtSeconds > 0)) return
        // Retire expired events, roll a new one if the cooldown has passed.
        updateCosmicEvent(now)
        // v3.2 — start the new week's challenge if the week turned over.
        refreshChallenge(now)
        // v4.0.4/4.0.5 — Seasonal Trails.
        refreshTrail(now)

        addStardust(state.stardustPerSecond * dtSeconds)

        checkAbsoluteAscension()
        checkAchievements()
        checkChallenge()

        automation.autoBuyStep()
        automation.autoBigBangStep()
        // v4.0 — Omniverse autopilots.
        omniverseAutomationStep(now)
        changed()
    }

    // MARK: - Achievements (v2.0)

    /** Achievements newly unlocked (appended on each check). UI may read and [clearRecentAchievementUnlocks]. */
    val recentAchievementUnlocks: MutableList<Achievement> = mutableListOf()

    fun clearRecentAchievementUnlocks() {
        recentAchievementUnlocks.clear()
        changed()
    }

    private fun checkAchievements() {
        val unlocked = state.unlockedAchievementIds
        val newly = AchievementCatalog.newlyMet(state, unlocked)
        if (newly.isEmpty()) return
        for (a in newly) {
            state.unlockedAchievementIds.add(a.id)
        }
        recentAchievementUnlocks.addAll(newly)
        save()
        hooks.onAchievementsUnlocked(newly)
    }

    // MARK: - Absolute Ascension (v1.3)

    /** Transient: true when the player first crosses Absolute, until [acknowledgeAscension]. */
    var showAbsoluteCelebration: Boolean = false
        private set

    private fun checkAbsoluteAscension() {
        checkOmniverseDoor()   // v4.0 — every path that adds Stardust comes through here
        if (state.absoluteAscendedAt != null) return
        if (!(state.lifetimeStardust >= Tier.absolute.threshold)) return
        state.absoluteAscendedAt = clock()
        state.cosmicShards = state.cosmicShards + absoluteAscensionShardBonus.toDouble()
        state.lifetimeCosmicShards = state.lifetimeCosmicShards + absoluteAscensionShardBonus.toDouble()
        showAbsoluteCelebration = true
        save()
        hooks.onAbsoluteAscension()
    }

    /** Called by the celebration sheet on dismiss. */
    fun acknowledgeAscension() {
        state.absoluteCelebrationShown = true
        showAbsoluteCelebration = false
        save()
    }

    // MARK: - Manual tap

    fun manualTap(): Big {
        val v = state.tapValue
        addStardust(v)
        state.totalTaps += 1
        changed()
        return v
    }

    // MARK: - Stardust gains

    /** Every Stardust gain goes through here (tick, tap, offline, Time Warp, daily reward). */
    private fun addStardust(amount: Big) {
        if (!(amount > 0)) return
        state.stardust = state.stardust + amount
        state.lifetimeStardust = state.lifetimeStardust + amount
    }

    // MARK: - Purchases

    fun buy(generatorId: String, amount: Int = 1): Boolean {
        if (!(amount > 0)) return false
        val idx = state.generators.indexOfFirst { it.id == generatorId }
        if (idx < 0) return false
        val gen = state.generators[idx]
        val total = gen.bulkCost(amount)
        if (!(state.stardust >= total)) return false
        state.stardust = state.stardust - total
        state.generators[idx].count += amount.toLong()
        state.totalGeneratorsBought += amount.toDouble()
        save()
        return true
    }

    fun buyMaxAffordable(generatorId: String): Int {
        val idx = state.generators.indexOfFirst { it.id == generatorId }
        if (idx < 0) return 0
        val gen = state.generators[idx]
        val n = gen.maxAffordable(state.stardust)
        if (!(n > 0)) return 0
        buy(generatorId, n)
        return n
    }

    fun buyUpgrade(id: String): Boolean {
        val idx = state.upgrades.indexOfFirst { it.id == id }
        if (idx < 0) return false
        val up = state.upgrades[idx]
        if (up.purchased || !up.isUnlocked(state.generators) || !(state.stardust >= up.cost)) return false
        state.stardust = state.stardust - up.cost
        state.upgrades[idx].purchased = true
        save()
        return true
    }

    // MARK: - Prestige

    val availableShards: Big
        get() {
            val base: Big = PrestigeCalculator.shardsEarned(state.lifetimeStardust, bigBangUnlockAt)
            val treeMult: Big = CosmicTree.bigBangYieldMultiplier(state.cosmicSkillLevels)
            val eventMult: Double = CosmicEventScheduler.bigBangYieldMultiplier(state.activeEvent)
            val wonderMult: Big = state.voidBigBangMultiplier * state.wonderBigBangYieldMultiplier   // v3.4 Spark Furnace
            val raw = PrestigeCalculator.kindled(
                base * treeMult * wonderMult * eventMult,
                state.lifetimeCosmicShards,
                state.cosmosCount,
            )
            if (!(raw > 0)) return Big.ZERO
            return raw.floored
        }

    /** v3.3 — Big Bangs pay x3 until enough shards for the whole tree (first cosmos only). */
    val kindlingActive: Boolean
        get() = PrestigeCalculator.kindlingActive(state.lifetimeCosmicShards, state.cosmosCount)

    val canPrestige: Boolean get() = availableShards > 0

    /** v3.0.4 — lifetime stardust this run needs before Big Bang unlocks. */
    val bigBangUnlockAt: Double
        get() = PrestigeCalculator.unlockFloor(state.prestigeCount, state.cosmosCount)

    fun bigBang(): Big = bigBangInternal(auto = false)

    private fun bigBangInternal(auto: Boolean): Big {
        val shards = availableShards
        if (!(shards > 0)) return Big.ZERO
        // v3.2 — latch a single-run challenge and record the run before it resets.
        checkChallenge()
        state.bestRunStardust = state.bestRunSoFar
        state.cosmosBestRun = state.cosmosBestSoFar   // v3.4.1 Cosmos Goal
        state.omniverseBestRun = state.omniverseBestSoFar   // v4.0
        state.cosmicShards = state.cosmicShards + shards
        state.lifetimeCosmicShards = state.lifetimeCosmicShards + shards
        state.prestigeCount += 1
        state.totalBigBangs += 1
        state.lastBigBangShards = shards
        state.stardust = CosmicTree.startingStardust(state.cosmicSkillLevels)
        state.lifetimeStardust = Big.ZERO
        // Reset generators/upgrades (also resets specialization).
        state.generators = GameContent.defaultGenerators.toMutableList()
        state.upgrades = GameContent.defaultUpgrades.toMutableList()
        state.lastSeen = clock()
        save()
        // v3.0 Phase 4 — after the shard grant, let auto-tree-buy sweep.
        automation.autoBuyCosmicTreeStep()
        hooks.onBigBang(shards, auto)
        return shards
    }

    // MARK: - True Cosmos (v1.4 meta-prestige)

    /** Reality Fragments a True Cosmos would pay right now. */
    val availableFragments: Big
        get() {
            val base: Big = CosmosCalculator.fragmentsEarned(state.cosmicShards)
            val rift = RiftCatalog.silentVoidRewardPerTier.pow(state.riftTier(RiftCatalog.silentVoidId).toDouble())   // v4.0
            return (base * state.voidFragmentMultiplier * (state.wonderFragmentMultiplier * rift)).floored
        }

    val canTrueCosmos: Boolean
        get() = state.hasAbsoluteAscended && availableFragments > 0 && cosmosGoalMet

    /** v3.4.1 — lifetime Stardust one run in this cosmos must reach first. */
    val cosmosGoal: Big get() = CosmosCalculator.goal(state.cosmosSinceOmniverse)
    val cosmosGoalMet: Boolean get() = state.cosmosBestSoFar >= cosmosGoal

    fun trueCosmos(): Big = trueCosmosInternal(auto = false)

    private fun trueCosmosInternal(auto: Boolean): Big {
        val fragments = availableFragments
        if (!(fragments > 0) || !canTrueCosmos) return Big.ZERO
        checkChallenge()
        state.bestRunStardust = state.bestRunSoFar
        state.omniverseBestRun = state.omniverseBestSoFar   // v4.0
        state.realityFragments = state.realityFragments + fragments
        state.lifetimeRealityFragments = state.lifetimeRealityFragments + fragments
        state.cosmosCount += 1
        state.cosmosSinceOmniverse += 1   // v4.0

        // v3.4 Null Seed — a share of the shards survives.
        val carried = (state.cosmicShards * state.voidShardCarryFraction).floored
        resetCosmos()
        if (carried > 0) state.cosmicShards = carried

        state.lastSeen = clock()
        save()
        hooks.onTrueCosmos(fragments, auto)
        return fragments
    }

    /** Everything a True Cosmos (and a Multiverse Collapse) resets. */
    private fun resetCosmos() {
        state.stardust = Big.ZERO
        state.lifetimeStardust = Big.ZERO
        state.cosmicShards = Big.ZERO
        state.prestigeCount = 0
        state.cosmosBestRun = Big.ZERO     // v3.4.1 — a new cosmos, a new goal
        state.generators = GameContent.defaultGenerators.toMutableList()
        state.upgrades = GameContent.defaultUpgrades.toMutableList()
        // v3.0 — Autonomy branch keys survive True Cosmos.
        state.cosmicSkillLevels = state.cosmicSkillLevels.filterKeys { it.startsWith("autonomy_") }.toMutableMap()
    }

    // MARK: - Multiverse Collapse (v3.4)

    val availableSparks: Big
        get() {
            val rift = RiftCatalog.silentVoidRewardPerTier.pow(state.riftTier(RiftCatalog.silentVoidId).toDouble())   // v4.0
            return (MultiverseCalculator.sparksEarned(state.realityFragments) * rift).floored
        }

    val multiverseUnlocked: Boolean get() = state.cosmosCount >= MultiverseCalculator.cosmosRequired
    val canCollapseMultiverse: Boolean get() = multiverseUnlocked && availableSparks > 0

    fun multiverseCollapse(): Big = multiverseCollapseInternal(auto = false)

    private fun multiverseCollapseInternal(auto: Boolean): Big {
        val sparks = availableSparks
        if (!canCollapseMultiverse || !(sparks > 0)) return Big.ZERO
        checkChallenge()
        state.bestRunStardust = state.bestRunSoFar
        state.omniverseBestRun = state.omniverseBestSoFar   // v4.0
        state.voidSparks = state.voidSparks + sparks
        state.lifetimeVoidSparks = state.lifetimeVoidSparks + sparks
        state.multiverseCount += 1
        state.realityFragments = Big.ZERO
        resetCosmos()
        state.lastSeen = clock()
        save()
        hooks.onMultiverseCollapse(sparks, auto)
        return sparks
    }

    /** Sparks to build or raise a Void Wonder; null if maxed or unknown. */
    fun voidWonderCost(id: String): Big? {
        val w = VoidWonderCatalog.wonder(id) ?: return null
        val level = state.wonderLevel(id)
        if (!(w.maxLevel == 0 || level < w.maxLevel)) return null
        return w.cost(level + 1)
    }

    fun buildVoidWonder(id: String): Boolean {
        val w = VoidWonderCatalog.wonder(id) ?: return false
        val cost = voidWonderCost(id) ?: return false
        if (state.multiverseCount < w.multiverseRequired) return false
        if (!(state.voidSparks >= cost)) return false
        state.voidSparks = state.voidSparks - cost
        state.wonderLevels[id] = state.wonderLevel(id) + 1
        save()
        return true
    }

    // MARK: - Omniverse (v4.0)

    val availableEchoes: Big get() = OmniverseCalculator.echoesEarned(state.omniverseBestSoFar)
    val omniverseUnlocked: Boolean get() = state.omniverseDoorOpen
    val canCollapseOmniverse: Boolean get() = omniverseUnlocked && availableEchoes > 0

    /** Transient: true the moment the door first opens, until the UI acknowledges it. */
    var showOmniverseDoor: Boolean = false
        private set

    fun acknowledgeOmniverseDoor() {
        showOmniverseDoor = false
        changed()
    }

    private fun checkOmniverseDoor() {
        checkRift()
        if (state.omniverseDoorOpen || !(state.lifetimeStardust >= Dilation.threshold)) return
        state.omniverseDoorOpen = true
        showOmniverseDoor = true
        save()
        hooks.onOmniverseDoorOpened()
    }

    fun omniverseCollapse(): Big {
        val gained = availableEchoes
        if (!canCollapseOmniverse || !(gained > 0)) return Big.ZERO
        checkChallenge()
        state.bestRunStardust = state.bestRunSoFar
        state.echoes = state.echoes + gained
        state.lifetimeEchoes = state.lifetimeEchoes + gained
        state.omniverseCount += 1
        val memory = minOf(
            state.omniverseLevel(OmniverseTree.sparkMemoryId),
            OmniverseTree.node(OmniverseTree.sparkMemoryId)?.maxLevel ?: 5,
        )
        state.voidSparks = (state.voidSparks * (OmniverseTree.sparkMemoryPerLevel * memory.toDouble())).floored
        for (w in VoidWonderCatalog.all) state.wonderLevels.remove(w.id)
        state.realityFragments = Big.ZERO
        state.cosmosSinceOmniverse = 0
        state.omniverseBestRun = Big.ZERO
        resetCosmos()
        state.lastSeen = clock()
        save()
        hooks.onOmniverseCollapse(gained)
        return gained
    }

    /** Echoes for the next level of a node; null if maxed or unknown. */
    fun omniverseNodeCost(id: String): Big? {
        val node = OmniverseTree.node(id) ?: return null
        val level = state.omniverseLevel(id)
        if (!(node.maxLevel == 0 || level < node.maxLevel)) return null
        return node.cost(level + 1)
    }

    fun buyOmniverseNode(id: String): Boolean {
        val cost = omniverseNodeCost(id) ?: return false
        if (!(state.echoes >= cost)) return false
        state.echoes = state.echoes - cost
        state.omniverseLevels[id] = state.omniverseLevel(id) + 1
        save()
        return true
    }

    /** Swift `.distantPast`: null = never. */
    private var lastOmniverseAutoAt: Long? = null

    /** Cosmic / Void Autopilot: at most one reset per 30 s, only when it at least doubles the holding. */
    fun omniverseAutomationStep(now: Long = clock()) {
        val last = lastOmniverseAutoAt
        if (last != null && secondsBetween(now, last) < 30) return
        if (state.inRift(RiftCatalog.loneHandId)) return   // Rift rule: no automation
        if (state.omniverseLevel(OmniverseTree.autoCollapseId) > 0 && canCollapseMultiverse &&
            availableSparks >= Big.larger(state.voidSparks, Big.ONE)
        ) {
            lastOmniverseAutoAt = now
            multiverseCollapseInternal(auto = true)
            return
        }
        if (state.omniverseLevel(OmniverseTree.autoCosmosId) > 0 && canTrueCosmos &&
            availableFragments >= Big.larger(state.realityFragments, Big(50))
        ) {
            lastOmniverseAutoAt = now
            trueCosmosInternal(auto = true)
        }
    }

    // MARK: - Rifts (v4.0)

    val riftsUnlocked: Boolean get() = state.omniverseCount >= 1
    val activeRift: Rift? get() = state.activeRiftId?.let { RiftCatalog.rift(it) }

    /** Transient: the Rift whose tier was just completed (the UI shows it once). */
    var completedRiftId: String? = null
        private set

    fun acknowledgeRiftCompletion() {
        completedRiftId = null
        changed()
    }

    /** log10 goal the next tier of `id` would ask for if entered now; null once all tiers are done. Swift: `riftGoalLog(for:)`. */
    fun riftGoalLog(id: String): Double? {
        val tier = state.riftTier(id)
        if (tier >= RiftCatalog.maxTier) return null
        return RiftCatalog.goalLog(tier, state.bestRunSoFar.log10Value)
    }

    fun enterRift(id: String): Boolean {
        if (!riftsUnlocked || state.activeRiftId != null || RiftCatalog.rift(id) == null) return false
        val goal = riftGoalLog(id) ?: return false
        checkChallenge()
        state.bestRunStardust = state.bestRunSoFar
        state.cosmosBestRun = state.cosmosBestSoFar
        state.omniverseBestRun = state.omniverseBestSoFar
        state.activeRiftId = id
        state.riftGoalLog = goal
        state.stardust = CosmicTree.startingStardust(state.cosmicSkillLevels)
        state.lifetimeStardust = Big.ZERO
        state.generators = GameContent.defaultGenerators.toMutableList()
        state.upgrades = GameContent.defaultUpgrades.toMutableList()
        save()
        return true
    }

    /** Leave without completing: the rule ends, the run in progress carries on. */
    fun leaveRift() {
        if (state.activeRiftId == null) return
        state.activeRiftId = null
        state.riftGoalLog = 0.0
        save()
    }

    private fun checkRift() {
        val id = state.activeRiftId ?: return
        if (!(state.lifetimeStardust.log10Value >= state.riftGoalLog)) return
        val tier = minOf(RiftCatalog.maxTier, state.riftTier(id) + 1)
        state.riftTiers[id] = tier
        state.activeRiftId = null
        state.riftGoalLog = 0.0
        completedRiftId = id
        save()
        hooks.onRiftTierCompleted(id, tier)
    }

    // MARK: - Cosmic tree

    fun cosmicSkillLevel(id: String): Int = state.cosmicSkillLevels[id] ?: 0

    /** Cosmic-shard cost of the next level or Stellar rank, or null if maxed / unknown. */
    fun cosmicSkillCost(id: String): Big? {
        val skill = CosmicTree.skill(id) ?: return null
        val lvl = cosmicSkillLevel(id)
        if (!skill.canLevel(lvl)) return null
        return skill.cost(lvl)
    }

    fun buyCosmicSkill(id: String): Boolean {
        val skill = CosmicTree.skill(id) ?: return false
        val lvl = cosmicSkillLevel(id)
        if (!skill.canLevel(lvl)) return false
        val cost = skill.cost(lvl)
        if (!(state.cosmicShards >= cost)) return false
        state.cosmicShards = state.cosmicShards - cost
        state.cosmicSkillLevels[id] = lvl + 1
        save()
        return true
    }

    // MARK: - Generator specialization

    fun canSpecialize(generatorId: String): Boolean =
        state.generators.firstOrNull { it.id == generatorId }?.isSpecializable ?: false

    fun specialize(generatorId: String, specId: String): Boolean {
        val idx = state.generators.indexOfFirst { it.id == generatorId }
        if (idx < 0) return false
        if (!state.generators[idx].isSpecializable) return false
        if (GeneratorSpecCatalog.spec(specId) == null) return false
        state.generators[idx].specialization = specId
        save()
        return true
    }

    // MARK: - Daily rewards

    private fun localDay(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()

    val dailyRewardAvailable: Boolean
        get() {
            val last = state.lastDailyClaim ?: return true
            return localDay(last) != localDay(clock())
        }

    private fun nextDailyStreak(): Int {
        val last = state.lastDailyClaim ?: return 1
        val days = ChronoUnit.DAYS.between(localDay(last), localDay(clock()))
        if (days <= 0L) return maxOf(1, state.dailyStreak)
        return if (days == 1L) state.dailyStreak + 1 else 1
    }

    private fun dailyStardust(mult: Double): Big =
        Big.larger(state.stardustPerSecond * (1800 * mult), Big(500))

    private fun reward(forStreak: Int): DailyReward {
        val streak = forStreak
        val day = ((streak - 1) % 7) + 1
        var stardust = Big.ZERO
        var shards = 0
        var boostHours = 0.0
        when (day) {
            1 -> stardust = dailyStardust(1.0)
            2 -> shards = 1
            3 -> boostHours = 1.0
            4 -> stardust = dailyStardust(2.0)
            5 -> shards = 2
            6 -> boostHours = 2.0
            else -> { shards = 3; stardust = dailyStardust(3.0) }
        }
        return DailyReward(day = day, streak = streak, stardust = stardust, cosmicShards = shards, boostHours = boostHours)
    }

    /** What claiming right now would grant (for the sheet preview). */
    fun previewDailyReward(): DailyReward = reward(nextDailyStreak())

    /** v3.4.1 — `multiplier` 2 when the player watched an ad to double it. */
    fun claimDaily(multiplier: Double = 1.0): DailyReward {
        val streak = nextDailyStreak()
        val r = reward(streak).scaled(maxOf(1.0, multiplier))
        addStardust(r.stardust)
        state.totalDailyClaims += 1
        val shardGain = r.cosmicShards.toDouble() * CosmicEventScheduler.shardGrantMultiplier(state.activeEvent)
        state.cosmicShards = state.cosmicShards + shardGain
        state.lifetimeCosmicShards = state.lifetimeCosmicShards + shardGain
        state.dailyStreak = streak
        state.lastDailyClaim = clock()
        if (r.boostHours > 0) grantBoost(r.boostHours * 3600)   // grantBoost saves
        else save()
        return r
    }

    // MARK: - Cosmic Events

    private fun updateCosmicEvent(now: Long) {
        val exp = state.activeEventExpiresAt
        if (exp != null && now >= exp) {
            state.activeEventId = null
            state.activeEventExpiresAt = null
            state.lastEventEndedAt = exp
        }
        if (state.activeEventId != null) return
        // v3.3 — Event Horizon Wonder: no cooldown.
        if (!(state.hasEventHorizon || CosmicEventScheduler.canRoll(now, state.lastEventEndedAt))) return
        val event = CosmicEventScheduler.rollEvent(now)
        state.activeEventId = event.id
        state.activeEventExpiresAt = now + secondsToMs(event.duration)
        hooks.onCosmicEventStarted(event)
    }

    /** Force a new event to fire (debug). */
    fun triggerEventNow() {
        val now = clock()
        val event = CosmicEventScheduler.rollEvent(now)
        state.activeEventId = event.id
        state.activeEventExpiresAt = now + secondsToMs(event.duration)
        save()
        hooks.onCosmicEventStarted(event)
    }

    // MARK: - Boosts

    /** v3.2 — what a boost of `duration` seconds actually lasts, Boost Extension included ("1h", "1h 40m"). */
    fun boostLabel(duration: Double): String {
        val total = ((duration + CosmicTree.boostExtensionSeconds(state.cosmicSkillLevels)) / 60).toInt()
        val h = total / 60
        val m = total % 60
        return if (m > 0) "${h}h ${m}m" else "${h}h"
    }

    /** Extend the 2x (ad-timer) boost, stacking on the current expiry. `duration` in seconds. */
    fun grantBoost(duration: Double) {
        val bonus = CosmicTree.boostExtensionSeconds(state.cosmicSkillLevels)
        val now = clock()
        val base = maxOf(now, state.adBoostExpiresAt ?: now)
        state.adBoostExpiresAt = base + secondsToMs(duration + bonus)
        save()
    }

    /** v3.0: timed Automation trial (rewarded-ad path), extending from max(now, expiry). */
    fun grantAutomationTrial(hours: Double) {
        val now = clock()
        val base = maxOf(now, state.automationTrialExpiresAt ?: now)
        state.automationTrialExpiresAt = base + secondsToMs(hours * 3600)
        save()
    }

    /** v3.0 — per-generator auto-buy toggle (removes the key when disabling). */
    fun setAutoBuy(generatorId: String, enabled: Boolean) {
        if (enabled) {
            state.autoBuyEnabled[generatorId] = true
        } else {
            state.autoBuyEnabled.remove(generatorId)
        }
        save()
    }

    // MARK: - Phase 3: auto-Big-Bang

    /** Same as [bigBang] but stamps `lastAutoBangAt` (automation cooldown). */
    fun autoBigBang(): Big {
        val shards = bigBangInternal(auto = true)
        if (shards > 0) {
            state.lastAutoBangAt = clock()
            save()
        }
        return shards
    }

    fun setAutoBigBangEnabled(enabled: Boolean) {
        state.autoBigBangEnabled = enabled
        save()
    }

    fun setAutoBigBangThreshold(threshold: Big) {
        state.autoBigBangThreshold = Big.larger(threshold, Big.ONE)
        save()
    }

    fun setAutoBigBangHoldForAbsolute(hold: Boolean) {
        state.autoBigBangHoldForAbsolute = hold
        save()
    }

    fun setAutoBuyCosmicTree(enabled: Boolean) {
        state.autoBuyCosmicTreeEnabled = enabled
        save()
    }

    // MARK: - v4.0.3 ad-boost cap

    /** What one rewarded ad adds (seconds): an hour plus Boost Extension. */
    val adBoostGrant: Double
        get() = 3600 + CosmicTree.boostExtensionSeconds(state.cosmicSkillLevels)

    /** v4.0.3 — true when another ad's hour would push the bank past the cap. */
    fun adBoostFull(now: Long = clock()): Boolean {
        val exp = state.adBoostExpiresAt
        val left = if (exp == null) 0.0 else maxOf(0.0, secondsBetween(exp, now))
        return left + adBoostGrant > adBoostBankCap
    }

    /** v4.0.3 — the paid boost: its own 3x timer. `duration` in seconds. */
    fun grantPaidBoost(duration: Double = 24.0 * 3600) {
        val bonus = CosmicTree.boostExtensionSeconds(state.cosmicSkillLevels)
        val now = clock()
        val base = maxOf(now, state.paidBoostExpiresAt ?: now)
        state.paidBoostExpiresAt = base + secondsToMs(duration + bonus)
        save()
    }

    /** v4.0.3 — the rewarded-ad boost, never past now + [adBoostBankCap] (never shortens a longer one). */
    fun grantAdBoost(now: Long = clock()) {
        val base = maxOf(now, state.adBoostExpiresAt ?: now)
        val capped = minOf(base + secondsToMs(adBoostGrant), now + secondsToMs(adBoostBankCap))
        state.adBoostExpiresAt = maxOf(base, capped)
        save()
    }

    /** Direct grant of Cosmic Shards (IAP, rewards). Applies the active event's shard multiplier. */
    fun grantShards(amount: Big) {
        val mult = CosmicEventScheduler.shardGrantMultiplier(state.activeEvent)
        val gain = amount * mult
        if (!(gain > 0)) return
        state.cosmicShards = state.cosmicShards + gain
        state.lifetimeCosmicShards = state.lifetimeCosmicShards + gain
        save()
    }

    /** v3.1 — what a shard pack grants: max(multiple x latest Big Bang (or what one would pay now), base). */
    fun shardPackAmount(base: Double, multiple: Double): Big {
        val reference = Big.larger(state.lastBigBangShards, availableShards)
        return Big.larger(reference * multiple, Big(base))
    }

    /** v3.4 — the biggest Cosmic Tree level or Wonder `amount` more shards would put in reach; null if none. */
    fun shardPackTarget(amount: Big): ShardPackTarget? {
        val have = state.cosmicShards
        val budget = have + amount
        var best: ShardPackTarget? = null
        fun consider(name: String, cost: Big?) {
            if (cost == null || !(cost > have) || !(cost <= budget)) return
            val b = best
            if (b == null || cost > b.cost) best = ShardPackTarget(name, cost)
        }
        for (skill in CosmicTree.skills) {
            if (skill.id.startsWith("autonomy_")) continue
            consider(skill.name, cosmicSkillCost(skill.id))
        }
        for (w in WondersCatalog.all) {
            if (state.cosmosCount < w.cosmosRequired) continue
            consider(w.title, wonderCost(w.id))
        }
        return best
    }

    /** v3.1 Time Warp — `hours` of production at the full online rate. */
    fun timeWarpAmount(hours: Double): Big =
        Big.larger(state.stardustPerSecond * (hours * 3600), Big.ZERO)

    fun applyTimeWarp(hours: Double): Big {
        val amount = timeWarpAmount(hours)
        if (!(amount > 0)) return Big.ZERO
        addStardust(amount)
        checkAbsoluteAscension()
        checkAchievements()
        checkChallenge()
        save()
        return amount
    }

    // MARK: - Free daily Time Warp (v3.4)

    /** One per local calendar day, like the daily reward. */
    fun freeWarpAvailable(now: Long = clock()): Boolean {
        val last = state.lastFreeWarpAt ?: return true
        return localDay(last) != localDay(now)
    }

    /** Grants the free warp and stamps the day (nothing stamped when it would be worth nothing). */
    fun claimFreeWarp(now: Long = clock()): Big {
        if (!freeWarpAvailable(now) || !(timeWarpAmount(freeWarpHours) > 0)) return Big.ZERO
        state.lastFreeWarpAt = now
        return applyTimeWarp(freeWarpHours)   // saves
    }

    // MARK: - Offline Catch-Up (v3.4.1)

    /** Seconds: the ad's cap (24h) plus the player's cap bonuses. */
    val adCatchUpCap: Double get() = OfflineAccrual.extendedCap + offlineCapBonuses
    /** Seconds: the IAP's cap (7 days) plus the player's cap bonuses. */
    val iapCatchUpCap: Double get() = 7.0 * 24 * 3600 + offlineCapBonuses
    private val offlineCapBonuses: Double
        get() = CosmicTree.offlineCapBonus(state.cosmicSkillLevels) + state.wonderOfflineCapBonus

    /** Seconds of the last absence a `cap` would pay for that haven't been paid yet. */
    fun catchUpSeconds(cap: Double): Double =
        maxOf(0.0, minOf(state.lastAwaySeconds, cap) - state.lastAwayPaidSeconds)

    fun offlineCatchUpAmount(cap: Double): Big =
        Big.larger(state.offlineStardustPerSecond * (catchUpSeconds(cap) * OfflineAccrual.offlineRate), Big.ZERO)

    /** Pays the part of the last absence the base cap cut off, up to `cap` seconds. */
    fun applyOfflineCatchUp(cap: Double): OfflineAccrual.Result {
        val secs = catchUpSeconds(cap)
        val earned = offlineCatchUpAmount(cap)
        addStardust(earned)
        state.lastAwayPaidSeconds += secs
        checkAbsoluteAscension()
        checkAchievements()
        checkChallenge()
        save()
        return OfflineAccrual.Result(
            stardustEarned = earned,
            secondsElapsed = state.lastAwaySeconds,
            secondsCounted = secs,
            capUsed = cap,
            wasCapped = state.lastAwaySeconds > cap,
        )
    }

    // MARK: - Offline accrual

    fun applyOffline(extended: Boolean = false): OfflineAccrual.Result {
        val result = OfflineAccrual.compute(
            now = clock(),
            lastSeen = state.lastSeen,
            ratePerSecond = state.offlineStardustPerSecond,   // v3.3 — Night Shift + Time Lens
            extended = extended,
            extraCap = CosmicTree.offlineCapBonus(state.cosmicSkillLevels) + state.wonderOfflineCapBonus,
        )
        addStardust(result.stardustEarned)
        // v3.4.1 — remember a real absence so Catch-Up can pay what the cap cut off.
        if (result.secondsElapsed >= 300) {
            state.lastAwaySeconds = result.secondsElapsed
            state.lastAwayPaidSeconds = result.secondsCounted
        }
        state.lastSeen = clock()
        offlinePending = false   // v4.0.2 — paid; saves may stamp lastSeen again
        checkAbsoluteAscension()
        checkAchievements()
        checkChallenge()
        save()
        return result
    }

    // MARK: - Cosmic Wonders (v2.0)

    /** Shards to build or upgrade a Wonder; null if maxed or unknown. */
    fun wonderCost(id: String): Big? {
        val wonder = WondersCatalog.wonder(id) ?: return null
        val level = state.wonderLevel(id)
        if (!(wonder.maxLevel == 0 || level < wonder.maxLevel)) return null
        return wonder.cost(level + 1)
    }

    fun buildWonder(id: String): Boolean {
        val wonder = WondersCatalog.wonder(id) ?: return false
        val cost = wonderCost(id) ?: return false
        if (state.cosmosCount < wonder.cosmosRequired) return false
        if (!(state.cosmicShards >= cost)) return false
        state.cosmicShards = state.cosmicShards - cost
        state.wonderLevels[id] = state.wonderLevel(id) + 1
        state.builtWonderIds.add(id)
        save()
        return true
    }

    // MARK: - Weekly Cosmic Challenge (v3.2)

    /** This week's challenge, or null before the first [refreshChallenge]. */
    val challenge: WeeklyChallenge? get() = WeeklyChallenge.stored(state)

    val challengeClaimable: Boolean get() = state.challengeCompleted && !state.challengeClaimed

    /** Half a Big Bang at the player's level, never less than 25. */
    val challengeRewardShards: Big get() = shardPackAmount(25.0, 0.5)

    /** When the week changed: pay any unclaimed reward from the old week, then set this week's. */
    fun refreshChallenge(now: Long = clock()) {
        val week = WeeklyChallenge.week(now)
        if (week == state.challengeWeek) return
        if (challengeClaimable) grantChallengeReward(state.challengeWeek)
        val c = WeeklyChallenge.make(week, state, now)
        state.challengeWeek = c.week
        state.challengeKindRaw = c.kind.rawValue
        state.challengeBaseline = c.baseline
        state.challengeTarget = c.target
        state.challengeCompleted = false
        state.challengeClaimed = false
        save()
    }

    /** Latch completion the moment the goal is met. */
    fun checkChallenge() {
        checkTrail()
        if (state.challengeCompleted) return
        val c = challenge ?: return
        if (!c.isMet(state)) return
        state.challengeCompleted = true
        save()
        hooks.onChallengeCompleted()
    }

    /** +1 Challenge Star and the shard reward. Returns the shards granted (0 if nothing to claim). */
    fun claimChallenge(): Big {
        if (!challengeClaimable) return Big.ZERO
        return grantChallengeReward(state.challengeWeek)
    }

    private fun grantChallengeReward(week: Int): Big {
        val shards = challengeRewardShards
        state.challengeStars += 1
        state.challengeStreak = if (state.lastChallengeClaimWeek == week - 1) state.challengeStreak + 1 else 1
        state.lastChallengeClaimWeek = week
        state.challengeClaimed = true
        grantShards(shards)   // saves
        checkAchievements()
        return shards
    }

    // MARK: - Seasonal Trails (v4.0.4 / v4.0.5)

    /** Shards one trail goal pays: a Big Bang's worth (min 50). */
    val trailRewardShards: Big
        get() = shardPackAmount(SeasonalTrails.shardsPerStepFloor, SeasonalTrails.shardsPerStepBigBangs)

    /** The trail this save is running (goals set), if any. */
    val trailEvent: TrailEvent?
        get() = if (state.solsticeTargets.isEmpty()) null else SeasonalTrails.event(state.trailEventId)

    /** After a window: pay met-but-unclaimed goals, then clear. Inside a window: set its goals once. */
    fun refreshTrail(now: Long = clock()) {
        val current = trailEvent
        if (current != null && now >= current.end) {
            for (step in current.steps) if (trailClaimable(step)) grantTrail(step, current)
            clearTrail()
        } else if (current == null && (state.solsticeTargets.isNotEmpty() || state.trailEventId.isNotEmpty())) {
            clearTrail()   // unknown id: start clean
        }
        val open = SeasonalTrails.open(now) ?: return
        if (state.trailEventId == open.id) return
        val stored = trailEvent
        if (stored != null) {
            for (step in stored.steps) if (trailClaimable(step)) grantTrail(step, stored)
        }
        state.solsticeBaselines = mutableMapOf()
        state.solsticeTargets = mutableMapOf()
        state.solsticeMet = mutableListOf()
        state.solsticeClaimed = mutableListOf()
        for ((step, goal) in SeasonalTrails.make(open, state)) {
            state.solsticeBaselines[step.rawValue] = goal.base
            state.solsticeTargets[step.rawValue] = goal.target
        }
        state.trailEventId = open.id
        save()
    }

    private fun clearTrail() {
        state.solsticeBaselines = mutableMapOf()
        state.solsticeTargets = mutableMapOf()
        state.solsticeMet = mutableListOf()
        state.solsticeClaimed = mutableListOf()
        state.trailEventId = ""
        save()
    }

    /** Latch goals the moment they're met, only while the trail's window is open. */
    fun checkTrail(now: Long = clock()) {
        val ev = trailEvent ?: return
        if (!ev.isOpen(now) || state.solsticeMet.size >= ev.steps.size) return
        var didChange = false
        for (step in ev.steps) {
            if (SeasonalTrails.isMet(step, state)) continue
            if (SeasonalTrails.reached(step, state)) {
                state.solsticeMet.add(step.rawValue)
                didChange = true
            }
        }
        if (didChange) save()
    }

    fun trailClaimable(step: TrailStep): Boolean =
        SeasonalTrails.isMet(step, state) && !SeasonalTrails.isClaimed(step, state)

    /** Claim one met goal. Returns the shards granted (0 if nothing to claim). */
    fun claimTrail(step: TrailStep): Big {
        val ev = trailEvent ?: return Big.ZERO
        if (!trailClaimable(step)) return Big.ZERO
        return grantTrail(step, ev)
    }

    private fun grantTrail(step: TrailStep, ev: TrailEvent): Big {
        val shards = trailRewardShards
        state.solsticeClaimed.add(step.rawValue)
        if (SeasonalTrails.claimedCount(ev, state) == ev.steps.size && !state.trailOrbsEarned.contains(ev.id)) {
            state.trailOrbsEarned.add(ev.id)
            if (ev.id == SeasonalTrails.solsticeId) state.solsticeOrbEarned = true
            state.challengeStars += 1
        }
        grantShards(shards)   // saves
        checkAchievements()
        return shards
    }

    // MARK: - Persistence

    /**
     * v4.0.2 — true from launch, and again from backgrounding, until [applyOffline] has paid the
     * absence. While true, [save] leaves `lastSeen` alone.
     */
    var offlinePending: Boolean = true
        private set

    /** The app is going to the background: stamp the moment play stopped and stop the tick. */
    fun enterBackground() {
        offlinePending = false
        save()
        stop()
        offlinePending = true
    }

    fun save() {
        if (!offlinePending) state.lastSeen = clock()
        try {
            persistence?.save(state)
        } catch (e: Exception) {
            hooks.onSaveFailed(e)
        }
        changed()
    }

    companion object {
        /** One-time reward granted with the Absolute Ascension. */
        const val absoluteAscensionShardBonus: Int = 500

        /** v4.0.3 — the most 2x time (seconds) a player can bank from rewarded ads. */
        const val adBoostBankCap: Double = 8.0 * 3600

        /** Length (hours) of the once-a-day Time Warp a rewarded ad pays for. */
        const val freeWarpHours: Double = 0.5

        /** v3.4 shard packs, sized in Big Bangs. */
        val smallShardPack: ShardPack = ShardPack(base = 500.0, bigBangs = 3.0)
        val largeShardPack: ShardPack = ShardPack(base = 5_000.0, bigBangs = 30.0)
        /** v4.0.3 Shards Huge: 4x Large's shards. */
        val hugeShardPack: ShardPack = ShardPack(base = 20_000.0, bigBangs = 120.0)
    }
}

/** A Cosmic Shard pack's sizing (Swift tuple `(base:, bigBangs:)`). */
data class ShardPack(val base: Double, val bigBangs: Double)

/** What a shard pack would put in reach (Swift tuple `(name:, cost:)`). */
data class ShardPackTarget(val name: String, val cost: Big)
