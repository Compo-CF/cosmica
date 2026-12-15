package com.compofelice.cosmica.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Flare
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.compofelice.cosmica.LocalApp
import com.compofelice.cosmica.ads.AdConfig
import com.compofelice.cosmica.ads.BannerAd
import com.compofelice.cosmica.game.Big
import com.compofelice.cosmica.game.services.EngagedOffer
import com.compofelice.cosmica.game.services.TrialEndOffer
import com.compofelice.cosmica.store.ProductId
import com.compofelice.cosmica.ui.core.CorePrefs
import com.compofelice.cosmica.ui.core.DailyRewardView
import com.compofelice.cosmica.ui.core.ObservatoryView
import com.compofelice.cosmica.ui.core.OnboardingView
import com.compofelice.cosmica.ui.core.OpenSheets
import com.compofelice.cosmica.ui.core.SplashView
import com.compofelice.cosmica.ui.core.SysColor
import com.compofelice.cosmica.ui.core.UpgradesView
import com.compofelice.cosmica.ui.core.WelcomeBackSheet
import com.compofelice.cosmica.ui.core.WhatsNewSheet
import com.compofelice.cosmica.ui.core.engineTick
import com.compofelice.cosmica.ui.core.getBool
import com.compofelice.cosmica.ui.core.putBool
import com.compofelice.cosmica.ui.design.DS
import com.compofelice.cosmica.ui.design.DSLayer
import com.compofelice.cosmica.ui.prestige.AbsoluteAscensionSheet
import com.compofelice.cosmica.ui.prestige.BigBangScreen
import com.compofelice.cosmica.ui.prestige.OmniverseDoorSheet
import com.compofelice.cosmica.ui.shop.SettingsScreen
import com.compofelice.cosmica.ui.shop.ShopScreen
import com.compofelice.cosmica.ui.shop.TipReminder
import com.compofelice.cosmica.ui.shop.TipReminderSheet
import com.compofelice.cosmica.ui.shop.EngagedOfferSheet
import com.compofelice.cosmica.ui.shop.TrialEndOfferSheet
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class RootTab(val label: String, val icon: ImageVector) {
    OBSERVATORY("Observatory", Icons.Filled.GpsFixed),
    UPGRADES("Upgrades", Icons.Filled.AutoFixHigh),
    BIG_BANG("Big Bang", Icons.Filled.Flare),
    SHOP("Shop", Icons.Filled.ShoppingCart),
    SETTINGS("Settings", Icons.Filled.Settings),
}

/** Which auto-presented bottom sheet is up. Only one at a time, highest priority first. */
private enum class RootSheet { WELCOME_BACK, DAILY, WHATS_NEW, TIP, TRIAL_END, ENGAGED_OFFER }

/** Cold-launch splash length before it fades (iOS CosmicaApp: 1.7 s, then a 0.45 s fade). */
private const val SPLASH_MS = 1_700L

/**
 * Port of `UI/RootView.swift` (+ the splash overlay from `CosmicaApp`): five tabs, the cold-launch
 * splash, first-run onboarding, every auto-presented sheet with the iOS gating, the snackbar for
 * `app.toast`, and the cycling banner above the navigation bar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RootScreen() {
    val app = LocalApp.current
    val engine = app.engine
    val prefs = app.prefs
    engineTick()
    val offline by app.session.offlineSummary.collectAsStateWithLifecycle()

    var showSplash by rememberSaveable { mutableStateOf(true) }
    var tabIndex by rememberSaveable { mutableIntStateOf(0) }
    val tab = RootTab.entries[tabIndex]
    var hasSeenOnboarding by remember { mutableStateOf(prefs.getBool(CorePrefs.HAS_SEEN_ONBOARDING)) }
    var hasSeenWhatsNew by remember { mutableStateOf(prefs.getBool(CorePrefs.HAS_SEEN_WHATS_NEW)) }
    var dailyDismissed by rememberSaveable { mutableStateOf(false) }
    var tipDismissed by rememberSaveable { mutableStateOf(false) }
    var showTip by rememberSaveable { mutableStateOf(false) }
    var showWhatsNew by rememberSaveable { mutableStateOf(false) }
    var showTrialOffer by rememberSaveable { mutableStateOf(false) }
    var showEngagedOffer by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }

    val absoluteUp = !showSplash && engine.showAbsoluteCelebration
    val doorUp = !showSplash && !engine.showAbsoluteCelebration && engine.showOmniverseDoor
    val offlineShowing = offline?.let { it.stardustEarned > Big.ZERO } == true
    val dailyBlocking = engine.dailyRewardAvailable && !dailyDismissed

    // A summary with nothing earned never shows (iOS); clear it so it doesn't hold back the daily sheet.
    LaunchedEffect(offline) {
        val o = offline
        if (o != null && !(o.stardustEarned > Big.ZERO)) app.session.dismissOfflineSummary()
    }

    // Splash: ~1.7 s on a cold launch, then fade.
    LaunchedEffect(Unit) {
        TipReminder.stampInstall(prefs)
        if (showSplash) {
            delay(SPLASH_MS)
            showSplash = false
        }
    }

    // v3.0 What's New: once per install, when nothing else is in the way. Re-checked whenever one of
    // the blockers clears (splash end, onboarding done, daily dismissed, welcome-back closed).
    fun maybeShowWhatsNew() {
        if (showSplash || !hasSeenOnboarding || hasSeenWhatsNew || showTip || showWhatsNew) return
        if (offline != null || (engine.dailyRewardAvailable && !dailyDismissed)) return
        if (engine.showAbsoluteCelebration || engine.showOmniverseDoor) return
        showWhatsNew = true
    }
    LaunchedEffect(showSplash, hasSeenOnboarding, dailyDismissed, offline == null) {
        delay(800)
        maybeShowWhatsNew()
    }

    // Gentle tip reminder: at most once per cold launch, after the higher-priority sheets had their chance.
    LaunchedEffect(Unit) {
        delay(2_500)
        if (!hasSeenOnboarding || offline != null || engine.dailyRewardAvailable || tipDismissed) return@LaunchedEffect
        if (!TipReminder.eligible(app)) return@LaunchedEffect
        TipReminder.recordShown(prefs)
        showTip = true
        tipDismissed = true
    }

    // Big-moment tip trigger (iOS pendingTipTrigger): the first True Cosmos and the first Wonder built.
    val cosmosCount = engine.state.cosmosCount
    val wondersBuilt = engine.state.wonderLevels.values.count { it > 0 }
    var prevCosmos by remember { mutableIntStateOf(cosmosCount) }
    var prevWonders by remember { mutableIntStateOf(wondersBuilt) }
    LaunchedEffect(cosmosCount, wondersBuilt) {
        val firstCosmos = prevCosmos == 0 && cosmosCount == 1
        val firstWonder = prevWonders == 0 && wondersBuilt >= 1
        prevCosmos = cosmosCount
        prevWonders = wondersBuilt
        if (firstCosmos || firstWonder) {
            delay(if (firstCosmos) 1_200L else 1_000L)
            if (TipReminder.eligibleForBigMoment(app)) {
                TipReminder.recordShown(prefs)
                tipDismissed = false
                showTip = true
            }
        }
    }

    // v3.0.5: the automation trial ran out. Offer Automation Core once, when nothing else is up.
    LaunchedEffect(Unit) {
        while (true) {
            delay(20_000)
            val now = engine.clock()
            if (showSplash || !hasSeenOnboarding || showTip || showWhatsNew || showTrialOffer) continue
            if (offline != null || (engine.dailyRewardAvailable && !dailyDismissed)) continue
            if (engine.showAbsoluteCelebration || engine.showOmniverseDoor) continue
            if (OpenSheets.count > 0 || app.activity == null) continue
            val expiry = engine.state.automationTrialExpiresAt ?: continue
            val show = TrialEndOffer.shouldShow(
                trialExpiresAt = expiry,
                automationOwned = engine.automationCoreOwned,
                lastOfferedExpiry = TrialEndOffer.lastOfferedExpiry(prefs),
                lastShownAt = TrialEndOffer.lastShownAt(prefs),
                now = now,
            )
            if (!show) continue
            // Never show a price that can't be bought.
            val lead = if (engine.removeAdsOwned) ProductId.AUTOMATION_CORE else ProductId.EVERYTHING_BUNDLE
            if (app.price(lead) == null) continue
            TrialEndOffer.recordShown(expiry, now, prefs)
            showTrialOffer = true
        }
    }

    // v4.1: a rare Everything Bundle offer for settled players who never started a trial. Rules in EngagedOffer;
    // same "nothing else on screen" guards as the trial offer, and only once the bundle's price has loaded.
    LaunchedEffect(Unit) {
        while (true) {
            delay(20_000)
            val now = engine.clock()
            if (showSplash || !hasSeenOnboarding || showTip || showWhatsNew || showTrialOffer || showEngagedOffer) continue
            if (offline != null || (engine.dailyRewardAvailable && !dailyDismissed)) continue
            if (engine.showAbsoluteCelebration || engine.showOmniverseDoor) continue
            if (OpenSheets.count > 0 || app.activity == null) continue
            val show = EngagedOffer.shouldShow(
                EngagedOffer.Context(
                    removeAdsOwned = engine.removeAdsOwned,
                    automationOwned = engine.automationCoreOwned,
                    premiumOwned = engine.premiumOwned,
                    totalBigBangs = engine.state.totalBigBangs,
                    firstLaunch = engine.state.firstLaunch,
                    trialExpiresAt = engine.state.automationTrialExpiresAt,
                    timesShown = EngagedOffer.timesShown(prefs),
                    lastShownAt = EngagedOffer.lastShownAt(prefs),
                    lastTrialOfferShownAt = TrialEndOffer.lastShownAt(prefs),
                    now = now,
                ),
            )
            if (!show) continue
            if (app.price(ProductId.EVERYTHING_BUNDLE) == null) continue
            EngagedOffer.recordShown(now, prefs)
            showEngagedOffer = true
        }
    }

    // Snackbar for app.toast ("No ad available right now", purchase errors).
    val toast = app.toast
    LaunchedEffect(toast) {
        if (toast == null) return@LaunchedEffect
        snackbar.showSnackbar(toast)
        if (app.toast == toast) app.toast = null
    }

    // Banner: 60 s visible / 45 s hidden, collapsing its space (iOS BannerAdSlot). Observatory and Shop only.
    var bannerOn by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(AdConfig.BANNER_VISIBLE_MS)
            bannerOn = false
            delay(AdConfig.BANNER_HIDDEN_MS)
            bannerOn = true
        }
    }
    val bannerVisible = bannerOn && hasSeenOnboarding && (tab == RootTab.OBSERVATORY || tab == RootTab.SHOP)

    // Back on another tab returns to the Observatory (inner screens register their own handlers later, so win).
    BackHandler(enabled = tab != RootTab.OBSERVATORY) { tabIndex = RootTab.OBSERVATORY.ordinal }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = DSLayer.CORE.depth,
            contentColor = Color.White,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = {
                Column(Modifier.fillMaxWidth()) {
                    AnimatedVisibility(
                        visible = bannerVisible,
                        enter = expandVertically(tween(450)) + fadeIn(tween(450)),
                        exit = shrinkVertically(tween(450)) + fadeOut(tween(450)),
                    ) {
                        BannerAd(Modifier.fillMaxWidth())
                    }
                    NavigationBar(containerColor = Color(0xFF0E0A16), contentColor = Color.White) {
                        RootTab.entries.forEach { t ->
                            NavigationBarItem(
                                selected = t == tab,
                                onClick = { tabIndex = t.ordinal },
                                icon = {
                                    // The weekly challenge card lives on the Observatory on Android, so its badge does too.
                                    if (t == RootTab.OBSERVATORY && engine.challengeClaimable) {
                                        BadgedBox(badge = { Badge { Text("1") } }) { Icon(t.icon, contentDescription = t.label) }
                                    } else {
                                        Icon(t.icon, contentDescription = t.label)
                                    }
                                },
                                label = { Text(t.label, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Color.White,
                                    selectedTextColor = SysColor.purple,
                                    indicatorColor = SysColor.purple.copy(alpha = 0.35f),
                                    unselectedIconColor = DS.secondary,
                                    unselectedTextColor = DS.secondary,
                                ),
                            )
                        }
                    }
                }
            },
        ) { inner ->
            Box(Modifier.fillMaxSize().padding(bottom = inner.calculateBottomPadding())) {
                when (tab) {
                    RootTab.OBSERVATORY -> ObservatoryView()
                    RootTab.UPGRADES -> UpgradesView()
                    RootTab.BIG_BANG -> BigBangScreen(onOpenShop = { tabIndex = RootTab.SHOP.ordinal })
                    RootTab.SHOP -> ShopScreen()
                    RootTab.SETTINGS -> SettingsScreen()
                }
            }
        }

        // First run: onboarding covers everything (under the splash).
        if (!hasSeenOnboarding) {
            OnboardingView(onFinish = {
                prefs.putBool(CorePrefs.HAS_SEEN_ONBOARDING, true)
                hasSeenOnboarding = true
            })
        }

        AnimatedVisibility(visible = showSplash, enter = EnterTransition.None, exit = fadeOut(tween(450))) {
            SplashView()
        }
    }

    // Absolute Ascension: the highest-priority full-screen moment.
    if (absoluteUp) {
        Dialog(
            onDismissRequest = { engine.acknowledgeAscension() },
            properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
        ) {
            Box(Modifier.fillMaxSize()) { AbsoluteAscensionSheet(onDismiss = { engine.acknowledgeAscension() }) }
        }
    } else if (doorUp) {
        // v4.0: the first run past 1.8e308 opens the Omniverse (waits for the Absolute moment).
        Dialog(
            onDismissRequest = { engine.acknowledgeOmniverseDoor() },
            properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
        ) {
            Box(Modifier.fillMaxSize()) { OmniverseDoorSheet(onDismiss = { engine.acknowledgeOmniverseDoor() }) }
        }
    }

    // Auto-presented sheets: one at a time, in iOS priority order, never over the splash / onboarding / a full-screen moment.
    val blocked = showSplash || !hasSeenOnboarding || absoluteUp || doorUp
    val sheet: RootSheet? = when {
        blocked -> null
        offlineShowing -> RootSheet.WELCOME_BACK
        offline == null && dailyBlocking -> RootSheet.DAILY
        showWhatsNew -> RootSheet.WHATS_NEW
        showTip -> RootSheet.TIP
        showTrialOffer -> RootSheet.TRIAL_END
        showEngagedOffer -> RootSheet.ENGAGED_OFFER
        else -> null
    }
    when (sheet) {
        RootSheet.WELCOME_BACK -> {
            val summary = offline
            if (summary != null) {
                RootBottomSheet(onDismissRequest = { app.session.dismissOfflineSummary() }) { close ->
                    WelcomeBackSheet(summary = summary, onDismiss = close)
                }
            }
        }
        RootSheet.DAILY -> RootBottomSheet(onDismissRequest = { dailyDismissed = true }) { close ->
            DailyRewardView(onClaim = close)
        }
        RootSheet.WHATS_NEW -> RootBottomSheet(onDismissRequest = {
            prefs.putBool(CorePrefs.HAS_SEEN_WHATS_NEW, true)
            hasSeenWhatsNew = true
            showWhatsNew = false
        }) { close -> WhatsNewSheet(onDismiss = close) }
        RootSheet.TIP -> RootBottomSheet(onDismissRequest = { showTip = false }) { close ->
            TipReminderSheet(onDismiss = close)
        }
        RootSheet.TRIAL_END -> RootBottomSheet(onDismissRequest = { showTrialOffer = false }) { close ->
            TrialEndOfferSheet(onDismiss = close)
        }
        RootSheet.ENGAGED_OFFER -> RootBottomSheet(onDismissRequest = { showEngagedOffer = false }) { close ->
            EngagedOfferSheet(onDismiss = close)
        }
        null -> Unit
    }
}

/**
 * A full-height ModalBottomSheet. [content] gets a `close` that animates the sheet away and then calls
 * [onDismissRequest], which is also what a swipe-down or Back does.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RootBottomSheet(onDismissRequest: () -> Unit, content: @Composable (close: () -> Unit) -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val close: () -> Unit = {
        scope.launch { state.hide() }.invokeOnCompletion { onDismissRequest() }
    }
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = state,
        containerColor = Color(0xFF120A1E),
        contentColor = Color.White,
    ) {
        content(close)
    }
}
