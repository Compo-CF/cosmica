import XCTest
@testable import Cosmica

/// v4.1.5 — bulk buying on the Cosmic Tree and autopilot switches (from a 4-star review).
@MainActor
final class V415Tests: XCTestCase {
    private func engine(_ s: GameState) -> GameEngine { GameEngine(state: s, persistence: Persistence.inMemory()) }

    /// Buying one at a time with the same budget: the answer `bulk` must match.
    private func oneByOne(_ skill: CosmicSkill, from level: Int, limit: Int, budget: Big) -> (Int, Big) {
        var n = 0, spent = Big.zero
        while n < limit, skill.canLevel(from: level + n) {
            let next = spent + skill.cost(atLevel: level + n)
            guard next <= budget else { break }
            spent = next; n += 1
        }
        return (n, spent)
    }

    func test_bulk_matchesBuyingOneAtATime() {
        for skill in CosmicTree.skills {
            for level in [0, 3, skill.maxLevel, skill.maxLevel + 7, skill.maxLevel + 600] {
                for digits in [0.3, 1.0, 3.7, 12.2, 41.5, 307.9, 420.6] {
                    for limit in [1, 10, Int.max] {
                        let budget = Big.fromLog10(digits)
                        let want = oneByOne(skill, from: level, limit: limit, budget: budget)
                        let got = skill.bulk(from: level, limit: limit, budget: budget)
                        XCTAssertEqual(got.count, want.0, "\(skill.id) L\(level) 1e\(digits) limit \(limit)")
                        if want.0 > 0 {
                            XCTAssertEqual((got.cost / want.1).double, 1, accuracy: 1e-6)
                        }
                        XCTAssertTrue(got.cost <= budget)
                    }
                }
            }
        }
    }

    func test_max_buysHundredsOfRanksInOneTap_andKeepsHalf() {
        var s = GameState()
        s.cosmicShards = Big.fromLog10(300)
        let e = engine(s)
        XCTAssertTrue(e.buyCosmicSkill("focus", mode: .max))
        XCTAssertGreaterThan(e.cosmicSkillLevel("focus"), 450)
        XCTAssertTrue(e.state.cosmicShards >= Big.fromLog10(300) * 0.4999)
    }

    func test_ten_buysTen_orWhatHalfCovers() {
        var s = GameState()
        s.cosmicShards = Big(1e9)
        let e = engine(s)
        XCTAssertTrue(e.buyCosmicSkill("focus", mode: .ten))
        XCTAssertEqual(e.cosmicSkillLevel("focus"), 10)
    }

    func test_bulk_fallsBackToOneLevel_andNeverOverspends() {
        var s = GameState()
        s.cosmicShards = Big(4)                       // Focus costs 3: more than half
        let e = engine(s)
        XCTAssertEqual(e.cosmicSkillPurchase("focus", mode: .max).count, 1)
        XCTAssertTrue(e.buyCosmicSkill("focus", mode: .max))
        XCTAssertEqual(e.state.cosmicShards, 1)
        XCTAssertFalse(e.buyCosmicSkill("focus", mode: .max))
        XCTAssertEqual(e.cosmicSkillLevel("focus"), 1)
    }

    func test_bulk_stopsAtMaxLevel_onNodesWithoutRanks() {
        var s = GameState()
        s.cosmicShards = Big(1e30)
        let e = engine(s)
        XCTAssertTrue(e.buyCosmicSkill("nightwatch", mode: .max))
        XCTAssertEqual(e.cosmicSkillLevel("nightwatch"), 8)
        XCTAssertFalse(e.buyCosmicSkill("nightwatch", mode: .max))
    }

    func test_voidAutopilot_collapsesOnlyWhileSwitchedOn() {
        var s = GameState()
        s.cosmosCount = MultiverseCalculator.cosmosRequired
        s.realityFragments = Big(1e12)
        s.omniverseLevels = [OmniverseTree.autoCollapseId: 1]
        let e = engine(s)
        XCTAssertTrue(e.canCollapseMultiverse)
        e.setAutopilot(OmniverseTree.autoCollapseId, enabled: false)
        e.omniverseAutomationStep(now: Date())
        XCTAssertEqual(e.state.multiverseCount, 0)
        e.setAutopilot(OmniverseTree.autoCollapseId, enabled: true)
        e.omniverseAutomationStep(now: Date())
        XCTAssertEqual(e.state.multiverseCount, 1)
    }

    func test_cosmicAutopilot_respectsItsOwnSwitch() {
        var s = GameState()
        s.absoluteAscendedAt = Date()
        s.cosmicShards = Big(1e8)
        s.omniverseLevels = [OmniverseTree.autoCosmosId: 1]
        let e = engine(s)
        e.setAutopilot(OmniverseTree.autoCosmosId, enabled: false)
        e.omniverseAutomationStep(now: Date())
        XCTAssertEqual(e.state.cosmosCount, 0)
        e.setAutopilot(OmniverseTree.autoCosmosId, enabled: true)
        e.omniverseAutomationStep(now: Date())
        XCTAssertEqual(e.state.cosmosCount, 1)
    }

    func test_switches_areSaved_andOldSavesKeepAutopilotsOn() throws {
        var s = GameState()
        s.omniverseLevels = [OmniverseTree.autoCollapseId: 1]
        s.autopilotsOff = [OmniverseTree.autoCollapseId]
        let data = try JSONEncoder().encode(s)
        XCTAssertFalse(try JSONDecoder().decode(GameState.self, from: data).autopilotOn(OmniverseTree.autoCollapseId))
        var json = try XCTUnwrap(JSONSerialization.jsonObject(with: data) as? [String: Any])
        json.removeValue(forKey: "autopilotsOff")
        let old = try JSONDecoder().decode(GameState.self, from: JSONSerialization.data(withJSONObject: json))
        XCTAssertTrue(old.autopilotOn(OmniverseTree.autoCollapseId))
    }
}
