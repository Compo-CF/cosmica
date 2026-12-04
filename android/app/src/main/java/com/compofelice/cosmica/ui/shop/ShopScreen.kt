package com.compofelice.cosmica.ui.shop

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Adjust
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoAwesomeMotion
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Update
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.Diamond
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.compofelice.cosmica.AppModel
import com.compofelice.cosmica.LocalApp
import com.compofelice.cosmica.ads.BannerAd
import com.compofelice.cosmica.game.Formatter
import com.compofelice.cosmica.game.engine.GameEngine
import com.compofelice.cosmica.game.engine.ShardPack
import com.compofelice.cosmica.game.model.GameState
import com.compofelice.cosmica.game.services.ShopStats
import com.compofelice.cosmica.store.Offers
import com.compofelice.cosmica.store.PremiumOffer
import com.compofelice.cosmica.store.ProductId
import com.compofelice.cosmica.ui.design.DS
import com.compofelice.cosmica.ui.design.DSCard
import com.compofelice.cosmica.ui.design.DSLayer
import com.compofelice.cosmica.ui.design.DSLayerBackground

/**
 * Port of iOS `ShopView`. Prices come only from Play Billing ([AppModel.price]); a product Play hasn't
 * loaded shows a disabled "Loading…" (or its card stays hidden, where iOS hides it). Consumable effects
 * are granted by [AppModel.onConsumable], never here.
 */
@Composable
fun ShopScreen() {
    val app = LocalApp.current
    val e = app.billing.entitlements
    // v3.4 — cards already counted as seen during this visit (Lazy, so a card counts once it scrolls on screen).
    val seen = remember { mutableSetOf<String>() }
    val markSeen: (String) -> Unit = { card -> if (seen.add(card)) app.shopStats.view(card) }
    LaunchedEffect(Unit) { app.shopStats.open() }

    val offer = Offers.premiumOffer(e)
    val premiumId = if (offer == PremiumOffer.ULTIMATE) ProductId.ULTIMATE_BUNDLE else ProductId.DELUXE_UPGRADE
    val showPremium = (offer == PremiumOffer.ULTIMATE || offer == PremiumOffer.DELUXE) && app.price(premiumId) != null
    val showCompleteSet = offer == PremiumOffer.COMPLETE_SET &&
        Offers.missingSetPieces(e).any { app.billing.isLoaded(it) }

    Box(Modifier.fillMaxSize()) {
        DSLayerBackground(DSLayer.CORE)
        LazyColumn(
            Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item("title") {
                Text("Shop", style = DS.Typo.hero, color = Color.White,
                    modifier = Modifier.padding(horizontal = DS.gutter).padding(top = DS.Space.m))
            }
            item("currency") { CurrencyRow() }
            if (showPremium) item("premium") { PremiumCard(premiumId, ultimate = offer == PremiumOffer.ULTIMATE, markSeen) }
            if (showCompleteSet) item("complete_set") { CompleteSetCard(markSeen) }
            if (!e.removeAds && !e.automation) item("bundle") { BundleCard(markSeen) }
            if (Offers.showsStandaloneRemoveAds(e, app.billing.isLoaded(ProductId.REMOVE_ADS))) {
                item("removeads") { RemoveAdsCard(markSeen) }
            }
            item("h_warp") { SectionHeader("Time Warp") }
            item("timewarp") { TimeWarpCard(markSeen) }
            item("h_boost") { SectionHeader("Earnings Boost") }
            // v3.3 — permanent ×2; only shown once Play has it (or it's owned).
            if (e.doubler || app.billing.isLoaded(ProductId.STARDUST_DOUBLER)) item("doubler") { DoublerCard(markSeen) }
            item("boost") { BoostCard(markSeen) }
            item("h_offline") { SectionHeader("Offline Catch-Up") }
            item("offline") { OfflineCatchUpCard(markSeen) }
            item("h_shards") { SectionHeader("Cosmic Shards") }
            item("shards_small") {
                ShardPackCard(ProductId.SHARDS_SMALL, GameEngine.smallShardPack, Icons.Outlined.Diamond, ShopColors.cyan, null, markSeen)
            }
            item("shards_large") {
                ShardPackCard(ProductId.SHARDS_LARGE, GameEngine.largeShardPack, Icons.Filled.Diamond, ShopColors.teal, null, markSeen)
            }
            // v4.0.3 — only once Play has it, so a new product never shows "Loading…".
            if (app.billing.isLoaded(ProductId.SHARDS_HUGE)) {
                item("shards_huge") {
                    ShardPackCard(ProductId.SHARDS_HUGE, GameEngine.hugeShardPack, Icons.Filled.AutoAwesome, ShopColors.indigo,
                        "Best value", markSeen)
                }
            }
            item("h_auto") { SectionHeader("Automation") }
            item("automation") { AutomationCard(markSeen) }
            if (e.supporter || app.billing.isLoaded(ProductId.SUPPORTER)) {
                item("h_support") { SectionHeader("Support the Developer") }
                item("supporter") { SupporterCard(markSeen) }
            }
            item("restore") {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        "Restore Purchases", fontSize = 13.sp, color = DS.secondary,
                        modifier = Modifier.clickable { app.restorePurchases() }.padding(top = 8.dp, bottom = 4.dp, start = 16.dp, end = 16.dp),
                    )
                }
            }
            item("banner") { BannerAd(Modifier.fillMaxWidth()) }
        }
    }
}

// region Pieces

@Composable
private fun Seen(card: String, markSeen: (String) -> Unit) {
    LaunchedEffect(card) { markSeen(card) }
}

@Composable
private fun SectionHeader(text: String) {
    Text(text, style = DS.Typo.headline, color = Color.White,
        modifier = Modifier.fillMaxWidth().padding(horizontal = DS.gutter).padding(top = 8.dp))
}

/** iOS `CurrencyBar`, reduced to the numbers the Shop needs. */
@Composable
private fun CurrencyRow() {
    engineTick()
    val s = LocalApp.current.engine.state
    Row(
        Modifier.fillMaxWidth().padding(horizontal = DS.gutter),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("${Formatter.short(s.stardust)} ✦", style = DS.Typo.number, color = DS.stardust)
        Text("+${Formatter.short(s.stardustPerSecond)}/sec", style = DS.Typo.caption, color = DS.secondary)
        Spacer(Modifier.weight(1f))
        Text("${Formatter.short(s.cosmicShards)} ◈", style = DS.Typo.number, color = ShopColors.cyan)
        if (s.boostMultiplier > 1.0) {
            Text("${GameState.boostText(s.boostMultiplier)} BOOST", fontSize = 11.sp, fontWeight = FontWeight.Bold,
                color = ShopColors.orange)
        }
    }
}

/** Icon + title + caption row used by most cards, with an optional trailing control. */
@Composable
private fun CardHeader(
    icon: ImageVector,
    tint: Color,
    title: String,
    body: String,
    extra: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.width(50.dp), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(32.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = DS.Typo.headline, color = Color.White)
            Text(body, style = DS.Typo.caption, color = DS.secondary)
            extra?.invoke()
        }
        trailing?.invoke()
    }
}

// endregion

// region Premium (v3.4)

@Composable
private fun PremiumCard(id: ProductId, ultimate: Boolean, markSeen: (String) -> Unit) {
    val app = LocalApp.current
    val price = app.price(id) ?: return
    Seen(ShopStats.key(id.id), markSeen)
    val bullets: List<Pair<ImageVector, String>> = (if (ultimate) listOf(
        Icons.Filled.Block to "No banner or interstitial ads",
        Icons.Filled.Settings to "Automation Core: auto-buy and auto-Big-Bang",
    ) else emptyList()) + listOf(
        Icons.Filled.AllInclusive to "Stardust Doubler: every Stardust ×2, forever",
        Icons.Filled.Star to "Supporter Pack: golden orb and Supporter badge",
        Icons.Filled.Adjust to "The Singularity orb, only in this pack",
    )
    DSCard(DSLayer.CORE, highlighted = true) {
        ShopTag(if (ultimate) "EVERYTHING" else "UPGRADE YOUR BUNDLE", DSLayer.CORE.gradient)
        Text(if (ultimate) "Ultimate Bundle" else "Deluxe Upgrade", style = DS.Typo.title, color = Color.White)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            bullets.forEach { (icon, text) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(icon, contentDescription = null, tint = DSLayer.CORE.accent, modifier = Modifier.size(16.dp))
                    Text(text, style = DS.Typo.caption, color = Color.White.copy(alpha = 0.9f))
                }
            }
        }
        ShopWideButton(price, DSLayer.CORE.gradient, enabled = !app.billing.purchaseInFlight, modifier = Modifier.fillMaxWidth()) {
            app.buy(id)
        }
    }
}

private data class SetPieceInfo(val name: String, val blurb: String, val icon: ImageVector, val color: Color)

private fun setPieceInfo(id: ProductId): SetPieceInfo = when (id) {
    ProductId.REMOVE_ADS -> SetPieceInfo("Remove Ads", "No banner or interstitial ads", Icons.Filled.Block, ShopColors.yellow)
    ProductId.AUTOMATION_CORE -> SetPieceInfo("Automation Core", "Auto-buy and auto-Big-Bang", Icons.Filled.Settings, ShopColors.green)
    ProductId.STARDUST_DOUBLER -> SetPieceInfo("Stardust Doubler", "Every Stardust ×2, forever", Icons.Filled.AllInclusive, ShopColors.orange)
    else -> SetPieceInfo("Supporter Pack", "Golden orb and Supporter badge", Icons.Filled.Star, ShopColors.yellow)
}

/** v3.4.2 — Complete Your Set: only the missing permanent pieces, each at its own Play price. */
@Composable
private fun CompleteSetCard(markSeen: (String) -> Unit) {
    val app = LocalApp.current
    val e = app.billing.entitlements
    val allMissing = Offers.missingSetPieces(e)
    val missing = allMissing.filter { app.billing.isLoaded(it) }
    if (missing.isEmpty()) return
    Seen("complete_set", markSeen)
    val total = ProductId.setPieces.size
    val owned = total - allMissing.size
    DSCard(DSLayer.CORE, highlighted = true) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ShopTag("COMPLETE YOUR SET", DSLayer.CORE.gradient)
            Text("You own $owned of $total", style = DS.Typo.caption, color = DS.secondary)
        }
        missing.forEach { id ->
            val info = setPieceInfo(id)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(info.icon, contentDescription = null, tint = info.color, modifier = Modifier.size(28.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(info.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Text(info.blurb, style = DS.Typo.caption, color = DS.secondary)
                }
                ShopPriceButton(app.priceLabel(id), DSLayer.CORE.accent, enabled = app.canBuy(id), textColor = Color.Black,
                    brush = DSLayer.CORE.gradient) { app.buy(id) }
            }
        }
        val key = Offers.deluxeUnlockedBy(e)
        val deluxe = app.price(ProductId.DELUXE_UPGRADE)
        if (key != null && deluxe != null) {
            Text(
                "Own ${setPieceInfo(key).name} too and the Deluxe Upgrade opens: Stardust Doubler, Supporter Pack and the Singularity orb for $deluxe.",
                style = DS.Typo.caption, color = ShopColors.orange,
            )
        }
    }
}

// endregion

// region Permanent products

/** v3.0.x — Everything Bundle (Remove Ads + Automation Core). Hidden once either is owned. */
@Composable
private fun BundleCard(markSeen: (String) -> Unit) {
    val app = LocalApp.current
    Seen("everything_bundle", markSeen)
    val id = ProductId.EVERYTHING_BUNDLE
    DSCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ShopTag("BEST VALUE", solid(ShopColors.yellow))
            Text("Save vs. buying separately", style = DS.Typo.caption, color = DS.secondary)
        }
        CardHeader(Icons.Filled.AutoAwesomeMotion, ShopColors.orange, "Everything Bundle",
            "Remove Ads + Automation Core, forever. One tap, one purchase.")
        ShopWideButton(app.priceLabel(id), ShopColors.orangeYellow, enabled = app.canBuy(id), modifier = Modifier.fillMaxWidth()) {
            app.buy(id)
        }
    }
}

@Composable
private fun RemoveAdsCard(markSeen: (String) -> Unit) {
    val app = LocalApp.current
    Seen("removeads", markSeen)
    val owned = app.billing.entitlements.removeAds
    val id = ProductId.REMOVE_ADS
    DSCard {
        CardHeader(
            if (owned) Icons.Filled.Verified else Icons.Filled.Block,
            if (owned) ShopColors.green else ShopColors.yellow,
            "Remove Ads",
            if (owned) "Banner and interstitial ads disabled. Thanks ✨"
            else "Disable banner & interstitial ads forever. Rewarded ads stay (they give bonuses).",
            trailing = if (owned) null else ({
                ShopPriceButton(app.priceLabel(id), ShopColors.purple, enabled = app.canBuy(id)) { app.buy(id) }
            }),
        )
    }
}

/** v3.3 — Stardust Doubler, with what it's worth to this player right now. */
@Composable
private fun DoublerCard(markSeen: (String) -> Unit) {
    val app = LocalApp.current
    engineTick()
    Seen("stardust_doubler", markSeen)
    val owned = app.billing.entitlements.doubler
    val rate = app.engine.state.stardustPerSecond
    val id = ProductId.STARDUST_DOUBLER
    val price = app.price(id)
    DSCard {
        CardHeader(
            if (owned) Icons.Filled.Verified else Icons.Filled.AllInclusive,
            if (owned) ShopColors.green else ShopColors.orange,
            "Stardust Doubler",
            if (owned) "Owned: every Stardust you earn is doubled, forever ✨"
            else "All Stardust earnings ×2, forever. Stacks with boosts and survives every Big Bang and True Cosmos.",
            extra = if (!owned && rate > 0) ({
                Text("Right now that's +${Formatter.short(rate)} ✦/s", fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    color = ShopColors.orange)
            }) else null,
            trailing = if (!owned && price != null) ({
                ShopPriceButton(price, ShopColors.orange, enabled = !app.billing.purchaseInFlight, textColor = Color.Black) {
                    app.buy(id)
                }
            }) else null,
        )
    }
}

/** v3.1 — Supporter Pack: golden orb and badge. */
@Composable
private fun SupporterCard(markSeen: (String) -> Unit) {
    val app = LocalApp.current
    Seen("supporter", markSeen)
    val owned = app.billing.entitlements.supporter
    val id = ProductId.SUPPORTER
    val price = app.price(id)
    DSCard {
        CardHeader(
            if (owned) Icons.Filled.Star else Icons.Filled.StarBorder,
            ShopColors.yellow,
            "Supporter Pack",
            if (owned) "Thank you! Your golden orb and Supporter badge are on (switch the orb in Settings)."
            else "Cosmica is made by one person. Support it and get a golden tap orb and a Supporter badge.",
            trailing = if (!owned && price != null) ({
                ShopPriceButton(price, ShopColors.orange, enabled = !app.billing.purchaseInFlight, textColor = Color.Black) {
                    app.buy(id) { ok -> if (ok) TipReminder.markTipped(app.prefs) }
                }
            }) else null,
        )
    }
}

/** v3.0 — Automation Core, plus the 4-hour rewarded-ad trial. */
@Composable
private fun AutomationCard(markSeen: (String) -> Unit) {
    val app = LocalApp.current
    engineTick()
    Seen("automation_core", markSeen)
    val owned = app.billing.entitlements.automation
    val automation = app.engine.automation
    val trialing = automation.trialActive
    val id = ProductId.AUTOMATION_CORE
    DSCard {
        CardHeader(
            if (owned) Icons.Filled.Verified else Icons.Filled.AutoAwesomeMotion,
            if (owned) ShopColors.green else ShopColors.yellow,
            "Automation Core",
            when {
                owned -> "Automation unlocked. Tap the gear on a generator to auto-buy it; auto-Big-Bang is on the Big Bang tab."
                trialing -> "Trial · ${Formatter.duration(automation.trialRemaining)} left. Tap the gear on a generator to auto-buy it."
                else -> "Auto-buy generators and auto-Big-Bang. Works on your first generators right away. Try 4 hours free."
            },
        )
        if (!owned) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ShopActionButton(
                    title = if (app.ads.rewardedReady) "Watch Ad" else "Loading…",
                    subtitle = "4 hours", color = ShopColors.orange, disabled = false, modifier = Modifier.weight(1f),
                ) { app.watchAd("automation") { automation.grantTrial(4.0) } }
                ShopActionButton(
                    title = app.priceLabel(id), subtitle = "Forever", color = ShopColors.purple,
                    disabled = !app.canBuy(id), modifier = Modifier.weight(1f),
                ) { app.buy(id) }
            }
        }
    }
}

// endregion

// region Consumables

@Composable
private fun BoostCard(markSeen: (String) -> Unit) {
    val app = LocalApp.current
    engineTick()
    Seen("boost", markSeen)
    val engine = app.engine
    val s = engine.state
    val boosted = s.boostMultiplier > 1.0
    val full = engine.adBoostFull()
    val id = ProductId.BOOST_24H
    DSCard {
        // v4.0.3 — ads give 2×, the paid boost 3×, and the two multiply.
        CardHeader(
            Icons.Filled.Bolt, ShopColors.orange, "Earnings Boost",
            if (boosted) "${GameState.boostText(s.boostMultiplier)} active — ${boostRemaining(app)}"
            else "Ads: 2× Stardust. Paid: 3× for a day. Together: 6×.",
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ShopActionButton(
                title = if (full) "Boost Full" else (if (app.ads.rewardedReady) "Watch Ad" else "Loading…"),
                subtitle = if (full) "8h max from ads" else engine.boostLabel(3600.0),
                color = ShopColors.orange, disabled = full, modifier = Modifier.weight(1f),
            ) { app.watchAd("boost") { engine.grantAdBoost() } }
            ShopActionButton(
                title = app.priceLabel(id),
                subtitle = "3× · ${engine.boostLabel(24.0 * 3600)} · stacks",
                color = ShopColors.purple, disabled = !app.canBuy(id), modifier = Modifier.weight(1f),
            ) { app.buy(id) }   // AppModel.onConsumable grants the 3× timer
        }
    }
}

/** v4.0.3 — one line per running timer ("2× 1h 20m · 3× 23h 5m left"). */
private fun boostRemaining(app: AppModel): String {
    val s = app.engine.state
    val now = System.currentTimeMillis()
    val parts = listOf(2.0 to s.adBoostExpiresAt, GameState.paidBoostRate to s.paidBoostExpiresAt).mapNotNull { (rate, exp) ->
        if (exp == null || exp <= now) null
        else "${GameState.boostText(rate)} ${Formatter.duration((exp - now) / 1000.0)}"
    }
    return parts.joinToString(" · ") + " left"
}

/** v3.4.1 — pays the part of the last absence the base cap cut off. Neither button sells nothing. */
@Composable
private fun OfflineCatchUpCard(markSeen: (String) -> Unit) {
    val app = LocalApp.current
    engineTick()
    Seen("offline", markSeen)
    val engine = app.engine
    val adAmount = engine.offlineCatchUpAmount(engine.adCatchUpCap)
    val iapAmount = engine.offlineCatchUpAmount(engine.iapCatchUpCap)
    val id = ProductId.OFFLINE_7DAY
    DSCard {
        CardHeader(
            Icons.Filled.Bedtime, ShopColors.blue, "Offline Catch-Up",
            if (iapAmount > 0)
                "Your last time away was ${Formatter.duration(engine.state.lastAwaySeconds)}; your cap counted " +
                    "${Formatter.duration(engine.state.lastAwayPaidSeconds)}. Claim the rest."
            else "When you're away longer than your offline cap, claim the time it missed here.",
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ShopActionButton(
                title = if (adAmount <= 0) "Nothing missed" else (if (app.ads.rewardedReady) "Watch Ad" else "Loading…"),
                subtitle = if (adAmount > 0) "Up to 24h · +${Formatter.short(adAmount)} ✦" else "24 hour cap",
                color = ShopColors.blue, disabled = adAmount <= 0, modifier = Modifier.weight(1f),
            ) { app.watchAd("offline") { engine.applyOfflineCatchUp(engine.adCatchUpCap) } }
            ShopActionButton(
                title = if (iapAmount <= 0) "Nothing missed" else app.priceLabel(id),
                subtitle = if (iapAmount > 0) "Up to 7 days · +${Formatter.short(iapAmount)} ✦" else "7 day cap",
                color = ShopColors.indigo, disabled = !app.canBuy(id) || iapAmount <= 0, modifier = Modifier.weight(1f),
            ) { app.buy(id) }   // AppModel.onConsumable pays up to the 7-day cap
        }
    }
}

/** v3.4 — packs sized in Big Bangs at the player's progress, saying what they'd buy next. */
@Composable
private fun ShardPackCard(
    id: ProductId,
    pack: ShardPack,
    icon: ImageVector,
    color: Color,
    tag: String?,
    markSeen: (String) -> Unit,
) {
    val app = LocalApp.current
    engineTick()
    Seen(id.id, markSeen)
    val engine = app.engine
    val amount = engine.shardPackAmount(pack.base, pack.bigBangs)
    val target = engine.shardPackTarget(amount)
    DSCard {
        CardHeader(
            icon, color, "+${Formatter.short(amount)} Cosmic Shards ◈",
            "Worth ${pack.bigBangs.toInt()} Big Bangs at your progress.",
            extra = {
                if (target != null) {
                    Text("Enough for ${target.name} (${Formatter.short(target.cost)} ◈)", fontSize = 12.sp,
                        fontWeight = FontWeight.Bold, color = color)
                } else {
                    Text("Unspent shards add +2% earnings each.", style = DS.Typo.caption, color = DS.secondary)
                }
                if (tag != null) ShopTag(tag.uppercase(), solid(color), Color.White)
            },
            trailing = { ShopPriceButton(app.priceLabel(id), color, enabled = app.canBuy(id)) { app.buy(id) } },
        )
    }
}

/** v3.1 Time Warp (8h / 24h at the full rate) + v3.4 free 30-minute warp once a day. */
@Composable
private fun TimeWarpCard(markSeen: (String) -> Unit) {
    val app = LocalApp.current
    engineTick()
    Seen("timewarp", markSeen)
    val engine = app.engine
    DSCard {
        CardHeader(Icons.Filled.Update, ShopColors.mint, "Time Warp",
            "Get hours of production instantly, at your full rate. Grows with you.")

        val available = engine.freeWarpAvailable()
        val freeAmount = engine.timeWarpAmount(GameEngine.freeWarpHours)
        ShopActionButton(
            title = if (!available) "Claimed today" else (if (app.ads.rewardedReady) "Watch Ad · Free" else "Loading…"),
            subtitle = when {
                !available -> "Your free warp is back tomorrow"
                freeAmount > 0 -> "30 min · +${Formatter.short(freeAmount)} ✦, once a day"
                else -> "Buy a generator first"
            },
            color = ShopColors.green, disabled = !available || freeAmount <= 0, modifier = Modifier.fillMaxWidth(),
        ) { app.watchAd("free_warp") { engine.claimFreeWarp() } }

        val has8 = app.price(ProductId.TIMEWARP_8H) != null
        val has24 = app.price(ProductId.TIMEWARP_24H) != null
        if (has8 || has24) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (has8) TimeWarpButton(ProductId.TIMEWARP_8H, 8.0, ShopColors.mint, Modifier.weight(1f))
                if (has24) TimeWarpButton(ProductId.TIMEWARP_24H, 24.0, ShopColors.teal, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun TimeWarpButton(id: ProductId, hours: Double, color: Color, modifier: Modifier) {
    val app = LocalApp.current
    val price = app.price(id) ?: return
    // Never sell a warp worth nothing: a fresh game waits for its first generator.
    val amount = app.engine.timeWarpAmount(hours)
    ShopActionButton(
        title = price,
        subtitle = if (amount > 0) "${hours.toInt()}h · +${Formatter.short(amount)} ✦" else "Buy a generator first",
        color = color, disabled = app.billing.purchaseInFlight || amount <= 0, modifier = modifier,
    ) { app.buy(id) }   // AppModel.onConsumable applies the warp
}

// endregion
