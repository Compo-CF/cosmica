import AppTrackingTransparency
import FBSDKCoreKit
import Foundation
import StoreKit
import UIKit
import UserMessagingPlatform

/// v4.0.8 — Meta (Facebook) SDK, only so Meta Ads Manager can run an App-installs campaign
/// (it refuses one without the SDK: no Aggregated Event Measurement data).
///
/// Deliberately narrow:
/// - Info.plist turns off automatic app-event logging and advertiser-ID collection, so the SDK
///   sends nothing on its own (no implicit purchase logging, no auto events).
/// - The SDK is not initialised at launch. `start()` runs after Google's consent flow and the
///   ATT prompt (CosmicaApp.startAdsFlow), and only outside regulated regions (UMP reports
///   consent `.notRequired`); the EEA/UK/CH GDPR message covers Google's partners, not Meta,
///   so players there send Meta nothing.
/// - Advertiser-ID collection and tracking follow the ATT answer. FBSDK 17+ on iOS 17+ also
///   reads ATTrackingManager itself; setting the flag keeps older code paths in line.
/// - Events: app activation (install + launches, needed for install attribution) and verified
///   StoreKit purchases. Nothing else.
@MainActor
enum MetaAttribution {
    private(set) static var started = false

    /// Call once consent and the ATT prompt are settled.
    static func start() {
        guard !started, !DemoMode.isActive else { return }
        guard ConsentInformation.shared.consentStatus == .notRequired else { return }
        applyTrackingStatus()
        ApplicationDelegate.shared.application(UIApplication.shared, didFinishLaunchingWithOptions: nil)
        started = true
        AppEvents.shared.activateApp()
    }

    /// Foreground: re-read ATT (the player can change it in Settings) and log the activation.
    static func didBecomeActive() {
        guard started else { return }
        applyTrackingStatus()
        AppEvents.shared.activateApp()
    }

    /// A verified StoreKit purchase (bundles, packs, boosts, tips).
    static func logPurchase(_ product: Product) {
        guard started else { return }
        let amount = NSDecimalNumber(decimal: product.price).doubleValue
        let currency = product.priceFormatStyle.currencyCode
        AppEvents.shared.logPurchase(
            amount: amount,
            currency: currency,
            parameters: [AppEvents.ParameterName.contentID: product.id]
        )
    }

    private static func applyTrackingStatus() {
        let authorized = ATTrackingManager.trackingAuthorizationStatus == .authorized
        Settings.shared.isAdvertiserIDCollectionEnabled = authorized
        Settings.shared.isAdvertiserTrackingEnabled = authorized
        Settings.shared.isAutoLogAppEventsEnabled = false
    }
}
