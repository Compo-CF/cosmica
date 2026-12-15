import Foundation

/// v4.1 — a quiet, rare Everything Bundle offer for players who have clearly
/// settled in and never started an automation trial (the trial-end offer only
/// reaches players who did).
///
/// Why: the Everything Bundle ($4.99) is the conversion engine (about 138 units,
/// ~75% of revenue) but only 0.8% of Shop views buy it, and the Shop is the only
/// place it is shown. Proceeds per paying user are the weak metric, so reaching
/// engaged players once, at a calm moment, beats showing more ads.
///
/// Rules (all required):
///   - owns neither Remove Ads, Automation Core nor a premium bundle
///   - at least 5 Big Bangs and at least 48 h since install
///   - no automation trial running, and none ended in the last 72 h
///     (`TrialEndOffer` owns that moment)
///   - shown at most twice ever, at least 14 days apart
///   - not within 24 h of the trial-end offer
/// RootView adds the "nothing else on screen" checks.
enum EngagedOffer {
    static let minBigBangs = 5
    static let minAge: TimeInterval = 48 * 3600
    static let trialQuiet: TimeInterval = 72 * 3600
    static let maxShows = 2
    static let minGap: TimeInterval = 14 * 86_400
    static let afterTrialOfferGap: TimeInterval = 24 * 3600

    struct Context {
        var removeAdsOwned: Bool
        var automationOwned: Bool
        var premiumOwned: Bool
        var totalBigBangs: Int
        var firstLaunch: Date
        var trialExpiresAt: Date?
        var timesShown: Int
        var lastShownAt: Date?
        var lastTrialOfferShownAt: Date?
        var now: Date
    }

    static func shouldShow(_ c: Context) -> Bool {
        guard !c.removeAdsOwned, !c.automationOwned, !c.premiumOwned else { return false }
        guard c.totalBigBangs >= minBigBangs, c.now.timeIntervalSince(c.firstLaunch) >= minAge else { return false }
        if let trial = c.trialExpiresAt, c.now.timeIntervalSince(trial) < trialQuiet { return false }
        guard c.timesShown < maxShows else { return false }
        if let last = c.lastShownAt, c.now.timeIntervalSince(last) < minGap { return false }
        if let t = c.lastTrialOfferShownAt, c.now.timeIntervalSince(t) < afterTrialOfferGap { return false }
        return true
    }

    // MARK: - Per-device memory (UserDefaults)

    private static let countKey = "cosmica.engagedOffer.count"
    private static let shownAtKey = "cosmica.engagedOffer.shownAt"

    static func timesShown(_ d: UserDefaults = .standard) -> Int { d.integer(forKey: countKey) }

    static func lastShownAt(_ d: UserDefaults = .standard) -> Date? { d.object(forKey: shownAtKey) as? Date }

    static func recordShown(at now: Date, _ d: UserDefaults = .standard) {
        d.set(timesShown(d) + 1, forKey: countKey)
        d.set(now, forKey: shownAtKey)
    }
}
