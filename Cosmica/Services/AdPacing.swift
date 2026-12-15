import Foundation

/// v4.1 — when a forced (interstitial) ad may appear. Pure rules, so they are unit-tested.
///
/// Why: ads earn about 8% of Cosmica's revenue (about $0.03-0.09 per download) while
/// IAP earns about 92%. An ad that annoys a new player costs far more in lost
/// buyers than the ad earns, so interstitials are held back for new players and
/// paying players, and capped for everyone else. Player-started rewarded ads
/// (welcome-back, daily x2, boost chip, Shop) are NOT limited here: the player
/// chooses them and they are paid for in game.
///
/// Rules (all must pass):
///   - not in the first 24 h after install, and not before the 3rd Big Bang
///   - not for players who have bought anything (Remove Ads is handled elsewhere)
///   - at least 5 min since the last interstitial (was 3 min)
///   - at most 4 a day and 3 per app session
///   - not within 10 min of a rewarded ad the player chose to watch
enum AdPacing {
    static let newPlayerGrace: TimeInterval = 24 * 3600
    static let minBigBangs = 3
    static let minInterval: TimeInterval = 5 * 60
    static let dailyCap = 4
    static let sessionCap = 3
    static let quietAfterRewarded: TimeInterval = 10 * 60

    struct Context {
        var firstLaunch: Date
        var totalBigBangs: Int
        var payingPlayer: Bool
        var lastInterstitialAt: Date?
        var lastRewardedAt: Date?
        var shownToday: Int
        var shownThisSession: Int
        var now: Date
    }

    static func allowsInterstitial(_ c: Context) -> Bool {
        guard !c.payingPlayer else { return false }
        guard c.now.timeIntervalSince(c.firstLaunch) >= newPlayerGrace else { return false }
        guard c.totalBigBangs >= minBigBangs else { return false }
        if let last = c.lastInterstitialAt, c.now.timeIntervalSince(last) < minInterval { return false }
        if let rewarded = c.lastRewardedAt, c.now.timeIntervalSince(rewarded) < quietAfterRewarded { return false }
        guard c.shownToday < dailyCap, c.shownThisSession < sessionCap else { return false }
        return true
    }

    // MARK: - Per-device daily count (UserDefaults)

    private static let dayKey = "cosmica.adpacing.day"
    private static let countKey = "cosmica.adpacing.count"

    static func dayStamp(_ now: Date, calendar: Calendar = .current) -> String {
        let c = calendar.dateComponents([.year, .month, .day], from: now)
        return "\(c.year ?? 0)-\(c.month ?? 0)-\(c.day ?? 0)"
    }

    /// Interstitials shown on `now`'s local day (0 once the day has changed).
    static func shownToday(_ now: Date, _ d: UserDefaults = .standard) -> Int {
        d.string(forKey: dayKey) == dayStamp(now) ? d.integer(forKey: countKey) : 0
    }

    static func recordShown(_ now: Date, _ d: UserDefaults = .standard) {
        let n = shownToday(now, d) + 1
        d.set(dayStamp(now), forKey: dayKey)
        d.set(n, forKey: countKey)
    }
}
