import SwiftUI

/// v3.0 — paginated "here's what's new" walkthrough. Four cards covering the
/// major features returning players should re-notice: the new Automation Core
/// (Phase 1-5 of the release), plus three long-standing systems that endgame
/// players sometimes miss — Generator Specialization, Cosmic Tree, Cosmic
/// Wonders.
///
/// Shown once per install per major version, gated in `RootView` by
/// `@AppStorage("hasSeenWhatsNew_3_4")`. Update the copy AND rename the
/// AppStorage key each major-version release so a new "what's new" fires
/// exactly once after that version installs.
struct WhatsNewSheet: View {
    let onDismiss: () -> Void

    @State private var pageIndex: Int = 0

    /// Cards in order. Automation first (the thing they'll open the app to
    /// explore), then three system reminders that compound with automation.
    private let cards: [Card] = [
        // v3.4 — the third prestige layer, a free daily warp, bigger shard packs.
        Card(
            eyebrow: String(localized: "New in 3.4"),
            title: String(localized: "The Multiverse"),
            subtitle: String(localized: "A third layer past True Cosmos, and more to claim every day."),
            icon: "circle.circle.fill",
            tintGradient: [.purple, .orange],
            bullets: [
                Bullet(icon: "circle.circle.fill",   text: String(localized: "Multiverse Collapse — after 10 cosmoi, trade Reality Fragments for Void Sparks: permanent Stardust and fragment bonuses.")),
                Bullet(icon: "leaf.circle.fill",     text: String(localized: "Three Void Wonders: keep shards through True Cosmos, double Big Bang shards, double Reality Fragments.")),
                Bullet(icon: "clock.arrow.2.circlepath", text: String(localized: "A free 30-minute Time Warp once a day in the Shop, for watching an ad.")),
                Bullet(icon: "diamond.fill",         text: String(localized: "Shard packs are bigger (3 and 30 Big Bangs' worth) and show what they'll unlock."))
            ],
            footnote: String(localized: "The Multiverse opens from the True Cosmos screen.")
        ),
        // v3.3 — depth for long-running universes (from an Oct 2026 App Store review).
        Card(
            eyebrow: String(localized: "New in 3.3"),
            title: String(localized: "Deeper Cosmos"),
            subtitle: String(localized: "More to build, and real choices to make."),
            icon: "hammer.circle.fill",
            tintGradient: [.orange, .pink],
            bullets: [
                Bullet(icon: "flame.circle.fill",    text: String(localized: "Specializations are real choices now: Overcharged, Resonant, Night Shift or Thrifty. Each wins in a different situation.")),
                Bullet(icon: "star.fill",            text: String(localized: "Stellar ranks — Cosmic Tree production nodes keep going past their max, multiplying their effect.")),
                Bullet(icon: "building.columns.fill", text: String(localized: "Wonders level up, and three new ones: Time Lens, Event Horizon and the Stellar Forge.")),
                Bullet(icon: "flame.fill",           text: String(localized: "Kindling — early Big Bangs pay ×3 shards until you've earned enough for the whole Cosmic Tree."))
            ],
            footnote: String(localized: "Unspent shards still boost earnings, so every rank and Wonder level is an invest-or-hoard choice.")
        ),
        // v3.2 — the long game. Shown first to upgrading players; the 3.0
        // cards after it still work as a primer for new installs.
        Card(
            eyebrow: String(localized: "New in 3.2"),
            title: String(localized: "The Long Game"),
            subtitle: String(localized: "New goals for every stage, and a reason to come back each week."),
            icon: "star.circle.fill",
            tintGradient: [.yellow, .orange],
            bullets: [
                Bullet(icon: "calendar",             text: String(localized: "Weekly Challenge — a new goal every Monday on the Big Bang tab. Each one earns a Challenge Star: +10% earnings, forever.")),
                Bullet(icon: "rosette",              text: String(localized: "18 new achievements, including Mythic goals for the longest-running universes.")),
                Bullet(icon: "circle.fill",          text: String(localized: "Earn new tap orbs — Aurora, Nebula, Pulsar and Void. Pick yours in Settings.")),
                Bullet(icon: "music.note",           text: String(localized: "Sound and music — soft effects and an ambient soundtrack. Switch either off in Settings."))
            ],
            footnote: String(localized: "Unclaimed challenge rewards are added automatically when the week ends.")
        ),
        Card(
            eyebrow: String(localized: "New in 3.0"),
            title: String(localized: "Automation"),
            subtitle: String(localized: "Your universe now runs on its own."),
            icon: "gearshape.2.fill",
            tintGradient: [.orange, .yellow],
            bullets: [
                Bullet(icon: "circle.grid.3x3.fill", text: String(localized: "Auto-buy generators — toggle the gear on any of your first four generators right away. The Autonomy branch on the Cosmic Tree extends it to the rest.")),
                Bullet(icon: "burst.fill",           text: String(localized: "Auto-Big-Bang — pick a shard threshold in the Big Bang tab, and prestige runs itself.")),
                Bullet(icon: "circle.hexagongrid.fill", text: String(localized: "Auto-spend Cosmic Shards — banked shards flow into your cheapest tree node after every Big Bang.")),
                Bullet(icon: "bell.badge.fill",      text: String(localized: "Optional local notifications when your reactor is ready."))
            ],
            footnote: String(localized: "Try 4 hours free by watching an ad in the Shop, or unlock Automation Core forever.")
        ),
        Card(
            eyebrow: String(localized: "Long-press to commit"),
            title: String(localized: "Generator Specialization"),
            subtitle: String(localized: "Each generator can lock in one permanent buff."),
            icon: "flame.circle.fill",
            tintGradient: [.pink, .purple],
            bullets: [
                Bullet(icon: "hand.tap.fill",        text: String(localized: "Tap the info icon on any owned generator to open its detail sheet.")),
                Bullet(icon: "arrow.triangle.branch", text: String(localized: "Pick a specialization — the choice is permanent for this Big Bang cycle.")),
                Bullet(icon: "arrow.clockwise",       text: String(localized: "Specializations reset at every Big Bang, so experiment freely."))
            ],
            footnote: String(localized: "Specialization unlocks after you've bought a handful of that generator.")
        ),
        Card(
            eyebrow: String(localized: "◈ Cosmic Shards → permanent upgrades"),
            title: String(localized: "The Cosmic Tree"),
            subtitle: String(localized: "Every Big Bang leaves you with Cosmic Shards. Spend them here."),
            icon: "circle.hexagongrid.fill",
            tintGradient: [.cyan, .blue],
            bullets: [
                Bullet(icon: "sparkles",              text: String(localized: "Levels persist across every Big Bang — permanent power.")),
                Bullet(icon: "scope",                 text: String(localized: "Cluster nodes buff whole tiers of generators at once.")),
                Bullet(icon: "gearshape.2.fill",      text: String(localized: "The Autonomy branch extends auto-buy to your higher generator clusters."))
            ],
            footnote: String(localized: "Unspent Cosmic Shards ALSO grant +2% earnings each — a real invest-or-hoard choice.")
        ),
        Card(
            eyebrow: String(localized: "5 permanent unlocks"),
            title: String(localized: "Cosmic Wonders"),
            subtitle: String(localized: "Wonders survive Big Bang AND True Cosmos."),
            icon: "building.columns.fill",
            tintGradient: [.yellow, .orange],
            bullets: [
                Bullet(icon: "clock.fill",            text: String(localized: "Chronosphere — +12h offline earning cap")),
                Bullet(icon: "sparkles",              text: String(localized: "Nexus Lattice — ×3 stardust during Cosmic Events")),
                Bullet(icon: "burst.fill",            text: String(localized: "Voidkeeper — +50% Big Bang shard yield")),
                Bullet(icon: "hand.tap.fill",         text: String(localized: "Multiverse Engine — ×2 manual tap value")),
                Bullet(icon: "infinity.circle.fill",  text: String(localized: "Absolute Aperture — +25% Reality Fragments per True Cosmos"))
            ],
            footnote: String(localized: "The Wonders tab appears once you've completed at least one True Cosmos.")
        )
    ]

    var body: some View {
        VStack(spacing: 0) {
            topBar
            TabView(selection: $pageIndex) {
                ForEach(cards.indices, id: \.self) { i in
                    card(cards[i])
                        .tag(i)
                }
            }
            .tabViewStyle(.page(indexDisplayMode: .always))
            .indexViewStyle(.page(backgroundDisplayMode: .always))
            bottomButton
        }
        .background(background)
    }

    private var topBar: some View {
        HStack {
            Text("What's New")
                .font(.headline)
                .foregroundStyle(.white)
            Spacer()
            Button("Skip") {
                onDismiss()
            }
            .font(.subheadline)
            .foregroundStyle(.secondary)
        }
        .padding(.horizontal, 20)
        .padding(.top, 20)
    }

    private func card(_ c: Card) -> some View {
        ScrollView {
            VStack(spacing: 20) {
                heroIcon(icon: c.icon, gradient: c.tintGradient)
                    .padding(.top, 12)
                VStack(spacing: 8) {
                    Text(c.eyebrow.uppercased())
                        .font(.caption.bold())
                        .foregroundStyle(.secondary)
                        .tracking(1.2)
                    Text(c.title)
                        .font(.largeTitle.bold())
                        .foregroundStyle(.white)
                        .multilineTextAlignment(.center)
                    Text(c.subtitle)
                        .font(.title3)
                        .foregroundStyle(.secondary)
                        .multilineTextAlignment(.center)
                }
                VStack(alignment: .leading, spacing: 14) {
                    ForEach(c.bullets.indices, id: \.self) { i in
                        bulletRow(c.bullets[i], tint: c.tintGradient.first ?? .white)
                    }
                }
                .padding(.horizontal, 4)
                if !c.footnote.isEmpty {
                    Text(c.footnote)
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                        .multilineTextAlignment(.center)
                        .padding(.top, 4)
                }
                Spacer(minLength: 30)  // room above the page indicator
            }
            .padding(.horizontal, 24)
            .padding(.top, 12)
        }
    }

    private func heroIcon(icon: String, gradient: [Color]) -> some View {
        ZStack {
            Circle()
                .fill(LinearGradient(colors: gradient,
                                     startPoint: .topLeading, endPoint: .bottomTrailing))
                .frame(width: 96, height: 96)
                .shadow(color: (gradient.first ?? .white).opacity(0.55), radius: 22)
            Image(systemName: icon)
                .font(.system(size: 44, weight: .bold))
                .foregroundStyle(.white)
        }
    }

    private func bulletRow(_ b: Bullet, tint: Color) -> some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: b.icon)
                .font(.subheadline)
                .foregroundStyle(tint)
                .frame(width: 24, alignment: .center)
                .padding(.top, 3)
            Text(b.text)
                .font(.subheadline)
                .foregroundStyle(.white)
                .fixedSize(horizontal: false, vertical: true)
            Spacer(minLength: 0)
        }
    }

    private var bottomButton: some View {
        Button {
            if pageIndex < cards.count - 1 {
                withAnimation(.easeInOut(duration: 0.25)) {
                    pageIndex += 1
                }
            } else {
                onDismiss()
            }
        } label: {
            HStack {
                Text(pageIndex < cards.count - 1 ? String(localized: "Next") : String(localized: "Get Started"))
                    .font(.headline)
                if pageIndex < cards.count - 1 {
                    Image(systemName: "chevron.right")
                        .font(.subheadline.bold())
                }
            }
            .frame(maxWidth: .infinity, minHeight: 54)
            .background(
                LinearGradient(colors: [.purple, .indigo],
                               startPoint: .leading, endPoint: .trailing),
                in: RoundedRectangle(cornerRadius: 14)
            )
            .foregroundStyle(.white)
        }
        .padding(.horizontal, 20)
        .padding(.bottom, 24)
        .padding(.top, 4)
    }

    private var background: some View {
        ZStack {
            Color.black
            RadialGradient(
                colors: [Color.purple.opacity(0.35), .clear],
                center: .top, startRadius: 20, endRadius: 400
            )
        }
        .ignoresSafeArea()
    }

    // MARK: - Data model

    private struct Card {
        let eyebrow: String
        let title: String
        let subtitle: String
        let icon: String
        let tintGradient: [Color]
        let bullets: [Bullet]
        let footnote: String
    }

    private struct Bullet {
        let icon: String
        let text: String
    }
}
