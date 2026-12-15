import XCTest
@testable import Cosmica

final class AdPacingTests: XCTestCase {
    private let now = Date(timeIntervalSince1970: 1_800_000_000)

    /// A settled, free player who is allowed an ad; each test changes one thing.
    private func ctx(_ edit: (inout AdPacing.Context) -> Void = { _ in }) -> AdPacing.Context {
        var c = AdPacing.Context(
            firstLaunch: now.addingTimeInterval(-3 * 86_400), totalBigBangs: 10, payingPlayer: false,
            lastInterstitialAt: nil, lastRewardedAt: nil, shownToday: 0, shownThisSession: 0, now: now)
        edit(&c)
        return c
    }

    func test_settledFreePlayer_mayBeShownAnAd() {
        XCTAssertTrue(AdPacing.allowsInterstitial(ctx()))
    }

    func test_newPlayer_isSpared_firstDay_andBeforeThirdBigBang() {
        XCTAssertFalse(AdPacing.allowsInterstitial(ctx { $0.firstLaunch = now.addingTimeInterval(-3600) }))
        XCTAssertFalse(AdPacing.allowsInterstitial(ctx { $0.totalBigBangs = 2 }))
        XCTAssertTrue(AdPacing.allowsInterstitial(ctx { $0.totalBigBangs = 3 }))
    }

    func test_payingPlayers_neverSeeInterstitials() {
        XCTAssertFalse(AdPacing.allowsInterstitial(ctx { $0.payingPlayer = true }))
    }

    func test_fiveMinuteGap() {
        XCTAssertFalse(AdPacing.allowsInterstitial(ctx { $0.lastInterstitialAt = now.addingTimeInterval(-240) }))
        XCTAssertTrue(AdPacing.allowsInterstitial(ctx { $0.lastInterstitialAt = now.addingTimeInterval(-301) }))
    }

    func test_dailyAndSessionCaps() {
        XCTAssertTrue(AdPacing.allowsInterstitial(ctx { $0.shownToday = AdPacing.dailyCap - 1 }))
        XCTAssertFalse(AdPacing.allowsInterstitial(ctx { $0.shownToday = AdPacing.dailyCap }))
        XCTAssertTrue(AdPacing.allowsInterstitial(ctx { $0.shownThisSession = AdPacing.sessionCap - 1 }))
        XCTAssertFalse(AdPacing.allowsInterstitial(ctx { $0.shownThisSession = AdPacing.sessionCap }))
    }

    func test_quietAfterAnAdThePlayerChose() {
        XCTAssertFalse(AdPacing.allowsInterstitial(ctx { $0.lastRewardedAt = now.addingTimeInterval(-300) }))
        XCTAssertTrue(AdPacing.allowsInterstitial(ctx { $0.lastRewardedAt = now.addingTimeInterval(-601) }))
    }

    func test_dailyCount_resetsOnANewDay() {
        let d = UserDefaults(suiteName: "adpacing.test.\(UUID().uuidString)")!
        XCTAssertEqual(AdPacing.shownToday(now, d), 0)
        AdPacing.recordShown(now, d)
        AdPacing.recordShown(now, d)
        XCTAssertEqual(AdPacing.shownToday(now, d), 2)
        XCTAssertEqual(AdPacing.shownToday(now.addingTimeInterval(2 * 86_400), d), 0)
    }
}
