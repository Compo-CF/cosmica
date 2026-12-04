package com.compofelice.cosmica.game.model

import com.compofelice.cosmica.game.*
import com.compofelice.cosmica.game.content.*
import com.compofelice.cosmica.game.engine.*
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonObject
import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * Dates are epoch **milliseconds** in memory and epoch **seconds** (a JSON number) on disk, the
 * same encoding as iOS (`JSONEncoder.dateEncodingStrategy = .secondsSince1970`), so a save file
 * reads the same on both platforms.
 */
object EpochSecondsSerializer : KSerializer<Long> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("com.compofelice.cosmica.game.EpochSeconds", PrimitiveKind.DOUBLE)

    override fun serialize(encoder: Encoder, value: Long) = encoder.encodeDouble(value / 1000.0)
    override fun deserialize(decoder: Decoder): Long = (decoder.decodeDouble() * 1000.0).roundToLong()
}

object NullableEpochSecondsSerializer : KSerializer<Long?> by EpochSecondsSerializer.nullable

/**
 * Port of `Game/Model/GameState.swift`: the player's save. A mutable class (Swift's is a value
 * type: use [deepCopy] where Swift relied on a copy). JSON keys are the Swift property names.
 *
 * Load with [GameState.fromJson], which runs [migrate] (the logic of Swift's `init(from:)`).
 * Times are epoch ms; durations (`lastAwaySeconds` …) are seconds like Swift's `TimeInterval`.
 */
@Serializable
class GameState {
    // Save format versioning — bump when a breaking schema change ships
    var saveVersion: Int = 2

    // ───────── Currencies ─────────
    var stardust: Big = Big.ZERO
    var lifetimeStardust: Big = Big.ZERO
    var cosmicShards: Big = Big.ZERO

    // ───────── Progression ─────────
    var prestigeCount: Int = 0
    var totalTaps: Long = 0
    @Serializable(with = EpochSecondsSerializer::class)
    var firstLaunch: Long = GameClock.now()
    @Serializable(with = EpochSecondsSerializer::class)
    var lastSeen: Long = GameClock.now()

    // ───────── Content ─────────
    var generators: MutableList<Generator> = GameContent.defaultGenerators.toMutableList()
    var upgrades: MutableList<Upgrade> = GameContent.defaultUpgrades.toMutableList()

    // ───────── Cosmic tree ─────────
    var cosmicSkillLevels: MutableMap<String, Int> = mutableMapOf()

    // ───────── Daily rewards ─────────
    @Serializable(with = NullableEpochSecondsSerializer::class)
    var lastDailyClaim: Long? = null
    var dailyStreak: Int = 0

    // ───────── Cosmic Events (timed buff windows) ─────────
    var activeEventId: String? = null
    @Serializable(with = NullableEpochSecondsSerializer::class)
    var activeEventExpiresAt: Long? = null
    @Serializable(with = NullableEpochSecondsSerializer::class)
    var lastEventEndedAt: Long? = null

    // ───────── Boosts ─────────
    @Serializable(with = NullableEpochSecondsSerializer::class)
    var adBoostExpiresAt: Long? = null
    /** v4.0.3 — the paid boost (3×) runs on its own timer and multiplies with the ad boost. */
    @Serializable(with = NullableEpochSecondsSerializer::class)
    var paidBoostExpiresAt: Long? = null
    var removeAdsOwned: Boolean = false
    /** v3.3 — owns the Stardust Doubler (permanent ×2). Billing is the source of truth; copied in by the engine. */
    var doublerOwned: Boolean = false

    // ───────── Absolute Ascension (v1.3) ─────────
    @Serializable(with = NullableEpochSecondsSerializer::class)
    var absoluteAscendedAt: Long? = null
    var absoluteCelebrationShown: Boolean = false

    // ───────── True Cosmos meta-prestige (v1.4) ─────────
    var realityFragments: Big = Big.ZERO
    var cosmosCount: Int = 0
    var lifetimeRealityFragments: Big = Big.ZERO

    // ───────── Achievements (v2.0) ─────────
    var unlockedAchievementIds: MutableSet<String> = mutableSetOf()
    var lifetimeCosmicShards: Big = Big.ZERO

    // ───────── Cosmic Wonders (v2.0) ─────────
    var builtWonderIds: MutableSet<String> = mutableSetOf()
    /** v3.3 — Wonders level up. Level 1 = built; missing = not built. */
    var wonderLevels: MutableMap<String, Int> = mutableMapOf()

    // ───────── Automation (v3.0) ─────────
    @Serializable(with = NullableEpochSecondsSerializer::class)
    var automationTrialExpiresAt: Long? = null
    var autoBuyEnabled: MutableMap<String, Boolean> = mutableMapOf()
    var autoBigBangEnabled: Boolean = false
    var autoBigBangThreshold: Big = Big(100)
    @Serializable(with = NullableEpochSecondsSerializer::class)
    var lastAutoBangAt: Long? = null
    var autoBigBangHoldForAbsolute: Boolean = false
    var lastBigBangShards: Big = Big.ZERO
    var autoBuyCosmicTreeEnabled: Boolean = false

    // ───────── Lifetime counters (v3.2) ─────────
    var totalBigBangs: Long = 0
    var totalGeneratorsBought: Double = 0.0
    var totalDailyClaims: Int = 0
    var bestRunStardust: Big = Big.ZERO

    // ───────── Weekly Cosmic Challenge (v3.2) ─────────
    var challengeWeek: Int = -1
    var challengeKindRaw: String = ""
    var challengeBaseline: Big = Big.ZERO
    var challengeTarget: Big = Big.ZERO
    var challengeCompleted: Boolean = false
    var challengeClaimed: Boolean = false
    var challengeStars: Int = 0
    var challengeStreak: Int = 0
    var lastChallengeClaimWeek: Int = -1

    // ───────── Multiverse Collapse (v3.4) ─────────
    var voidSparks: Big = Big.ZERO
    var lifetimeVoidSparks: Big = Big.ZERO
    var multiverseCount: Int = 0

    // ───────── Free daily Time Warp (v3.4) ─────────
    @Serializable(with = NullableEpochSecondsSerializer::class)
    var lastFreeWarpAt: Long? = null

    // ───────── Offline catch-up (v3.4.1), seconds ─────────
    var lastAwaySeconds: Double = 0.0
    var lastAwayPaidSeconds: Double = 0.0

    // ───────── Cosmos Goal (v3.4.1) ─────────
    var cosmosBestRun: Big = Big.ZERO

    // ───────── Omniverse (v4.0, fourth layer) ─────────
    var echoes: Big = Big.ZERO
    var lifetimeEchoes: Big = Big.ZERO
    var omniverseCount: Int = 0
    var cosmosSinceOmniverse: Int = 0
    var omniverseLevels: MutableMap<String, Int> = mutableMapOf()
    var omniverseDoorOpen: Boolean = false
    var omniverseBestRun: Big = Big.ZERO

    // ───────── Rifts (v4.0 challenge runs) ─────────
    var activeRiftId: String? = null
    var riftGoalLog: Double = 0.0
    var riftTiers: MutableMap<String, Int> = mutableMapOf()

    // ───────── Seasonal Trails (v4.0.4 / v4.0.5) ─────────
    var trailEventId: String = ""
    var trailOrbsEarned: MutableList<String> = mutableListOf()
    var solsticeBaselines: MutableMap<String, Big> = mutableMapOf()
    var solsticeTargets: MutableMap<String, Big> = mutableMapOf()
    var solsticeMet: MutableList<String> = mutableListOf()
    var solsticeClaimed: MutableList<String> = mutableListOf()
    var solsticeOrbEarned: Boolean = false

    // ───────── Save / load ─────────

    companion object {
        /** The JSON configuration for saves (lenient: unknown keys ignored, nulls coerced to defaults). */
        val json: Json = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
            explicitNulls = false
            encodeDefaults = true
        }

        /** v4.0.3 — what the paid boost multiplies by while it runs. */
        const val paidBoostRate: Double = 3.0

        /** Decode a save and run [migrate]. Throws on malformed JSON (Persistence falls back to a fresh save). */
        fun fromJson(text: String): GameState {
            val obj = json.parseToJsonElement(text).jsonObject
            val state = json.decodeFromJsonElement(serializer(), obj)
            // Swift `decodeIfPresent` treats a null like a missing key.
            val present = obj.filterValues { it !is JsonNull }.keys
            state.migrate(present)
            return state
        }

        /** "2×", "3×", "6×" for the boost badges. */
        fun boostText(m: Double): String = "${swiftRounded(m).toInt()}×"
    }

    fun toJson(): String = json.encodeToString(serializer(), this)

    /** A full independent copy (Swift's struct copy). */
    fun deepCopy(): GameState = fromJson(toJson())

    /**
     * Swift's `init(from:)` fallbacks for keys an older save lacks, plus the one-time
     * Autonomous Reactor refund. `presentKeys` = the JSON keys that had a non-null value.
     */
    fun migrate(presentKeys: Set<String>) {
        // A pre-3.3 save has built Wonders but no levels: each is level 1.
        if ("wonderLevels" !in presentKeys) {
            wonderLevels = builtWonderIds.associateWith { 1 }.toMutableMap()
        }
        // A pre-3.2 save has no lifetime count; this cosmos's prestiges are a fair lower bound.
        if ("totalBigBangs" !in presentKeys) totalBigBangs = prestigeCount.toLong()
        // A pre-3.4.1 save: the cosmos's best run isn't known; the all-time best can only help.
        if ("cosmosBestRun" !in presentKeys) cosmosBestRun = Big.larger(lifetimeStardust, bestRunStardust)
        if ("cosmosSinceOmniverse" !in presentKeys) cosmosSinceOmniverse = cosmosCount
        if ("omniverseBestRun" !in presentKeys) omniverseBestRun = Big.larger(lifetimeStardust, bestRunStardust)
        if ("trailEventId" !in presentKeys) {
            trailEventId = if (solsticeTargets.isEmpty()) "" else SeasonalTrails.solsticeId
        }
        if ("trailOrbsEarned" !in presentKeys) {
            trailOrbsEarned = if (solsticeOrbEarned) mutableListOf(SeasonalTrails.solsticeId) else mutableListOf()
        }
        // v3.0.4 — the Autonomous Reactor node was retired. Give back the 25 ◈ it cost, once.
        val reactor = cosmicSkillLevels.remove(CosmicTree.reactorSkillId) ?: 0
        if (reactor > 0) {
            cosmicShards = cosmicShards + CosmicTree.reactorRefund
        }
    }

    // ───────── Derived ─────────

    /** True once the player has crossed Absolute at any point in their save. */
    val hasAbsoluteAscended: Boolean get() = absoluteAscendedAt != null

    /**
     * v3.0.2 — progress measure for choosing between two saves. Every component never goes down
     * in normal play; compared lexicographically.
     */
    val progressRank: List<Big>
        get() = listOf(
            lifetimeEchoes,
            Big(omniverseCount),
            lifetimeVoidSparks,
            lifetimeRealityFragments,
            lifetimeCosmicShards,
            Big(unlockedAchievementIds.size),
            Big(cosmosCount),
            Big(totalTaps),
            Big(challengeStars),
            lifetimeStardust,
        )

    /** True when this save represents strictly more progress than `other`. Swift: `isAhead(of:)`. */
    fun isAhead(other: GameState): Boolean {
        val mine = progressRank
        val theirs = other.progressRank
        for (i in 0 until minOf(mine.size, theirs.size)) {
            if (mine[i] != theirs[i]) return mine[i] > theirs[i]
        }
        return false
    }

    /** v3.0: true while the 4-hour Automation trial is still valid. */
    val automationTrialActive: Boolean
        get() {
            val exp = automationTrialExpiresAt ?: return false
            return GameClock.now() < exp
        }

    val currentTier: Tier get() = Tier.current(lifetimeStardust)

    /** Passive multiplier from un-spent Cosmic Shards (+2% each). */
    val shardMultiplier: Big get() = cosmicShards * 0.02 + 1

    val adBoostMultiplier: Double
        get() {
            val exp = adBoostExpiresAt ?: return 1.0
            return if (GameClock.now() < exp) 2.0 else 1.0
        }

    val paidBoostMultiplier: Double
        get() {
            val exp = paidBoostExpiresAt ?: return 1.0
            return if (GameClock.now() < exp) paidBoostRate else 1.0
        }

    /** v4.0.3 — every timed boost together: ad 2× × paid 3× = 6× while both run. */
    val boostMultiplier: Double get() = adBoostMultiplier * paidBoostMultiplier

    /** The currently active `CosmicEvent`, or null if the window has expired. */
    val activeEvent: CosmicEvent?
        get() {
            val id = activeEventId ?: return null
            val exp = activeEventExpiresAt ?: return null
            if (GameClock.now() >= exp) return null
            return CosmicEventCatalog.event(id)
        }

    /** Event ✦/s multiplier; Nexus Lattice Wonder multiplies it further while an event runs. */
    val eventStardustMultiplier: Double
        get() {
            val event = activeEvent
            val base = CosmicEventScheduler.stardustPerSecondMultiplier(event)
            val lattice = wonderLevel("nexus_lattice")
            if (event != null && lattice > 0) {
                return base * (1 + 2 * lattice.toDouble())   // ×3, ×5, ×7…
            }
            return base
        }

    /** Cumulative bonus from every unlocked Achievement (1.0 with none). */
    val achievementMultiplier: Double get() = AchievementCatalog.multiplier(unlockedAchievementIds)

    /** v3.3 — a Wonder's level (0 = not built). */
    fun wonderLevel(id: String): Int = wonderLevels[id] ?: (if (builtWonderIds.contains(id)) 1 else 0)

    /** Chronosphere (+12h per level) and Short Night Rift tiers: seconds added to the offline cap. */
    val wonderOfflineCapBonus: Double
        get() = 12.0 * 3600 * wonderLevel("chronosphere").toDouble() +
            RiftCatalog.shortNightRewardPerTier * riftTier(RiftCatalog.shortNightId).toDouble()

    /** Voidkeeper: +50% Cosmic Shards on every Big Bang per level. */
    val wonderBigBangYieldMultiplier: Double get() = 1 + 0.5 * wonderLevel("voidkeeper").toDouble()

    /** Multiverse Engine: taps ×2 per level. */
    val wonderTapMultiplier: Big get() = Big.power(2.0, wonderLevel("multiverse_engine").toDouble())

    /** Absolute Aperture: +25% Reality Fragments per True Cosmos per level. */
    val wonderFragmentMultiplier: Double get() = 1 + 0.25 * wonderLevel("absolute_aperture").toDouble()

    /** Stellar Forge (v3.3): all generators ×2 per level. */
    val wonderForgeMultiplier: Big get() = Big.power(2.0, wonderLevel("stellar_forge").toDouble())

    /** Time Lens (v3.3): offline earnings at the full online rate instead of half. */
    val wonderOfflineRateFactor: Double
        get() = if (wonderLevel("time_lens") > 0) 1 / OfflineAccrual.offlineRate else 1.0

    /** Event Horizon (v3.3): no cooldown between Cosmic Events. */
    val hasEventHorizon: Boolean get() = wonderLevel("event_horizon") > 0

    /** Permanent multiplier from accumulated Reality Fragments. */
    val realityFragmentMultiplier: Big
        get() {
            if (inRift(RiftCatalog.silentVoidId)) return Big.ONE   // v4.0 Rift rule
            return CosmosCalculator.multiplier(realityFragments)
        }

    /** v3.2 — permanent +10% per claimed weekly challenge. */
    val challengeMultiplier: Double get() = 1.0 + challengeStars.toDouble() * WeeklyChallenge.starBonus

    /** v3.3 — Stardust Doubler: ×2 forever. */
    val doublerMultiplier: Double get() = if (doublerOwned) 2.0 else 1.0

    // ───────── Multiverse (v3.4) ─────────
    /** Unspent Void Sparks: +250% Stardust each. */
    val voidSparkMultiplier: Big
        get() = if (inRift(RiftCatalog.silentVoidId)) Big.ONE
        else MultiverseCalculator.stardustMultiplier(voidSparks)

    /** Reality Fragments per True Cosmos: unspent sparks × Fragment Prism (×2 per level). */
    val voidFragmentMultiplier: Big
        get() = MultiverseCalculator.fragmentMultiplier(voidSparks) *
            Big.power(2.0, wonderLevel(VoidWonderCatalog.prismId).toDouble())

    /** Spark Furnace: Big Bang shards ×2 per level. */
    val voidBigBangMultiplier: Big get() = Big.power(2.0, wonderLevel(VoidWonderCatalog.furnaceId).toDouble())

    /** Null Seed: share of Cosmic Shards kept through a True Cosmos (10% per level, up to 50%). */
    val voidShardCarryFraction: Double
        get() {
            val cap = VoidWonderCatalog.wonder(VoidWonderCatalog.seedId)?.maxLevel ?: 5
            return VoidWonderCatalog.carryPerLevel * minOf(wonderLevel(VoidWonderCatalog.seedId), cap).toDouble()
        }

    /** v3.2 — best single run including the one in progress. */
    val bestRunSoFar: Big get() = Big.larger(bestRunStardust, lifetimeStardust)
    /** v3.4.1 — best single run in this cosmos, including the one in progress. */
    val cosmosBestSoFar: Big get() = Big.larger(cosmosBestRun, lifetimeStardust)

    // ───────── Omniverse (v4.0) ─────────
    fun omniverseLevel(id: String): Int = omniverseLevels[id] ?: 0

    /** How much each ×10 of production past 1.8e308 counts (0.5 → 0.62 with Thin the Veil). */
    val dilationStrength: Double
        get() {
            val veil = minOf(
                Dilation.maxStrength,
                Dilation.baseStrength + OmniverseTree.veilStep * omniverseLevel(OmniverseTree.veilId).toDouble(),
            )
            // Heavy Veil Rift tiers go past the Veil's cap.
            return veil + RiftCatalog.heavyVeilRewardPerTier * riftTier(RiftCatalog.heavyVeilId).toDouble()
        }

    // ───────── Rifts (v4.0) ─────────
    fun riftTier(id: String): Int = riftTiers[id] ?: 0
    fun inRift(id: String): Boolean = activeRiftId == id
    val echoMultiplier: Big get() = OmniverseCalculator.multiplier(echoes)
    val omniverseBestSoFar: Big get() = Big.larger(omniverseBestRun, lifetimeStardust)

    /** Full multiplier stack on Stardust production (bounded factors as one Double, then the Big ones). */
    val totalMultiplier: Big
        get() {
            val bounded: Double = currentTier.multiplier *
                boostMultiplier *
                eventStardustMultiplier *
                achievementMultiplier *
                challengeMultiplier *
                doublerMultiplier
            val tree: Big = CosmicTree.focusMultiplier(cosmicSkillLevels) * CosmicTree.harvestMultiplier(cosmicSkillLevels)
            val layers: Big = shardMultiplier * realityFragmentMultiplier * voidSparkMultiplier
            return layers * tree * wonderForgeMultiplier * bounded
        }

    /** Stardust per second across all generators. */
    val stardustPerSecond: Big get() = productionRate(offline = false)

    /** v3.3 — the rate offline earnings use (Night Shift, Time Lens). The 50% factor is applied by `OfflineAccrual`. */
    val offlineStardustPerSecond: Big
        get() {
            if (inRift(RiftCatalog.shortNightId)) return Big.ZERO   // v4.0 Rift rule: no offline earnings
            return productionRate(offline = true) * wonderOfflineRateFactor
        }

    /** v3.3 — production with Resonant generators boosting every other generator. */
    private fun productionRate(offline: Boolean): Big {
        val totalResonance = generators.fold(0.0) { acc, g -> acc + (if (g.count > 0) g.resonance else 0.0) }
        var base = Big.ZERO
        val dimStars = inRift(RiftCatalog.dimStarsId)
        val lowBoost = RiftCatalog.dimStarsRewardPerTier.pow(riftTier(RiftCatalog.dimStarsId).toDouble())
        for (g in generators) {
            if (dimStars && g.index >= 8) continue           // v4.0 Rift rule: generators 9–16 dark
            val tierMult: Big = CosmicTree.generatorTierMultiplier(g.index, cosmicSkillLevels)
            val fromOthers: Double = 1 + totalResonance - (if (g.count > 0) g.resonance else 0.0)
            val own: Double = g.ratePerSecond(upgrades, offline) * fromOthers *
                (if (g.index < 8) lowBoost else 1.0)          // Dim Stars reward
            base = base + tierMult * own
        }
        val globalUpgradeMult = upgrades
            .filter { it.purchased && it.isGlobal }
            .fold(1.0) { acc, u -> acc * u.multiplier }
        // v4.0 — dilation past 1.8e308, then unspent Echoes on top.
        var raw = base * globalUpgradeMult * totalMultiplier
        if (inRift(RiftCatalog.shortNightId)) raw = raw * RiftCatalog.shortNightProductionBoost
        val dilated = if (inRift(RiftCatalog.heavyVeilId))
            Dilation.apply(raw, RiftCatalog.heavyVeilStrength, RiftCatalog.heavyVeilThreshold)
        else Dilation.apply(raw, dilationStrength)
        return dilated * echoMultiplier
    }

    /** Value of a single manual tap. */
    val tapValue: Big
        get() {
            val base: Big = Big.larger(stardustPerSecond * 0.1, Big.ONE)
            val tree: Big = CosmicTree.tapMultiplier(cosmicSkillLevels)
            val rift = RiftCatalog.loneHandRewardPerTier.pow(riftTier(RiftCatalog.loneHandId).toDouble()) *
                (if (inRift(RiftCatalog.loneHandId)) RiftCatalog.loneHandTapBoost else 1.0)
            return base * tree * wonderTapMultiplier * (CosmicEventScheduler.tapMultiplier(activeEvent) * rift)
        }
}
