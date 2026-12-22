import SwiftUI

struct RootView: View {
    @Environment(GameEngine.self) private var engine
    @Environment(IAPManager.self) private var iap
    @Environment(ReviewPrompter.self) private var reviewPrompter
    @Environment(NotificationManager.self) private var notif
    @Environment(AutomationManager.self) private var automation
    @Binding var offlineSummary: OfflineAccrual.Result?
    /// True while the cold-launch splash is still on-screen. All auto-presenting
    /// sheets (offline, daily reward, tip) and full-screen covers (Absolute
    /// Ascension) gate on `!showSplash` so nothing pops over the splash.
    @Binding var showSplash: Bool
    @State private var selectedTab: Tab = .observatory
    @AppStorage("hasSeenOnboarding") private var hasSeenOnboarding: Bool = false
    /// v3.0: one-shot "here's what's new" flag. Rename the key when v4.0 ships.
    @AppStorage("hasSeenWhatsNew_3_4") private var hasSeenWhatsNew_3_4: Bool = false
    @State private var showOnboarding: Bool = false
    @State private var dailyDismissed: Bool = false
    @State private var tipDismissed: Bool = false
    @State private var showTipReminder: Bool = false
    @State private var showWhatsNew: Bool = false
    @State private var showTrialOffer: Bool = false
    @State private var showEngagedOffer: Bool = false

    enum Tab: Hashable { case observatory, upgrades, prestige, shop, settings }

    var body: some View {
        TabView(selection: $selectedTab) {
            ObservatoryView()
                .tabItem { Label("Observatory", systemImage: "scope") }
                .tag(Tab.observatory)

            UpgradesView()
                .tabItem { Label("Upgrades", systemImage: "wand.and.stars") }
                .tag(Tab.upgrades)

            BigBangView()
                .tabItem { Label("Big Bang", systemImage: "burst.fill") }
                // v3.2 — a finished weekly challenge waiting to be claimed.
                .badge(engine.challengeClaimable ? 1 : 0)
                .tag(Tab.prestige)

            ShopView()
                .tabItem { Label("Shop", systemImage: "cart") }
                .tag(Tab.shop)

            SettingsView()
                .tabItem { Label("Settings", systemImage: "gearshape") }
                .tag(Tab.settings)
        }
        .tint(.purple)
        .sheet(isPresented: Binding(
            get: { !showSplash && offlineSummary != nil && (offlineSummary?.stardustEarned ?? .zero) > 0 && hasSeenOnboarding },
            set: { if !$0 { offlineSummary = nil } }
        )) {
            if let summary = offlineSummary {
                OfflineWelcomeBackSheet(summary: summary) {
                    offlineSummary = nil
                }
                .presentationDetents([.medium])
            }
        }
        .sheet(isPresented: Binding(
            get: { !showSplash && engine.dailyRewardAvailable && hasSeenOnboarding && offlineSummary == nil && !dailyDismissed },
            set: { if !$0 { dailyDismissed = true } }
        )) {
            DailyRewardView { dailyDismissed = true }
                .presentationDetents([.medium])
        }
        .sheet(isPresented: $showTipReminder) {
            TipReminderView()
        }
        // v3.0.5 — automation trial just ran out: offer the bundle once.
        .sheet(isPresented: $showTrialOffer) {
            TrialEndOfferSheet { showTrialOffer = false }
                .presentationDetents([.medium, .large])
        }
        // v4.1 — rare Everything Bundle offer for settled players (rules in EngagedOffer).
        .sheet(isPresented: $showEngagedOffer) {
            EngagedOfferSheet { showEngagedOffer = false }
                .presentationDetents([.medium])
        }
        // Absolute Ascension — highest-priority full-screen moment. Engine flips
        // showAbsoluteCelebration the first time lifetime crosses 1e36 ✦; the sheet
        // acknowledges it (which persists a "shown" flag so it never re-fires).
        .fullScreenCover(isPresented: Binding(
            get: { !showSplash && engine.showAbsoluteCelebration },
            set: { if !$0 { engine.acknowledgeAscension() } }
        )) {
            AbsoluteAscensionView()
        }
        // v4.0 — the first run past 1.8e308 opens the Omniverse. Waits for the
        // Absolute moment if both somehow land together (a restored save).
        .fullScreenCover(isPresented: Binding(
            get: { !showSplash && !engine.showAbsoluteCelebration && engine.showOmniverseDoor },
            set: { if !$0 { engine.acknowledgeOmniverseDoor() } }
        )) {
            OmniverseDoorView()
        }
        .fullScreenCover(isPresented: $showOnboarding) {
            OnboardingView()
        }
        // v3.0: one-shot "What's New" sheet for players upgrading from v2.x.
        // Brand new installs skip because prestigeCount/lifetimeStardust are 0
        // and hasSeenWhatsNew_3_4 will get seeded when they finish onboarding
        // (see the .onChange below).
        .sheet(isPresented: $showWhatsNew) {
            WhatsNewSheet {
                hasSeenWhatsNew_3_4 = true
                showWhatsNew = false
            }
        }
        .onAppear {
            if !hasSeenOnboarding { showOnboarding = true }
        }
        // Fire the What's New once splash + onboarding are out of the way, and
        // only for players who had prior progress (upgrade path, not new install).
        .onChange(of: showSplash) { _, isSplash in
            guard !isSplash else { return }
            maybeShowWhatsNew()
        }
        // Fire the WhatsNew sheet after onboarding finishes. New installs
        // land here immediately after their first-launch flow; upgrading
        // players had onboarding-done from an earlier version, so the
        // splash-finish path above catches them instead.
        .onChange(of: hasSeenOnboarding) { _, done in
            if done { maybeShowWhatsNew() }
        }
        // If the daily-reward sheet was blocking us, try again once dismissed.
        .onChange(of: dailyDismissed) { _, dismissed in
            if dismissed { maybeShowWhatsNew() }
        }
        // v3.0 Phase 5 — a tapped notification tells us which tab to land on.
        // NotificationManager sets pendingTab; we consume + clear it.
        .onChange(of: notif.pendingTab) { _, pending in
            guard let pending else { return }
            switch pending {
            case .bigBang:     selectedTab = .prestige
            case .observatory: selectedTab = .observatory
            case .shop:        selectedTab = .shop
            }
            notif.pendingTab = nil
        }
        // v4.0 — the every-5-achievements rating ask is gone: it fired in the first
        // session, before players cared (ReviewPrompter: big moments only).
        // v2.1: view-layer tip trigger. First True Cosmos and first Wonder built
        // both set pendingTipTrigger; here we honor it if the "big moment" gate
        // agrees (opt-out, hasEverTipped, products loaded, past 7-day grace).
        .onChange(of: iap.pendingTipTrigger) { _, newValue in
            guard newValue else { return }
            iap.pendingTipTrigger = false   // consume regardless of eligibility
            guard iap.tipReminderEligibleForBigMoment else { return }
            iap.recordTipPromptShown()
            tipDismissed = false
            showTipReminder = true
        }
        // v3.0 WhatsNew fires after splash on the first cold launch of the
        // upgraded build for any player with prior progress. Never on brand
        // new installs (see .onChange(hasSeenOnboarding) above).
        .task {
            try? await Task.sleep(nanoseconds: 800_000_000)
            maybeShowWhatsNew()
        }
        // v3.0.5 — a trial can run out mid-session or while the app was closed,
        // so check on a slow loop rather than only at launch.
        .task {
            while !Task.isCancelled {
                try? await Task.sleep(nanoseconds: 20_000_000_000)
                maybeShowTrialOffer()
                maybeShowEngagedOffer()
            }
        }
        // Fire the gentle tip reminder at most once per cold launch, after any
        // higher-priority sheet has had its chance (onboarding, offline sheet,
        // daily reward). Gating lives in IAPManager.tipReminderEligible; we
        // just wait until the moment is right and stamp the last-shown clock.
        .task {
            // Give products a moment to load before we consult eligibility.
            try? await Task.sleep(nanoseconds: 2_500_000_000)
            guard hasSeenOnboarding,
                  offlineSummary == nil,
                  !engine.dailyRewardAvailable,
                  !tipDismissed,
                  iap.tipReminderEligible
            else { return }
            iap.recordTipPromptShown()
            showTipReminder = true
            tipDismissed = true
        }
    }

    /// Fire the v3.0 WhatsNew sheet at most once per install. Fires for BOTH
    /// fresh installs (as a feature primer) AND upgrading players (as "what
    /// changed"). Trigger callers: splash-finish, onboarding-finish, daily-
    /// dismissed — whichever unblocks last actually shows it, all others
    /// no-op through the guards below.
    private func maybeShowWhatsNew() {
        guard !showSplash,
              hasSeenOnboarding,
              !hasSeenWhatsNew_3_4,
              !showOnboarding,
              !showTipReminder,
              !showWhatsNew,
              offlineSummary == nil,
              (dailyDismissed || !engine.dailyRewardAvailable),
              !engine.showAbsoluteCelebration
        else { return }
        showWhatsNew = true
    }

    /// v3.0.5 — present the trial-end offer when `TrialEndOffer` says so, nothing
    /// else is on screen, and the product it leads with has actually loaded.
    private func maybeShowTrialOffer() {
        let now = Date()
        guard !showSplash,
              hasSeenOnboarding,
              !showOnboarding, !showTipReminder, !showWhatsNew, !showTrialOffer,
              offlineSummary == nil,
              (dailyDismissed || !engine.dailyRewardAvailable),
              !engine.showAbsoluteCelebration,
              // Another view's sheet (boost nudge, generator detail) or a
              // full-screen ad is up: try again on the next pass.
              // (nil top = app not in the foreground; also wait.)
              let top = UIApplication.shared.topMostViewController(),
              top.presentingViewController == nil,
              TrialEndOffer.shouldShow(
                  trialExpiresAt: engine.state.automationTrialExpiresAt,
                  automationOwned: iap.automationCoreOwned,
                  lastOfferedExpiry: TrialEndOffer.lastOfferedExpiry(),
                  lastShownAt: TrialEndOffer.lastShownAt(),
                  now: now),
              let expiry = engine.state.automationTrialExpiresAt
        else { return }
        // Never show a price that can't be bought.
        let leadId = iap.removeAdsOwned ? IAPManager.automationCoreProductId
                                        : IAPManager.everythingBundleProductId
        guard iap.displayPrice(for: leadId) != nil else { return }
        TrialEndOffer.recordShown(forExpiry: expiry, at: now)
        showTrialOffer = true
    }

    /// v4.1 — the rare Everything Bundle offer. Same "nothing else on screen"
    /// guards as the trial-end offer; `EngagedOffer` holds the player rules.
    private func maybeShowEngagedOffer() {
        let now = Date()
        guard !showSplash,
              hasSeenOnboarding,
              !showOnboarding, !showTipReminder, !showWhatsNew, !showTrialOffer, !showEngagedOffer,
              offlineSummary == nil,
              (dailyDismissed || !engine.dailyRewardAvailable),
              !engine.showAbsoluteCelebration,
              let top = UIApplication.shared.topMostViewController(),
              top.presentingViewController == nil,
              EngagedOffer.shouldShow(.init(
                  removeAdsOwned: iap.removeAdsOwned,
                  automationOwned: iap.automationCoreOwned,
                  premiumOwned: iap.premiumOwned,
                  totalBigBangs: engine.state.totalBigBangs,
                  firstLaunch: engine.state.firstLaunch,
                  trialExpiresAt: engine.state.automationTrialExpiresAt,
                  timesShown: EngagedOffer.timesShown(),
                  lastShownAt: EngagedOffer.lastShownAt(),
                  lastTrialOfferShownAt: TrialEndOffer.lastShownAt(),
                  now: now))
        else { return }
        // Never show a price that can't be bought.
        guard iap.displayPrice(for: IAPManager.everythingBundleProductId) != nil else { return }
        EngagedOffer.recordShown(at: now)
        showEngagedOffer = true
    }
}

struct OfflineWelcomeBackSheet: View {
    let summary: OfflineAccrual.Result
    let onDismiss: () -> Void

    @Environment(GameEngine.self) private var engine
    @Environment(AdManager.self) private var ads
    @Environment(HapticsManager.self) private var haptics
    /// v3.4.1 — set once the ad paid out, to show what it added.
    @State private var adEarned: Big?
    @State private var adBusy = false

    var body: some View {
        VStack(spacing: 18) {
            Image(systemName: "moon.stars.fill")
                .font(.system(size: 60))
                .foregroundStyle(.purple)
                .padding(.top, 20)

            Text("Welcome back, observer")
                .font(.title2.bold())

            Text("While you were away (\(Formatter.duration(summary.secondsCounted)))")
                .foregroundStyle(.secondary)

            Text("+\(Formatter.short(summary.stardustEarned + (adEarned ?? .zero))) ✦")
                .font(.system(size: 48, weight: .heavy, design: .rounded))
                .foregroundStyle(LinearGradient(colors: [.purple, .blue], startPoint: .leading, endPoint: .trailing))

            if let adEarned {
                Text("+\(Formatter.short(adEarned)) ✦ more from your time away")
                    .font(.footnote.weight(.semibold))
                    .foregroundStyle(.green)
            } else if summary.wasCapped {
                // v3.4.1 — the ad used to live only in the Shop, and the Shop's
                // version paid for a few seconds (see applyOfflineCatchUp).
                let extra = engine.offlineCatchUpAmount(cap: engine.adCatchUpCap)
                Text("Capped at \(Formatter.duration(summary.capUsed)) of \(Formatter.duration(summary.secondsElapsed)) away.")
                    .font(.footnote)
                    .foregroundStyle(.secondary)
                    .multilineTextAlignment(.center)
                    .padding(.horizontal)
                if extra > 0 {
                    Button {
                        adBusy = true
                        ads.watch(placement: "welcome_back", onReward: {
                            adEarned = engine.applyOfflineCatchUp(cap: engine.adCatchUpCap).stardustEarned
                            haptics.upgrade()
                        }, onDismiss: { adBusy = false })
                    } label: {
                        HStack {
                            Image(systemName: "play.rectangle.fill")
                            Text(ads.rewardedReady
                                 ? String(localized: "Watch Ad · +\(Formatter.short(extra)) ✦ (up to \(Formatter.duration(engine.adCatchUpCap)))")
                                 : String(localized: "Ad loading…"))
                        }
                        .font(.subheadline.bold())
                        .frame(maxWidth: .infinity, minHeight: 46)
                        .background(Color.white.opacity(0.12), in: RoundedRectangle(cornerRadius: 12))
                        .foregroundStyle(.primary)
                    }
                    .disabled(adBusy || !ads.rewardedReady)
                    .padding(.horizontal)
                }
            }

            Spacer()

            Button(action: onDismiss) {
                Text("Continue")
            }
            .buttonStyle(DSPrimaryButtonStyle(layer: .core))   // v4.0.1 design system
            .padding(.bottom, 24)
        }
    }
}
