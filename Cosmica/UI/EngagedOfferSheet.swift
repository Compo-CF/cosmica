import SwiftUI

/// v4.1 — the rare Everything Bundle offer (rules in `EngagedOffer`). One
/// product, one button, an easy "Not now". RootView only presents it when the
/// bundle's price has loaded, so there is never a price that can't be bought.
struct EngagedOfferSheet: View {
    @Environment(IAPManager.self) private var iap
    @Environment(HapticsManager.self) private var haptics
    let onDismiss: () -> Void

    @State private var errorText: String?

    private var productId: String { IAPManager.everythingBundleProductId }

    var body: some View {
        VStack(spacing: 16) {
            Image(systemName: "sparkles")
                .font(.system(size: 54))
                .foregroundStyle(LinearGradient(colors: [.orange, .yellow], startPoint: .topLeading, endPoint: .bottomTrailing))
                .padding(.top, 24)

            Text("Enjoying Cosmica?")
                .font(.title2.bold())
                .foregroundStyle(.white)

            Text("Everything Bundle keeps your universe growing while you're away: auto-buy and auto Big Bang, with no forced ads, for one price. Optional bonus videos stay.")
                .font(.subheadline)
                .foregroundStyle(.secondary)
                .multilineTextAlignment(.center)
                .padding(.horizontal)

            if let price = iap.displayPrice(for: productId) {
                Button {
                    Task { await buy() }
                } label: {
                    VStack(spacing: 2) {
                        Text("Everything Bundle · \(price)").font(.headline)
                        Text("Automation + no forced ads, forever.").font(.caption).opacity(0.8)
                    }
                    .frame(maxWidth: .infinity, minHeight: 56)
                    .foregroundStyle(.black)
                    .background(
                        LinearGradient(colors: [.orange, .yellow], startPoint: .leading, endPoint: .trailing),
                        in: RoundedRectangle(cornerRadius: 12)
                    )
                }
                .padding(.horizontal)
            }

            if let errorText {
                Text(errorText)
                    .font(.caption)
                    .foregroundStyle(.red)
                    .multilineTextAlignment(.center)
                    .padding(.horizontal)
            }

            Spacer(minLength: 0)

            Button("Not now", action: onDismiss)
                .font(.footnote)
                .foregroundStyle(.secondary)
                .padding(.bottom, 20)
        }
        .frame(maxWidth: .infinity)
        .background(Color.black.ignoresSafeArea())
        .disabled(iap.purchaseInFlight)
        .onAppear { ShopStats.shared.view("engaged_offer") }
    }

    @MainActor
    private func buy() async {
        errorText = nil
        ShopStats.shared.tap(productId)
        if await iap.purchase(productId) {
            ShopStats.shared.buy(productId)
            haptics.purchase()
            onDismiss()
        } else if let msg = iap.lastError, !msg.isEmpty {
            // User cancels leave lastError empty, and stay quiet.
            errorText = msg
            iap.lastError = nil
        }
    }
}
