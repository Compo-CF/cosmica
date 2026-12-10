import XCTest
@testable import Cosmica

/// Cross-promo shelf (shared template app-promo/xpromo/swift/): this app never lists itself, the
/// featured game comes first, the campaign token is xpromo_<selfID>, the bundled promo.json parses,
/// and a bad feed (captive portal HTML) never wipes the list.
@MainActor
final class StudioShelfProviderTests: XCTestCase {
    private let selfID = "cosmica"

    private func fixture(_ me: String) -> Data {
        Data("""
        {"version":2,"featured":"f","providerToken":"1600444","campaignPrefix":"xpromo_","games":[
         {"id":"a","appStoreID":"111","name":"A","tagline":"a","iconURL":"https://example.com/a.png","sortWeight":5},
         {"id":"\(me)","appStoreID":"222","name":"Me","tagline":"me","iconURL":"https://example.com/m.png","sortWeight":1},
         {"id":"f","appStoreID":"333","name":"F","tagline":"f","iconURL":"https://example.com/f.png","sortWeight":50,"featured":true}]}
        """.utf8)
    }

    func testDropsSelfAndPutsFeaturedFirst() {
        let p = StudioShelfProvider(selfID: selfID, cacheURL: nil)
        XCTAssertTrue(p.apply(data: fixture(selfID)))
        XCTAssertEqual(p.games.map(\.id), ["f", "a"])
        XCTAssertTrue(p.games[0].isFeatured)
        XCTAssertEqual(p.campaignToken, "xpromo_\(selfID)")
        XCTAssertEqual(p.providerToken, "1600444")
    }

    func testBadFeedKeepsList() {
        let p = StudioShelfProvider(selfID: selfID, cacheURL: nil)
        p.apply(data: fixture(selfID))
        XCTAssertFalse(p.apply(data: Data("<html>captive portal</html>".utf8)))
        XCTAssertEqual(p.games.count, 2)
    }

    func testBundledFallbackListsOthersOnly() {
        let p = StudioShelfProvider(selfID: selfID, bundle: .main, cacheURL: nil)
        XCTAssertFalse(p.games.isEmpty, "promo.json is bundled in the app target")
        XCTAssertFalse(p.games.contains { $0.id == selfID })
    }
}
