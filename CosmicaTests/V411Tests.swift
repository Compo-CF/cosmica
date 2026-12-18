import XCTest
@testable import Cosmica

/// v4.1.1 — Comet Chase (15 Feb – 18 Mar 2027), the third Seasonal Trail.
@MainActor
final class V411Tests: XCTestCase {
    private func engine() -> GameEngine {
        GameEngine(state: GameState(), persistence: Persistence.inMemory())
    }
    private let binary = SeasonalTrails.binaryStars
    private let comet = SeasonalTrails.cometChase
    private var during: Date { comet.start.addingTimeInterval(86_400) }

    func test_window_matchesTheInAppEvent() {
        var cal = Calendar(identifier: .gregorian); cal.timeZone = TimeZone(identifier: "UTC")!
        let s = cal.dateComponents([.year, .month, .day, .hour], from: comet.start)
        let e = cal.dateComponents([.year, .month, .day, .hour], from: comet.end)
        XCTAssertEqual([s.year, s.month, s.day, s.hour], [2027, 2, 15, 8])
        XCTAssertEqual([e.year, e.month, e.day, e.hour], [2027, 3, 18, 7])
        XCTAssertLessThan(comet.end.timeIntervalSince(comet.start), 31 * 86_400, "Apple's 31-day limit")
        XCTAssertEqual(comet.start.timeIntervalSince(binary.end), 3600, "an hour after Binary Stars")
    }

    func test_trailsAreOrdered_andNeverOverlap() {
        let all = SeasonalTrails.all
        XCTAssertEqual(all.last?.id, comet.id)
        for (a, b) in zip(all, all.dropFirst()) {
            XCTAssertLessThan(a.start, a.end)
            XCTAssertLessThanOrEqual(a.end, b.start, "\(a.id) overlaps \(b.id)")
        }
    }

    func test_banner_previewsCometChase_rightAfterBinaryStars() {
        XCTAssertEqual(SeasonalTrails.featured(binary.end.addingTimeInterval(60))?.id, comet.id)
        XCTAssertEqual(SeasonalTrails.featured(during)?.id, comet.id)
        XCTAssertNil(SeasonalTrails.featured(comet.end.addingTimeInterval(60)))
    }

    func test_goals_sizedForTheComet() {
        let e = engine()
        e.refreshTrail(now: during)
        XCTAssertEqual(e.trailEvent?.id, comet.id)
        XCTAssertEqual(SeasonalTrails.goalAmount(.generators, e.state).double, 1_500, accuracy: 1e-6)
        XCTAssertEqual(SeasonalTrails.goalAmount(.taps, e.state).double, 3_000, accuracy: 1e-6)
        XCTAssertEqual(SeasonalTrails.goalAmount(.dailies, e.state).double, 6, accuracy: 1e-9)
        XCTAssertEqual(comet.sizes.bestRunFactor, 1_000)
        XCTAssertNil(e.state.solsticeTargets[TrailStep.weeklies.rawValue], "Comet Chase has no weekly goal")
        XCTAssertEqual(SeasonalTrails.title(.bestRun, e.state).contains("1"), true)
    }

    func test_binaryHandsOffToComet_keepingTheBinaryOrb() {
        let e = engine()
        e.refreshTrail(now: binary.start.addingTimeInterval(60))
        for step in binary.steps { e.state.solsticeMet.append(step.rawValue) }
        for step in binary.steps.dropLast() { e.claimTrail(step) }
        e.refreshTrail(now: during)
        XCTAssertTrue(e.state.trailOrbsEarned.contains(binary.id), "unclaimed goal paid at close, orb earned")
        XCTAssertEqual(e.trailEvent?.id, comet.id)
        XCTAssertTrue(e.state.solsticeMet.isEmpty && e.state.solsticeClaimed.isEmpty)
    }

    func test_allFive_payTheCometOrb() {
        let e = engine()
        e.refreshTrail(now: during)
        let stars = e.state.challengeStars
        for step in comet.steps { e.state.solsticeMet.append(step.rawValue) }
        for step in comet.steps { e.claimTrail(step) }
        XCTAssertEqual(e.state.challengeStars, stars + 1)
        XCTAssertTrue(OrbSkin.comet.isUnlocked(state: e.state, supporter: false))
        XCTAssertFalse(OrbSkin.binary.isUnlocked(state: e.state, supporter: false))
    }
}
