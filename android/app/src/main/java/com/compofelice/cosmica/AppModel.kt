package com.compofelice.cosmica

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.compofelice.cosmica.ads.AdManager
import com.compofelice.cosmica.game.Big
import com.compofelice.cosmica.game.engine.EngineHooks
import com.compofelice.cosmica.game.engine.GameEngine
import com.compofelice.cosmica.game.engine.GameSession
import com.compofelice.cosmica.game.services.KeyValueStore
import com.compofelice.cosmica.game.services.Persistence
import com.compofelice.cosmica.game.services.ReviewPrompter
import com.compofelice.cosmica.game.services.ShopStats
import com.compofelice.cosmica.store.Entitlements
import com.compofelice.cosmica.store.PlayBilling
import com.compofelice.cosmica.store.ProductId
import com.compofelice.cosmica.store.PurchaseSink
import com.google.android.play.core.review.ReviewManagerFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

/** SharedPreferences-backed KeyValueStore (iOS UserDefaults). */
class PrefsStore(private val prefs: SharedPreferences) : KeyValueStore {
    override fun getString(key: String): String? = prefs.getString(key, null)
    override fun putString(key: String, value: String) { prefs.edit().putString(key, value).apply() }
    override fun remove(key: String) { prefs.edit().remove(key).apply() }
}

/**
 * Everything a screen needs, in one place (the Android stand-in for the iOS `.environment` objects:
 * GameEngine, IAPManager, AdManager, AutomationManager, ReviewPrompter). Created once by MainActivity.
 * Screens read `engine.state` keyed on `engine.version`, and call the actions here for anything that
 * touches Play Billing, AdMob or Play In-App Review.
 */
class AppModel(context: Context, val scope: CoroutineScope = MainScope()) : PurchaseSink {
    val prefs: KeyValueStore = PrefsStore(context.getSharedPreferences("cosmica", Context.MODE_PRIVATE))
    val persistence = Persistence(context.filesDir)
    val engine = GameEngine(persistence.load(), persistence)
    val session = GameSession(engine)
    val shopStats = ShopStats(prefs)
    val ads = AdManager(context)
    val billing = PlayBilling(context, this, scope)

    /** The activity currently in front (billing flows, ads and the review sheet need one). */
    var activity: Activity? = null

    /** One-line message for a snackbar ("No ad available right now", purchase errors). Screens clear it. */
    var toast: String? by mutableStateOf(null)

    private val review = ReviewPrompter(prefs, shopStats) { launchReview() }

    init {
        engine.hooks = object : EngineHooks {
            override fun onBigBang(shards: Big, auto: Boolean) { if (!auto) review.maybePrompt("bigBang", engine.state) }
            override fun onAbsoluteAscension() = review.maybePrompt("absolute", engine.state)
            override fun onAchievementsUnlocked(achievements: List<com.compofelice.cosmica.game.model.Achievement>) =
                review.maybePrompt("achievements", engine.state)
            override fun onTrueCosmos(fragments: Big, auto: Boolean) { if (!auto) review.maybePrompt("trueCosmos", engine.state) }
        }
    }

    fun start() {
        session.launch()
        billing.start()
    }

    // region PurchaseSink (Play Billing -> game)

    override fun onEntitlements(e: Entitlements) {
        engine.applyEntitlements(e.removeAds, e.automation, e.doubler, e.supporter, e.premium)
        ads.removeAdsOwned = e.removeAds
    }

    override fun onConsumable(id: ProductId, quantity: Int) {
        engine.grantConsumable(id.id, quantity)
        engine.save()
    }

    // endregion

    // region Actions for screens

    fun price(id: ProductId): String? = billing.price(id)

    /** Starts a Play purchase. Records Shop counts like iOS, and asks for a review after a success. */
    fun buy(id: ProductId, onDone: (Boolean) -> Unit = {}) {
        val act = activity ?: return
        shopStats.tap(id.id)
        scope.launch {
            val ok = billing.purchase(act, id)
            if (ok) {
                shopStats.buy(id.id)
                review.maybePrompt("purchase", engine.state)
            }
            billing.message?.let { toast = it; billing.message = null }
            onDone(ok)
        }
    }

    fun restorePurchases() {
        scope.launch {
            billing.restore()
            billing.message?.let { toast = it; billing.message = null }
        }
    }

    val rewardedReady: Boolean get() = ads.rewardedReady

    /**
     * Rewarded ad for a [placement] ("boost", "daily", "offline", "trial", "warp", ...). [onReward] runs only
     * when the player earned it. Says so in [toast] when no ad is ready.
     */
    fun watchAd(placement: String, onReward: () -> Unit) {
        val act = activity ?: return
        shopStats.ad(placement)
        val shown = ads.showRewarded(act, onReward = {
            shopStats.reward(placement)
            onReward()
            engine.save()
        })
        if (!shown) toast = "No ad available right now. Try again in a minute."
    }

    /** Has bought anything that unlocks a feature (iOS `payingPlayer`): never gets a forced ad, and is never pitched the bundle. */
    val payingPlayer: Boolean
        get() = engine.removeAdsOwned || engine.automationCoreOwned || engine.supporterOwned ||
            engine.state.doublerOwned || engine.premiumOwned

    /** After a manual Big Bang only (iOS rule); [com.compofelice.cosmica.game.services.AdPacing] decides (v4.1). */
    fun afterManualBigBang() {
        val act = activity ?: return
        ads.showInterstitialIfReady(
            act,
            firstLaunch = engine.state.firstLaunch,
            totalBigBangs = engine.state.totalBigBangs,
            payingPlayer = payingPlayer,
            store = prefs,
        )
    }

    fun requestReview(reason: String) = review.maybePrompt(reason, engine.state)

    private fun launchReview() {
        val act = activity ?: return
        val manager = ReviewManagerFactory.create(act)
        manager.requestReviewFlow().addOnCompleteListener { task ->
            if (task.isSuccessful) manager.launchReviewFlow(act, task.result)
        }
    }

    // endregion
}

/** Provided by MainActivity; screens use `LocalApp.current`. */
val LocalApp = staticCompositionLocalOf<AppModel> { error("AppModel not provided") }
