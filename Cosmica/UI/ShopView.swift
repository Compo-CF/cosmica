import SwiftUI
import StoreKit

struct ShopView: View {
    @Environment(GameEngine.self) var engine
    @Environment(AdManager.self) var ads
    @Environment(IAPManager.self) var iap
    @Environment(HapticsManager.self) var haptics
    @Environment(AutomationManager.self) var automation
    @Environment(ReviewPrompter.self) var reviewPrompter

    @State private var adUnavailableAlert = false
    @State private var purchaseErrorAlert = false
    @State private var purchaseErrorMessage = ""
    /// v3.4 — cards already counted as seen during this visit to the Shop.
    @State private var seenThisVisit: Set<String> = []

    private var stats: ShopStats { ShopStats.shared }

    var body: some View {
        NavigationStack {
            ZStack {
                DSLayerBackground(layer: .core)   // v4.0.1 design system
                ScrollView {
                    // v3.4 — Lazy, so a card's onAppear means it actually scrolled
                    // on screen (ShopStats counts it as seen).
                    LazyVStack(spacing: 16) {
                        CurrencyBar().background(.clear)
                        switch iap.premiumOffer {
                        case .ultimate, .deluxe: premiumCard
                        case .completeSet:       completeSetCard
                        case .none:              EmptyView()
                        }
                        if !iap.removeAdsOwned && !iap.automationCoreOwned {
                            bundleCard.seen("everything_bundle", in: self)
                        }
                        if IAPManager.showsStandaloneRemoveAds(
                            iap.entitlements,
                            removeAdsLoaded: iap.product(for: IAPManager.removeAdsProductId) != nil) {
                            removeAdsCard.seen("removeads", in: self)
                        }
                        sectionHeader(String(localized: "Time Warp"))
                        timeWarpCard.seen("timewarp", in: self)
                        sectionHeader(String(localized: "Earnings Boost"))
                        // v3.3 — permanent ×2; only shown once StoreKit has it (or it's owned).
                        if iap.doublerOwned || iap.product(for: IAPManager.stardustDoublerProductId) != nil {
                            doublerCard.seen("stardust_doubler", in: self)
                        }
                        boost2xCard.seen("boost", in: self)
                        sectionHeader(String(localized: "Offline Catch-Up"))
                        offlineCatchUpCard.seen("offline", in: self)
                        sectionHeader(String(localized: "Cosmic Shards"))
                        shardsPackCard(productId: IAPManager.shardsSmallProductId,
                                       pack: GameEngine.smallShardPack, icon: "diamond", color: .cyan)
                            .seen("shards_pack_small", in: self)
                        shardsPackCard(productId: IAPManager.shardsLargeProductId,
                                       pack: GameEngine.largeShardPack, icon: "diamond.fill", color: .teal)
                            .seen("shards_pack_large", in: self)
                        // v4.0.3 — only once StoreKit has it, so a new product never shows "Loading…".
                        if iap.product(for: IAPManager.shardsHugeProductId) != nil {
                            shardsPackCard(productId: IAPManager.shardsHugeProductId,
                                           pack: GameEngine.hugeShardPack, icon: "sparkles", color: .indigo,
                                           tag: String(localized: "Best value"))
                                .seen("shards_pack_huge", in: self)
                        }
                        sectionHeader(String(localized: "Automation"))
                        automationCard.seen("automation_core", in: self)
                        if iap.supporterOwned || iap.product(for: IAPManager.supporterProductId) != nil {
                            sectionHeader(String(localized: "Support the Developer"))
                            supporterCard.seen("supporter", in: self)
                        }
                        // v3.5 — cross-promo to Anthony's other games. Zero cost,
                        // zero disruption; a tap opens the App Store product page
                        // inline via SKStoreProductViewController.
                        StudioShelfView()
                            .padding(.top, 8)
                        restoreButton
                        BannerAdSlot()
                    }
                    .padding(.bottom, 24)
                }
            }
            .navigationTitle("Shop")
            // 3.3.1 — if the launch-time product load failed (offline, slow
            // network), try again whenever the Shop opens.
            .task {
                if iap.products.isEmpty { await iap.loadProducts() }
            }
            .onAppear {
                seenThisVisit = []
                stats.open()
            }
            .onDisappear {
                Task { await ShopStats.shared.flush() }
            }
            .toolbarBackground(Color.black, for: .navigationBar)
            .toolbarColorScheme(.dark, for: .navigationBar)
            .alert("Ad not ready yet", isPresented: $adUnavailableAlert) {
                Button("OK", role: .cancel) {}
            } message: {
                Text("AdMob hasn't loaded the next ad yet — this is common with brand-new ad accounts. Try again in a minute or two; the app retries automatically in the background.")
            }
            .alert("Purchase Unavailable", isPresented: $purchaseErrorAlert) {
                Button("OK", role: .cancel) {}
            } message: {
                Text(purchaseErrorMessage.isEmpty
                     ? String(localized: "This item isn't available right now. The App Store may still be preparing the products — try again in a few minutes.")
                     : purchaseErrorMessage)
            }
        }
    }

    /// Count a card as seen once per visit.
    @MainActor
    fileprivate func markSeen(_ card: String) {
        guard !seenThisVisit.contains(card) else { return }
        seenThisVisit.insert(card)
        stats.view(card)
    }

    // MARK: - Sections

    private func sectionHeader(_ text: String) -> some View {
        HStack {
            Text(text)
                .font(.headline)
                .foregroundStyle(.white)
            Spacer()
        }
        .padding(.horizontal)
        .padding(.top, 8)
    }

    // v3.4 — the premium tier. Ultimate for players who own none of its parts;
    // Deluxe Upgrade for Everything Bundle owners (Apple has no upgrade
    // pricing). `IAPManager.premiumOffer` never offers anything already owned.
    // Shown only once StoreKit has loaded the product: never a made-up price.
    @ViewBuilder
    private var premiumCard: some View {
        let ultimate = iap.premiumOffer == .ultimate
        let productId = ultimate ? IAPManager.ultimateBundleProductId : IAPManager.deluxeUpgradeProductId
        if let price = iap.displayPrice(for: productId) {
            // v4.0.6 — Black Friday: StoreKit already charges the sale price (scheduled in ASC);
            // this only labels it, and only while it's really below the remembered price.
            let regular = BlackFridaySale.regular(productId)
            let sale = BlackFridaySale.onSale(now: Date(), price: iap.product(for: productId)?.price,
                                              regular: regular?.price)
            let parts = ultimate
                ? [IAPManager.removeAdsProductId, IAPManager.automationCoreProductId,
                   IAPManager.stardustDoublerProductId, IAPManager.supporterProductId]
                : [IAPManager.stardustDoublerProductId, IAPManager.supporterProductId]
            let bullets: [(icon: String, text: String)] = (ultimate ? [
                ("rectangle.slash", String(localized: "No banner or pop-up ads. Optional bonus videos stay.")),
                ("gearshape.2.fill", String(localized: "Automation Core: auto-buys generators and upgrades, plus auto-Big-Bang")),
            ] : []) + [
                ("infinity.circle.fill", String(localized: "Stardust Doubler: every Stardust ×2, forever")),
                ("star.circle.fill", String(localized: "Supporter Pack: golden orb and Supporter badge")),
                ("circle.circle.fill", String(localized: "The Singularity orb, only in this pack")),
            ]
            cardBackground {
                VStack(alignment: .leading, spacing: 12) {
                    HStack(spacing: 10) {
                        Text(sale ? String(localized: "BLACK FRIDAY SALE") : (ultimate ? String(localized: "EVERYTHING") : String(localized: "UPGRADE YOUR BUNDLE")))
                            .lineLimit(1).minimumScaleFactor(0.6)   // v4.0.1 — tags stay on one line
                            .font(.caption2.bold())
                            .foregroundStyle(.black)
                            .padding(.horizontal, 8)
                            .padding(.vertical, 3)
                            .background(DSLayer.core.gradient,
                                        in: Capsule())
                        if let worth = separatePrice(parts) {
                            Text("\(worth) if bought separately")
                                .font(.caption)
                                .foregroundStyle(.secondary)
                        }
                        Spacer()
                    }
                    Text(ultimate ? String(localized: "Ultimate Bundle") : String(localized: "Deluxe Upgrade"))
                        .font(.title3.bold())
                        .foregroundStyle(.white)
                    VStack(alignment: .leading, spacing: 6) {
                        ForEach(bullets.indices, id: \.self) { i in
                            Label(bullets[i].text, systemImage: bullets[i].icon)
                                .font(.caption)
                                .foregroundStyle(.white.opacity(0.9))
                        }
                    }
                    Button {
                        Task { await attemptPurchase(productId) { haptics.purchase() } }
                    } label: {
                        Text(price)
                            .font(.headline)
                            .frame(maxWidth: .infinity, minHeight: 46)
                            .background(DSLayer.core.gradient,
                                        in: RoundedRectangle(cornerRadius: 12))
                            .foregroundStyle(.black)
                    }
                    .disabled(iap.purchaseInFlight)
                    if sale {
                        HStack(spacing: 6) {
                            if let regular, regular.label != price {
                                Text(regular.label).strikethrough().foregroundStyle(.secondary)
                            }
                            Text("Sale ends in \(Formatter.duration(BlackFridaySale.end.timeIntervalSince(Date())))")
                                .foregroundStyle(.orange)
                        }
                        .font(.caption.bold())
                        .frame(maxWidth: .infinity)
                    }
                }
            }
            .seen(ShopStats.key(productId), in: self)
        }
    }

    // v3.4.2 — Complete Your Set. For players who bought some permanent pieces
    // one at a time and so fit neither bundle: lists only what they're missing,
    // each at its own App Store price (Apple has no upgrade pricing, so nothing
    // here ever charges for something they own). Rows wait for StoreKit's
    // price; the card hides if none has loaded.
    @ViewBuilder
    private var completeSetCard: some View {
        let e = iap.entitlements
        let missing = IAPManager.missingSetPieces(e).filter { iap.product(for: $0) != nil }
        if !missing.isEmpty {
            let owned = IAPManager.setPieceIds.count - IAPManager.missingSetPieces(e).count
            cardBackground {
                VStack(alignment: .leading, spacing: 12) {
                    HStack(spacing: 10) {
                        Text("COMPLETE YOUR SET")
                            .lineLimit(1).minimumScaleFactor(0.6)   // v4.0.1 — tags stay on one line
                            .font(.caption2.bold())
                            .foregroundStyle(.black)
                            .padding(.horizontal, 8)
                            .padding(.vertical, 3)
                            .background(DSLayer.core.gradient,
                                        in: Capsule())
                        Text("You own \(owned) of \(IAPManager.setPieceIds.count)")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                        Spacer()
                    }
                    ForEach(missing, id: \.self) { id in
                        setPieceRow(id)
                    }
                    if let key = IAPManager.deluxeUnlockedBy(e),
                       let deluxe = iap.displayPrice(for: IAPManager.deluxeUpgradeProductId) {
                        Label("Own \(setPieceInfo(key).name) too and the Deluxe Upgrade opens: Stardust Doubler, Supporter Pack and the Singularity orb for \(deluxe).",
                              systemImage: "circle.circle.fill")
                            .font(.caption)
                            .foregroundStyle(.orange)
                    }
                }
            }
            .seen("complete_set", in: self)
        }
    }

    private func setPieceInfo(_ id: String) -> (name: String, blurb: String, icon: String, color: Color) {
        switch id {
        case IAPManager.removeAdsProductId:
            return (String(localized: "Remove Ads"), String(localized: "No banner or pop-up ads. Optional bonus videos stay."), "rectangle.slash", .yellow)
        case IAPManager.automationCoreProductId:
            return (String(localized: "Automation Core"), String(localized: "Auto-buy and auto-Big-Bang"), "gearshape.2.fill", .green)
        case IAPManager.stardustDoublerProductId:
            return (String(localized: "Stardust Doubler"), String(localized: "Every Stardust ×2, forever"), "infinity.circle.fill", .orange)
        default:
            return (String(localized: "Supporter Pack"), String(localized: "Golden orb and Supporter badge"), "star.circle.fill", .yellow)
        }
    }

    private func setPieceRow(_ id: String) -> some View {
        let info = setPieceInfo(id)
        return HStack(spacing: 12) {
            Image(systemName: info.icon)
                .font(.title3)
                .foregroundStyle(info.color)
                .frame(width: 32)
            VStack(alignment: .leading, spacing: 2) {
                Text(info.name).font(.subheadline.bold()).foregroundStyle(.white)
                Text(info.blurb).font(.caption).foregroundStyle(.secondary)
            }
            Spacer()
            Button {
                Task { await attemptPurchase(id) { haptics.purchase() } }
            } label: {
                Text(iap.priceLabel(for: id))
                    .font(.subheadline.bold())
                    .padding(.horizontal, 14)
                    .frame(minHeight: 36)
                    .background(DSLayer.core.gradient,
                                in: RoundedRectangle(cornerRadius: 10))
                    .foregroundStyle(.black)
            }
            .disabled(iap.purchaseInFlight)
        }
    }

    /// The App Store prices of `productIds` added up, in the store's own
    /// currency; nil unless every one has loaded.
    private func separatePrice(_ productIds: [String]) -> String? {
        let products = productIds.compactMap { iap.product(for: $0) }
        guard products.count == productIds.count, let first = products.first else { return nil }
        let total = products.reduce(Decimal(0)) { $0 + $1.price }
        return total.formatted(first.priceFormatStyle)
    }

    // v3.0.x — Everything Bundle. Hidden once the player owns either component
    // so we never charge them for something they already have. On purchase, the
    // IAPManager grants both `removeAdsOwned` and `automationCoreOwned`, which
    // makes this card disappear on the next render.
    private var bundleCard: some View {
        let price = iap.priceLabel(for: IAPManager.everythingBundleProductId)
        return cardBackground {
            VStack(alignment: .leading, spacing: 12) {
                HStack(spacing: 10) {
                    Text("BEST VALUE")
                        .lineLimit(1).minimumScaleFactor(0.6)   // v4.0.1 — tags stay on one line
                        .font(.caption2.bold())
                        .foregroundStyle(.black)
                        .padding(.horizontal, 8)
                        .padding(.vertical, 3)
                        .background(Color.yellow, in: Capsule())
                    Text("Save vs. buying separately")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                    Spacer()
                }
                HStack(spacing: 14) {
                    Image(systemName: "sparkles.rectangle.stack.fill")
                        .font(.title)
                        .foregroundStyle(
                            LinearGradient(colors: [.orange, .yellow],
                                           startPoint: .topLeading, endPoint: .bottomTrailing)
                        )
                        .frame(width: 50)
                    VStack(alignment: .leading, spacing: 4) {
                        Text("Everything Bundle")
                            .font(.headline)
                            .foregroundStyle(.white)
                        Text("Remove Ads + Automation Core, forever. One purchase. Optional bonus videos stay.")
                            .font(.caption)
                            .foregroundStyle(.secondary)
                    }
                    Spacer()
                }
                Button {
                    Task {
                        await attemptPurchase(IAPManager.everythingBundleProductId) {
                            haptics.purchase()
                        }
                    }
                } label: {
                    Text(price)
                        .font(.headline)
                        .frame(maxWidth: .infinity, minHeight: 46)
                        .background(
                            LinearGradient(colors: [.orange, .yellow],
                                           startPoint: .leading, endPoint: .trailing),
                            in: RoundedRectangle(cornerRadius: 12)
                        )
                        .foregroundStyle(.black)
                }
                .disabled(iap.purchaseInFlight)
            }
        }
    }

    private var removeAdsCard: some View {
        let owned = iap.removeAdsOwned
        let price = iap.priceLabel(for: IAPManager.removeAdsProductId)
        return cardBackground {
            HStack(spacing: 14) {
                Image(systemName: owned ? "checkmark.seal.fill" : "rectangle.slash")
                    .font(.title)
                    .foregroundStyle(owned ? .green : .yellow)
                    .frame(width: 50)
                VStack(alignment: .leading, spacing: 4) {
                    Text("Remove Ads").font(.headline).foregroundStyle(.white)
                    Text(owned
                         ? String(localized: "Banner and pop-up ads are off. Optional bonus videos stay. Thanks ✨")
                         : String(localized: "Disable banner & interstitial ads forever. Rewarded ads stay (they give bonuses)."))
                        .font(.caption).foregroundStyle(.secondary)
                }
                Spacer()
                if !owned {
                    Button {
                        Task { await attemptPurchase(IAPManager.removeAdsProductId) { haptics.purchase() } }
                    } label: {
                        Text(price)
                            .font(.headline)
                            .padding(.vertical, 8).padding(.horizontal, 14)
                            .background(.purple, in: RoundedRectangle(cornerRadius: 10))
                            .foregroundStyle(.white)
                    }
                    .disabled(iap.purchaseInFlight)
                }
            }
        }
    }

    /// v3.3 — Stardust Doubler: ×2 earnings forever. Shows what it's worth to
    /// this player right now (their current rate again, per second), so the
    /// price is judged against something concrete.
    private var doublerCard: some View {
        let owned = iap.doublerOwned
        let rate = engine.state.stardustPerSecond
        return cardBackground {
            HStack(spacing: 14) {
                Image(systemName: owned ? "checkmark.seal.fill" : "infinity.circle.fill")
                    .font(.title)
                    .foregroundStyle(owned ? .green : .orange)
                    .frame(width: 50)
                VStack(alignment: .leading, spacing: 4) {
                    Text("Stardust Doubler").font(.headline).foregroundStyle(.white)
                    Text(owned
                         ? String(localized: "Owned: every Stardust you earn is doubled, forever ✨")
                         : String(localized: "All Stardust earnings ×2, forever. Stacks with boosts and survives every Big Bang and True Cosmos."))
                        .font(.caption).foregroundStyle(.secondary)
                    if !owned && rate > 0 {
                        Text("Right now that's +\(Formatter.short(rate)) ✦/s")
                            .font(.caption.bold()).foregroundStyle(.orange)
                    }
                }
                Spacer()
                if !owned, let price = iap.displayPrice(for: IAPManager.stardustDoublerProductId) {
                    Button {
                        Task { await attemptPurchase(IAPManager.stardustDoublerProductId) { haptics.purchase() } }
                    } label: {
                        Text(price)
                            .font(.headline)
                            .padding(.vertical, 8).padding(.horizontal, 14)
                            .background(.orange, in: RoundedRectangle(cornerRadius: 10))
                            .foregroundStyle(.black)
                    }
                    .disabled(iap.purchaseInFlight)
                }
            }
        }
    }

    private var boost2xCard: some View {
        let boosted = engine.state.boostMultiplier > 1.0
        return cardBackground {
            VStack(alignment: .leading, spacing: 12) {
                HStack(spacing: 14) {
                    Image(systemName: "bolt.fill")
                        .font(.title)
                        .foregroundStyle(.orange)
                        .frame(width: 50)
                    VStack(alignment: .leading, spacing: 4) {
                        Text("Earnings Boost").font(.headline).foregroundStyle(.white)
                        // v4.0.3 — ads give 2×, the paid boost 3×, and the two multiply.
                        Text(boosted
                             ? String(localized: "\(GameState.boostText(engine.state.boostMultiplier)) active — \(formattedBoostRemaining())")
                             : String(localized: "Ads: 2× Stardust. Paid: 3× for a day. Together: 6×."))
                            .font(.caption).foregroundStyle(.secondary)
                    }
                    Spacer()
                }
                HStack(spacing: 10) {
                    // v4.0.3 — at most 8h banked from ads (GameEngine.adBoostBankCap).
                    let full = engine.adBoostFull()
                    actionButton(
                        title: full ? String(localized: "Boost Full") : (ads.rewardedReady ? String(localized: "Watch Ad") : String(localized: "Loading…")),
                        subtitle: full ? String(localized: "8h max from ads") : engine.boostLabel(3600),
                        color: .orange,
                        disabled: full
                    ) {
                        watchAd(placement: "boost") { engine.grantAdBoost(); haptics.upgrade() }
                    }
                    actionButton(
                        title: iap.priceLabel(for: IAPManager.boost2x24hrProductId),
                        subtitle: String(localized: "3× · \(engine.boostLabel(24 * 3600)) · stacks"),
                        color: .purple,
                        disabled: iap.purchaseInFlight
                    ) {
                        Task {
                            await attemptPurchase(IAPManager.boost2x24hrProductId) {
                                engine.grantPaidBoost(duration: 24 * 3600)   // v4.0.3 — own 3× timer
                                haptics.purchase()
                            }
                        }
                    }
                }
            }
        }
    }

    // v3.4.1 — Catch-Up pays the part of your last absence the base cap cut
    // off (it used to measure from the last save and pay for seconds). Both
    // buttons say what they'd add, and neither sells anything worth nothing.
    private var offlineCatchUpCard: some View {
        let adAmount = engine.offlineCatchUpAmount(cap: engine.adCatchUpCap)
        let iapAmount = engine.offlineCatchUpAmount(cap: engine.iapCatchUpCap)
        return cardBackground {
            VStack(alignment: .leading, spacing: 12) {
                HStack(spacing: 14) {
                    Image(systemName: "moon.zzz.fill")
                        .font(.title)
                        .foregroundStyle(.blue)
                        .frame(width: 50)
                    VStack(alignment: .leading, spacing: 4) {
                        Text("Offline Catch-Up").font(.headline).foregroundStyle(.white)
                        Text(iapAmount > 0
                             ? String(localized: "Your last time away was \(Formatter.duration(engine.state.lastAwaySeconds)); your cap counted \(Formatter.duration(engine.state.lastAwayPaidSeconds)). Claim the rest.")
                             : String(localized: "When you're away longer than your offline cap, claim the time it missed here."))
                            .font(.caption).foregroundStyle(.secondary)
                    }
                    Spacer()
                }
                HStack(spacing: 10) {
                    actionButton(
                        title: adAmount <= 0 ? String(localized: "Nothing missed") : (ads.rewardedReady ? String(localized: "Watch Ad") : String(localized: "Loading…")),
                        subtitle: adAmount > 0 ? String(localized: "Up to 24h · +\(Formatter.short(adAmount)) ✦") : String(localized: "24 hour cap"),
                        color: .blue,
                        disabled: adAmount <= 0
                    ) {
                        watchAd(placement: "offline") {
                            _ = engine.applyOfflineCatchUp(cap: engine.adCatchUpCap)
                            haptics.upgrade()
                        }
                    }
                    actionButton(
                        title: iapAmount <= 0 ? String(localized: "Nothing missed") : iap.priceLabel(for: IAPManager.offline7dayProductId),
                        subtitle: iapAmount > 0 ? String(localized: "Up to 7 days · +\(Formatter.short(iapAmount)) ✦") : String(localized: "7 day cap"),
                        color: .indigo,
                        disabled: iap.purchaseInFlight || iapAmount <= 0
                    ) {
                        Task {
                            await attemptPurchase(IAPManager.offline7dayProductId) {
                                _ = engine.applyOfflineCatchUp(cap: engine.iapCatchUpCap)
                                haptics.purchase()
                            }
                        }
                    }
                }
            }
        }
    }

    // v3.4 — packs are sized in Big Bangs (3 and 30) and say what they'd let
    // the player buy next, not just how many shards they are.
    private func shardsPackCard(productId: String, pack: (base: Double, bigBangs: Double),
                                icon: String, color: Color, tag: String? = nil) -> some View {
        let price = iap.priceLabel(for: productId)
        let amount = engine.shardPackAmount(base: pack.base, multiple: pack.bigBangs)
        let target = engine.shardPackTarget(amount: amount)
        return cardBackground {
            HStack(spacing: 14) {
                Image(systemName: icon)
                    .font(.title)
                    .foregroundStyle(color)
                    .frame(width: 50)
                VStack(alignment: .leading, spacing: 4) {
                    if let tag {
                        Text(tag.uppercased())
                            .font(.caption2.bold())
                            .padding(.horizontal, 6).padding(.vertical, 2)
                            .background(color, in: Capsule())
                            .foregroundStyle(.white)
                    }
                    Text("+\(Formatter.short(amount)) Cosmic Shards ◈").font(.headline).foregroundStyle(.white)
                    Text("Worth \(Int(pack.bigBangs)) Big Bangs at your progress.")
                        .font(.caption).foregroundStyle(.secondary)
                    if let target {
                        Text("Enough for \(target.name) (\(Formatter.short(target.cost)) ◈)")
                            .font(.caption.bold()).foregroundStyle(color)
                    } else {
                        Text("Unspent shards add +2% earnings each.")
                            .font(.caption).foregroundStyle(.secondary)
                    }
                }
                Spacer()
                Button {
                    Task {
                        await attemptPurchase(productId) {
                            // Sized at the moment of purchase, so it matches the card.
                            engine.grantShards(engine.shardPackAmount(base: pack.base, multiple: pack.bigBangs))
                            haptics.purchase()
                        }
                    }
                } label: {
                    Text(price)
                        .font(.headline)
                        .padding(.vertical, 8).padding(.horizontal, 14)
                        .background(color, in: RoundedRectangle(cornerRadius: 10))
                        .foregroundStyle(.white)
                }
                .disabled(iap.purchaseInFlight)
            }
        }
    }

    // v3.1: Time Warp. Shows exactly what each warp would add right now (it's
    // N hours at the current full rate), so the price is easy to judge. A
    // buy button only appears for a product the App Store has actually loaded.
    // v3.4: plus a free 30-minute warp once a day for watching an ad.
    private var timeWarpCard: some View {
        cardBackground {
            VStack(alignment: .leading, spacing: 12) {
                HStack(spacing: 14) {
                    Image(systemName: "clock.arrow.2.circlepath")
                        .font(.title)
                        .foregroundStyle(.mint)
                        .frame(width: 50)
                    VStack(alignment: .leading, spacing: 4) {
                        Text("Time Warp").font(.headline).foregroundStyle(.white)
                        Text("Get hours of production instantly, at your full rate. Grows with you.")
                            .font(.caption).foregroundStyle(.secondary)
                    }
                    Spacer()
                }
                freeWarpButton
                if iap.product(for: IAPManager.timeWarp8hProductId) != nil
                    || iap.product(for: IAPManager.timeWarp24hProductId) != nil {
                    HStack(spacing: 10) {
                        timeWarpButton(IAPManager.timeWarp8hProductId, hours: 8, color: .mint)
                        timeWarpButton(IAPManager.timeWarp24hProductId, hours: 24, color: .teal)
                    }
                }
            }
        }
    }

    private var freeWarpButton: some View {
        let available = engine.freeWarpAvailable()
        let amount = engine.timeWarpAmount(hours: GameEngine.freeWarpHours)
        let title = !available ? String(localized: "Claimed today") : (ads.rewardedReady ? String(localized: "Watch Ad · Free") : String(localized: "Loading…"))
        let subtitle = !available ? String(localized: "Your free warp is back tomorrow")
            : (amount > 0 ? String(localized: "30 min · +\(Formatter.short(amount)) ✦, once a day") : String(localized: "Buy a generator first"))
        return actionButton(title: title, subtitle: subtitle, color: .green,
                            disabled: !available || amount <= 0) {
            watchAd(placement: "free_warp") {
                if engine.claimFreeWarp() > 0 { haptics.upgrade() }
            }
        }
    }

    @ViewBuilder
    private func timeWarpButton(_ productId: String, hours: Double, color: Color) -> some View {
        if let price = iap.displayPrice(for: productId) {
            // Never sell a warp worth nothing: with no production yet (a fresh
            // game) the button waits until the first generator is running.
            let amount = engine.timeWarpAmount(hours: hours)
            actionButton(
                title: price,
                subtitle: amount > 0 ? "\(Int(hours))h · +\(Formatter.short(amount)) ✦" : String(localized: "Buy a generator first"),
                color: color,
                disabled: iap.purchaseInFlight || amount <= 0
            ) {
                Task {
                    await attemptPurchase(productId) {
                        engine.applyTimeWarp(hours: hours)
                        haptics.purchase()
                    }
                }
            }
        }
    }

    // v3.1: Supporter Pack. A non-consumable thank-you (golden orb + badge);
    // the tip jar sold nothing in 60 days, players buy things rather than donate.
    private var supporterCard: some View {
        let owned = iap.supporterOwned
        return cardBackground {
            HStack(spacing: 14) {
                Image(systemName: owned ? "star.circle.fill" : "star.circle")
                    .font(.title)
                    .foregroundStyle(LinearGradient(colors: [.yellow, .orange], startPoint: .top, endPoint: .bottom))
                    .frame(width: 50)
                VStack(alignment: .leading, spacing: 4) {
                    Text("Supporter Pack").font(.headline).foregroundStyle(.white)
                    Text(owned
                         ? String(localized: "Thank you! Your golden orb and Supporter badge are on (switch the orb in Settings).")
                         : String(localized: "Cosmica is made by one person. Support it and get a golden tap orb and a Supporter badge."))
                        .font(.caption).foregroundStyle(.secondary)
                }
                Spacer()
                if !owned, let price = iap.displayPrice(for: IAPManager.supporterProductId) {
                    Button {
                        Task { await attemptPurchase(IAPManager.supporterProductId) { haptics.upgrade() } }
                    } label: {
                        Text(price)
                            .font(.headline)
                            .padding(.vertical, 8).padding(.horizontal, 14)
                            .background(Color.orange, in: RoundedRectangle(cornerRadius: 10))
                            .foregroundStyle(.black)
                    }
                    .disabled(iap.purchaseInFlight)
                }
            }
        }
    }

    // v3.0: Automation Core card. Buy path grants a one-time non-consumable that
    // unlocks the whole automation feature set. Watch-Ad path grants a 4-hour
    // trial. Both go through the same paths used by every other card in this file.
    private var automationCard: some View {
        let owned = iap.automationCoreOwned
        let trialing = automation.trialActive
        let price = iap.priceLabel(for: IAPManager.automationCoreProductId)
        return cardBackground {
            VStack(alignment: .leading, spacing: 12) {
                HStack(spacing: 14) {
                    Image(systemName: owned ? "checkmark.seal.fill" : "sparkles.rectangle.stack.fill")
                        .font(.title)
                        .foregroundStyle(owned ? .green : .yellow)
                        .frame(width: 50)
                    VStack(alignment: .leading, spacing: 4) {
                        Text("Automation Core").font(.headline).foregroundStyle(.white)
                        Text(owned
                             ? String(localized: "Automation unlocked. Tap the gear on a generator to auto-buy it. The first four work now; Autonomous Nexus and Autonomous Absolute in the Cosmic Tree add the rest. Auto-Big-Bang is on the Big Bang tab.")
                             : (trialing
                                ? String(localized: "Trial · \(Formatter.duration(automation.trialRemaining)) left. Tap the gear on a generator to auto-buy it.")
                                : String(localized: "Buys generators and upgrades for you, plus auto-Big-Bang. Covers your first four generators; two Cosmic Tree nodes add the rest. Try 4 hours free.")))
                            .font(.caption).foregroundStyle(.secondary)
                    }
                    Spacer()
                }
                if !owned {
                    HStack(spacing: 10) {
                        actionButton(
                            title: ads.rewardedReady ? String(localized: "Watch Ad") : String(localized: "Loading…"),
                            subtitle: String(localized: "4 hours"),
                            color: .orange,
                            disabled: false
                        ) {
                            watchAd(placement: "automation") {
                                automation.grantTrial(hours: 4)
                                haptics.upgrade()
                            }
                        }
                        actionButton(
                            title: price,
                            subtitle: String(localized: "Forever"),
                            color: .purple,
                            disabled: iap.purchaseInFlight
                        ) {
                            Task {
                                await attemptPurchase(IAPManager.automationCoreProductId) {
                                    haptics.purchase()
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private var restoreButton: some View {
        Button("Restore Purchases") {
            Task { await iap.restore() }
        }
        .font(.footnote)
        .foregroundStyle(.secondary)
        .padding(.top, 8)
    }

    // MARK: - Helpers

    private func actionButton(title: String, subtitle: String, color: Color, disabled: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            VStack(spacing: 2) {
                Text(title).font(.subheadline.bold())
                Text(subtitle).font(.caption2).opacity(0.85)
            }
            .frame(maxWidth: .infinity, minHeight: 46)
            .background(color, in: RoundedRectangle(cornerRadius: 10))
            .foregroundStyle(.white)
            .opacity(disabled ? 0.5 : 1.0)
        }
        .disabled(disabled)
    }

    /// v4.0.3 — one line per running timer ("2× 1h 20m · 3× 23h 5m left").
    private func formattedBoostRemaining() -> String {
        let s = engine.state
        let parts: [String] = [(2.0, s.adBoostExpiresAt), (GameState.paidBoostRate, s.paidBoostExpiresAt)]
            .compactMap { rate, exp in
                guard let exp, exp > Date() else { return nil }
                return "\(GameState.boostText(rate)) \(Formatter.duration(exp.timeIntervalSinceNow))"
            }
        return String(localized: "\(parts.joined(separator: " · ")) left")
    }

    /// Attempts an IAP purchase and surfaces failures with a user-visible alert.
    /// Previously, when the product wasn't loaded StoreKit returned nil and nothing
    /// happened — that read as an "unresponsive" button to App Review and triggered
    /// the 2.1(b) App Completeness rejection.
    @MainActor
    private func attemptPurchase(_ productId: String, onSuccess: @escaping () -> Void) async {
        stats.tap(productId)
        // 3.3.1 — a button still showing "Loading…" retries the App Store load,
        // then buys if the product arrived, rather than failing outright.
        if iap.product(for: productId) == nil {
            await iap.loadProducts()
            guard iap.product(for: productId) != nil else {
                iap.lastError = nil
                purchaseErrorMessage = String(localized: "Couldn't reach the App Store for this item. Check your connection and try again in a moment.")
                purchaseErrorAlert = true
                return
            }
        }
        let ok = await iap.purchase(productId)
        if ok {
            stats.buy(productId)
            onSuccess()
            // v3.0.5 — a buyer who just got what they paid for is the happiest
            // player we have. Wait for the StoreKit sheet to finish closing.
            DispatchQueue.main.asyncAfter(deadline: .now() + 1.5) {
                reviewPrompter.maybePrompt(reason: "purchase_\(productId)", state: engine.state)
            }
            return
        }
        // Purchase didn't complete. If it was a user cancel there's no lastError set,
        // and showing an alert would be annoying — only show it when we have an actual
        // error message to display.
        if let msg = iap.lastError, !msg.isEmpty {
            purchaseErrorMessage = msg
            purchaseErrorAlert = true
            iap.lastError = nil
        } else if iap.product(for: productId) == nil {
            // Product just isn't loaded yet — surface this so the button doesn't feel dead.
            purchaseErrorMessage = String(localized: "The App Store hasn't loaded this product yet. It may still be preparing after a recent purchase configuration change — try again in a moment.")
            purchaseErrorAlert = true
        }
    }

    private func watchAd(placement: String, onReward: @escaping () -> Void) {
        stats.ad(placement)
        guard ads.rewardedReady else {
            adUnavailableAlert = true
            // Kick off another load attempt so by the time the user dismisses
            // the alert, an ad may be ready.
            Task { await ads.loadRewarded() }
            return
        }
        guard let root = UIApplication.shared.topMostViewController() else { return }
        let shown = ads.showRewarded(from: root, onReward: {
            ShopStats.shared.reward(placement)
            onReward()
        })
        if !shown { adUnavailableAlert = true }   // v3.4.1 — the loaded ad had expired
    }

    @ViewBuilder
    private func cardBackground<C: View>(@ViewBuilder content: () -> C) -> some View {
        content()
            .dsCard(.core)
    }
}

private extension View {
    /// v3.4 — counts the card as seen (once per Shop visit) when it scrolls on screen.
    @MainActor
    func seen(_ card: String, in shop: ShopView) -> some View {
        onAppear { shop.markSeen(card) }
    }
}

extension UIApplication {
    @MainActor
    func topMostViewController() -> UIViewController? {
        guard let scene = connectedScenes
            .first(where: { $0.activationState == .foregroundActive }) as? UIWindowScene,
              let window = scene.windows.first(where: { $0.isKeyWindow }),
              var top = window.rootViewController
        else { return nil }
        while let presented = top.presentedViewController { top = presented }
        return top
    }
}
