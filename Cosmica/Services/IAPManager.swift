import Foundation
import Observation
import StoreKit

/// StoreKit 2 wrapper covering all of Cosmica's in-app purchases:
/// - Non-consumables: `removeads`, automation_core, everything_bundle, supporter (v3.1)
/// - Consumables: boost_2x_24hr, offline_7day, shards_pack_small, shards_pack_large,
///   shards_pack_huge (v4.0.3),
///   timewarp_8h / timewarp_24h (v3.1)
/// - Three consumable tips (v1.2): tip.small, tip.medium, tip.large
///
/// Consumable purchases return a success flag via `purchase(productId:)`; the caller
/// (ShopView) is responsible for applying the in-game effect (boost duration, shard
/// grant, etc.) once the receipt verifies.
///
/// The tip reminder algorithm mirrors S-Tier Eats' PurchaseStore: never in the first
/// 14 days after install, at most once every 60 days, never after any tip, and a hard
/// "Don't ask again" opt-out.
@MainActor
@Observable
final class IAPManager {
    // MARK: - Product IDs (must match App Store Connect)
    static let removeAdsProductId      = "com.centricfiber.cosmica.removeads"
    static let boost2x24hrProductId    = "com.centricfiber.cosmica.boost_2x_24hr"
    static let offline7dayProductId    = "com.centricfiber.cosmica.offline_7day"
    static let shardsSmallProductId    = "com.centricfiber.cosmica.shards_pack_small"
    static let shardsLargeProductId    = "com.centricfiber.cosmica.shards_pack_large"
    static let shardsHugeProductId     = "com.centricfiber.cosmica.shards_pack_huge"   // v4.0.3

    // v3.0: Automation Core — one-time non-consumable that unlocks the whole
    // automation feature set (auto-buy generators, auto-Big-Bang, auto-spend
    // Cosmic Tree). Rewarded ad grants a 4-hour trial that
    // sets `GameState.automationTrialExpiresAt` instead of setting this flag.
    static let automationCoreProductId = "com.centricfiber.cosmica.automation_core"

    // v3.0.x: Everything Bundle — one-shot non-consumable that grants both
    // `removeAds` AND `automationCore` entitlements at a discount vs. buying
    // them separately. Apple's ASC has no first-class IAP bundle type, so
    // this is a plain non-consumable whose purchase we treat as granting the
    // two member products' flags below.
    static let everythingBundleProductId = "com.centricfiber.cosmica.everything_bundle"

    // Tip jar (v1.2). All consumables. No in-game effect — pure "buy me a coffee".
    static let tipSmallProductId       = "com.centricfiber.cosmica.tip.small"
    static let tipMediumProductId      = "com.centricfiber.cosmica.tip.medium"
    static let tipLargeProductId       = "com.centricfiber.cosmica.tip.large"

    static let tipProductIds: [String] = [
        tipSmallProductId, tipMediumProductId, tipLargeProductId,
    ]

    // v3.1 Time Warp — consumables that grant N hours of production at the
    // full online rate, instantly. Scale with progress, so they stay worth
    // buying late game where fixed shard packs had stopped mattering.
    static let timeWarp8hProductId     = "com.centricfiber.cosmica.timewarp_8h"
    static let timeWarp24hProductId    = "com.centricfiber.cosmica.timewarp_24h"

    // v3.1 Supporter Pack — non-consumable. Unlocks the golden tap orb and a
    // Supporter badge; counts as a tip. Zero tips sold in the 60 days before
    // it: players buy things rather than donate, so the thank-you is a thing.
    static let supporterProductId      = "com.centricfiber.cosmica.supporter"

    // v3.3 Stardust Doubler — non-consumable: all Stardust earnings ×2,
    // forever. Spend per paying player was bottom-quartile ($3.10 vs a $9.83
    // median, Sep 2026): most buyers took the Bundle and had nothing left to
    // want. A permanent multiplier is the idle genre's standard second buy.
    static let stardustDoublerProductId = "com.centricfiber.cosmica.stardust_doubler"

    // v3.4 premium tier — non-consumables. 80 of ~150 paying players had bought
    // only the $4.99 Everything Bundle (Oct 2026) and had nothing left to want.
    // Ultimate = Remove Ads + Automation Core + Stardust Doubler + Supporter Pack
    // + the exclusive Singularity orb, for players who own none of those.
    // Deluxe Upgrade = Doubler + Supporter + Singularity, shown only to players
    // who already own Remove Ads + Automation (the Everything Bundle), since
    // Apple has no upgrade pricing. See `premiumOffer`.
    static let ultimateBundleProductId = "com.centricfiber.cosmica.ultimate_bundle"
    static let deluxeUpgradeProductId  = "com.centricfiber.cosmica.deluxe_upgrade"

    static let allProductIds: [String] = [
        removeAdsProductId,
        boost2x24hrProductId,
        offline7dayProductId,
        shardsSmallProductId,
        shardsLargeProductId,
        shardsHugeProductId,
        automationCoreProductId,
        everythingBundleProductId,
        timeWarp8hProductId,
        timeWarp24hProductId,
        supporterProductId,
        stardustDoublerProductId,
        ultimateBundleProductId,
        deluxeUpgradeProductId,
    ] + tipProductIds

    /// What each non-consumable unlocks. One table for purchase and restore.
    struct Entitlements: Equatable {
        var removeAds = false, automation = false, supporter = false, doubler = false, premium = false

        // Main-actor like the product ids it reads; == stays nonisolated.
        @MainActor mutating func grant(_ productId: String) {
            switch productId {
            case IAPManager.removeAdsProductId:        removeAds = true
            case IAPManager.automationCoreProductId:   automation = true
            case IAPManager.everythingBundleProductId: removeAds = true; automation = true
            case IAPManager.supporterProductId:        supporter = true
            case IAPManager.stardustDoublerProductId:  doubler = true
            case IAPManager.ultimateBundleProductId:
                removeAds = true; automation = true; supporter = true; doubler = true; premium = true
            case IAPManager.deluxeUpgradeProductId:
                supporter = true; doubler = true; premium = true
            default: break
            }
        }
    }

    /// v3.4 — which premium card the Shop offers. Never one that would charge
    /// for something already owned.
    /// v3.4.2 — `.completeSet` for players who own some of the four permanent
    /// pieces but fit neither bundle (bought Remove Ads or Automation alone, or
    /// the Doubler first). Before 3.4.2 they saw no bundle card at all.
    enum PremiumOffer: Equatable { case ultimate, deluxe, completeSet, none }

    static func premiumOffer(_ e: Entitlements) -> PremiumOffer {
        if e.premium { return .none }
        if !e.removeAds && !e.automation && !e.doubler && !e.supporter { return .ultimate }
        if e.removeAds && e.automation && !e.doubler && !e.supporter { return .deluxe }
        return missingSetPieces(e).isEmpty ? .none : .completeSet
    }

    /// v3.4.2 — the four permanent purchases, in the order the set card lists them.
    static let setPieceIds: [String] = [
        removeAdsProductId, automationCoreProductId, stardustDoublerProductId, supporterProductId,
    ]

    /// The pieces of the set `e` doesn't own yet.
    static func missingSetPieces(_ e: Entitlements) -> [String] {
        setPieceIds.filter { id in
            switch id {
            case removeAdsProductId:       return !e.removeAds
            case automationCoreProductId:  return !e.automation
            case stardustDoublerProductId: return !e.doubler
            default:                       return !e.supporter
            }
        }
    }

    /// When buying one piece would open the Deluxe Upgrade (owns exactly one of
    /// Remove Ads / Automation and neither Doubler nor Supporter), that piece.
    static func deluxeUnlockedBy(_ e: Entitlements) -> String? {
        guard !e.premium, !e.doubler, !e.supporter, e.removeAds != e.automation else { return nil }
        return e.removeAds ? automationCoreProductId : removeAdsProductId
    }

    /// v3.4.3 — the standalone Remove Ads card is hidden while the Complete Your
    /// Set card is already selling Remove Ads (it lists it once its price loads).
    /// Owners still see the standalone card's "disabled, thanks" state.
    static func showsStandaloneRemoveAds(_ e: Entitlements, removeAdsLoaded: Bool) -> Bool {
        !(premiumOffer(e) == .completeSet && !e.removeAds && removeAdsLoaded)
    }

    var entitlements: Entitlements {
        Entitlements(removeAds: removeAdsOwned, automation: automationCoreOwned,
                     supporter: supporterOwned, doubler: doublerOwned, premium: premiumOwned)
    }

    var premiumOffer: PremiumOffer { Self.premiumOffer(entitlements) }

    static let consumableIds: Set<String> = [
        boost2x24hrProductId,
        offline7dayProductId,
        shardsSmallProductId,
        shardsLargeProductId,
        shardsHugeProductId,
        timeWarp8hProductId,
        timeWarp24hProductId,
        tipSmallProductId, tipMediumProductId, tipLargeProductId,
    ]

    // MARK: - Tip reminder cadence (tuned in v2.1 for higher opportunity)
    private let hasEverTippedKey    = "cosmica.iap.hasEverTipped"
    private let tipNeverAskKey      = "cosmica.tip.neverAsk"
    private let tipLastPromptKey    = "cosmica.tip.lastPromptAt"  // epoch seconds
    private let tipInstallDateKey   = "cosmica.tip.firstSeenAt"   // epoch seconds
    private let graceDays: Double = 7        // was 14 — bring first ask into week 2 instead of week 3
    private let betweenPromptDays: Double = 45  // was 60 — still respectful, more moments captured

    // MARK: - Boost nudge cadence (v2.1)
    private let boostNudgeLastShownKey = "cosmica.boost.nudge.lastShownAt"
    private let betweenBoostNudgeDays: Double = 7

    // MARK: - State

    var products: [Product] = []
    var removeAdsOwned: Bool = false
    /// v3.0: true once the player owns Automation Core. NOT true during trial —
    /// trial lives on `GameState.automationTrialExpiresAt` and is checked by
    /// `AutomationManager.isActive` together with this flag.
    var automationCoreOwned: Bool = false
    /// v3.1: owns the Supporter Pack (golden orb + badge).
    var supporterOwned: Bool = false
    /// v3.3: owns the Stardust Doubler (permanent ×2 earnings). Mirrored onto
    /// `GameState.doublerOwned` by CosmicaApp, where the earnings math reads it.
    var doublerOwned: Bool = false
    /// v3.4: owns Ultimate Bundle or Deluxe Upgrade (unlocks the Singularity orb).
    var premiumOwned: Bool = false
    var purchaseInFlight: Bool = false
    /// Briefly true after a successful tip so the UI can show a thank-you beat.
    var didTip: Bool = false
    /// View-layer coordination flag. Non-cold-launch trigger points (first True
    /// Cosmos, first Wonder built) set this to `true`; `RootView` observes and
    /// shows the tip sheet if `tipReminderEligibleForBigMoment` is also true.
    var pendingTipTrigger: Bool = false
    /// Whether the user has ever tipped (persisted). Once true, the reminder never fires again.
    private(set) var hasEverTipped: Bool = false
    var lastError: String?

    private var updatesTask: Task<Void, Never>?

    // MARK: - Lookups

    func product(for id: String) -> Product? {
        products.first(where: { $0.id == id })
    }

    var removeAdsProduct: Product? { product(for: Self.removeAdsProductId) }

    /// The three tip products, sorted small → large by price.
    var tipProducts: [Product] {
        products
            .filter { Self.tipProductIds.contains($0.id) }
            .sorted { $0.price < $1.price }
    }

    func displayPrice(for productId: String) -> String? {
        product(for: productId)?.displayPrice
    }

    static let loadingPriceLabel = String(localized: "Loading…")

    /// Button title for a product: its real, localized App Store price, or
    /// "Loading…" until StoreKit has it. Never a made-up price — before 3.3.1
    /// the Shop showed a US-dollar fallback that errored when tapped.
    func priceLabel(for productId: String) -> String {
        displayPrice(for: productId) ?? Self.loadingPriceLabel
    }

    // MARK: - Lifecycle

    func start() async {
        // Stamp first-seen exactly once so the grace-period clock has a baseline.
        if UserDefaults.standard.object(forKey: tipInstallDateKey) == nil {
            UserDefaults.standard.set(Date().timeIntervalSince1970, forKey: tipInstallDateKey)
        }
        hasEverTipped = UserDefaults.standard.bool(forKey: hasEverTippedKey)
        updatesTask?.cancel()
        updatesTask = listenForTransactions()
        await loadProducts()
        await refreshEntitlements()
    }

    func loadProducts() async {
        do {
            products = try await Product.products(for: Self.allProductIds)
            // v4.0.6 — remember the pre-sale bundle prices so the Black Friday tag can show the old
            // price, and never claims a sale StoreKit isn't charging (BlackFridaySale.onSale).
            for id in [Self.ultimateBundleProductId, Self.deluxeUpgradeProductId] {
                if let p = product(for: id) {
                    BlackFridaySale.remember(id, price: p.price, label: p.displayPrice, now: Date())
                }
            }
        } catch {
            lastError = String(localized: "Couldn't load products: \(error.localizedDescription)")
        }
    }

    // MARK: - Purchases

    /// Purchases the product with the given ID. Returns `true` on a verified successful purchase.
    @discardableResult
    func purchase(_ productId: String) async -> Bool {
        guard let product = product(for: productId) else {
            lastError = String(localized: "Product unavailable: \(productId)")
            return false
        }
        purchaseInFlight = true
        defer { purchaseInFlight = false }

        do {
            let result = try await product.purchase()
            switch result {
            case .success(let verification):
                guard case .verified(let txn) = verification else {
                    lastError = String(localized: "Purchase couldn't be verified.")
                    return false
                }
                // Add what this product unlocks to what's already owned.
                var e = entitlements
                e.grant(productId)
                apply(e)
                // Buying the Supporter Pack (alone or in a premium bundle) counts as a tip.
                var bought = Entitlements()
                bought.grant(productId)
                if Self.tipProductIds.contains(productId) || bought.supporter {
                    markTipped()
                }
                await txn.finish()
                MetaAttribution.logPurchase(product)   // v4.0.8 — no-op unless the Meta SDK started
                return true
            case .userCancelled:
                return false
            case .pending:
                lastError = String(localized: "Purchase pending — check back after it clears.")
                return false
            @unknown default:
                return false
            }
        } catch {
            lastError = String(localized: "Purchase failed: \(error.localizedDescription)")
            return false
        }
    }

    /// Convenience for the TipReminderView — same purchase flow, but flips `didTip`
    /// so a caller can show a small thank-you beat before dismissing.
    @discardableResult
    func purchaseTip(_ product: Product) async -> Bool {
        await purchase(product.id)
    }

    func restore() async {
        do {
            try await AppStore.sync()
        } catch {
            lastError = String(localized: "Restore failed: \(error.localizedDescription)")
        }
        await refreshEntitlements()
    }

    private func refreshEntitlements() async {
        // v3.0: two non-consumables (Remove Ads + Automation Core). v3.0.x adds
        // the Everything Bundle, whose ownership implies BOTH member flags.
        // Iterate the full entitlement list so a bundle transaction or
        // individual purchases both settle to the right flags in one pass.
        // v3.4: one table (`Entitlements.grant`) for every non-consumable,
        // including the premium bundles, which imply several flags at once.
        var e = Entitlements()
        for await result in Transaction.currentEntitlements {
            guard case .verified(let txn) = result else { continue }
            e.grant(txn.productID)
        }
        apply(e)
        // A supporter has already said thank you; stop the tip reminder.
        if e.supporter && !hasEverTipped { markTipped() }
    }

    private func apply(_ e: Entitlements) {
        removeAdsOwned = e.removeAds
        automationCoreOwned = e.automation
        supporterOwned = e.supporter
        doublerOwned = e.doubler
        premiumOwned = e.premium
    }

    private func listenForTransactions() -> Task<Void, Never> {
        Task.detached { [weak self] in
            for await update in Transaction.updates {
                guard let self else { break }
                if case .verified(let txn) = update {
                    await self.refreshEntitlements()
                    await txn.finish()
                }
            }
        }
    }

    // MARK: - Tip reminder gating (mirrors S-Tier Eats PurchaseStore)

    /// Whether it's OK to surface the gentle tip reminder on this launch.
    /// False if: opted out, already tipped, tip products not loaded, purchase in
    /// flight, still in the 2-week grace after install, or fewer than 60 days
    /// since the last prompt.
    var tipReminderEligible: Bool {
        let d = UserDefaults.standard
        guard !d.bool(forKey: tipNeverAskKey),
              !hasEverTipped,
              !tipProducts.isEmpty,
              !purchaseInFlight
        else { return false }
        let now = Date().timeIntervalSince1970
        let firstSeen = d.double(forKey: tipInstallDateKey)
        guard firstSeen > 0, now - firstSeen >= graceDays * 86400 else { return false }
        let last = d.double(forKey: tipLastPromptKey)
        return last == 0 ? true : (now - last >= betweenPromptDays * 86400)
    }

    /// Same gates as `tipReminderEligible` EXCEPT the between-prompt cooldown.
    /// Use ONLY from one-shot big-moment triggers (first True Cosmos, first Wonder
    /// build) where the emotional beat justifies bypassing cadence. Still honors
    /// opt-out, already-tipped, grace period, product-load — all the real gates.
    var tipReminderEligibleForBigMoment: Bool {
        let d = UserDefaults.standard
        guard !d.bool(forKey: tipNeverAskKey),
              !hasEverTipped,
              !tipProducts.isEmpty,
              !purchaseInFlight
        else { return false }
        let now = Date().timeIntervalSince1970
        let firstSeen = d.double(forKey: tipInstallDateKey)
        return firstSeen > 0 && now - firstSeen >= graceDays * 86400
    }

    /// Boost-nudge sheet is eligible when: player is monetizable (no Remove Ads yet
    /// — those users already engaged), the boost product loaded, and it's been at
    /// least `betweenBoostNudgeDays` since the last showing.
    var boostNudgeEligible: Bool {
        guard !removeAdsOwned else { return false }
        guard product(for: Self.boost2x24hrProductId) != nil else { return false }
        let now = Date().timeIntervalSince1970
        let last = UserDefaults.standard.double(forKey: boostNudgeLastShownKey)
        return last == 0 ? true : (now - last >= betweenBoostNudgeDays * 86400)
    }

    /// Call when the boost nudge sheet is presented, to reset the 7-day clock.
    func recordBoostNudgeShown() {
        UserDefaults.standard.set(Date().timeIntervalSince1970, forKey: boostNudgeLastShownKey)
    }

    /// Call when the reminder is shown, to reset the between-prompt clock.
    func recordTipPromptShown() {
        UserDefaults.standard.set(Date().timeIntervalSince1970, forKey: tipLastPromptKey)
    }

    /// "Don't ask again" — permanently silences the reminder.
    func stopTipReminders() {
        UserDefaults.standard.set(true, forKey: tipNeverAskKey)
    }

    private func markTipped() {
        didTip = true
        hasEverTipped = true
        UserDefaults.standard.set(true, forKey: hasEverTippedKey)
    }
}
