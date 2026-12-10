import Foundation
import Observation

/// v2 — Holds the "More from After Hours Dev Studio" catalog.
/// Shared template: app-promo/xpromo/swift/.
///
/// On init: seed `games` from the on-disk cache (or the bundled `promo.json`). `refresh()` pulls
/// https://afterhoursdevstudio.com/promo.json (throttled), caches it and republishes `games`.
/// This app (`selfID`) never lists itself; the featured game comes first. No SDKs, no tracking:
/// the only traffic is a plain GET for the feed and icons. Store pages open with
/// `providerToken` + `campaignToken` (ct=xpromo_<selfID>) so ASC > Analytics > Campaigns shows
/// which game sent each download.
@MainActor
@Observable
final class StudioShelfProvider {
    private(set) var games: [StudioGame] = []
    private(set) var isRefreshing = false
    private(set) var lastRefreshed: Date?
    private(set) var providerToken = "1600444"
    private(set) var campaignPrefix = "xpromo_"

    let selfID: String
    let catalogURL: URL
    let minRefreshInterval: TimeInterval

    var campaignToken: String { campaignPrefix + selfID }

    private let session: URLSession
    private let bundle: Bundle
    private let cacheURL: URL?
    private static let resourceName = "promo"

    init(selfID: String,
         catalogURL: URL = URL(string: "https://afterhoursdevstudio.com/promo.json")!,
         minRefreshInterval: TimeInterval = 3_600,
         session: URLSession = .shared,
         bundle: Bundle = .main,
         cacheURL: URL? = FileManager.default.urls(for: .cachesDirectory, in: .userDomainMask)
            .first?.appendingPathComponent("promo.json")) {
        self.selfID = selfID
        self.catalogURL = catalogURL
        self.minRefreshInterval = minRefreshInterval
        self.session = session
        self.bundle = bundle
        self.cacheURL = cacheURL
        if let cached = cacheURL.flatMap({ try? Data(contentsOf: $0) }), apply(data: cached) {
            return
        }
        if let url = bundle.url(forResource: Self.resourceName, withExtension: "json"),
           let data = try? Data(contentsOf: url) {
            _ = apply(data: data)
        }
    }

    func refresh(force: Bool = false) async {
        if isRefreshing { return }
        if !force, let last = lastRefreshed, Date().timeIntervalSince(last) < minRefreshInterval { return }
        isRefreshing = true
        defer { isRefreshing = false }
        var request = URLRequest(url: catalogURL)
        request.cachePolicy = .reloadIgnoringLocalCacheData
        request.timeoutInterval = 10
        guard let result = try? await session.data(for: request) else { return }
        let (data, response) = result
        guard let http = response as? HTTPURLResponse, (200..<300).contains(http.statusCode),
              apply(data: data) else { return }
        if let cacheURL { try? data.write(to: cacheURL, options: .atomic) }
        lastRefreshed = Date()
    }

    /// Parses a feed and republishes `games`. Returns false and keeps the old list on bad data.
    @discardableResult
    func apply(data: Data) -> Bool {
        guard let catalog = try? JSONDecoder().decode(StudioCatalog.self, from: data) else { return false }
        if let pt = catalog.providerToken, !pt.isEmpty { providerToken = pt }
        if let prefix = catalog.campaignPrefix, !prefix.isEmpty { campaignPrefix = prefix }
        let raw = catalog.games
        games = raw
            .filter { $0.id != selfID && !($0.hiddenFromApps?.contains(selfID) ?? false) }
            .enumerated()
            .sorted { a, b in
                if a.element.isFeatured != b.element.isFeatured { return a.element.isFeatured }
                let l = a.element.sortWeight ?? Int.max, r = b.element.sortWeight ?? Int.max
                return l != r ? l < r : a.offset < b.offset
            }
            .map(\.element)
        return true
    }
}
