import XCTest
@testable import Cosmica

final class EngagedOfferTests: XCTestCase {
    private let now = Date(timeIntervalSince1970: 1_800_000_000)

    /// A settled free player who qualifies; each test changes one thing.
    private func ctx(_ edit: (inout EngagedOffer.Context) -> Void = { _ in }) -> EngagedOffer.Context {
        var c = EngagedOffer.Context(
            removeAdsOwned: false, automationOwned: false, premiumOwned: false,
            totalBigBangs: 8, firstLaunch: now.addingTimeInterval(-5 * 86_400),
            trialExpiresAt: nil, timesShown: 0, lastShownAt: nil, lastTrialOfferShownAt: nil, now: now)
        edit(&c)
        return c
    }

    func test_qualifyingPlayer_isOffered() {
        XCTAssertTrue(EngagedOffer.shouldShow(ctx()))
    }

    func test_notForOwners() {
        XCTAssertFalse(EngagedOffer.shouldShow(ctx { $0.removeAdsOwned = true }))
        XCTAssertFalse(EngagedOffer.shouldShow(ctx { $0.automationOwned = true }))
        XCTAssertFalse(EngagedOffer.shouldShow(ctx { $0.premiumOwned = true }))
    }

    func test_needsFiveBigBangs_and48Hours() {
        XCTAssertFalse(EngagedOffer.shouldShow(ctx { $0.totalBigBangs = 4 }))
        XCTAssertTrue(EngagedOffer.shouldShow(ctx { $0.totalBigBangs = 5 }))
        XCTAssertFalse(EngagedOffer.shouldShow(ctx { $0.firstLaunch = now.addingTimeInterval(-47 * 3600) }))
    }

    func test_leavesTheTrialMomentToTrialEndOffer() {
        XCTAssertFalse(EngagedOffer.shouldShow(ctx { $0.trialExpiresAt = now.addingTimeInterval(600) }))
        XCTAssertFalse(EngagedOffer.shouldShow(ctx { $0.trialExpiresAt = now.addingTimeInterval(-3600) }))
        XCTAssertTrue(EngagedOffer.shouldShow(ctx { $0.trialExpiresAt = now.addingTimeInterval(-(EngagedOffer.trialQuiet + 60)) }))
        XCTAssertFalse(EngagedOffer.shouldShow(ctx { $0.lastTrialOfferShownAt = now.addingTimeInterval(-3600) }))
    }

    func test_atMostTwice_fourteenDaysApart() {
        XCTAssertFalse(EngagedOffer.shouldShow(ctx { $0.timesShown = 2 }))
        XCTAssertFalse(EngagedOffer.shouldShow(ctx { $0.timesShown = 1; $0.lastShownAt = now.addingTimeInterval(-13 * 86_400) }))
        XCTAssertTrue(EngagedOffer.shouldShow(ctx { $0.timesShown = 1; $0.lastShownAt = now.addingTimeInterval(-15 * 86_400) }))
    }

    func test_memory_countsAndStamps() {
        let d = UserDefaults(suiteName: "engaged.test.\(UUID().uuidString)")!
        XCTAssertEqual(EngagedOffer.timesShown(d), 0)
        XCTAssertNil(EngagedOffer.lastShownAt(d))
        EngagedOffer.recordShown(at: now, d)
        XCTAssertEqual(EngagedOffer.timesShown(d), 1)
        XCTAssertEqual(EngagedOffer.lastShownAt(d), now)
    }
}
