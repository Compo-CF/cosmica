import SwiftUI

/// Main game screen — tap zone + generator list.
struct ObservatoryView: View {
    @Environment(GameEngine.self) var engine
    @Environment(HapticsManager.self) var haptics
    /// v3.0.1: adaptive tap-zone sizing. `.compact` = shorter iPhones (Plus/Pro
    /// landscape, or very small portrait). We shrink further there so the
    /// generator list has room to breathe.
    @Environment(\.verticalSizeClass) private var vSizeClass
    @Environment(IAPManager.self) private var iap
    @Environment(AdManager.self) private var ads
    /// v3.2 — orb skin picked in Settings (3.1's golden orb is one of them).
    @AppStorage(OrbSkin.storageKey) private var pickedSkin = ""
    @AppStorage(OrbSkin.legacyGoldenKey) private var legacyGolden = true
    @State private var floats: [Floater] = []
    /// v4.0.9 — measured heights that size the orb (see `orbSide`).
    @State private var screenHeight: CGFloat = 0
    @State private var headerHeight: CGFloat = 0

    private var skin: OrbSkin {
        OrbSkin.resolve(picked: pickedSkin, legacyGolden: legacyGolden,
                        state: engine.state, supporter: iap.supporterOwned, premium: iap.premiumOwned)
    }
    private static let gold = Color(red: 1.0, green: 0.80, blue: 0.32)

    struct Floater: Identifiable { let id = UUID(); let value: Big; let x: CGFloat }

    var body: some View {
        ZStack {
            background
            // v4.0.9 — banner overlap fix (1-star AU review: "banner ads cover the upgrades
            // completely"). On short phones (SE, mini, iPhone-on-iPad) with event banners and
            // large text, the fixed header + 194pt orb left the generator list ~0pt tall, so the
            // banner sat exactly where the list should be, and at accessibility sizes the stack
            // overflowed under the tab bar. Now:
            //  - the banner is a bottom safe-area inset, so the list always ends above it and
            //    nothing tappable can sit underneath it;
            //  - the orb shrinks (down to `minOrb`) so the list keeps `minListHeight`, and if even
            //    that can't fit, the whole screen scrolls as one list;
            //  - the HUD chrome caps Dynamic Type at xxxLarge (list rows still scale fully).
            Group {
                if layoutFits {
                    VStack(spacing: 0) {
                        hud
                        orbZone
                        generatorList
                    }
                } else {
                    // Too short even with the smallest orb (SE/mini + big text + event banners):
                    // the whole screen scrolls as one list, so the generators are never squeezed out.
                    ScrollView {
                        VStack(spacing: 0) {
                            hud
                            orbZone
                            BuyModePicker()
                            generatorRows.padding(.top, 8)
                        }
                    }
                    .accessibilityIdentifier("generatorList")
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
            .safeAreaInset(edge: .bottom, spacing: 0) {
                BannerAdSlot()
            }
            // Measured outside the inset, so the orb doesn't resize each time the banner cycles.
            .onGeometryChange(for: CGFloat.self) { $0.size.height } action: { screenHeight = $0 }
        }
    }

    /// v4.0.9 — room the generator list always keeps (buy-mode picker + ~2 rows).
    static let minListHeight: CGFloat = 220
    /// v4.0.9 — smallest the orb may shrink to so the list keeps `minListHeight`.
    static let minOrb: CGFloat = 88
    /// v4.0.9 — height of the banner slot when one may show (AdSizeBanner is 50pt).
    static let bannerHeight: CGFloat = 50

    /// v4.0.9 — height left for the orb once the HUD, banner and minimum list are placed.
    private var orbRoom: CGFloat {
        let banner = ads.removeAdsOwned ? 0 : Self.bannerHeight
        return screenHeight - banner - headerHeight - Self.minListHeight - 2 * tapZoneVerticalPad
    }

    /// v4.0.9 — orb size for this screen: full size when it fits, smaller on short screens.
    private var orbSide: CGFloat {
        guard screenHeight > 0, headerHeight > 0 else { return orbSize }
        return min(orbSize, max(Self.minOrb, orbRoom))
    }

    /// v4.0.9 — false when even the smallest orb leaves the list under `minListHeight`.
    private var layoutFits: Bool {
        screenHeight == 0 || headerHeight == 0 || orbRoom >= Self.minOrb
    }

    /// Currency HUD, tier strip and the time-limited banners (Dynamic Type capped).
    private var hud: some View {
        VStack(spacing: 0) {
            CurrencyBar()
            tierStrip
            SeasonalTrailBanner()   // v4.0.4/4.0.5 — Seasonal Trails (time-limited events)
            BlackFridayBanner()     // v4.0.6 — Black Friday 2026 sale (hidden outside the window)
            if let event = engine.state.activeEvent {
                eventBanner(event)
            }
        }
        .dynamicTypeSize(...DynamicTypeSize.xxxLarge)
        .onGeometryChange(for: CGFloat.self) { $0.size.height } action: { headerHeight = $0 }
    }

    private var orbZone: some View {
        tapZone
            .overlay(alignment: .topTrailing) { boostChip }
            .dynamicTypeSize(...DynamicTypeSize.xxxLarge)
    }

    /// Live banner shown while a Cosmic Event is running. Updates its own remaining-time
    /// text every second via a Timer.publish so the countdown feels responsive.
    private func eventBanner(_ event: CosmicEvent) -> some View {
        TimelineView(.periodic(from: .now, by: 1)) { context in
            let secs = max(0, engine.state.activeEventExpiresAt?.timeIntervalSince(context.date) ?? 0)
            HStack(spacing: 10) {
                Image(systemName: event.symbol)
                    .foregroundStyle(.orange)
                VStack(alignment: .leading, spacing: 2) {
                    Text(event.name).font(.subheadline.bold()).foregroundStyle(.white)
                    Text(event.detail).font(.caption).foregroundStyle(.orange)
                }
                Spacer()
                Text(Formatter.duration(secs))
                    .font(.caption.bold())
                    .foregroundStyle(.orange)
                    .monospacedDigit()
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 8)
            .background(
                LinearGradient(colors: [.orange.opacity(0.28), .red.opacity(0.14)], startPoint: .leading, endPoint: .trailing),
                in: RoundedRectangle(cornerRadius: 10)
            )
            .overlay(
                RoundedRectangle(cornerRadius: 10).stroke(Color.orange.opacity(0.5), lineWidth: 1)
            )
        }
        .padding(.horizontal)
        .padding(.top, 2)
    }

    // MARK: - v3.4.1 boost chip

    /// A small corner chip by the orb: while a 2× boost runs it shows the time
    /// left; otherwise, once a rewarded ad is loaded, it offers a free hour.
    /// Hidden for brand-new players and whenever there's no ad to show, so it
    /// never sits there as a dead button.
    @ViewBuilder
    private var boostChip: some View {
        TimelineView(.periodic(from: .now, by: 1)) { context in
            let left = max(0, engine.state.adBoostExpiresAt?.timeIntervalSince(context.date) ?? 0)
            if left > 0 {
                Label("\(GameState.boostText(engine.state.boostMultiplier)) · \(Formatter.duration(left))", systemImage: "bolt.fill")   // v4.0.3: ×paid
                    .font(.caption.weight(.bold))
                    .monospacedDigit()
                    .foregroundStyle(.black)
                    .padding(.horizontal, 9).padding(.vertical, 5)
                    .background(Color.yellow, in: Capsule())
                    .padding(.trailing, 12)
            } else if ads.rewardedReady && engine.state.totalGeneratorsBought >= 10 {
                Button {
                    ads.watch(placement: "chip_boost", onReward: {
                        engine.grantAdBoost()   // v4.0.3 — capped ad grant
                        haptics.upgrade()
                    })
                } label: {
                    Label("2× free · \(engine.boostLabel(3600))", systemImage: "play.rectangle.fill")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(.yellow)
                        .padding(.horizontal, 9).padding(.vertical, 5)
                        .background(Color.yellow.opacity(0.15), in: Capsule())
                        .overlay(Capsule().stroke(Color.yellow.opacity(0.5), lineWidth: 1))
                }
                .padding(.trailing, 12)
            }
        }
    }

    // MARK: - Components

    /// v4.0 — the sky takes the colour of the furthest layer the player has reached,
    /// so the home screen itself changes as they climb (plan phase 4, "hero scene").
    private var homeLayer: DSLayer {
        let s = engine.state
        if s.omniverseDoorOpen { return .omniverse }
        if s.multiverseCount > 0 { return .multiverse }
        if s.cosmosCount > 0 { return .cosmos }
        if s.totalBigBangs > 0 { return .bigBang }
        return .core
    }

    private var background: some View {
        DSLayerBackground(layer: homeLayer)
        .overlay {
            // Stars
            Canvas { ctx, size in
                let seed: UInt64 = 0xC051_CA00_C051_CA00
                var rng = SeededGenerator(seed: seed)
                for _ in 0..<120 {
                    let x = CGFloat(rng.next01()) * size.width
                    let y = CGFloat(rng.next01()) * size.height
                    let r = CGFloat(0.5 + rng.next01() * 1.6)
                    let opacity = 0.3 + rng.next01() * 0.7
                    ctx.fill(Path(ellipseIn: CGRect(x: x, y: y, width: r, height: r)),
                             with: .color(Color.white.opacity(opacity)))
                }
            }
            .allowsHitTesting(false)
        }
        .ignoresSafeArea()
    }

    private var tierStrip: some View {
        let tier = engine.state.currentTier
        return HStack {
            Image(systemName: tier.symbol).foregroundStyle(tier.color)
            Text(tier.title).font(.subheadline.weight(.semibold)).foregroundStyle(.white)
            if iap.supporterOwned {
                Label("Supporter", systemImage: "star.fill")
                    .font(.caption2.weight(.bold))
                    .foregroundStyle(.black)
                    .padding(.horizontal, 7).padding(.vertical, 2)
                    .background(Self.gold, in: Capsule())
            }
            Spacer()
            Text("×\(String(format: "%.2f", locale: Formatter.locale, tier.multiplier))").font(.caption.bold()).foregroundStyle(tier.color)
        }
        .padding(.horizontal)
        .padding(.vertical, 8)
    }

    /// v3.0.1: adaptive tap-orb size. Shorter iPhones lose ~30pt in the orb
    /// and matching padding so the generator list gets 1-2 more visible rows.
    private var orbSize: CGFloat { vSizeClass == .compact ? 140 : 170 }
    private var orbSymbolSize: CGFloat { vSizeClass == .compact ? 40 : 48 }
    private var tapZoneVerticalPad: CGFloat { vSizeClass == .compact ? 8 : 12 }

    private var tapZone: some View {
        orb(side: orbSide)
            .frame(maxWidth: .infinity)
            .padding(.vertical, tapZoneVerticalPad)
            .contentShape(Rectangle())
            .onTapGesture {
                let v = engine.manualTap()
                haptics.tap()
                let floater = Floater(value: v, x: CGFloat.random(in: -40...40))
                withAnimation(.easeOut(duration: 0.7)) {
                    floats.append(floater)
                }
                DispatchQueue.main.asyncAfter(deadline: .now() + 0.7) {
                    floats.removeAll { $0.id == floater.id }
                }
            }
    }

    /// The orb drawn at `orbSize` points (v4.0.9: size passed in, see `orbSide`).
    private func orb(side orbSize: CGFloat) -> some View {
        let orbSymbolSize = self.orbSymbolSize * orbSize / self.orbSize
        return ZStack {
            // v3.2: the picked skin's colour, or the tier colour by default.
            let skin = self.skin
            let orbColor = skin.core ?? engine.state.currentTier.color
            let skinned = skin != .tier
            Circle()
                .fill(RadialGradient(
                    colors: [orbColor.opacity(0.9),
                             (skinned ? skin.accent : orbColor).opacity(0.2),
                             .clear],
                    center: .center, startRadius: 5, endRadius: orbSize * 0.57))
                .frame(width: orbSize, height: orbSize)
                .overlay {
                    Image(systemName: "sparkles")
                        .font(.system(size: orbSymbolSize))
                        .foregroundStyle(skinned ? AnyShapeStyle(LinearGradient(colors: [.white, skin.accent],
                                                                                startPoint: .top, endPoint: .bottom))
                                                 : AnyShapeStyle(Color.white))
                        .shadow(color: orbColor, radius: skinned ? 20 : 14)
                }

            ForEach(floats) { f in
                Text("+\(Formatter.short(f.value))")
                    .font(.title3.bold())
                    .foregroundStyle(.white)
                    .offset(x: f.x, y: -(orbSize * 0.5 + 10))
                    .transition(.move(edge: .top).combined(with: .opacity))
                    .id(f.id)
            }
        }
    }

    private var generatorList: some View {
        VStack(spacing: 8) {
            BuyModePicker()
            ScrollView {
                generatorRows
            }
            .accessibilityIdentifier("generatorList")
        }
    }

    private var generatorRows: some View {
        LazyVStack(spacing: 10) {
            ForEach(engine.state.generators) { gen in
                GeneratorRow(generator: gen)
            }
        }
        .padding(.horizontal)
        .padding(.bottom, 16)
    }
}

/// Tiny seeded RNG for deterministic starfield rendering (so the sky doesn't reshuffle every frame).
private struct SeededGenerator {
    var state: UInt64
    init(seed: UInt64) { self.state = seed == 0 ? 1 : seed }
    mutating func next() -> UInt64 {
        state ^= state &<< 13
        state ^= state &>> 7
        state ^= state &<< 17
        return state
    }
    mutating func next01() -> Double {
        Double(next() % 10_000) / 10_000.0
    }
}
