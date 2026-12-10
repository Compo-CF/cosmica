import Foundation

/// v2 — One game in the "More from After Hours Dev Studio" shelf.
/// Shared template: app-promo/xpromo/swift/ (copy all four files; change nothing but styling).
///
/// The catalog is https://afterhoursdevstudio.com/promo.json, built by
/// app-promo/brand/build_linkpage.py from config/apps.json (live games only, featured first).
/// A bundled copy ships as `promo.json` so first launch and offline launches still have data.
/// Every optional field uses `decodeIfPresent`, so new server fields never break older binaries.
struct StudioGame: Codable, Identifiable, Hashable, Sendable {
    let id: String
    let appStoreID: String
    let name: String
    let tagline: String
    let iconURL: URL
    var sortWeight: Int?
    var featured: Bool?
    var hiddenFromApps: [String]?

    var isFeatured: Bool { featured ?? false }

    enum CodingKeys: String, CodingKey {
        case id, appStoreID, name, tagline, iconURL, sortWeight, featured, hiddenFromApps
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id             = try c.decode(String.self, forKey: .id)
        appStoreID     = try c.decode(String.self, forKey: .appStoreID)
        name           = try c.decode(String.self, forKey: .name)
        tagline        = try c.decode(String.self, forKey: .tagline)
        iconURL        = try c.decode(URL.self,    forKey: .iconURL)
        sortWeight     = try c.decodeIfPresent(Int.self,      forKey: .sortWeight)
        featured       = try c.decodeIfPresent(Bool.self,     forKey: .featured)
        hiddenFromApps = try c.decodeIfPresent([String].self, forKey: .hiddenFromApps)
    }

    init(id: String, appStoreID: String, name: String, tagline: String, iconURL: URL,
         sortWeight: Int? = nil, featured: Bool? = nil, hiddenFromApps: [String]? = nil) {
        self.id = id
        self.appStoreID = appStoreID
        self.name = name
        self.tagline = tagline
        self.iconURL = iconURL
        self.sortWeight = sortWeight
        self.featured = featured
        self.hiddenFromApps = hiddenFromApps
    }
}

struct StudioCatalog: Codable, Sendable {
    let version: Int
    let games: [StudioGame]
    var providerToken: String?
    var campaignPrefix: String?
}
