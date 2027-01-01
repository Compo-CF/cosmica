import SwiftUI
import GameKit

struct SettingsView: View {
    @Environment(GameEngine.self) var engine
    @Environment(IAPManager.self) var iap
    @Environment(HapticsManager.self) var haptics
    @Environment(GameCenterManager.self) var gameCenter
    @Environment(AutomationManager.self) var automation
    @Environment(ConsentManager.self) var consent
    @Environment(NotificationManager.self) var notif
    @Environment(SoundManager.self) var sound
    @State private var showResetConfirm = false
    // v3.0.2 — iCloud backup restore + developer tools gate
    @State private var devToolsAvailable = false
    @State private var loadingPrevious = false
    @State private var pendingPrevious: CloudSync.Snapshot?
    @State private var showPreviousConfirm = false
    @State private var cloudMessage: String?
    @State private var showGameCenter = false
    @AppStorage(OrbSkin.storageKey) private var pickedSkin = ""
    @AppStorage(OrbSkin.legacyGoldenKey) private var legacyGolden = true
    /// v3.4 — anonymous Shop counts (see ShopStats). Off stops counting and uploads.
    @AppStorage(ShopStats.enabledKey) private var shopStatsEnabled = true

    var body: some View {
        NavigationStack {
            List {
                if engine.state.hasAbsoluteAscended {
                    Section {
                        HStack(spacing: 12) {
                            Image(systemName: "infinity.circle.fill")
                                .font(.title2)
                                .foregroundStyle(
                                    LinearGradient(
                                        colors: [Color(red: 1.0, green: 0.55, blue: 0.90), Color(red: 0.30, green: 0.90, blue: 1.00), Color(red: 1.0, green: 0.72, blue: 0.20)],
                                        startPoint: .leading, endPoint: .trailing
                                    )
                                )
                            VStack(alignment: .leading, spacing: 2) {
                                Text("Absolute Observer")
                                    .font(.headline)
                                Text("You reached the end of the ladder.")
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            }
                            Spacer()
                        }
                        .padding(.vertical, 4)
                    }
                }

                Section("Stats") {
                    statRow(String(localized: "Stardust"), Formatter.short(engine.state.stardust) + " ✦")
                    statRow(String(localized: "Lifetime Stardust"), Formatter.short(engine.state.lifetimeStardust) + " ✦")
                    statRow(String(localized: "Cosmic Shards"), Formatter.short(engine.state.cosmicShards) + " ◈")
                    statRow(String(localized: "Prestiges"), "\(engine.state.prestigeCount)")
                    statRow(String(localized: "Total Taps"), "\(engine.state.totalTaps)")
                    statRow(String(localized: "Current Tier"), engine.state.currentTier.title)
                    statRow(String(localized: "Earnings / sec"), Formatter.short(engine.state.stardustPerSecond) + " ✦/s")
                    if engine.state.multiverseCount > 0 {
                        statRow(String(localized: "Void Sparks"), Formatter.count(engine.state.voidSparks))
                        statRow(String(localized: "Multiverses Collapsed"), "\(engine.state.multiverseCount)")
                    }
                }

                Section("Game Center") {
                    Button("Open Leaderboards & Achievements") {
                        showGameCenter = true
                    }
                }

                Section("Purchases") {
                    HStack {
                        Text("Remove Ads")
                        Spacer()
                        Text(iap.removeAdsOwned ? String(localized: "Owned") : String(localized: "Not owned"))
                            .foregroundStyle(iap.removeAdsOwned ? .green : .secondary)
                    }
                    HStack {
                        Text("Automation Core")
                        Spacer()
                        Text(automationStatusLabel)
                            .foregroundStyle(automationStatusColor)
                            .monospacedDigit()
                    }
                    HStack {
                        Text("Stardust Doubler")
                        Spacer()
                        Text(iap.doublerOwned ? String(localized: "Owned · ×2 forever") : String(localized: "Not owned"))
                            .foregroundStyle(iap.doublerOwned ? .green : .secondary)
                    }
                    if iap.premiumOwned {
                        HStack {
                            Text("Singularity orb")
                            Spacer()
                            Text("Owned").foregroundStyle(.green)
                        }
                    }
                    Button("Restore Purchases") {
                        Task { await iap.restore() }
                    }
                }

                automationSection

                notificationsSection

                tipJarSection

                soundSection

                orbSection

                // v3.5 — cross-promo to Anthony's other games. Full shelf is a
                // push destination so Settings stays short; also appears inline
                // at the bottom of the Shop tab.
                Section("More from After Hours Dev Studio") {
                    NavigationLink("Browse the studio") {
                        ScrollView {
                            StudioShelfView()
                                .padding()
                        }
                        .navigationTitle("After Hours Dev Studio")
                        .navigationBarTitleDisplayMode(.inline)
                    }
                }

                Section("Support Cosmica") {
                    // Manual Rate button — bypasses the ReviewPrompter's 3/year
                    // limit by routing straight to the App Store review composer.
                    // Some users WANT to leave a review and can't find where.
                    Link(destination: URL(string: "https://apps.apple.com/app/id6784340038?action=write-review")!) {
                        HStack {
                            Image(systemName: "star.fill").foregroundStyle(.yellow)
                            Text("Rate Cosmica").foregroundStyle(.primary)
                            Spacer()
                            Image(systemName: "arrow.up.forward.square").font(.footnote).foregroundStyle(.secondary)
                        }
                    }
                    ShareLink(item: URL(string: "https://apps.apple.com/us/app/cosmica-idle-universe/id6784340038")!) {
                        HStack {
                            Image(systemName: "square.and.arrow.up").foregroundStyle(.purple)
                            Text("Share Cosmica").foregroundStyle(.primary)
                            Spacer()
                        }
                    }
                }

                Section("Legal") {
                    NavigationLink("Privacy Policy") {
                        PrivacyPolicyView()
                    }
                    // v3.1.2 — required where GDPR-style rules apply: reopen the ad consent form.
                    if consent.privacyOptionsRequired {
                        Button("Privacy choices") {
                            Task { await consent.presentPrivacyOptions() }
                        }
                    }
                    NavigationLink("Terms of Service") {
                        TermsOfServiceView()
                    }
                    // v3.4 — the anonymous Shop counts described in the Privacy Policy.
                    Toggle("Share anonymous Shop stats", isOn: $shopStatsEnabled)
                        .tint(.purple)
                        .onChange(of: shopStatsEnabled) { _, on in
                            if !on { ShopStats.shared.clear() }
                        }
                }

                Section {
                    Button {
                        Task { await loadPrevious() }
                    } label: {
                        HStack {
                            Text("Restore previous save")
                            Spacer()
                            if loadingPrevious { ProgressView() }
                        }
                    }
                    .disabled(loadingPrevious)
                } header: {
                    Text("iCloud Save")
                } footer: {
                    Text("Cosmica keeps one earlier copy of your iCloud save (refreshed about once a day, and before any reset or restore). Restoring swaps it with your current progress, so you can undo it.")
                }

                Section("About") {
                    HStack {
                        Text("Version")
                        Spacer()
                        Text(versionString).foregroundStyle(.secondary).monospacedDigit()
                    }
                    HStack {
                        Text("Developer")
                        Spacer()
                        Text("After Hours Dev Studio").foregroundStyle(.secondary)
                    }
                }

                if devToolsAvailable {
                    Section("Developer") {
                        NavigationLink("Developer Restore") { DeveloperRestoreView() }
                    }
                }

                Section("Danger Zone") {
                    Button("Reset Game", role: .destructive) {
                        showResetConfirm = true
                    }
                }
            }
            // v4.0.1 design system: the list floats over the core layer's sky like every other tab.
            .scrollContentBackground(.hidden)
            .background(DSLayerBackground(layer: .core))
            .navigationTitle("Settings")
            .task { devToolsAvailable = await DevTools.isAvailable() }
            .confirmationDialog("Restore previous save?",
                                isPresented: $showPreviousConfirm,
                                titleVisibility: .visible,
                                presenting: pendingPrevious) { snapshot in
                Button("Restore", role: .destructive) { restore(snapshot) }
                Button("Cancel", role: .cancel) {}
            } message: { snapshot in
                Text(previousSummary(snapshot))
            }
            .alert("iCloud Save", isPresented: Binding(
                get: { cloudMessage != nil },
                set: { if !$0 { cloudMessage = nil } }
            )) {
                Button("OK", role: .cancel) { cloudMessage = nil }
            } message: {
                Text(cloudMessage ?? "")
            }
            .confirmationDialog(
                "Reset all progress?",
                isPresented: $showResetConfirm,
                titleVisibility: .visible
            ) {
                Button("Reset Everything", role: .destructive) {
                    engine.state = GameState()
                    engine.save()
                    // v3.0.2 — force the reset to iCloud too; otherwise the sync
                    // would treat the old (further-along) cloud save as newer and
                    // restore it. The old save is checkpointed as the backup.
                    let fresh = engine.state
                    Task { _ = try? await CloudSync.shared.push(state: fresh, force: true) }
                }
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("This wipes your progress on this device and in iCloud. Your current save is kept as the iCloud backup, restorable from Settings → Restore previous save.")
            }
            .sheet(isPresented: $showGameCenter) {
                GameCenterDashboard()
                    .ignoresSafeArea()
            }
            .alert("Thank you! 🙏", isPresented: Binding(
                get: { iap.didTip },
                set: { if !$0 { iap.didTip = false } }
            )) {
                Button("You're welcome", role: .cancel) { iap.didTip = false }
            } message: {
                Text("Your tip genuinely helps keep Cosmica free and shipping updates. It means a lot.")
            }
        }
    }

    // MARK: - Sound (v3.2)

    /// Effects and music. Both follow the ringer/silent switch and mix with the
    /// player's own audio (see `SoundManager`).
    private var soundSection: some View {
        Section {
            Toggle(isOn: Binding(get: { sound.effectsEnabled }, set: { sound.setEffectsEnabled($0) })) {
                Label("Sound effects", systemImage: "speaker.wave.2.fill")
            }
            Toggle(isOn: Binding(get: { sound.musicEnabled }, set: { sound.setMusicEnabled($0) })) {
                Label("Music", systemImage: "music.note")
            }
            if sound.musicEnabled {
                HStack(spacing: 10) {
                    Image(systemName: "speaker.fill").foregroundStyle(.secondary)
                    Slider(value: Binding(get: { sound.musicVolume }, set: { sound.setMusicVolume($0) }), in: 0...1)
                    Image(systemName: "speaker.wave.3.fill").foregroundStyle(.secondary)
                }
                .accessibilityLabel("Music volume")
            }
        } header: {
            Text("Sound")
        } footer: {
            Text("Sound follows your ringer switch and plays alongside your own music or podcasts.")
        }
        .tint(.purple)
    }

    // MARK: - Tap orb (v3.2)

    /// Orb skins: tier colour by default, the Supporter Pack's golden orb, and
    /// skins earned through play. Locked ones show what unlocks them.
    private var orbSection: some View {
        let current = OrbSkin.resolve(picked: pickedSkin, legacyGolden: legacyGolden,
                                      state: engine.state, supporter: iap.supporterOwned, premium: iap.premiumOwned)
        return Section {
            ForEach(OrbSkin.allCases) { skin in
                orbRow(skin, selected: skin == current,
                       unlocked: skin.isUnlocked(state: engine.state, supporter: iap.supporterOwned,
                                                 premium: iap.premiumOwned))
            }
        } header: {
            Text("Tap Orb")
        } footer: {
            Text("Earn new orbs by reaching Absolute, collapsing cosmoi and completing weekly challenges.")
        }
    }

    private func orbRow(_ skin: OrbSkin, selected: Bool, unlocked: Bool) -> some View {
        Button {
            guard unlocked else { return }
            pickedSkin = skin.rawValue
            haptics.tap()
        } label: {
            HStack(spacing: 12) {
                Circle()
                    .fill(RadialGradient(colors: [(skin.core ?? engine.state.currentTier.color), skin.accent.opacity(0.35)],
                                         center: .center, startRadius: 1, endRadius: 14))
                    .frame(width: 26, height: 26)
                    .opacity(unlocked ? 1 : 0.35)
                VStack(alignment: .leading, spacing: 2) {
                    Text(skin.title).foregroundStyle(unlocked ? .primary : .secondary)
                    if !unlocked || skin == .tier {
                        Text(skin.requirement).font(.caption).foregroundStyle(.secondary)
                    }
                }
                Spacer()
                if selected {
                    Image(systemName: "checkmark").foregroundStyle(.purple)
                } else if !unlocked {
                    Image(systemName: "lock.fill").foregroundStyle(.secondary)
                }
            }
        }
        .disabled(!unlocked)
    }

    // MARK: - Tip jar (always-accessible)

    /// v1.2: in-app tip jar (StoreKit consumables). Hidden until products load so
    /// there are never dead buttons. Labels map small → generous; the amount comes
    /// from StoreKit's localized price, never hard-coded. Matches S-Tier Eats'
    /// AboutSheetView pattern.
    @ViewBuilder
    private var tipJarSection: some View {
        let tips = iap.tipProducts
        if !tips.isEmpty {
            Section {
                VStack(alignment: .leading, spacing: 10) {
                    Text("Cosmica is free. If it's earned a spot in your day, a tip helps keep it going — no pressure.")
                        .font(.caption)
                        .foregroundStyle(.secondary)

                    HStack(spacing: 10) {
                        ForEach(Array(tips.enumerated()), id: \.element.id) { idx, product in
                            Button {
                                Task {
                                    let ok = await iap.purchaseTip(product)
                                    if ok { haptics.upgrade() }
                                }
                            } label: {
                                VStack(spacing: 3) {
                                    Text(tipLabel(idx))
                                        .font(.caption.weight(.semibold))
                                        .foregroundStyle(.secondary)
                                    Text(product.displayPrice)
                                        .font(.subheadline.bold())
                                        .foregroundStyle(.primary)
                                }
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 10)
                                .background(Color(.secondarySystemBackground), in: RoundedRectangle(cornerRadius: 10))
                            }
                            .buttonStyle(.plain)
                            .disabled(iap.purchaseInFlight)
                        }
                    }
                }
                .padding(.vertical, 4)
            } header: {
                Text("Leave a tip")
            }
        }
    }

    private func tipLabel(_ idx: Int) -> String {
        [String(localized: "Small tip"), String(localized: "Medium tip"), String(localized: "Generous tip")][min(idx, 2)]
    }

    // v3.0 Phase 5 — Notifications. Local notifications only (no APNs).
    // Master toggle triggers the OS permission prompt the first time the player
    // flips it on. Denied state shows a link to iOS Settings — the app-store-
    // blessed way to guide users back to the toggle.
    @ViewBuilder
    private var notificationsSection: some View {
        Section {
            Toggle("Notifications", isOn: Binding(
                get: { notif.masterEnabled && notif.authorizationStatus == .authorized },
                set: { newValue in
                    if newValue {
                        // First tap ON — request the OS permission. If already
                        // authorized, this just sets the master flag. If denied
                        // at the OS level, the toggle will snap back to off and
                        // the "Open iOS Settings" link below will guide the user.
                        Task { await notif.requestPermission() }
                    } else {
                        notif.masterEnabled = false
                        notif.cancelAll()
                    }
                }
            ))
            if notif.authorizationStatus == .denied {
                Button {
                    notif.openSystemSettings()
                } label: {
                    HStack {
                        Text("Enable in iOS Settings")
                        Spacer()
                        Image(systemName: "arrow.up.forward.square")
                            .font(.footnote)
                    }
                }
            }
            if notif.masterEnabled && notif.authorizationStatus == .authorized {
                Toggle("Reactor ready", isOn: Binding(
                    get: { notif.reactorEnabled },
                    set: { notif.reactorEnabled = $0 }
                ))
                Toggle("Daily reward available", isOn: Binding(
                    get: { notif.dailyEnabled },
                    set: { notif.dailyEnabled = $0 }
                ))
                Text("Local reminders — Cosmica pings you when your reactor is ready or your daily reward is back. Nothing is sent to a server.")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
        } header: {
            Text("Notifications")
        }
    }

    // v3.0 Phase 4 — Automation Core-gated preferences. Hidden entirely when
    // the player doesn't have automation active (no ghost UI for feature they
    // can't use).
    // v4.1.5 — also shown for owned Omniverse autopilots, which need no purchase.
    @ViewBuilder
    private var automationSection: some View {
        let autopilots = OmniverseTree.all.filter {
            OmniverseTree.autopilotIds.contains($0.id) && engine.state.omniverseLevel($0.id) > 0
        }
        if automation.isActive || !autopilots.isEmpty {
            Section {
                ForEach(autopilots) { node in
                    Toggle(node.title, isOn: Binding(
                        get: { engine.state.autopilotOn(node.id) },
                        set: { engine.setAutopilot(node.id, enabled: $0) }
                    ))
                    Text(node.detail)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
                if automation.isActive {
                    Toggle("Auto-buy upgrades", isOn: Binding(
                        get: { engine.state.autoBuyUpgradesEnabled },
                        set: { engine.setAutoBuyUpgrades($0) }
                    ))
                    Text("Buys an upgrade once it costs no more than half your Stardust.")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                    Toggle("Auto-buy Cosmic Tree", isOn: Binding(
                        get: { engine.state.autoBuyCosmicTreeEnabled },
                        set: { engine.setAutoBuyCosmicTree($0) }
                    ))
                    Text("After each Big Bang, spends banked ◈ Cosmic Shards on the cheapest available Cosmic Tree node. Skips the Autonomy branch. Stops before dipping below 100 shards so you can still hoard for a targeted purchase.")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
            } header: {
                Text("Automation")
            }
        }
    }

    // v3.0: Automation Core row status. Owned > Trial > Not owned.
    private var automationStatusLabel: String {
        if iap.automationCoreOwned { return String(localized: "Owned") }
        if automation.trialActive {
            return String(localized: "Trial · \(Formatter.duration(automation.trialRemaining)) left")
        }
        return String(localized: "Not owned")
    }

    private var automationStatusColor: Color {
        if iap.automationCoreOwned { return .green }
        if automation.trialActive   { return .orange }
        return .secondary
    }

    // MARK: - iCloud backup restore (v3.0.2)

    private func loadPrevious() async {
        loadingPrevious = true
        defer { loadingPrevious = false }
        guard await CloudSync.shared.accountAvailable() else {
            cloudMessage = String(localized: "Sign in to iCloud in the Settings app to use your iCloud save.")
            return
        }
        do {
            if let snapshot = try await CloudSync.shared.pullPrevious() {
                pendingPrevious = snapshot
                showPreviousConfirm = true
            } else {
                cloudMessage = String(localized: "No earlier save yet. Cosmica creates one about once a day while you play, and before any reset or restore.")
            }
        } catch {
            cloudMessage = String(localized: "Couldn't read your iCloud save: \(CloudSync.describe(error))")
        }
    }

    private func previousSummary(_ snapshot: CloudSync.Snapshot) -> String {
        let s = snapshot.state
        let when = snapshot.savedAt.map {
            $0.formatted(.relative(presentation: .named))
        } ?? String(localized: "at an unknown time")
        return String(localized: "Saved \(when): \(s.cosmosCount) True Cosmos, \(s.prestigeCount) Big Bangs this cosmos, \(s.unlockedAchievementIds.count) achievements. Your current progress becomes the new backup.")
    }

    private func restore(_ snapshot: CloudSync.Snapshot) {
        var restored = snapshot.state
        restored.lastSeen = Date()   // no offline windfall for the gap
        engine.state = restored
        engine.save()
        Task {
            do {
                _ = try await CloudSync.shared.push(state: restored, force: true)
                cloudMessage = String(localized: "Previous save restored.")
            } catch {
                cloudMessage = String(localized: "Restored on this device, but the iCloud upload failed: \(CloudSync.describe(error)). It will retry the next time you leave the app.")
            }
        }
    }

    private var versionString: String {
        let dict = Bundle.main.infoDictionary
        let v = dict?["CFBundleShortVersionString"] as? String ?? "—"
        let b = dict?["CFBundleVersion"] as? String ?? "—"
        return "\(v) (\(b))"
    }

    private func statRow(_ label: String, _ value: String) -> some View {
        HStack {
            Text(label)
            Spacer()
            Text(value).foregroundStyle(.secondary).monospacedDigit()
        }
    }
}

/// SwiftUI bridge for GameKit's GKGameCenterViewController.
struct GameCenterDashboard: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> GKGameCenterViewController {
        let vc = GKGameCenterViewController(state: .dashboard)
        vc.gameCenterDelegate = context.coordinator
        return vc
    }
    func updateUIViewController(_ uiViewController: GKGameCenterViewController, context: Context) {}
    func makeCoordinator() -> Coordinator { Coordinator() }
    final class Coordinator: NSObject, GKGameCenterControllerDelegate {
        func gameCenterViewControllerDidFinish(_ gameCenterViewController: GKGameCenterViewController) {
            gameCenterViewController.dismiss(animated: true)
        }
    }
}
