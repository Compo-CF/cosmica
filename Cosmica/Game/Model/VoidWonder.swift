import Foundation

/// v3.4 — Wonders bought with Void Sparks, the Multiverse Collapse currency.
/// Like Cosmic Wonders they survive every reset. Levels live in
/// `GameState.wonderLevels` under their `void_` ids; they are deliberately kept
/// out of `builtWonderIds`, which counts the shard Wonders (and their
/// achievements).
///
/// Spending sparks lowers the passive bonus unspent sparks give, the same
/// invest-or-hoard choice shards have always been.
struct VoidWonder: Identifiable, Hashable {
    let id: String
    let title: String
    let flavor: String
    let symbol: String
    let colorHex: String
    let multiverseRequired: Int
    /// Spark cost of level 1; each later level costs `costGrowth` × the last.
    let sparkCost: Double
    let costGrowth: Double
    /// 0 = no limit.
    let maxLevel: Int

    /// v4.0 — `Big` (unlimited levels).
    func cost(toReachLevel level: Int) -> Big {
        Big.power(costGrowth, Double(max(0, level - 1))) * sparkCost
    }

    func effect(atLevel level: Int) -> String {
        let l = max(1, level)
        switch id {
        case VoidWonderCatalog.seedId:
            return String(localized: "Keep \(Int(VoidWonderCatalog.carryPerLevel * 100 * Double(min(l, maxLevel))))% of your Cosmic Shards through every True Cosmos")
        case VoidWonderCatalog.furnaceId:
            return String(localized: "Big Bangs pay ×\(Formatter.count(Big.power(2, Double(l)))) Cosmic Shards")
        case VoidWonderCatalog.prismId:
            return String(localized: "True Cosmos pays ×\(Formatter.count(Big.power(2, Double(l)))) Reality Fragments")
        default:
            return ""
        }
    }
}

enum VoidWonderCatalog {
    static let seedId = "void_seed"
    static let furnaceId = "void_furnace"
    static let prismId = "void_prism"

    /// Null Seed: share of Cosmic Shards kept through True Cosmos, per level.
    static let carryPerLevel = 0.10

    static let all: [VoidWonder] = [
        VoidWonder(id: seedId, title: String(localized: "Null Seed"),
                   flavor: String(localized: "A grain of nothing that remembers what the last universe held."),
                   symbol: "leaf.circle.fill", colorHex: "8C7CFF",
                   multiverseRequired: 1, sparkCost: 2, costGrowth: 2, maxLevel: 5),
        VoidWonder(id: furnaceId, title: String(localized: "Spark Furnace"),
                   flavor: String(localized: "It burns the space between universes and leaves shards in the ash."),
                   symbol: "flame.circle.fill", colorHex: "FF7A45",
                   // v3.4.1: each level ×9 the last (was ×3) — ×2 shards for ×3
                   // the cost compounded too fast. Levels already built keep their effect.
                   multiverseRequired: 1, sparkCost: 3, costGrowth: 9, maxLevel: 0),
        VoidWonder(id: prismId, title: String(localized: "Fragment Prism"),
                   flavor: String(localized: "Split one collapsing cosmos and it falls into many."),
                   symbol: "rhombus.fill", colorHex: "5CE1E6",
                   // v3.4.1: ×16 per level (was ×4), same reason as the Furnace.
                   multiverseRequired: 2, sparkCost: 5, costGrowth: 16, maxLevel: 0),
    ]

    static func wonder(id: String) -> VoidWonder? { all.first { $0.id == id } }
}
