import Foundation

/// Generator and upgrade names are written into the save file, so they stay English there and
/// are translated only when drawn. The keys live in Localizable.strings under the English name.
extension Generator {
    var displayName: String { NSLocalizedString(name, comment: String(localized: "Generator name")) }
}

extension Upgrade {
    var displayName: String {
        guard !isGlobal, let g = GameContent.defaultGenerators.first(where: { $0.id == targetGeneratorId }) else {
            return NSLocalizedString(name, comment: String(localized: "Global upgrade name"))
        }
        return String(localized: "\(g.displayName) +\(Int(multiplier))× Output")
    }
}
