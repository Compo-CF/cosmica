package com.compofelice.cosmica.ui.shop

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.compofelice.cosmica.AppModel
import com.compofelice.cosmica.LocalApp
import com.compofelice.cosmica.game.services.KeyValueStore
import com.compofelice.cosmica.store.ProductId
import com.compofelice.cosmica.ui.design.DS

/** iOS system colours (dark appearance) used by the Shop cards. */
internal object ShopColors {
    val orange = Color(0xFFFF9F0A)
    val yellow = Color(0xFFFFD60A)
    val green = Color(0xFF30D158)
    val mint = Color(0xFF63E6E2)
    val teal = Color(0xFF40C8E0)
    val cyan = Color(0xFF64D2FF)
    val blue = Color(0xFF0A84FF)
    val indigo = Color(0xFF5E5CE6)
    val purple = Color(0xFFBF5AF2)
    val red = Color(0xFFFF453A)
    val orangeYellow: Brush get() = Brush.horizontalGradient(listOf(orange, yellow))
}

/** Subscribes the calling composable to engine changes (`engine.version`), returning the version. */
@Composable
internal fun engineTick(): Long = LocalApp.current.engine.version.collectAsStateWithLifecycle().value

internal const val LOADING_PRICE = "Loading…"

/** Button title for a product: its real Play price, or "Loading…" until it has loaded. */
internal fun AppModel.priceLabel(id: ProductId): String = price(id) ?: LOADING_PRICE

/** Whether a buy button for [id] may be tapped: price loaded and no purchase running. */
internal fun AppModel.canBuy(id: ProductId): Boolean = price(id) != null && !billing.purchaseInFlight

/** Two-line button used for paired actions (Watch Ad / Buy). iOS `ShopView.actionButton`. */
@Composable
internal fun ShopActionButton(
    title: String,
    subtitle: String,
    color: Color,
    disabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier
            .heightIn(min = 46.dp)
            .alpha(if (disabled) 0.5f else 1f)
            .clip(RoundedCornerShape(10.dp))
            .background(color)
            .clickable(enabled = !disabled, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.Center,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(subtitle, fontSize = 11.sp, color = Color.White.copy(alpha = 0.85f), textAlign = TextAlign.Center,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** Compact coloured price button (iOS card-trailing buy buttons). */
@Composable
internal fun ShopPriceButton(
    text: String,
    color: Color,
    enabled: Boolean,
    textColor: Color = Color.White,
    brush: Brush? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .alpha(if (enabled) 1f else 0.5f)
            .clip(RoundedCornerShape(10.dp))
            .background(brush ?: solid(color))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = DS.Typo.headline, color = textColor, maxLines = 1)
    }
}

/** Full-width wide buy button with a brush background. */
@Composable
internal fun ShopWideButton(
    text: String,
    brush: Brush,
    enabled: Boolean,
    subtitle: String? = null,
    textColor: Color = Color.Black,
    minHeight: Int = 46,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier
            .heightIn(min = minHeight.dp)
            .alpha(if (enabled) 1f else 0.5f)
            .clip(RoundedCornerShape(12.dp))
            .background(brush)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(text, style = DS.Typo.headline, color = textColor, textAlign = TextAlign.Center)
        if (subtitle != null) {
            Text(subtitle, fontSize = 12.sp, color = textColor.copy(alpha = 0.8f), textAlign = TextAlign.Center)
        }
    }
}

/** Capsule tag ("BEST VALUE", "EVERYTHING"). */
@Composable
internal fun ShopTag(text: String, bg: Brush, textColor: Color = Color.Black) {
    Text(
        text,
        fontSize = 11.sp, fontWeight = FontWeight.Bold, color = textColor, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.clip(CircleShape).background(bg).padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

internal fun solid(c: Color): Brush = Brush.horizontalGradient(listOf(c, c))

/** Opens [url] in the browser / Play Store; returns false when nothing can handle it. */
internal fun openUrl(context: Context, url: String): Boolean = try {
    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (e: ActivityNotFoundException) {
    false
}

internal object Links {
    const val PRIVACY = "https://afterhoursdevstudio.com/cosmica/privacy/#android"  // M-03: opens on the Android section
    const val TERMS = "https://afterhoursdevstudio.com/cosmica/terms/"
    const val PACKAGE = "com.compofelice.cosmica"
    const val MARKET = "market://details?id=$PACKAGE"
    const val PLAY_WEB = "https://play.google.com/store/apps/details?id=$PACKAGE"
    const val SUPPORT_EMAIL = "hello@afterhoursdevstudio.com"
}

/**
 * iOS `IAPManager` tip-reminder gating (same UserDefaults keys, epoch seconds). The caller presenting
 * [TipReminderSheet] should check [eligible] (or [eligibleForBigMoment]) and call [recordShown].
 * Call [stampInstall] once at launch so the grace period has a baseline.
 */
object TipReminder {
    private const val hasEverTippedKey = "cosmica.iap.hasEverTipped"
    private const val neverAskKey = "cosmica.tip.neverAsk"
    private const val lastPromptKey = "cosmica.tip.lastPromptAt"
    private const val installDateKey = "cosmica.tip.firstSeenAt"
    private const val graceDays = 7.0
    private const val betweenPromptDays = 45.0

    private fun nowSeconds(): Double = System.currentTimeMillis() / 1000.0

    fun stampInstall(prefs: KeyValueStore) {
        if (prefs.getDouble(installDateKey) == null) prefs.putDouble(installDateKey, nowSeconds())
    }

    fun hasEverTipped(prefs: KeyValueStore): Boolean = prefs.getString(hasEverTippedKey) == "true"
    fun markTipped(prefs: KeyValueStore) = prefs.putString(hasEverTippedKey, "true")
    fun stop(prefs: KeyValueStore) = prefs.putString(neverAskKey, "true")
    fun recordShown(prefs: KeyValueStore) = prefs.putDouble(lastPromptKey, nowSeconds())

    private fun baseGates(app: AppModel): Boolean {
        val p = app.prefs
        if (p.getString(neverAskKey) == "true") return false
        if (hasEverTipped(p) || app.billing.entitlements.supporter) return false
        if (ProductId.tips.none { app.billing.isLoaded(it) }) return false
        if (app.billing.purchaseInFlight) return false
        val firstSeen = p.getDouble(installDateKey) ?: return false
        return firstSeen > 0 && nowSeconds() - firstSeen >= graceDays * 86400
    }

    /** At most once every [betweenPromptDays], never in the first week, never after a tip. */
    fun eligible(app: AppModel): Boolean {
        if (!baseGates(app)) return false
        val last = app.prefs.getDouble(lastPromptKey) ?: 0.0
        return last == 0.0 || nowSeconds() - last >= betweenPromptDays * 86400
    }

    /** Same gates minus the cooldown, for one-shot big moments (first True Cosmos, first Wonder). */
    fun eligibleForBigMoment(app: AppModel): Boolean = baseGates(app)
}

/** iOS `IAPManager.boostNudgeEligible` / `recordBoostNudgeShown` for the caller of [BoostNudgeSheet]. */
object BoostNudge {
    private const val lastShownKey = "cosmica.boost.nudge.lastShownAt"
    private const val betweenDays = 7.0

    fun eligible(app: AppModel): Boolean {
        if (app.billing.entitlements.removeAds) return false
        if (!app.billing.isLoaded(ProductId.BOOST_24H)) return false
        val last = app.prefs.getDouble(lastShownKey) ?: 0.0
        return last == 0.0 || System.currentTimeMillis() / 1000.0 - last >= betweenDays * 86400
    }

    fun recordShown(app: AppModel) = app.prefs.putDouble(lastShownKey, System.currentTimeMillis() / 1000.0)
}
