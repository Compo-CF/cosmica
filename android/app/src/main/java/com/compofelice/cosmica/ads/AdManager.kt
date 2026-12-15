package com.compofelice.cosmica.ads

import android.app.Activity
import android.content.Context
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.compofelice.cosmica.BuildConfig
import com.compofelice.cosmica.game.services.AdPacing
import com.compofelice.cosmica.game.services.KeyValueStore
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import java.util.concurrent.atomic.AtomicBoolean

/** AdMob unit IDs. Debug builds always use Google's public test units; release falls back to them for any unit not set. */
object AdConfig {
    private const val TEST_REWARDED = "ca-app-pub-3940256099942544/5224354917"
    private const val TEST_INTERSTITIAL = "ca-app-pub-3940256099942544/1033173712"
    private const val TEST_BANNER = "ca-app-pub-3940256099942544/9214589741"

    private fun pick(live: String, test: String) = if (BuildConfig.DEBUG || live.isBlank()) test else live

    val rewardedUnit = pick(BuildConfig.ADMOB_REWARDED, TEST_REWARDED)
    val interstitialUnit = pick(BuildConfig.ADMOB_INTERSTITIAL, TEST_INTERSTITIAL)
    val bannerUnit = pick(BuildConfig.ADMOB_BANNER, TEST_BANNER)

    /** iOS AdManager.maxAdAge: a loaded ad older than this is thrown away and reloaded. */
    const val MAX_AD_AGE_MS = 55L * 60 * 1000
    /** Banner cycles visible 60 s / hidden 45 s and collapses its space (idle-game playbook). */
    const val BANNER_VISIBLE_MS = 60_000L
    const val BANNER_HIDDEN_MS = 45_000L
}

/**
 * Port of the iOS AdManager + ConsentManager: UMP consent first, then banner, interstitial (only after a
 * manual Big Bang, 3-minute floor, never for Remove Ads owners) and rewarded ads. Content rating G.
 */
class AdManager(context: Context) {
    private val app = context.applicationContext
    private val consent: ConsentInformation = UserMessagingPlatform.getConsentInformation(app)
    private val sdkStarted = AtomicBoolean(false)

    /** True once consent allows ads and the SDK is running. Banners and ad buttons wait for this. */
    var isStarted by mutableStateOf(false); private set
    /** Mirrors Remove Ads ownership: no banner, no interstitial. Rewarded ads stay (the player asks for them). */
    var removeAdsOwned by mutableStateOf(false)

    private var rewarded: RewardedAd? by mutableStateOf(null)
    private var rewardedLoadedAt = 0L
    private var interstitial: InterstitialAd? = null
    private var interstitialLoadedAt = 0L
    private var lastInterstitialAt = 0L
    private var lastRewardedShownAt = 0L
    private var interstitialsThisSession = 0
    private var loadingRewarded = false
    private var loadingInterstitial = false

    val rewardedReady: Boolean get() = rewarded != null && fresh(rewardedLoadedAt)

    /** Call from the foreground activity at launch (iOS: ConsentManager.gather after onboarding). */
    fun start(activity: Activity) {
        MobileAds.setRequestConfiguration(
            RequestConfiguration.Builder()
                .setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_G)
                .build(),
        )
        consent.requestConsentInfoUpdate(activity, ConsentRequestParameters.Builder().build(),
            { UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { startSdkIfAllowed() } },
            { startSdkIfAllowed() })
        // Consent from a previous launch lets ads start right away.
        startSdkIfAllowed()
    }

    private fun startSdkIfAllowed() {
        if (!consent.canRequestAds() || !sdkStarted.compareAndSet(false, true)) return
        MobileAds.initialize(app) {
            isStarted = true
            loadRewarded()
            loadInterstitial()
        }
    }

    /** Settings shows "Privacy choices" when a regulation requires it (EEA/UK/US states). */
    val privacyOptionsRequired: Boolean
        get() = consent.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    fun showPrivacyOptions(activity: Activity) = UserMessagingPlatform.showPrivacyOptionsForm(activity) { startSdkIfAllowed() }

    private fun fresh(loadedAt: Long) = System.currentTimeMillis() - loadedAt < AdConfig.MAX_AD_AGE_MS

    // region Rewarded

    fun loadRewarded() {
        if (!isStarted || loadingRewarded) return
        if (rewarded != null && fresh(rewardedLoadedAt)) return
        loadingRewarded = true
        RewardedAd.load(app, AdConfig.rewardedUnit, AdRequest.Builder().build(), object : RewardedAdLoadCallback() {
            override fun onAdLoaded(ad: RewardedAd) { loadingRewarded = false; rewarded = ad; rewardedLoadedAt = System.currentTimeMillis() }
            override fun onAdFailedToLoad(error: LoadAdError) { loadingRewarded = false }
        })
    }

    /**
     * Shows a rewarded ad. [onReward] runs only if the player watched to the end; [onDismiss] always runs.
     * Returns false (and calls nothing) when no ad is ready, so the caller can say "No ad available".
     */
    fun showRewarded(activity: Activity, onReward: () -> Unit, onDismiss: () -> Unit = {}): Boolean {
        val ad = rewarded?.takeIf { fresh(rewardedLoadedAt) } ?: run { rewarded = null; loadRewarded(); return false }
        var earned = false
        lastRewardedShownAt = System.currentTimeMillis()
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                rewarded = null
                if (earned) onReward()
                onDismiss()
                loadRewarded()
            }
            override fun onAdFailedToShowFullScreenContent(error: AdError) { rewarded = null; onDismiss(); loadRewarded() }
        }
        ad.show(activity) { earned = true }
        return true
    }

    // endregion

    // region Interstitial

    private fun loadInterstitial() {
        if (!isStarted || loadingInterstitial) return
        if (interstitial != null && fresh(interstitialLoadedAt)) return
        loadingInterstitial = true
        InterstitialAd.load(app, AdConfig.interstitialUnit, AdRequest.Builder().build(), object : InterstitialAdLoadCallback() {
            override fun onAdLoaded(ad: InterstitialAd) { loadingInterstitial = false; interstitial = ad; interstitialLoadedAt = System.currentTimeMillis() }
            override fun onAdFailedToLoad(error: LoadAdError) { loadingInterstitial = false }
        })
    }

    /**
     * After a manual Big Bang only (iOS rule). [AdPacing] decides (v4.1 parity): nothing in the first 24 h or
     * before the 3rd Big Bang, never for paying players, 5-minute floor, 4 a day, 3 a session, quiet for 10
     * minutes after a rewarded ad. [onDone] always runs.
     */
    fun showInterstitialIfReady(
        activity: Activity,
        firstLaunch: Long,
        totalBigBangs: Long,
        payingPlayer: Boolean,
        store: KeyValueStore,
        onDone: () -> Unit = {},
    ) {
        val now = System.currentTimeMillis()
        val ad = interstitial?.takeIf { fresh(interstitialLoadedAt) }
        val allowed = !removeAdsOwned && AdPacing.allowsInterstitial(
            AdPacing.Context(
                firstLaunch = firstLaunch,
                totalBigBangs = totalBigBangs,
                payingPlayer = payingPlayer,
                lastInterstitialAt = lastInterstitialAt.takeIf { it > 0 },
                lastRewardedAt = lastRewardedShownAt.takeIf { it > 0 },
                shownToday = AdPacing.shownToday(now, store),
                shownThisSession = interstitialsThisSession,
                now = now,
            ),
        )
        if (!allowed || ad == null) {
            if (ad == null) loadInterstitial()
            onDone(); return
        }
        lastInterstitialAt = now
        interstitialsThisSession += 1
        AdPacing.recordShown(now, store)
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() { interstitial = null; onDone(); loadInterstitial() }
            override fun onAdFailedToShowFullScreenContent(error: AdError) { interstitial = null; onDone(); loadInterstitial() }
        }
        ad.show(activity)
    }

    // endregion
}

/** Null in previews and tests; screens hide ad buttons without it. */
val LocalAds = staticCompositionLocalOf<AdManager?> { null }

/** Anchored adaptive banner. Shows nothing until ads have started or when Remove Ads is owned. */
@Composable
fun BannerAd(modifier: Modifier = Modifier) {
    val ads = LocalAds.current ?: return
    if (!ads.isStarted || ads.removeAdsOwned) return
    BoxWithConstraints(modifier) {
        val width = maxWidth.value.toInt()
        AndroidView(
            factory = { ctx ->
                AdView(ctx).apply {
                    adUnitId = AdConfig.bannerUnit
                    setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(ctx, width))
                    loadAd(AdRequest.Builder().build())
                }
            },
            onRelease = { it.destroy() },
        )
    }
}
