import Foundation

/// Player state persisted to disk (and mirrored to CloudKit). Every stored field has
/// a default so `GameState()` yields a fresh save; a custom `init(from:)` below uses
/// `decodeIfPresent` for every key so v1.0.x saves that lack the v2 fields load
/// cleanly instead of throwing (which would silently wipe existing players' progress).
struct GameState: Codable {
    // Save format versioning — bump when a breaking schema change ships
    var saveVersion: Int = 2

    // ───────── Currencies ─────────
    // v4.0 — every currency and every unbounded total is `Big` (see Shared/Big.swift).
    // The save keys are unchanged and Big decodes the old JSON numbers directly.
    var stardust: Big = .zero
    var lifetimeStardust: Big = .zero
    var cosmicShards: Big = .zero

    // ───────── Progression ─────────
    var prestigeCount: Int = 0
    var totalTaps: Int = 0
    var firstLaunch: Date = Date()
    var lastSeen: Date = Date()

    // ───────── Content ─────────
    var generators: [Generator] = GameContent.defaultGenerators
    var upgrades: [Upgrade] = GameContent.defaultUpgrades

    // ───────── Cosmic tree ─────────
    var cosmicSkillLevels: [String: Int] = [:]

    // ───────── Daily rewards ─────────
    var lastDailyClaim: Date? = nil
    var dailyStreak: Int = 0

    // ───────── Cosmic Events (timed buff windows) ─────────
    var activeEventId: String? = nil
    var activeEventExpiresAt: Date? = nil
    var lastEventEndedAt: Date? = nil

    // ───────── Boosts ─────────
    var adBoostExpiresAt: Date? = nil
    /// v4.0.3 — the paid boost (product `boost_2x_24hr`, now 3×) runs on its own timer and
    /// multiplies with the ad boost, so ads stay worth watching after a purchase.
    var paidBoostExpiresAt: Date? = nil
    var removeAdsOwned: Bool = false
    /// v3.3 — owns the Stardust Doubler (permanent ×2 earnings). StoreKit is the
    /// source of truth: CosmicaApp copies `IAPManager.doublerOwned` here at launch,
    /// on purchase/refund, and after adopting an iCloud save. Lives on the state
    /// so the earnings math (and the widget's offline projection) can read it.
    var doublerOwned: Bool = false

    // ───────── Absolute Ascension (v1.3) ─────────
    /// The moment the player's lifetime Stardust first crossed the Absolute threshold.
    /// nil = never ascended. Persists across Big Bang (lifetime resets, this doesn't).
    var absoluteAscendedAt: Date? = nil
    /// Whether we've already shown the celebration sheet. Guards against re-showing on
    /// every cold launch after ascension.
    var absoluteCelebrationShown: Bool = false

    // ───────── True Cosmos meta-prestige (v1.4) ─────────
    /// Permanent meta-currency earned by True Cosmoi. Never resets. Each fragment adds
    /// +5% to `totalMultiplier` via `CosmosCalculator.multiplier(fragments:)`.
    var realityFragments: Big = .zero
    /// How many True Cosmoi the player has performed. Cosmetic — surfaces as a title.
    var cosmosCount: Int = 0
    /// Sum of Reality Fragments ever earned. Kept separate from `realityFragments` so a
    /// future fragment sink doesn't lose historical count.
    var lifetimeRealityFragments: Big = .zero

    // ───────── Achievements (v2.0) ─────────
    /// Ids of every Achievement the player has ever satisfied. Never removed once added,
    /// so the passive `achievementMultiplier` only ratchets up.
    var unlockedAchievementIds: Set<String> = []
    /// Sum of Cosmic Shards ever earned (grant path only — spending doesn't reduce this).
    /// Backs the `.lifetimeCosmicShards` Achievement goal.
    var lifetimeCosmicShards: Big = .zero

    // ───────── Cosmic Wonders (v2.0) ─────────
    /// Ids of every built Wonder. Persistent — survives Big Bang AND True Cosmos.
    var builtWonderIds: Set<String> = []
    /// v3.3 — Wonders level up. Level 1 = built; missing = not built. Kept in step
    /// with `builtWonderIds` (which older code and achievements still read).
    var wonderLevels: [String: Int] = [:]

    // ───────── Automation (v3.0) ─────────
    /// When the player's 4-hour Automation trial expires. nil = never trialed.
    /// Ownership of the Automation Core IAP is separate and lives on
    /// `IAPManager.automationCoreOwned`; `AutomationManager.isActive` OR's both.
    /// Rewarded-ad grants extend from max(now, existing) so a second ad
    /// doesn't waste time already granted.
    var automationTrialExpiresAt: Date? = nil

    /// Per-generator auto-buy opt-in. Key is generator.id, value is whether the
    /// player has toggled auto-buy ON for that generator. Missing key = off.
    /// The tier gate (Autonomy branch unlock) is checked separately in
    /// `CosmicTree.isGeneratorAutoBuyUnlocked` — this field is purely player intent.
    var autoBuyEnabled: [String: Bool] = [:]

    /// v3.0 Phase 3 — auto-Big-Bang. When enabled AND `availableShards >= threshold`,
    /// `AutomationManager.autoBigBangStep` fires `engine.autoBigBang()` on tick.
    /// Rate-limited to at most one fire per 30 seconds via `lastAutoBangAt`.
    var autoBigBangEnabled: Bool = false
    var autoBigBangThreshold: Big = Big(100)
    var lastAutoBangAt: Date? = nil
    /// v3.1 — pause auto-Big-Bang until the first Absolute Ascension. Absolute
    /// needs 1e36 lifetime in ONE run, and an auto-Big-Bang firing every 30s
    /// keeps resetting that run (Reddit, Oct 2026: a player at 600T shards
    /// couldn't reach it). Switches itself off once ascended.
    var autoBigBangHoldForAbsolute: Bool = false

    /// v3.1 — shards granted by the most recent Big Bang (manual or auto).
    /// Sizes the Cosmic Shard packs so they stay worth buying late game: a
    /// fixed 250 is nothing to a player earning trillions per Big Bang.
    var lastBigBangShards: Big = .zero

    /// v3.0 Phase 4 — auto-buy Cosmic Tree upgrades. After each Big Bang (manual
    /// or auto), spend banked shards on the cheapest available NON-Autonomy node,
    /// stopping when either nothing's affordable OR the next purchase would drop
    /// the balance below the reserve (100 shards). Reserve lets the player still
    /// hoard for a targeted purchase without wrestling the automator.
    var autoBuyCosmicTreeEnabled: Bool = false

    /// v4.1.3 — automation also buys upgrades. On by default, including for saves
    /// from before 4.1.3; only matters while automation is active.
    var autoBuyUpgradesEnabled: Bool = true

    /// v4.1.5 — owned Omniverse autopilots the player switched off (node ids). Empty
    /// by default, so older saves keep running theirs. Kept through every reset.
    var autopilotsOff: Set<String> = []

    /// Owned and not switched off.
    func autopilotOn(_ id: String) -> Bool { omniverseLevel(id) > 0 && !autopilotsOff.contains(id) }

    // ───────── Lifetime counters (v3.2) ─────────
    // Never reset by Big Bang or True Cosmos (prestigeCount and lifetimeStardust
    // both do). The weekly challenge measures against these as deltas, so saves
    // from before 3.2 simply start counting at 0.
    var totalBigBangs: Int = 0
    var totalGeneratorsBought: Double = 0
    var totalDailyClaims: Int = 0
    /// Highest lifetime Stardust reached in any single run (recorded as a run
    /// ends; `bestRunSoFar` folds in the run in progress).
    var bestRunStardust: Big = .zero

    // ───────── Weekly Cosmic Challenge (v3.2) ─────────
    /// Week index (`WeeklyChallenge.week(for:)`) the current challenge belongs to; -1 = none yet.
    var challengeWeek: Int = -1
    var challengeKindRaw: String = ""
    /// Counter value when the week's challenge was set (unused by single-run goals).
    var challengeBaseline: Big = .zero
    var challengeTarget: Big = .zero
    /// Latched once the goal is met, so a later Big Bang can't un-complete it.
    var challengeCompleted: Bool = false
    var challengeClaimed: Bool = false
    /// Permanent: each claimed challenge adds +10% earnings. Never reset.
    var challengeStars: Int = 0
    var challengeStreak: Int = 0
    var lastChallengeClaimWeek: Int = -1

    // ───────── Multiverse Collapse (v3.4) ─────────
    /// Third-layer currency. Unspent sparks multiply Stardust and the Reality
    /// Fragments a True Cosmos pays (`MultiverseCalculator`). Never reset.
    var voidSparks: Big = .zero
    /// Sum of sparks ever earned (spending doesn't reduce it).
    var lifetimeVoidSparks: Big = .zero
    var multiverseCount: Int = 0

    // ───────── Free daily Time Warp (v3.4) ─────────
    /// When the once-a-day rewarded-ad Time Warp was last claimed.
    var lastFreeWarpAt: Date? = nil

    // ───────── Offline catch-up (v3.4.1) ─────────
    /// The last real absence (≥ 5 min) and how much of it has been paid for.
    /// Catch-Up (ad or IAP) pays the part a longer cap would have covered.
    /// Before 3.4.1 it measured from `lastSeen`, which every save resets, so
    /// it paid for a few seconds.
    var lastAwaySeconds: Double = 0
    var lastAwayPaidSeconds: Double = 0

    // ───────── Cosmos Goal (v3.4.1) ─────────
    /// Best single run in the current cosmos. A True Cosmos needs it to reach
    /// `CosmosCalculator.goal(cosmosCount:)`. Reset by True Cosmos and collapse.
    var cosmosBestRun: Big = .zero

    // ───────── Omniverse (v4.0, fourth layer) ─────────
    /// Echoes: earned by an Omniverse collapse, never reset. Unspent ones multiply
    /// production ×(1 + Echoes) after dilation; they also buy Omniverse nodes.
    var echoes: Big = .zero
    var lifetimeEchoes: Big = .zero
    var omniverseCount: Int = 0
    /// Cosmoi since the last Omniverse collapse. The Cosmos Goal climbs with this,
    /// so a collapse restarts the goal ladder. A pre-4.0 save starts at cosmosCount
    /// (the goal it already had).
    var cosmosSinceOmniverse: Int = 0
    var omniverseLevels: [String: Int] = [:]
    /// Set the first time a run passes 1.8e308.
    var omniverseDoorOpen: Bool = false
    /// Best single run since the last Omniverse collapse (sizes the Echoes it pays).
    var omniverseBestRun: Big = .zero

    // ───────── Rifts (v4.0 challenge runs) ─────────
    /// The Rift being run right now, if any (see Rifts.swift).
    var activeRiftId: String? = nil
    /// log10 of the lifetime Stardust that completes the active Rift's next tier.
    var riftGoalLog: Double = 0
    /// Completed tiers per Rift (0–3). Rewards scale with these and are kept forever.
    var riftTiers: [String: Int] = [:]

    // ───────── Seasonal Trails (v4.0.4 Solstice; v4.0.5 any trail, see SeasonalTrail.swift) ─────────
    /// The running trail (`TrailEvent.id`), "" = none. A 4.0.4 save with goals set is the Solstice.
    var trailEventId: String = ""
    /// Trails whose orb was earned (all five claimed). Never reset.
    var trailOrbsEarned: [String] = []
    /// Per-goal baseline and target of the running trail (keys = `TrailStep.rawValue`), set the
    /// first time the game runs inside its window. Empty = no trail running. (Key names from 4.0.4.)
    var solsticeBaselines: [String: Big] = [:]
    var solsticeTargets: [String: Big] = [:]
    /// Goals met (latched) and goals claimed.
    var solsticeMet: [String] = []
    var solsticeClaimed: [String] = []
    /// 4.0.4: the Frost orb. Kept for old saves; `trailOrbsEarned` is the source of truth now.
    var solsticeOrbEarned: Bool = false

    // ───────── Codable: lenient decode so v1.0.x saves migrate to v2 ─────────

    init() {}   // memberwise-equivalent default init for fresh saves.

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        saveVersion         = try c.decodeIfPresent(Int.self,           forKey: .saveVersion)         ?? 2
        stardust            = try c.decodeIfPresent(Big.self,           forKey: .stardust)            ?? .zero
        lifetimeStardust    = try c.decodeIfPresent(Big.self,           forKey: .lifetimeStardust)    ?? .zero
        cosmicShards        = try c.decodeIfPresent(Big.self,           forKey: .cosmicShards)        ?? .zero
        prestigeCount       = try c.decodeIfPresent(Int.self,           forKey: .prestigeCount)       ?? 0
        totalTaps           = try c.decodeIfPresent(Int.self,           forKey: .totalTaps)           ?? 0
        firstLaunch         = try c.decodeIfPresent(Date.self,          forKey: .firstLaunch)         ?? Date()
        lastSeen            = try c.decodeIfPresent(Date.self,          forKey: .lastSeen)            ?? Date()
        generators          = try c.decodeIfPresent([Generator].self,   forKey: .generators)          ?? GameContent.defaultGenerators
        upgrades            = try c.decodeIfPresent([Upgrade].self,     forKey: .upgrades)            ?? GameContent.defaultUpgrades
        cosmicSkillLevels   = try c.decodeIfPresent([String: Int].self, forKey: .cosmicSkillLevels)   ?? [:]
        lastDailyClaim      = try c.decodeIfPresent(Date.self,          forKey: .lastDailyClaim)
        dailyStreak         = try c.decodeIfPresent(Int.self,           forKey: .dailyStreak)         ?? 0
        activeEventId       = try c.decodeIfPresent(String.self,        forKey: .activeEventId)
        activeEventExpiresAt = try c.decodeIfPresent(Date.self,         forKey: .activeEventExpiresAt)
        lastEventEndedAt    = try c.decodeIfPresent(Date.self,          forKey: .lastEventEndedAt)
        adBoostExpiresAt    = try c.decodeIfPresent(Date.self,          forKey: .adBoostExpiresAt)
        paidBoostExpiresAt  = try c.decodeIfPresent(Date.self,          forKey: .paidBoostExpiresAt)
        removeAdsOwned      = try c.decodeIfPresent(Bool.self,          forKey: .removeAdsOwned)      ?? false
        doublerOwned        = try c.decodeIfPresent(Bool.self,          forKey: .doublerOwned)        ?? false
        absoluteAscendedAt  = try c.decodeIfPresent(Date.self,          forKey: .absoluteAscendedAt)
        absoluteCelebrationShown = try c.decodeIfPresent(Bool.self,     forKey: .absoluteCelebrationShown) ?? false
        realityFragments    = try c.decodeIfPresent(Big.self,           forKey: .realityFragments)    ?? .zero
        cosmosCount         = try c.decodeIfPresent(Int.self,           forKey: .cosmosCount)         ?? 0
        lifetimeRealityFragments = try c.decodeIfPresent(Big.self,      forKey: .lifetimeRealityFragments) ?? .zero
        unlockedAchievementIds = try c.decodeIfPresent(Set<String>.self, forKey: .unlockedAchievementIds) ?? []
        lifetimeCosmicShards = try c.decodeIfPresent(Big.self,          forKey: .lifetimeCosmicShards) ?? .zero
        builtWonderIds      = try c.decodeIfPresent(Set<String>.self,   forKey: .builtWonderIds)      ?? []
        // A pre-3.3 save has built Wonders but no levels: each is level 1.
        wonderLevels        = try c.decodeIfPresent([String: Int].self, forKey: .wonderLevels)
            ?? Dictionary(uniqueKeysWithValues: builtWonderIds.map { ($0, 1) })
        automationTrialExpiresAt = try c.decodeIfPresent(Date.self,     forKey: .automationTrialExpiresAt)
        autoBuyEnabled      = try c.decodeIfPresent([String: Bool].self, forKey: .autoBuyEnabled)      ?? [:]
        autoBigBangEnabled  = try c.decodeIfPresent(Bool.self,          forKey: .autoBigBangEnabled)  ?? false
        autoBigBangThreshold = try c.decodeIfPresent(Big.self,          forKey: .autoBigBangThreshold) ?? Big(100)
        lastAutoBangAt      = try c.decodeIfPresent(Date.self,          forKey: .lastAutoBangAt)
        autoBigBangHoldForAbsolute = try c.decodeIfPresent(Bool.self,   forKey: .autoBigBangHoldForAbsolute) ?? false
        lastBigBangShards   = try c.decodeIfPresent(Big.self,           forKey: .lastBigBangShards)   ?? .zero
        autoBuyCosmicTreeEnabled = try c.decodeIfPresent(Bool.self,     forKey: .autoBuyCosmicTreeEnabled) ?? false
        autoBuyUpgradesEnabled = try c.decodeIfPresent(Bool.self,       forKey: .autoBuyUpgradesEnabled) ?? true
        autopilotsOff       = try c.decodeIfPresent(Set<String>.self,   forKey: .autopilotsOff)       ?? []
        // A pre-3.2 save has no lifetime count; this cosmos's prestiges are a
        // fair lower bound, so "Big Bang 250 times" isn't a full restart.
        totalBigBangs       = try c.decodeIfPresent(Int.self,           forKey: .totalBigBangs)       ?? prestigeCount
        totalGeneratorsBought = try c.decodeIfPresent(Double.self,      forKey: .totalGeneratorsBought) ?? 0
        totalDailyClaims    = try c.decodeIfPresent(Int.self,           forKey: .totalDailyClaims)    ?? 0
        bestRunStardust     = try c.decodeIfPresent(Big.self,           forKey: .bestRunStardust)     ?? .zero
        challengeWeek       = try c.decodeIfPresent(Int.self,           forKey: .challengeWeek)       ?? -1
        challengeKindRaw    = try c.decodeIfPresent(String.self,        forKey: .challengeKindRaw)    ?? ""
        challengeBaseline   = try c.decodeIfPresent(Big.self,           forKey: .challengeBaseline)   ?? .zero
        challengeTarget     = try c.decodeIfPresent(Big.self,           forKey: .challengeTarget)     ?? .zero
        challengeCompleted  = try c.decodeIfPresent(Bool.self,          forKey: .challengeCompleted)  ?? false
        challengeClaimed    = try c.decodeIfPresent(Bool.self,          forKey: .challengeClaimed)    ?? false
        challengeStars      = try c.decodeIfPresent(Int.self,           forKey: .challengeStars)      ?? 0
        challengeStreak     = try c.decodeIfPresent(Int.self,           forKey: .challengeStreak)     ?? 0
        lastChallengeClaimWeek = try c.decodeIfPresent(Int.self,        forKey: .lastChallengeClaimWeek) ?? -1
        voidSparks          = try c.decodeIfPresent(Big.self,           forKey: .voidSparks)          ?? .zero
        lifetimeVoidSparks  = try c.decodeIfPresent(Big.self,           forKey: .lifetimeVoidSparks)  ?? .zero
        multiverseCount     = try c.decodeIfPresent(Int.self,           forKey: .multiverseCount)     ?? 0
        lastFreeWarpAt      = try c.decodeIfPresent(Date.self,          forKey: .lastFreeWarpAt)
        lastAwaySeconds     = try c.decodeIfPresent(Double.self,        forKey: .lastAwaySeconds)     ?? 0
        lastAwayPaidSeconds = try c.decodeIfPresent(Double.self,        forKey: .lastAwayPaidSeconds) ?? 0
        // A pre-3.4.1 save: the cosmos's best run isn't known. The current run
        // and the all-time best are both fair stand-ins; the all-time best can
        // only help, so nobody is set back by the update.
        cosmosBestRun       = try c.decodeIfPresent(Big.self,           forKey: .cosmosBestRun)
            ?? max(lifetimeStardust, bestRunStardust)
        echoes              = try c.decodeIfPresent(Big.self,           forKey: .echoes)              ?? .zero
        lifetimeEchoes      = try c.decodeIfPresent(Big.self,           forKey: .lifetimeEchoes)      ?? .zero
        omniverseCount      = try c.decodeIfPresent(Int.self,           forKey: .omniverseCount)      ?? 0
        cosmosSinceOmniverse = try c.decodeIfPresent(Int.self,          forKey: .cosmosSinceOmniverse) ?? cosmosCount
        omniverseLevels     = try c.decodeIfPresent([String: Int].self, forKey: .omniverseLevels)     ?? [:]
        omniverseDoorOpen   = try c.decodeIfPresent(Bool.self,          forKey: .omniverseDoorOpen)   ?? false
        omniverseBestRun    = try c.decodeIfPresent(Big.self,           forKey: .omniverseBestRun)
            ?? max(lifetimeStardust, bestRunStardust)
        activeRiftId        = try c.decodeIfPresent(String.self,        forKey: .activeRiftId)
        riftGoalLog         = try c.decodeIfPresent(Double.self,        forKey: .riftGoalLog)         ?? 0
        riftTiers           = try c.decodeIfPresent([String: Int].self, forKey: .riftTiers)           ?? [:]
        solsticeBaselines   = try c.decodeIfPresent([String: Big].self, forKey: .solsticeBaselines)   ?? [:]
        solsticeTargets     = try c.decodeIfPresent([String: Big].self, forKey: .solsticeTargets)     ?? [:]
        solsticeMet         = try c.decodeIfPresent([String].self,      forKey: .solsticeMet)         ?? []
        solsticeClaimed     = try c.decodeIfPresent([String].self,      forKey: .solsticeClaimed)     ?? []
        solsticeOrbEarned   = try c.decodeIfPresent(Bool.self,          forKey: .solsticeOrbEarned)   ?? false
        trailEventId        = try c.decodeIfPresent(String.self,        forKey: .trailEventId)
            ?? (solsticeTargets.isEmpty ? "" : SeasonalTrails.solsticeId)
        trailOrbsEarned     = try c.decodeIfPresent([String].self,      forKey: .trailOrbsEarned)
            ?? (solsticeOrbEarned ? [SeasonalTrails.solsticeId] : [])

        // v3.0.4 — the Autonomous Reactor node was retired (automation now covers
        // its cluster). Give back the 25 ◈ it cost. Removing the key makes this
        // run once per save: the next save/upload no longer carries it.
        // lifetimeCosmicShards is untouched — a refund isn't new progress.
        if (cosmicSkillLevels.removeValue(forKey: CosmicTree.reactorSkillId) ?? 0) > 0 {
            cosmicShards += CosmicTree.reactorRefund
        }
    }

    /// Convenience — true once the player has crossed Absolute at any point in their save.
    /// Uses the persisted date so it survives Big Bang (lifetime resets each prestige).
    var hasAbsoluteAscended: Bool { absoluteAscendedAt != nil }

    // ───────── Cloud conflict resolution (v3.0.2) ─────────
    /// Progress measure for choosing between two saves (this device vs iCloud).
    /// Compared lexicographically — the first component that differs decides.
    ///
    /// Every component is one that NEVER goes down in normal play. The old rule
    /// compared `lifetimeStardust`, which resets to 0 on every Big Bang and True
    /// Cosmos — so a veteran who had just prestiged "lost" to a 20-second fresh
    /// install on a new phone, and the fresh save overwrote months of progress.
    ///   1. lifetimeRealityFragments — survives everything
    ///   2. lifetimeCosmicShards     — survives Big Bang and True Cosmos
    ///   3. achievements unlocked    — never removed
    ///   4. cosmosCount              — only increases
    ///   5. totalTaps                — never reset
    ///   6. challengeStars           — v3.2, never reset
    ///   7. lifetimeStardust         — current-run tiebreaker only
    /// v3.4 — lifetimeVoidSparks goes first: a Multiverse Collapse zeroes the
    /// fragment balance but never this, and only a collapsed save has any.
    var progressRank: [Big] {
        [lifetimeEchoes,          // v4.0 — only an Omniverse save has any
         Big(omniverseCount),
         lifetimeVoidSparks,
         lifetimeRealityFragments,
         lifetimeCosmicShards,
         Big(unlockedAchievementIds.count),
         Big(cosmosCount),
         Big(totalTaps),
         Big(challengeStars),
         lifetimeStardust]
    }

    /// True when this save represents strictly more progress than `other`.
    func isAhead(of other: GameState) -> Bool {
        for (a, b) in zip(progressRank, other.progressRank) where a != b {
            return a > b
        }
        return false
    }

    /// v3.0: true while the 4-hour Automation trial is still valid. Not the whole
    /// active-state check — see `AutomationManager.isActive` which OR's this with
    /// IAP ownership.
    var automationTrialActive: Bool {
        guard let exp = automationTrialExpiresAt else { return false }
        return Date() < exp
    }

    // ───────── Derived (not persisted by Codable choice — recomputed each frame) ─────────

    var currentTier: Tier {
        Tier.current(forLifetime: lifetimeStardust)
    }

    /// Passive multiplier from *un-spent* Cosmic Shards. Spending shards on the Cosmic tree
    /// reduces this — a real invest-or-hoard tradeoff every Big Bang.
    var shardMultiplier: Big {
        cosmicShards * 0.02 + 1
    }

    var adBoostMultiplier: Double {
        guard let exp = adBoostExpiresAt, Date() < exp else { return 1.0 }
        return 2.0
    }

    /// v4.0.3 — what the paid boost multiplies by while it runs.
    static let paidBoostRate = 3.0

    var paidBoostMultiplier: Double {
        guard let exp = paidBoostExpiresAt, Date() < exp else { return 1.0 }
        return Self.paidBoostRate
    }

    /// v4.0.3 — every timed boost together: ad 2× × paid 3× = 6× while both run.
    var boostMultiplier: Double { adBoostMultiplier * paidBoostMultiplier }

    /// "2×", "3×", "6×" for the boost badges (Formatter.multiplier would print "×6.00").
    static func boostText(_ m: Double) -> String { "\(Int(m.rounded()))×" }

    /// The currently active `CosmicEvent`, or nil if the window has expired.
    var activeEvent: CosmicEvent? {
        guard let id = activeEventId,
              let exp = activeEventExpiresAt,
              Date() < exp
        else { return nil }
        return CosmicEventCatalog.event(id: id)
    }

    /// Product of Cosmic-tree "Harvest Moon" × active-event ✦/s multiplier.
    /// Applied on top of tier × shards × ad boost.
    /// Nexus Lattice Wonder: while an event is active, further ×3.
    var eventStardustMultiplier: Double {
        let base = CosmicEventScheduler.stardustPerSecondMultiplier(activeEvent)
        let lattice = wonderLevel("nexus_lattice")
        if activeEvent != nil && lattice > 0 {
            return base * (1 + 2 * Double(lattice))   // ×3, ×5, ×7…
        }
        return base
    }

    // ───────── Achievement multiplier ─────────
    /// Cumulative bonus from every unlocked Achievement (1.0 with none).
    var achievementMultiplier: Double {
        AchievementCatalog.multiplier(unlocked: unlockedAchievementIds)
    }

    // ───────── Wonder-derived helpers folded into other systems ─────────
    /// v3.3 — a Wonder's level (0 = not built).
    func wonderLevel(_ id: String) -> Int { wonderLevels[id] ?? (builtWonderIds.contains(id) ? 1 : 0) }

    // Every effect grows with the Wonder's level (v3.3); level 1 is the old effect.
    /// Chronosphere: +12 hours to the offline cap per level.
    var wonderOfflineCapBonus: TimeInterval {
        // v4.0 — Short Night Rift tiers add here too (every offline-cap reader sums this).
        12 * 3600 * Double(wonderLevel("chronosphere"))
            + RiftCatalog.shortNightRewardPerTier * Double(riftTier(RiftCatalog.shortNightId))
    }
    /// Voidkeeper: +50% Cosmic Shards on every Big Bang per level.
    var wonderBigBangYieldMultiplier: Double {
        1 + 0.5 * Double(wonderLevel("voidkeeper"))
    }
    /// Multiverse Engine: taps ×2 per level (×2, ×4, ×8…).
    var wonderTapMultiplier: Big {
        Big.power(2, Double(wonderLevel("multiverse_engine")))
    }
    /// Absolute Aperture: +25% Reality Fragments per True Cosmos per level.
    var wonderFragmentMultiplier: Double {
        1 + 0.25 * Double(wonderLevel("absolute_aperture"))
    }
    /// Stellar Forge (v3.3): all generators ×2 per level.
    var wonderForgeMultiplier: Big {
        Big.power(2, Double(wonderLevel("stellar_forge")))
    }
    /// Time Lens (v3.3): offline earnings at the full online rate instead of half.
    var wonderOfflineRateFactor: Double {
        wonderLevel("time_lens") > 0 ? 1 / OfflineAccrual.offlineRate : 1
    }
    /// Event Horizon (v3.3): no cooldown between Cosmic Events, so one is always running.
    var hasEventHorizon: Bool { wonderLevel("event_horizon") > 0 }

    /// Permanent multiplier from accumulated Reality Fragments. Never resets — this is
    /// what carries power across True Cosmoi.
    var realityFragmentMultiplier: Big {
        if inRift(RiftCatalog.silentVoidId) { return .one }   // v4.0 Rift rule
        return CosmosCalculator.multiplier(fragments: realityFragments)
    }

    /// v3.2 — permanent +10% per claimed weekly challenge (additive, like fragments).
    var challengeMultiplier: Double {
        1.0 + Double(challengeStars) * WeeklyChallenge.starBonus
    }

    /// v3.3 — Stardust Doubler: ×2 forever. Stacks with the 24-hour 2× boost.
    var doublerMultiplier: Double { doublerOwned ? 2.0 : 1.0 }

    // ───────── Multiverse (v3.4) ─────────
    /// Unspent Void Sparks: +250% Stardust each.
    var voidSparkMultiplier: Big {
        inRift(RiftCatalog.silentVoidId) ? .one : MultiverseCalculator.stardustMultiplier(sparks: voidSparks)
    }
    /// Reality Fragments per True Cosmos: unspent sparks (v3.4.1: +25% × √sparks)
    /// × Fragment Prism (×2 per level).
    var voidFragmentMultiplier: Big {
        MultiverseCalculator.fragmentMultiplier(sparks: voidSparks)
            * Big.power(2, Double(wonderLevel(VoidWonderCatalog.prismId)))
    }
    /// Spark Furnace: Big Bang shards ×2 per level.
    var voidBigBangMultiplier: Big { Big.power(2, Double(wonderLevel(VoidWonderCatalog.furnaceId))) }
    /// Null Seed: share of Cosmic Shards kept through a True Cosmos (10% per level, up to 50%).
    var voidShardCarryFraction: Double {
        let cap = VoidWonderCatalog.wonder(id: VoidWonderCatalog.seedId)?.maxLevel ?? 5
        return VoidWonderCatalog.carryPerLevel * Double(min(wonderLevel(VoidWonderCatalog.seedId), cap))
    }

    /// v3.2 — best single run including the one in progress.
    var bestRunSoFar: Big { max(bestRunStardust, lifetimeStardust) }
    /// v3.4.1 — best single run in this cosmos, including the one in progress.
    var cosmosBestSoFar: Big { max(cosmosBestRun, lifetimeStardust) }

    // ───────── Omniverse (v4.0) ─────────
    func omniverseLevel(_ id: String) -> Int { omniverseLevels[id] ?? 0 }
    /// How much each ×10 of production past 1.8e308 counts (0.5 → 0.62 with Thin the Veil).
    var dilationStrength: Double {
        let veil = min(Dilation.maxStrength,
                       Dilation.baseStrength + OmniverseTree.veilStep * Double(omniverseLevel(OmniverseTree.veilId)))
        // Heavy Veil Rift tiers go past the Veil's cap (3 × 0.7% → 0.641, still under ~0.65).
        return veil + RiftCatalog.heavyVeilRewardPerTier * Double(riftTier(RiftCatalog.heavyVeilId))
    }

    // ───────── Rifts (v4.0) ─────────
    func riftTier(_ id: String) -> Int { riftTiers[id] ?? 0 }
    func inRift(_ id: String) -> Bool { activeRiftId == id }
    var echoMultiplier: Big { OmniverseCalculator.multiplier(echoes: echoes) }
    var omniverseBestSoFar: Big { max(omniverseBestRun, lifetimeStardust) }

    /// Full multiplier stack on Stardust production.
    /// v4.0 — `Big`. The bounded factors are folded into one Double first, then the
    /// unbounded ones (shards, fragments, sparks, tree ranks, Forge) as `Big`.
    /// Split into steps so the type checker doesn't stall on one long chain.
    var totalMultiplier: Big {
        let bounded: Double = currentTier.multiplier
            * boostMultiplier
            * eventStardustMultiplier
            * achievementMultiplier
            * challengeMultiplier
            * doublerMultiplier
        let tree: Big = CosmicTree.focusMultiplier(cosmicSkillLevels) * CosmicTree.harvestMultiplier(cosmicSkillLevels)
        let layers: Big = shardMultiplier * realityFragmentMultiplier * voidSparkMultiplier
        return layers * tree * wonderForgeMultiplier * bounded
    }

    /// Base stardust per second across all generators, with each generator's tier-cluster
    /// tree buff, per-generator upgrades, and specialization applied.
    var stardustPerSecond: Big { productionRate(offline: false) }

    /// v3.3 — the rate offline earnings (and the widget's projection) use: Night Shift
    /// generators at their away-from-the-game strength, and Time Lens folded in. The
    /// 50% offline factor itself is still applied by `OfflineAccrual`.
    var offlineStardustPerSecond: Big {
        if inRift(RiftCatalog.shortNightId) { return .zero }   // v4.0 Rift rule: no offline earnings
        return productionRate(offline: true) * wonderOfflineRateFactor
    }

    /// v3.3 — production with Resonant generators boosting every other generator.
    private func productionRate(offline: Bool) -> Big {
        let totalResonance = generators.reduce(0.0) { $0 + ($1.count > 0 ? $1.resonance : 0) }
        var base = Big.zero
        let dimStars = inRift(RiftCatalog.dimStarsId)
        let lowBoost = pow(RiftCatalog.dimStarsRewardPerTier, Double(riftTier(RiftCatalog.dimStarsId)))
        for g in generators {
            if dimStars && g.index >= 8 { continue }           // v4.0 Rift rule: generators 9–16 dark
            let tierMult: Big = CosmicTree.generatorTierMultiplier(g.index, cosmicSkillLevels)
            let fromOthers: Double = 1 + totalResonance - (g.count > 0 ? g.resonance : 0)
            let own: Double = g.ratePerSecond(with: upgrades, offline: offline) * fromOthers
                * (g.index < 8 ? lowBoost : 1)                // Dim Stars reward
            base += tierMult * own
        }
        let globalUpgradeMult = upgrades
            .filter { $0.purchased && $0.isGlobal }
            .reduce(1.0) { $0 * $1.multiplier }
        // v4.0 — dilation past 1.8e308, then unspent Echoes on top (see Omniverse.swift).
        var raw = base * globalUpgradeMult * totalMultiplier
        if inRift(RiftCatalog.shortNightId) { raw *= RiftCatalog.shortNightProductionBoost }
        let dilated = inRift(RiftCatalog.heavyVeilId)
            ? Dilation.apply(raw, strength: RiftCatalog.heavyVeilStrength, threshold: RiftCatalog.heavyVeilThreshold)
            : Dilation.apply(raw, strength: dilationStrength)
        return dilated * echoMultiplier
    }

    /// Value of a single manual tap.
    /// = max(1, one-tenth of a second of automated production) × tap-mastery × active-event tap boost × Multiverse Engine.
    var tapValue: Big {
        let base: Big = max(stardustPerSecond * 0.1, Big.one)
        let tree: Big = CosmicTree.tapMultiplier(cosmicSkillLevels)
        let rift = pow(RiftCatalog.loneHandRewardPerTier, Double(riftTier(RiftCatalog.loneHandId)))
            * (inRift(RiftCatalog.loneHandId) ? RiftCatalog.loneHandTapBoost : 1)
        return base * tree * wonderTapMultiplier * (CosmicEventScheduler.tapMultiplier(activeEvent) * rift)
    }
}
