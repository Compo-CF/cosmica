import SwiftUI

/// v4.1.5 — how many levels one tap on a tree node buys (up to).
enum TreeBuyMode: String, CaseIterable, Identifiable {
    case one = "1"
    case ten = "10"
    case max = "Max"

    var id: String { rawValue }

    var limit: Int {
        switch self {
        case .one: return 1
        case .ten: return 10
        case .max: return .max
        }
    }
}

/// The Cosmic tree — spend Cosmic Shards (◈) on permanent, level-able upgrades.
/// Shards are also a passive multiplier (+2% each while unspent), so every level
/// bought is a real invest-or-hoard tradeoff.
struct CosmicTreeView: View {
    @Environment(GameEngine.self) var engine
    @Environment(HapticsManager.self) var haptics
    @AppStorage("treeBuyMode") private var buyMode: TreeBuyMode = .one

    var body: some View {
        ZStack {
            DSLayerBackground(layer: .bigBang)
            ScrollView {
                VStack(spacing: 12) {
                    balanceHeader
                    buyModePicker
                    ForEach(CosmicTree.skills) { skill in
                        skillRow(skill)
                    }
                }
                .padding(.horizontal)
                .padding(.bottom, 24)
            }
        }
        .navigationTitle("Cosmic Tree")
        .navigationBarTitleDisplayMode(.inline)
        .toolbarBackground(Color.black, for: .navigationBar)
        .toolbarColorScheme(.dark, for: .navigationBar)
    }

    private var balanceHeader: some View {
        VStack(spacing: 6) {
            HStack {
                Image(systemName: "diamond.fill").foregroundStyle(.cyan)
                Text("\(Formatter.short(engine.state.cosmicShards)) ◈ Cosmic Shards")
                    .font(.headline).foregroundStyle(.white).monospacedDigit()
                Spacer()
                Text("Passive: \(Formatter.multiplier(engine.state.shardMultiplier))")
                    .font(.caption).foregroundStyle(.secondary)
            }
            Text("Each un-spent Shard gives +2% earnings. Spending them here reduces that passive bonus.")
                .font(.caption2).foregroundStyle(.secondary)
                .frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding()
        .background(.ultraThinMaterial, in: RoundedRectangle(cornerRadius: 12))
        .padding(.top, 8)
    }

    /// v4.1.5 — 1 / 10 / Max per tap. Late Stellar ranks run to the hundreds.
    private var buyModePicker: some View {
        VStack(spacing: 6) {
            HStack(spacing: 6) {
                ForEach(TreeBuyMode.allCases) { mode in
                    Button {
                        if buyMode != mode { haptics.purchase() }
                        buyMode = mode
                    } label: {
                        Text(mode == .max ? String(localized: "Max") : mode.rawValue)
                            .font(.caption.bold())
                            .monospacedDigit()
                            .frame(maxWidth: .infinity, minHeight: 30)
                            .background(buyMode == mode ? Color.cyan : Color.white.opacity(0.06),
                                        in: RoundedRectangle(cornerRadius: 8))
                            .foregroundStyle(buyMode == mode ? .black : .secondary)
                    }
                    .buttonStyle(.plain)
                    .accessibilityAddTraits(buyMode == mode ? .isSelected : [])
                }
            }
            if buyMode != .one {
                Text("Each tap spends up to half your shards, or buys one level if that is all you can afford.")
                    .font(.caption2).foregroundStyle(.secondary)
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
        }
        .padding(8)
        .background(.ultraThinMaterial, in: RoundedRectangle(cornerRadius: 12))
    }

    private func skillRow(_ skill: CosmicSkill) -> some View {
        let level = engine.cosmicSkillLevel(skill.id)
        let ranks = max(0, level - skill.maxLevel)
        let regularDone = level >= skill.maxLevel
        let maxed = regularDone && !skill.hasRanks
        let purchase = engine.cosmicSkillPurchase(skill.id, mode: buyMode)
        let canAfford = purchase.count > 0
        let cost = canAfford ? purchase.cost : (engine.cosmicSkillCost(skill.id) ?? .zero)
        // v3.3 — past max, production nodes keep going as Stellar ranks (gold).
        let tint: Color = regularDone && skill.hasRanks ? Self.stellar : .cyan

        return HStack(spacing: 14) {
            Image(systemName: skill.symbol)
                .font(.title2)
                .frame(width: 40, height: 40)
                .foregroundStyle(tint)
                .background(tint.opacity(0.18), in: RoundedRectangle(cornerRadius: 10))

            VStack(alignment: .leading, spacing: 3) {
                HStack {
                    Text(skill.name).font(.subheadline.bold()).foregroundStyle(.white)
                    Spacer()
                    Text(ranks > 0 ? String(localized: "Lv \(skill.maxLevel) · ★\(ranks)") : String(localized: "Lv \(min(level, skill.maxLevel))/\(skill.maxLevel)"))
                        .font(.caption.bold())
                        .foregroundStyle(maxed ? .green : (ranks > 0 ? Self.stellar : .secondary))
                        .monospacedDigit()
                }
                Text(skill.detail).font(.caption).foregroundStyle(.secondary)
                if regularDone, let rank = skill.rankMultiplier {
                    Text("Stellar rank: ×\(String(format: "%.2f", locale: Formatter.locale, rank)) per rank (4× the cost each time)")
                        .font(.caption2).foregroundStyle(Self.stellar)
                } else {
                    ProgressView(value: Double(min(level, skill.maxLevel)), total: Double(skill.maxLevel)).tint(.cyan)
                }
            }

            if maxed {
                Image(systemName: "checkmark.seal.fill").foregroundStyle(.green)
            } else {
                Button {
                    if engine.buyCosmicSkill(skill.id, mode: buyMode) { haptics.skillUnlock() } else { haptics.error() }
                } label: {
                    VStack(spacing: 1) {
                        if purchase.count > 1 { Text("+\(purchase.count)").font(.caption2.bold()) }
                        Text("\(Formatter.short(cost)) ◈").font(.caption.bold())
                    }
                        .monospacedDigit()
                        .padding(.vertical, 6).padding(.horizontal, 10)
                        .background(canAfford ? tint : Color.gray.opacity(0.3),
                                    in: RoundedRectangle(cornerRadius: 8))
                        .foregroundStyle(.black)
                }
                .disabled(!canAfford)
            }
        }
        .padding(12)
        .background(.ultraThinMaterial, in: RoundedRectangle(cornerRadius: 14))
    }

    private static let stellar = Color(red: 1.0, green: 0.80, blue: 0.32)
}
