package com.compofelice.cosmica.ui.shop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.compofelice.cosmica.LocalApp
import com.compofelice.cosmica.store.ProductId
import com.compofelice.cosmica.ui.design.DS
import com.compofelice.cosmica.ui.design.DSLayer

// region TrialEndOfferSheet

/**
 * iOS `TrialEndOfferSheet` (v3.0.5): shown once when an Automation trial runs out. Leads with the
 * Everything Bundle (Automation Core leads for players who already own Remove Ads). Only products Play
 * has loaded get a button. Content only; the caller wraps it in a sheet and decides when to show it
 * (`TrialEndOffer.shouldShow` / `recordShown`).
 */
@Composable
fun TrialEndOfferSheet(onDismiss: () -> Unit) {
    val app = LocalApp.current
    val e = app.billing.entitlements
    val leadIsBundle = !e.removeAds
    val inFlight = app.billing.purchaseInFlight
    val bundlePrice = app.price(ProductId.EVERYTHING_BUNDLE)
    val corePrice = app.price(ProductId.AUTOMATION_CORE)

    fun buy(id: ProductId) {
        app.buy(id) { ok -> if (ok) onDismiss() }   // AppModel shows any error in its toast
    }

    Column(
        Modifier.fillMaxWidth().background(Color.Black).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        Icon(Icons.Filled.Settings, contentDescription = null, tint = ShopColors.orange, modifier = Modifier.size(54.dp))
        Text("Your automation stopped", style = DS.Typo.title, color = Color.White, textAlign = TextAlign.Center)
        Text(
            "The free trial is over, so auto-buy and auto Big Bang are paused. Keep them running for good:",
            fontSize = 15.sp, color = DS.secondary, textAlign = TextAlign.Center,
        )
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (leadIsBundle && bundlePrice != null) {
                ShopWideButton(
                    "Everything Bundle · $bundlePrice", ShopColors.orangeYellow, enabled = !inFlight,
                    subtitle = "Automation + no ads, forever. Best value.", minHeight = 56, modifier = Modifier.fillMaxWidth(),
                ) { buy(ProductId.EVERYTHING_BUNDLE) }
            }
            if (corePrice != null) {
                val prominent = !leadIsBundle
                ShopWideButton(
                    if (leadIsBundle) "Automation only · $corePrice" else "Automation Core · $corePrice",
                    if (prominent) ShopColors.orangeYellow else solid(Color.White.copy(alpha = 0.12f)),
                    enabled = !inFlight,
                    subtitle = if (leadIsBundle) null else "Auto-buy and auto Big Bang, forever.",
                    textColor = if (prominent) Color.Black else Color.White,
                    minHeight = if (leadIsBundle) 44 else 56,
                    modifier = Modifier.fillMaxWidth(),
                ) { buy(ProductId.AUTOMATION_CORE) }
            }
        }
        if (app.ads.rewardedReady) {
            Text(
                "Watch an ad for 4 more hours", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = ShopColors.orange,
                modifier = Modifier.clickable(enabled = !inFlight) {
                    // v3.4.1 — the sheet closes after the ad does (the reward lands on dismiss).
                    app.watchAd("trial") {
                        app.engine.automation.grantTrial(4.0)
                        onDismiss()
                    }
                }.padding(8.dp),
            )
        }
        Text(
            "Not now", fontSize = 13.sp, color = DS.secondary,
            modifier = Modifier.clickable(onClick = onDismiss).padding(8.dp),
        )
        Spacer(Modifier.height(12.dp))
    }
}

// endregion

// region EngagedOfferSheet

/**
 * iOS `EngagedOfferSheet` (v4.1): the rare Everything Bundle offer (rules in `EngagedOffer`). One product,
 * one button, an easy "Not now". The caller only presents it once the bundle's Play price has loaded.
 */
@Composable
fun EngagedOfferSheet(onDismiss: () -> Unit) {
    val app = LocalApp.current
    val inFlight = app.billing.purchaseInFlight
    val price = app.price(ProductId.EVERYTHING_BUNDLE)

    LaunchedEffect(Unit) { app.shopStats.view("engaged_offer") }

    Column(
        Modifier.fillMaxWidth().background(Color.Black).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(24.dp))
        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = ShopColors.orange, modifier = Modifier.size(54.dp))
        Text("Enjoying Cosmica?", style = DS.Typo.title, color = Color.White, textAlign = TextAlign.Center)
        Text(
            "Everything Bundle keeps your universe growing while you're away: auto-buy and auto Big Bang, with no ads, for one price.",
            fontSize = 15.sp, color = DS.secondary, textAlign = TextAlign.Center,
        )
        if (price != null) {
            ShopWideButton(
                "Everything Bundle · $price", ShopColors.orangeYellow, enabled = !inFlight,
                subtitle = "Automation + no ads, forever.", minHeight = 56, modifier = Modifier.fillMaxWidth(),
            ) { app.buy(ProductId.EVERYTHING_BUNDLE) { ok -> if (ok) onDismiss() } }   // AppModel shows any error in its toast
        }
        Text(
            "Not now", fontSize = 13.sp, color = DS.secondary,
            modifier = Modifier.clickable(onClick = onDismiss).padding(8.dp),
        )
        Spacer(Modifier.height(12.dp))
    }
}

// endregion

// region TipReminderSheet

/**
 * iOS `TipReminderView` (v1.2): the occasional, opt-out-able tip ask. Leads with the Supporter Pack, then the
 * three tips. Gating lives in [TipReminder] (caller checks `eligible` and calls `recordShown`).
 */
@Composable
fun TipReminderSheet(onDismiss: () -> Unit) {
    val app = LocalApp.current
    val e = app.billing.entitlements
    val supporterPrice = app.price(ProductId.SUPPORTER)
    val tips = ProductId.tips.filter { app.price(it) != null }.sortedBy { app.billing.priceMicros(it) ?: Long.MAX_VALUE }

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            IconButton(onClick = onDismiss) {
                Icon(Icons.Filled.Close, contentDescription = "Close", tint = DS.secondary)
            }
        }
        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = ShopColors.purple, modifier = Modifier.size(78.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Enjoying Cosmica?", style = DS.Typo.hero.copy(fontSize = 28.sp), color = Color.White, textAlign = TextAlign.Center)
            Text(
                "It's free and built by one person. If it's earned a spot in your day, a little support keeps it going — no pressure, and I won't ask often.",
                fontSize = 15.sp, color = DS.secondary, textAlign = TextAlign.Center,
            )
        }

        // v3.1 — lead with the Supporter Pack: a thank-you you can see (golden orb + badge).
        if (!e.supporter && supporterPrice != null) {
            ShopWideButton(
                "Supporter Pack · $supporterPrice",
                Brush.horizontalGradient(listOf(ShopColors.yellow, ShopColors.orange)),
                enabled = !app.billing.purchaseInFlight,
                subtitle = "Golden tap orb + Supporter badge",
                minHeight = 56,
                modifier = Modifier.fillMaxWidth(),
            ) {
                app.buy(ProductId.SUPPORTER) { ok ->
                    if (ok) TipReminder.markTipped(app.prefs)
                    onDismiss()
                }
            }
            Text("Or leave a tip", style = DS.Typo.caption, color = DS.secondary)
        }

        if (tips.isNotEmpty()) {
            TipRow(tips, labels = listOf("Small", "Medium", "Generous")) { onDismiss() }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Maybe later", style = DS.Typo.headline, color = DSLayer.CORE.accent,
                modifier = Modifier.clickable(onClick = onDismiss).padding(vertical = 6.dp, horizontal = 12.dp))
            Text("Don't ask again", fontSize = 14.sp, color = DS.secondary,
                modifier = Modifier.clickable {
                    TipReminder.stop(app.prefs)
                    onDismiss()
                }.padding(vertical = 6.dp, horizontal = 12.dp))
        }
        Spacer(Modifier.height(8.dp))
    }
}

// endregion

// region BoostNudgeSheet

/**
 * iOS `BoostNudgeSheet` (v2.1): post-Big-Bang nudge. Buy the 3x day boost, watch an ad for the free hour,
 * or dismiss. Gating lives in [BoostNudge]. [onOpenShop] is offered as a quiet link to the full Shop.
 */
@Composable
fun BoostNudgeSheet(onDismiss: () -> Unit, onOpenShop: () -> Unit) {
    val app = LocalApp.current
    engineTick()
    val engine = app.engine
    var busy by remember { mutableStateOf(false) }
    val inFlight = app.billing.purchaseInFlight || busy
    val price = app.price(ProductId.BOOST_24H)
    val dayLabel = engine.boostLabel(24.0 * 3600)

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Spacer(Modifier.height(16.dp))
        Icon(Icons.Filled.Bolt, contentDescription = null, tint = ShopColors.orange, modifier = Modifier.size(72.dp))
        Text("Your fresh universe is ready to grow.", style = DS.Typo.title.copy(fontSize = 20.sp), color = Color.White,
            textAlign = TextAlign.Center)
        Text("Supercharge it 3× for $dayLabel.", fontSize = 15.sp, color = DS.secondary, textAlign = TextAlign.Center)

        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            if (price != null) {
                ShopWideButton(
                    "Buy — 3× for $dayLabel", ShopColors.orangeYellow, enabled = !inFlight,
                    subtitle = price, minHeight = 58, modifier = Modifier.fillMaxWidth(),
                ) {
                    // AppModel.onConsumable starts the 3× timer; only close here.
                    app.buy(ProductId.BOOST_24H) { ok -> if (ok) onDismiss() }
                }
            }

            val adReady = app.ads.rewardedReady
            val adEnabled = !inFlight && adReady
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 46.dp)
                    .alpha(if (adEnabled) 1f else 0.5f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Gray.copy(alpha = 0.18f))
                    .clickable(enabled = adEnabled) {
                        val act = app.activity
                        if (act == null) { onDismiss(); return@clickable }
                        busy = true
                        app.shopStats.ad("boost_nudge")
                        val shown = app.ads.showRewarded(act, onReward = {
                            app.shopStats.reward("boost_nudge")
                            engine.grantAdBoost()   // free hour (v4.0.3: capped ad grant); saves
                        }, onDismiss = {
                            busy = false
                            onDismiss()
                        })
                        if (!shown) {
                            busy = false
                            app.toast = "No ad available right now. Try again in a minute."
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.PlayCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Text(if (adReady) "Watch Ad — ${engine.boostLabel(3600.0)} free" else "Ad loading…",
                        fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }

            Text("See the Shop", fontSize = 13.sp, color = DSLayer.CORE.accent,
                modifier = Modifier.clickable {
                    onDismiss()
                    onOpenShop()
                }.padding(6.dp))
            Text("Not now", fontSize = 13.sp, color = DS.secondary,
                modifier = Modifier.clickable(onClick = onDismiss).padding(6.dp))
        }
        Spacer(Modifier.height(20.dp))
    }
}

// endregion
