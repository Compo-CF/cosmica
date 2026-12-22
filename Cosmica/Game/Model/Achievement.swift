import Foundation

/// A permanent goal the player can satisfy exactly once. Every unlocked Achievement
/// adds a small flat bonus to `GameState.totalMultiplier` via `AchievementCatalog.multiplier`,
/// so this system is a slow, cumulative "engagement dividend" rather than another prestige loop.
struct Achievement: Identifiable, Codable, Hashable {
    let id: String
    let title: String
    let detail: String
    let symbol: String
    let tier: AchievementTier
    let goal: AchievementGoal
}

/// Bronze / Silver / Gold / Platinum — determines the multiplier bonus and the ring color.
/// Bonuses stack additively (see `AchievementCatalog.multiplier`).
enum AchievementTier: String, Codable, CaseIterable {
    case bronze, silver, gold, platinum
    /// v3.2 — endgame goals for long-running saves (beyond the original 25).
    case mythic

    /// Flat additive contribution to `totalMultiplier`. The original 25 cap around
    /// ×1.35; the v3.2 mythic set adds about +1.2 more for players who clear it.
    var bonus: Double {
        switch self {
        case .bronze:   return 0.005
        case .silver:   return 0.010
        case .gold:     return 0.020
        case .platinum: return 0.050
        case .mythic:   return 0.100
        }
    }

    var label: String {
        switch self {
        case .bronze:   return String(localized: "Bronze")
        case .silver:   return String(localized: "Silver")
        case .gold:     return String(localized: "Gold")
        case .platinum: return String(localized: "Platinum")
        case .mythic:   return String(localized: "Mythic")
        }
    }
}

/// The rule that decides when an Achievement is satisfied. Each case knows how to read
/// the running `GameState` — no engine-side dispatch table needed.
enum AchievementGoal: Codable, Hashable {
    case taps(Int)
    case lifetimeStardust(Double)
    case cosmicShards(Double)
    case lifetimeCosmicShards(Double)
    case prestigeCount(Int)
    case cosmosCount(Int)
    case realityFragments(Double)
    case ownGenerator(index: Int, count: Int)
    case ownAllGenerators(count: Int)
    case treeLevelsTotal(Int)
    case specializationsChosen(Int)
    // v3.2 — counted across every cosmos (prestigeCount resets on True Cosmos).
    case totalBigBangs(Int)
    case challengeStars(Int)
    case wondersBuilt(Int)
    // v4.0 — past 1.8e308 a Double can't hold the target, so single-run goals are
    // orders of magnitude (log10), and the Omniverse gets its own counters.
    case runMagnitude(Double)
    case omniverseCount(Int)
    case lifetimeEchoes(Double)
    case omniverseNodeLevel(id: String, level: Int)

    func isMet(state: GameState) -> Bool {
        switch self {
        case .taps(let n):                   return state.totalTaps >= n
        case .lifetimeStardust(let v):       return state.lifetimeStardust >= v
        case .cosmicShards(let v):           return state.cosmicShards >= v
        case .lifetimeCosmicShards(let v):   return state.lifetimeCosmicShards >= v
        case .prestigeCount(let n):          return state.prestigeCount >= n
        case .cosmosCount(let n):            return state.cosmosCount >= n
        case .realityFragments(let v):       return state.realityFragments >= v
        case .ownGenerator(let i, let c):
            guard i < state.generators.count else { return false }
            return state.generators[i].count >= c
        case .ownAllGenerators(let c):
            return !state.generators.isEmpty && state.generators.allSatisfy { $0.count >= c }
        case .treeLevelsTotal(let n):
            return state.cosmicSkillLevels.values.reduce(0, +) >= n
        case .specializationsChosen(let n):
            return state.generators.filter { $0.specialization != nil }.count >= n
        case .totalBigBangs(let n):          return state.totalBigBangs >= n
        case .challengeStars(let n):         return state.challengeStars >= n
        case .wondersBuilt(let n):           return state.builtWonderIds.count >= n
        case .runMagnitude(let m):           return state.lifetimeStardust.log10Value >= m
        case .omniverseCount(let n):         return state.omniverseCount >= n
        case .lifetimeEchoes(let v):         return state.lifetimeEchoes >= v
        case .omniverseNodeLevel(let id, let l): return state.omniverseLevel(id) >= l
        }
    }

    /// 0…1 for progress bars. Read-only — never mutates state.
    func progress(state: GameState) -> Double {
        switch self {
        case .taps(let n):                   return clamped(Double(state.totalTaps), Double(n))
        case .lifetimeStardust(let v):       return scaled(state.lifetimeStardust, v)
        case .cosmicShards(let v):           return scaled(state.cosmicShards, v)
        case .lifetimeCosmicShards(let v):   return scaled(state.lifetimeCosmicShards, v)
        case .prestigeCount(let n):          return clamped(Double(state.prestigeCount), Double(n))
        case .cosmosCount(let n):            return clamped(Double(state.cosmosCount), Double(n))
        case .realityFragments(let v):       return scaled(state.realityFragments, v)
        case .totalBigBangs(let n):          return clamped(Double(state.totalBigBangs), Double(n))
        case .challengeStars(let n):         return clamped(Double(state.challengeStars), Double(n))
        case .wondersBuilt(let n):           return clamped(Double(state.builtWonderIds.count), Double(n))
        case .runMagnitude(let m):           return clamped(max(0, state.lifetimeStardust.log10Value), m)
        case .omniverseCount(let n):         return clamped(Double(state.omniverseCount), Double(n))
        case .lifetimeEchoes(let v):         return scaled(state.lifetimeEchoes, v)
        case .omniverseNodeLevel(let id, let l): return clamped(Double(state.omniverseLevel(id)), Double(l))
        case .ownGenerator(let i, let c):
            guard i < state.generators.count else { return 0 }
            return clamped(Double(state.generators[i].count), Double(c))
        case .ownAllGenerators(let c):
            guard !state.generators.isEmpty else { return 0 }
            let per = state.generators.map { min(1.0, Double($0.count) / Double(c)) }
            return per.reduce(0, +) / Double(per.count)
        case .treeLevelsTotal(let n):
            return clamped(Double(state.cosmicSkillLevels.values.reduce(0, +)), Double(n))
        case .specializationsChosen(let n):
            return clamped(Double(state.generators.filter { $0.specialization != nil }.count), Double(n))
        }
    }

    private func clamped(_ current: Double, _ target: Double) -> Double {
        guard target > 0 else { return current > 0 ? 1 : 0 }
        return min(1, max(0, current / target))
    }

    /// v3.2 — huge targets (1e100 Stardust, 1e24 shards) on a log scale, so the
    /// bar moves with every ×10 instead of sitting at 0% until the last step.
    /// Small targets stay linear, matching how they read before.
    private func scaled(_ current: Big, _ target: Double) -> Double {
        guard target >= 1e6 else { return clamped(current.double, target) }
        return min(1, max(0, max(current, Big.one).log10Value / log10(target)))
    }
}

/// The read-only catalog of every shipping achievement, plus catalog-level helpers.
/// Ordering here also drives the on-screen order in `AchievementsView`.
enum AchievementCatalog {
    static let all: [Achievement] = [
        // ─── Tap milestones ──────────────────────────────────────────
        Achievement(id: "tap_100",  title: String(localized: "First Sparks"), detail: String(localized: "Tap 100 times"),     symbol: "hand.tap.fill", tier: .bronze, goal: .taps(100)),
        Achievement(id: "tap_1k",   title: String(localized: "Steady Hand"),  detail: String(localized: "Tap 1,000 times"),   symbol: "hand.tap.fill", tier: .silver, goal: .taps(1_000)),
        Achievement(id: "tap_10k",  title: String(localized: "Percussive"),   detail: String(localized: "Tap 10,000 times"),  symbol: "hand.tap.fill", tier: .gold,   goal: .taps(10_000)),

        // ─── Lifetime Stardust milestones ────────────────────────────
        Achievement(id: "sd_1k",    title: String(localized: "Small Nebula"),  detail: String(localized: "Reach 1K lifetime ✦"),   symbol: "sparkles", tier: .bronze,   goal: .lifetimeStardust(1_000)),
        Achievement(id: "sd_1m",    title: String(localized: "Star Cluster"),  detail: String(localized: "Reach 1M lifetime ✦"),   symbol: "sparkles", tier: .silver,   goal: .lifetimeStardust(1_000_000)),
        Achievement(id: "sd_1b",    title: String(localized: "Galactic"),      detail: String(localized: "Reach 1B lifetime ✦"),   symbol: "sparkles", tier: .gold,     goal: .lifetimeStardust(1_000_000_000)),
        Achievement(id: "sd_1qa",   title: String(localized: "Supercluster"),  detail: String(localized: "Reach 1Qa lifetime ✦"),  symbol: "sparkles", tier: .platinum, goal: .lifetimeStardust(1e15)),

        // ─── Cosmic Shards ───────────────────────────────────────────
        Achievement(id: "cs_10",    title: String(localized: "First Shards"),    detail: String(localized: "Hold 10 Cosmic Shards"),  symbol: "diamond.fill", tier: .bronze,   goal: .cosmicShards(10)),
        Achievement(id: "cs_500",   title: String(localized: "Shard Collector"), detail: String(localized: "Hold 500 Cosmic Shards"), symbol: "diamond.fill", tier: .gold,     goal: .cosmicShards(500)),
        Achievement(id: "lcs_1k",   title: String(localized: "Diamond Hoarder"), detail: String(localized: "Earn 1,000 lifetime ◈"),  symbol: "diamond.fill", tier: .platinum, goal: .lifetimeCosmicShards(1_000)),

        // ─── Prestige (Big Bang) ─────────────────────────────────────
        Achievement(id: "prestige_1",  title: String(localized: "Big Bang!"),        detail: String(localized: "Prestige for the first time"), symbol: "burst.fill", tier: .silver,   goal: .prestigeCount(1)),
        Achievement(id: "prestige_10", title: String(localized: "Reborn Ten Times"), detail: String(localized: "Prestige 10 times"),           symbol: "burst.fill", tier: .gold,     goal: .prestigeCount(10)),
        Achievement(id: "prestige_50", title: String(localized: "Cyclic"),           detail: String(localized: "Prestige 50 times"),           symbol: "burst.fill", tier: .platinum, goal: .prestigeCount(50)),

        // ─── Meta-prestige (True Cosmos) ─────────────────────────────
        Achievement(id: "cosmos_1",   title: String(localized: "Realm-Walker"),     detail: String(localized: "Collapse one cosmos"),  symbol: "infinity.circle.fill", tier: .platinum, goal: .cosmosCount(1)),
        Achievement(id: "cosmos_5",   title: String(localized: "Multiverse"),       detail: String(localized: "Collapse 5 cosmoi"),    symbol: "infinity.circle.fill", tier: .platinum, goal: .cosmosCount(5)),
        Achievement(id: "cosmos_20",  title: String(localized: "Absolute Weaver"),  detail: String(localized: "Collapse 20 cosmoi"),   symbol: "infinity.circle.fill", tier: .platinum, goal: .cosmosCount(20)),

        // ─── Reality Fragments ───────────────────────────────────────
        Achievement(id: "rf_10",  title: String(localized: "Ten Fragments"),     detail: String(localized: "Hold 10 Reality Fragments"),  symbol: "sparkle", tier: .gold,     goal: .realityFragments(10)),
        Achievement(id: "rf_100", title: String(localized: "A Hundred Slivers"), detail: String(localized: "Hold 100 Reality Fragments"), symbol: "sparkle", tier: .platinum, goal: .realityFragments(100)),

        // ─── Generator breadth ───────────────────────────────────────
        Achievement(id: "gen1_10",      title: String(localized: "Newborn Cluster"), detail: String(localized: "Own 10 of the first generator"),    symbol: "scope", tier: .bronze,   goal: .ownGenerator(index: 0, count: 10)),
        Achievement(id: "all_gen_1",    title: String(localized: "Every Tool"),      detail: String(localized: "Own at least 1 of every generator"), symbol: "scope", tier: .silver,  goal: .ownAllGenerators(count: 1)),
        Achievement(id: "all_gen_25",   title: String(localized: "Full Fleet"),      detail: String(localized: "Own 25 of every generator"),         symbol: "scope", tier: .gold,     goal: .ownAllGenerators(count: 25)),
        Achievement(id: "all_gen_100",  title: String(localized: "Overkill"),        detail: String(localized: "Own 100 of every generator"),        symbol: "scope", tier: .platinum, goal: .ownAllGenerators(count: 100)),

        // ─── Cosmic Tree ─────────────────────────────────────────────
        Achievement(id: "tree_10", title: String(localized: "Rooted"), detail: String(localized: "Buy 10 tree skill levels total"), symbol: "leaf.fill", tier: .bronze, goal: .treeLevelsTotal(10)),
        Achievement(id: "tree_50", title: String(localized: "Canopy"), detail: String(localized: "Buy 50 tree skill levels total"), symbol: "leaf.fill", tier: .gold,   goal: .treeLevelsTotal(50)),

        // ─── Specializations ─────────────────────────────────────────
        Achievement(id: "spec_1", title: String(localized: "Specialist"),        detail: String(localized: "Choose one generator specialization"),   symbol: "gearshape.2.fill", tier: .silver,   goal: .specializationsChosen(1)),
        Achievement(id: "spec_5", title: String(localized: "Master Specialist"), detail: String(localized: "Choose 5 generator specializations"),    symbol: "gearshape.2.fill", tier: .platinum, goal: .specializationsChosen(5)),

        // ═══ v3.2 — the long game ═══════════════════════════════════
        // The original fragment goals stopped at 100 while late saves earn
        // hundreds of thousands per collapse. These carry on from there.

        // ─── Weekly challenges ───────────────────────────────────────
        Achievement(id: "ch_1",  title: String(localized: "Challenger"),           detail: String(localized: "Complete a weekly challenge"),  symbol: "star.circle.fill", tier: .silver, goal: .challengeStars(1)),
        Achievement(id: "ch_10", title: String(localized: "Ten Weeks Strong"),     detail: String(localized: "Earn 10 Challenge Stars"),      symbol: "star.circle.fill", tier: .gold,   goal: .challengeStars(10)),
        Achievement(id: "ch_52", title: String(localized: "A Year of Challenges"), detail: String(localized: "Earn 52 Challenge Stars"),      symbol: "star.circle.fill", tier: .mythic, goal: .challengeStars(52)),

        // ─── Taps and Big Bangs, across every cosmos ─────────────────
        Achievement(id: "tap_100k",  title: String(localized: "Tireless"),         detail: String(localized: "Tap 100,000 times"),                     symbol: "hand.tap.fill", tier: .platinum, goal: .taps(100_000)),
        Achievement(id: "bb_250",    title: String(localized: "Perpetual Motion"), detail: String(localized: "Big Bang 250 times, across every cosmos"), symbol: "burst.fill",  tier: .platinum, goal: .totalBigBangs(250)),
        Achievement(id: "bb_1000",   title: String(localized: "A Thousand Dawns"), detail: String(localized: "Big Bang 1,000 times, across every cosmos"), symbol: "burst.fill", tier: .mythic, goal: .totalBigBangs(1_000)),

        // ─── Single-run Stardust past Absolute ───────────────────────
        Achievement(id: "sd_1qad",   title: String(localized: "Past the Ladder"),    detail: String(localized: "Reach 1Qad ✦ in a single run"),            symbol: "sparkles", tier: .mythic, goal: .lifetimeStardust(1e45)),
        Achievement(id: "sd_1nvd",   title: String(localized: "Edge of the Names"),  detail: String(localized: "Reach 1Nvd ✦ in a single run"),            symbol: "sparkles", tier: .mythic, goal: .lifetimeStardust(1e60)),
        Achievement(id: "sd_googol", title: String(localized: "A Googol"),           detail: String(localized: "Reach a googol (10¹⁰⁰) ✦ in a single run"), symbol: "sparkles", tier: .mythic, goal: .lifetimeStardust(1e100)),

        // ─── Cosmic Shards earned ────────────────────────────────────
        Achievement(id: "lcs_1t",    title: String(localized: "Shard Tycoon"),      detail: String(localized: "Earn 1T lifetime ◈"),  symbol: "diamond.fill", tier: .platinum, goal: .lifetimeCosmicShards(1e12)),
        Achievement(id: "lcs_1sp",   title: String(localized: "Shard Singularity"), detail: String(localized: "Earn 1Sp lifetime ◈"), symbol: "diamond.fill", tier: .mythic,   goal: .lifetimeCosmicShards(1e24)),

        // ─── True Cosmos ─────────────────────────────────────────────
        Achievement(id: "cosmos_50",  title: String(localized: "Cartographer of Cosmoi"), detail: String(localized: "Collapse 50 cosmoi"),  symbol: "infinity.circle.fill", tier: .mythic, goal: .cosmosCount(50)),
        Achievement(id: "cosmos_100", title: String(localized: "Eternal Return"),         detail: String(localized: "Collapse 100 cosmoi"), symbol: "infinity.circle.fill", tier: .mythic, goal: .cosmosCount(100)),

        // ─── Reality Fragments ───────────────────────────────────────
        Achievement(id: "rf_1k",   title: String(localized: "Fragment Storm"),    detail: String(localized: "Hold 1,000 Reality Fragments"), symbol: "sparkle", tier: .platinum, goal: .realityFragments(1_000)),
        Achievement(id: "rf_100k", title: String(localized: "Shattered Reality"), detail: String(localized: "Hold 100K Reality Fragments"),  symbol: "sparkle", tier: .mythic,   goal: .realityFragments(1e5)),
        Achievement(id: "rf_10m",  title: String(localized: "Reality Engine"),    detail: String(localized: "Hold 10M Reality Fragments"),   symbol: "sparkle", tier: .mythic,   goal: .realityFragments(1e7)),
        Achievement(id: "rf_1b",   title: String(localized: "Beyond Counting"),   detail: String(localized: "Hold 1B Reality Fragments"),    symbol: "sparkle", tier: .mythic,   goal: .realityFragments(1e9)),

        // ─── Wonders ─────────────────────────────────────────────────
        Achievement(id: "wonders_all", title: String(localized: "Wonder of Wonders"), detail: String(localized: "Build every Cosmic Wonder"), symbol: "building.columns.fill", tier: .mythic, goal: .wondersBuilt(WondersCatalog.all.count)),

        // ─── v4.0 Beyond the ceiling (single run, in orders of magnitude) ─
        Achievement(id: "sd_door",    title: String(localized: "Beyond the Ceiling"),   detail: String(localized: "Pass 1.8e308 ✦ in a single run"), symbol: "circle.hexagonpath.fill", tier: .mythic, goal: .runMagnitude(Dilation.threshold.log10Value)),
        Achievement(id: "sd_1e500",   title: String(localized: "Five Hundred Zeros"),   detail: String(localized: "Reach 1e500 ✦ in a single run"),  symbol: "sparkles", tier: .mythic, goal: .runMagnitude(500)),
        Achievement(id: "sd_1e1000",  title: String(localized: "The Thousandfold"),     detail: String(localized: "Reach 1e1000 ✦ in a single run"), symbol: "sparkles", tier: .mythic, goal: .runMagnitude(1_000)),
        Achievement(id: "sd_1e10000", title: String(localized: "Ten Thousand Zeros"),   detail: String(localized: "Reach 1e10,000 ✦ in a single run"), symbol: "sparkles", tier: .mythic, goal: .runMagnitude(10_000)),

        // ─── v4.0 Omniverse ──────────────────────────────────────────
        Achievement(id: "omni_1",     title: String(localized: "Echo of Everything"),   detail: String(localized: "Collapse the Omniverse"),          symbol: "circle.hexagonpath.fill", tier: .mythic, goal: .omniverseCount(1)),
        Achievement(id: "omni_10",    title: String(localized: "A Choir of Echoes"),    detail: String(localized: "Collapse the Omniverse 10 times"), symbol: "circle.hexagonpath.fill", tier: .mythic, goal: .omniverseCount(10)),
        Achievement(id: "echo_1k",    title: String(localized: "Resonance"),            detail: String(localized: "Earn 1,000 lifetime Echoes"),      symbol: "waveform", tier: .mythic, goal: .lifetimeEchoes(1_000)),
        Achievement(id: "veil_max",   title: String(localized: "Through the Veil"),     detail: String(localized: "Thin the Veil all the way"),       symbol: "aqi.medium", tier: .mythic, goal: .omniverseNodeLevel(id: OmniverseTree.veilId, level: 12)),
    ]

    static func achievement(id: String) -> Achievement? {
        all.first(where: { $0.id == id })
    }

    /// Achievements newly satisfied by `state` that are not yet in `unlocked`.
    /// Engine calls this every tick and folds the return into the unlocked set.
    static func newlyMet(state: GameState, unlocked: Set<String>) -> [Achievement] {
        all.filter { !unlocked.contains($0.id) && $0.goal.isMet(state: state) }
    }

    /// Cumulative +earnings multiplier from every unlocked achievement.
    /// 1.0 with none; ~1.35 with all 25 satisfied.
    static func multiplier(unlocked: Set<String>) -> Double {
        1.0 + unlocked.compactMap { achievement(id: $0)?.tier.bonus }.reduce(0, +)
    }
}
