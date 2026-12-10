import SwiftUI
import StoreKit

/// v2 — Presents the App Store product page for another studio game inline (no app switch),
/// with the provider + campaign tokens so ASC attributes the download to this game's shelf.
/// Shared template: app-promo/xpromo/swift/.
struct AppStoreProductSheet: UIViewControllerRepresentable {
    let appStoreID: String
    var providerToken: String? = nil
    var campaignToken: String? = nil

    func makeCoordinator() -> Coordinator { Coordinator() }

    func makeUIViewController(context: Context) -> SKStoreProductViewController {
        let vc = SKStoreProductViewController()
        vc.delegate = context.coordinator
        var params: [String: Any] = [SKStoreProductParameterITunesItemIdentifier: appStoreID]
        if let providerToken { params[SKStoreProductParameterProviderToken] = providerToken }
        if let campaignToken { params[SKStoreProductParameterCampaignToken] = campaignToken }
        vc.loadProduct(withParameters: params) { _, _ in }
        return vc
    }

    func updateUIViewController(_ uiViewController: SKStoreProductViewController, context: Context) {}

    final class Coordinator: NSObject, SKStoreProductViewControllerDelegate {
        func productViewControllerDidFinish(_ viewController: SKStoreProductViewController) {
            viewController.dismiss(animated: true)
        }
    }
}
