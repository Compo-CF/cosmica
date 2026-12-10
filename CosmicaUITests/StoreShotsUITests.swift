import XCTest

/// store-shots branch only: the App Store screenshot captures (Pro Max simulator, clock set
/// inside the Winter Solstice Trail window by the store-shots workflow).
final class StoreShotsUITests: XCTestCase {
    private var app: XCUIApplication!

    override func setUp() {
        continueAfterFailure = true
        app = XCUIApplication()
        app.launchArguments = ["-cosmicaDemo"]
        app.launch()
        sleep(5)
    }

    func test_storeShots() {
        snap("s01-observatory")
        let trail = app.buttons.containing(NSPredicate(format: "label CONTAINS[c] %@", "Solstice")).firstMatch
        if trail.waitForExistence(timeout: 3) {
            trail.tap(); sleep(2); snap("s02-trail")
            app.swipeUp(); sleep(1); snap("s03-trail-lower")
            let done = app.buttons["Done"]
            if done.exists { done.tap() } else { app.swipeDown(velocity: .fast) }
            sleep(1)
        }
        tab("Upgrades"); snap("s04-upgrades")
        tab("Big Bang"); snap("s05-bigbang")
        app.swipeUp(); snap("s06-bigbang-mid")
        for name in ["Cosmic Tree", "Cosmic Wonders", "Multiverse", "True Cosmos"] {
            tab("Big Bang")
            guard open(name) else { continue }
            sleep(1); snap("s1x-" + name.lowercased().replacingOccurrences(of: " ", with: "-"))
            app.navigationBars.buttons.element(boundBy: 0).tap()
        }
        tab("Big Bang")
        if open("Omniverse") {
            sleep(1); snap("s20-omniverse")
            app.swipeUp(); snap("s21-omniverse-lower")
            if open("Rifts") { sleep(1); snap("s22-rifts") }
        }
        tab("Shop"); snap("s30-shop")
    }

    private func tab(_ label: String) {
        let button = app.tabBars.buttons[label]
        if button.waitForExistence(timeout: 3) { button.tap() }
        sleep(1)
    }

    @discardableResult
    private func open(_ name: String) -> Bool {
        let link = app.buttons.containing(NSPredicate(format: "label CONTAINS[c] %@", name)).firstMatch
        for _ in 0..<6 {
            if link.exists && link.isHittable { link.tap(); return true }
            app.swipeUp()
        }
        return false
    }

    private func snap(_ name: String) {
        let shot = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        shot.name = name
        shot.lifetime = .keepAlways
        add(shot)
    }
}
