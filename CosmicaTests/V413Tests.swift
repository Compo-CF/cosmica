import XCTest
@testable import Cosmica

/// v4.1.3 — automation buys in batches and buys upgrades (from a 1-star review).
@MainActor
final class V413Tests: XCTestCase {
    /// Engine with a running automation trial, auto-buy on for the first `on` generators.
    private func setup(stardust: Big, owned: [Int], on: Int) -> (GameEngine, AutomationManager) {
        var s = GameState()
        s.stardust = stardust
        for (i, n) in owned.enumerated() { s.generators[i].count = n }
        for i in 0..<on { s.autoBuyEnabled[s.generators[i].id] = true }
        s.automationTrialExpiresAt = Date().addingTimeInterval(3600)
        let e = GameEngine(state: s, persistence: Persistence.inMemory())
        let a = AutomationManager()
        a.engine = e
        return (e, a)
    }

    func test_oneStep_buysManyUnits_andSpendsAtMostHalf() {
        let (e, a) = setup(stardust: Big(1e12), owned: [1, 1, 1, 1], on: 4)
        e.setAutoBuyUpgrades(false)
        a.autoBuyStep()
        XCTAssertGreaterThan(e.state.totalGeneratorsBought, 50)
        XCTAssertGreaterThanOrEqual(e.state.stardust.double, 0.5e12 * 0.999)
    }

    func test_batches_keepEnabledGeneratorsLevelInPrice() {
        let (e, a) = setup(stardust: Big(1e12), owned: [1, 1, 1, 1], on: 4)
        e.setAutoBuyUpgrades(false)
        for _ in 0..<30 { a.autoBuyStep() }
        let costs = e.state.generators.prefix(4).map { $0.nextCost.log10Value }
        XCTAssertLessThan(costs.max()! - costs.min()!, 0.2, "no generator left behind")
    }

    func test_buysUnlockedUpgrades_onlyWithinHalf() {
        let (e, a) = setup(stardust: Big(1e6), owned: [10], on: 0)
        let first = e.state.upgrades[0]
        XCTAssertEqual(first.targetGeneratorId, e.state.generators[0].id)
        a.autoBuyStep()
        XCTAssertTrue(e.state.upgrades[0].purchased)
        XCTAssertFalse(e.state.upgrades[1].purchased, "needs 25 owned")
        XCTAssertEqual(e.state.stardust.double, 1e6 - first.cost, accuracy: 1)

        let (poor, b) = setup(stardust: Big(first.cost * 1.5), owned: [10], on: 0)
        b.autoBuyStep()
        XCTAssertFalse(poor.state.upgrades[0].purchased, "costs more than half")
    }

    func test_upgradeSwitchOff_andInactiveAutomation_buyNothing() {
        let (e, a) = setup(stardust: Big(1e6), owned: [10], on: 0)
        e.setAutoBuyUpgrades(false)
        a.autoBuyStep()
        XCTAssertFalse(e.state.upgrades.contains { $0.purchased })

        let idle = AutomationManager()
        var s = GameState(); s.stardust = Big(1e6); s.generators[0].count = 10
        s.autoBuyEnabled[s.generators[0].id] = true
        let e2 = GameEngine(state: s, persistence: Persistence.inMemory())
        idle.engine = e2
        idle.autoBuyStep()
        XCTAssertEqual(e2.state.generators[0].count, 10)
        XCTAssertFalse(e2.state.upgrades.contains { $0.purchased })
    }

    func test_respectsTogglesAndTheAutonomyBranch() {
        let (e, a) = setup(stardust: Big(1e30), owned: [1, 1, 1, 1, 1, 1], on: 6)
        let off = e.state.generators[2].id
        e.state.autoBuyEnabled[off] = nil
        a.autoBuyStep()
        XCTAssertGreaterThan(e.state.generators[0].count, 1)
        XCTAssertEqual(e.state.generators[2].count, 1, "switched off")
        XCTAssertEqual(e.state.generators[4].count, 1, "needs Autonomous Nexus")
    }

    func test_hugeNumbers_doNotTrap() {
        let (e, a) = setup(stardust: Big.fromLog10(5_000), owned: [1, 1, 1, 1], on: 4)
        a.autoBuyStep()
        XCTAssertGreaterThan(e.state.generators[0].count, 1_000)
        XCTAssertGreaterThan(e.state.stardust, .zero)
    }

    func test_olderSaves_getUpgradesOn_andTheChoicePersists() throws {
        var json = try XCTUnwrap(JSONSerialization.jsonObject(
            with: JSONEncoder().encode(GameState())) as? [String: Any])
        json.removeValue(forKey: "autoBuyUpgradesEnabled")
        let old = try JSONDecoder().decode(GameState.self, from: JSONSerialization.data(withJSONObject: json))
        XCTAssertTrue(old.autoBuyUpgradesEnabled)
        var s = GameState(); s.autoBuyUpgradesEnabled = false
        let back = try JSONDecoder().decode(GameState.self, from: JSONEncoder().encode(s))
        XCTAssertFalse(back.autoBuyUpgradesEnabled)
    }
}
