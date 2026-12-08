import XCTest

/// v4.0 — walks every screen on the `-cosmicaDemo` save and attaches a screenshot of
/// each (named NN-screen). CI exports them from the .xcresult and pushes them to the
/// `ci-screens` branch for the visual audit. Not part of the main test scheme.
final class ScreensUITests: XCTestCase {
    private var app: XCUIApplication!

    override func setUp() {
        continueAfterFailure = true
        app = XCUIApplication()
        app.launchArguments = ["-cosmicaDemo"]
        app.launch()
        sleep(4)   // splash (1.7 s) + fade
    }

    func test_captureEveryScreen() {
        snap("01-observatory")
        tab("Upgrades");  snap("02-upgrades")
        tab("Shop");      snap("03-shop-top")
        app.swipeUp(); app.swipeUp(); snap("04-shop-lower")
        tab("Settings");  snap("05-settings")
        tab("Big Bang");  snap("06-bigbang-top")
        app.swipeUp(); snap("07-bigbang-mid")
        app.swipeUp(); snap("08-bigbang-lower")

        for (i, name) in ["Cosmic Tree", "Achievements", "Cosmic Wonders", "True Cosmos", "Multiverse", "Omniverse"].enumerated() {
            tab("Big Bang")
            guard open(name) else { continue }
            sleep(1)
            snap(String(format: "%02d-%@", 10 + i * 2, slug(name)))
            app.swipeUp()
            snap(String(format: "%02d-%@-lower", 11 + i * 2, slug(name)))
            app.navigationBars.buttons.element(boundBy: 0).tap()
        }
        // v4.0 — Rifts sit under the Omniverse.
        tab("Big Bang")
        if open("Omniverse"), open("Rifts") {
            sleep(1); snap("22-rifts"); app.swipeUp(); snap("23-rifts-lower")
        }
    }

    /// v4.0.1 — the main screens at a large accessibility text size, to catch clipping.
    func test_captureLargeText() {
        app.terminate()
        app.launchArguments = ["-cosmicaDemo", "-UIPreferredContentSizeCategoryName", "UICTContentSizeCategoryAccessibilityL"]
        app.launch()
        sleep(4)
        snap("40-xl-observatory")
        tab("Upgrades"); snap("41-xl-upgrades")
        tab("Shop");     snap("42-xl-shop")
        tab("Big Bang"); snap("43-xl-bigbang"); app.swipeUp(); snap("44-xl-bigbang-lower")
        if open("Omniverse") { sleep(1); snap("45-xl-omniverse") }
    }

    /// v4.0.9 — the Observatory with a stand-in banner (`-cosmicaDemoAds`), at default and
    /// accessibility text sizes. Fails if the banner overlaps the generator list or the tab
    /// bar, or if the list is squeezed below two rows (1-star AU review, Dec 2026).
    func test_bannerLayout() {
        for (size, name) in [("UICTContentSizeCategoryL", "50-ads-observatory"),
                             ("UICTContentSizeCategoryAccessibilityL", "51-ads-xl-observatory")] {
            app.terminate()
            app.launchArguments = ["-cosmicaDemo", "-cosmicaDemoAds", "-UIPreferredContentSizeCategoryName", size]
            app.launch()
            sleep(4)
            snap(name)
            let banner = app.descendants(matching: .any)["bannerAdSlot"].firstMatch
            let list = app.scrollViews["generatorList"].firstMatch
            let tabBar = app.tabBars.firstMatch
            guard banner.waitForExistence(timeout: 3), list.exists, tabBar.exists else {
                XCTFail("\(name): banner/list/tab bar not found"); continue
            }
            let b = banner.frame, l = list.frame, t = tabBar.frame
            print("LAYOUT \(name) screen=\(app.frame.size) list=\(l) banner=\(b) tabBar=\(t)")
            // ScrollView frames extend into the bottom safe area (content is inset), so measure the
            // visible list as list top -> banner top, and check the 50pt banner sits above the tab bar.
            XCTAssertEqual(b.height, 50, accuracy: 1, "\(name): banner slot is \(b.height)pt")
            XCTAssertLessThanOrEqual(b.maxY, t.minY + 0.5, "\(name): banner runs under the tab bar")
            XCTAssertGreaterThanOrEqual(b.minY - l.minY, 150, "\(name): only \(b.minY - l.minY)pt of list above the banner")
        }
    }

    // MARK: Helpers

    private func tab(_ label: String) {
        let button = app.tabBars.buttons[label]
        if button.waitForExistence(timeout: 3) { button.tap() }
        sleep(1)
    }

    /// Scrolls the Big Bang tab until a link whose label mentions `name` appears, then taps it.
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

    private func slug(_ s: String) -> String { s.lowercased().replacingOccurrences(of: " ", with: "-") }
}
