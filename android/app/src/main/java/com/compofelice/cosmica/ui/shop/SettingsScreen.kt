package com.compofelice.cosmica.ui.shop

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.compofelice.cosmica.BuildConfig
import com.compofelice.cosmica.LocalApp
import com.compofelice.cosmica.game.Formatter
import com.compofelice.cosmica.game.model.GameState
import com.compofelice.cosmica.game.model.OrbSkin
import com.compofelice.cosmica.game.model.Rgb
import com.compofelice.cosmica.store.ProductId
import com.compofelice.cosmica.ui.design.DS
import com.compofelice.cosmica.ui.design.DSCard
import com.compofelice.cosmica.ui.design.DSLayer
import com.compofelice.cosmica.ui.design.DSLayerBackground
import com.compofelice.cosmica.ui.design.DSStatRow

/**
 * Port of iOS `SettingsView`. Dropped on Android: Game Center, iCloud save restore, notifications, sound,
 * StudioShelf and developer tools. Privacy Policy / Terms open the web pages in the browser.
 */
@Composable
fun SettingsScreen() {
    val app = LocalApp.current
    engineTick()
    val engine = app.engine
    val s = engine.state
    val e = app.billing.entitlements
    val context = LocalContext.current
    var showResetConfirm by remember { mutableStateOf(false) }
    var showThanks by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        DSLayerBackground(DSLayer.CORE)
        LazyColumn(
            Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item("title") {
                Text("Settings", style = DS.Typo.hero, color = Color.White,
                    modifier = Modifier.padding(horizontal = DS.gutter).padding(top = DS.Space.m))
            }

            if (s.hasAbsoluteAscended) {
                item("absolute") {
                    DSCard(DSLayer.OMNIVERSE, highlighted = true) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(Icons.Filled.AllInclusive, contentDescription = null, tint = Color(1.0f, 0.72f, 0.20f),
                                modifier = Modifier.size(30.dp))
                            Column {
                                Text("Absolute Observer", style = DS.Typo.headline, color = Color.White)
                                Text("You reached the end of the ladder.", style = DS.Typo.caption, color = DS.secondary)
                            }
                        }
                    }
                }
            }

            item("stats") {
                engineTick()
                val st = engine.state
                SettingsSection("Stats") {
                    DSStatRow("Stardust", Formatter.short(st.stardust) + " ✦")
                    DSStatRow("Lifetime Stardust", Formatter.short(st.lifetimeStardust) + " ✦")
                    DSStatRow("Cosmic Shards", Formatter.short(st.cosmicShards) + " ◈")
                    DSStatRow("Prestiges", "${st.prestigeCount}")
                    DSStatRow("Total Taps", "${st.totalTaps}")
                    DSStatRow("Current Tier", st.currentTier.title)
                    DSStatRow("Earnings / sec", Formatter.short(st.stardustPerSecond) + " ✦/s")
                    if (st.multiverseCount > 0) {
                        DSStatRow("Void Sparks", Formatter.count(st.voidSparks))
                        DSStatRow("Multiverses Collapsed", "${st.multiverseCount}")
                    }
                }
            }

            item("purchases") {
                engineTick()
                val automation = engine.automation
                SettingsSection("Purchases") {
                    StatusRow("Remove Ads", if (e.removeAds) "Owned" else "Not owned", if (e.removeAds) ShopColors.green else DS.secondary)
                    val (autoLabel, autoColor) = when {
                        e.automation -> "Owned" to ShopColors.green
                        automation.trialActive -> "Trial · ${Formatter.duration(automation.trialRemaining)} left" to ShopColors.orange
                        else -> "Not owned" to DS.secondary
                    }
                    StatusRow("Automation Core", autoLabel, autoColor)
                    StatusRow("Stardust Doubler", if (e.doubler) "Owned · ×2 forever" else "Not owned",
                        if (e.doubler) ShopColors.green else DS.secondary)
                    if (e.premium) StatusRow("Singularity orb", "Owned", ShopColors.green)
                    LinkRow("Restore Purchases") { app.restorePurchases() }
                }
            }

            // v3.0 Phase 4 — only while automation is active (owned or trial).
            if (engine.automation.isActive) {
                item("automation") {
                    engineTick()
                    SettingsSection("Automation") {
                        ToggleRow("Auto-buy Cosmic Tree", engine.state.autoBuyCosmicTreeEnabled) { engine.setAutoBuyCosmicTree(it) }
                        Text(
                            "After each Big Bang, spends banked ◈ Cosmic Shards on the cheapest available Cosmic Tree node. " +
                                "Skips the Autonomy branch. Stops before dipping below 100 shards so you can still hoard for a targeted purchase.",
                            style = DS.Typo.caption, color = DS.secondary,
                        )
                    }
                }
            }

            // v1.2 tip jar: hidden until Play has loaded the tips, so there are never dead buttons.
            val tips = ProductId.tips.filter { app.price(it) != null }
                .sortedBy { app.billing.priceMicros(it) ?: Long.MAX_VALUE }
            if (tips.isNotEmpty()) {
                item("tips") {
                    SettingsSection("Leave a tip") {
                        Text("Cosmica is free. If it's earned a spot in your day, a tip helps keep it going — no pressure.",
                            style = DS.Typo.caption, color = DS.secondary)
                        TipRow(tips, labels = listOf("Small tip", "Medium tip", "Generous tip")) { showThanks = true }
                    }
                }
            }

            item("orb") { OrbSection() }

            item("support") {
                SettingsSection("Support Cosmica") {
                    IconLinkRow(Icons.Filled.Star, ShopColors.yellow, "Rate Cosmica") { rateApp(context) }
                    IconLinkRow(Icons.Filled.Share, ShopColors.purple, "Share Cosmica") { shareApp(context) }
                    IconLinkRow(Icons.Filled.Email, ShopColors.blue, "Contact support") { contactSupport(context) }
                }
            }

            item("legal") {
                SettingsSection("Legal") {
                    LinkRow("Privacy Policy", external = true) { openUrl(context, Links.PRIVACY) }
                    // v3.1.2 — required where GDPR-style rules apply: reopen the ad consent form.
                    if (app.ads.privacyOptionsRequired) {
                        LinkRow("Privacy choices") { app.activity?.let { app.ads.showPrivacyOptions(it) } }
                    }
                    LinkRow("Terms of Service", external = true) { openUrl(context, Links.TERMS) }
                    // v3.4 — the anonymous Shop counts described in the Privacy Policy.
                    var statsOn by remember { mutableStateOf(app.shopStats.enabled) }
                    ToggleRow("Share anonymous Shop stats", statsOn) { on ->
                        statsOn = on
                        app.shopStats.enabled = on
                        if (!on) app.shopStats.clear()
                    }
                }
            }

            item("about") {
                SettingsSection("About") {
                    DSStatRow("Version", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                    DSStatRow("Developer", "After Hours Dev Studio")
                }
            }

            item("danger") {
                SettingsSection("Danger Zone") {
                    LinkRow("Reset Game", color = ShopColors.red) { showResetConfirm = true }
                }
            }
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset all progress?") },
            text = { Text("This wipes your progress on this device. It can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    showResetConfirm = false
                    engine.state = GameState()
                    engine.save()
                }) { Text("Reset Everything", color = ShopColors.red) }
            },
            dismissButton = { TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") } },
        )
    }

    if (showThanks) {
        AlertDialog(
            onDismissRequest = { showThanks = false },
            title = { Text("Thank you! 🙏") },
            text = { Text("Your tip genuinely helps keep Cosmica free and shipping updates. It means a lot.") },
            confirmButton = { TextButton(onClick = { showThanks = false }) { Text("You're welcome") } },
        )
    }
}

// region Rows

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title.uppercase(), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = DS.secondary,
            modifier = Modifier.padding(horizontal = DS.gutter + 4.dp))
        DSCard { content() }
    }
}

@Composable
private fun StatusRow(label: String, value: String, color: Color) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = DS.Typo.body, color = Color.White)
        Spacer(Modifier.weight(1f))
        Text(value, style = DS.Typo.number, color = color)
    }
}

@Composable
private fun LinkRow(label: String, color: Color = DSLayer.CORE.accent, external: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 40.dp).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = DS.Typo.body, color = color)
        Spacer(Modifier.weight(1f))
        if (external) {
            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = DS.tertiary, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun IconLinkRow(icon: ImageVector, tint: Color, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 40.dp).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Text(label, style = DS.Typo.body, color = Color.White, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = DS.tertiary, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = DS.Typo.body, color = Color.White, modifier = Modifier.weight(1f))
        Switch(
            checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = ShopColors.purple, checkedThumbColor = Color.White),
        )
    }
}

/** Three tip buttons (Settings tip jar and the tip reminder). [onTipped] runs after a completed tip. */
@Composable
internal fun TipRow(tips: List<ProductId>, labels: List<String>, onTipped: () -> Unit) {
    val app = LocalApp.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        tips.forEachIndexed { idx, id ->
            val price = app.price(id) ?: LOADING_PRICE
            val enabled = app.canBuy(id)
            Column(
                Modifier
                    .weight(1f)
                    .alpha(if (enabled) 1f else 0.5f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = 0.10f))
                    .clickable(enabled = enabled) {
                        app.buy(id) { ok ->
                            if (ok) {
                                TipReminder.markTipped(app.prefs)
                                onTipped()
                            }
                        }
                    }
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(labels[minOf(idx, labels.size - 1)], fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = DS.secondary)
                Text(price, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}

// endregion

// region Tap orb (v3.2)

internal fun Rgb.toColor(alpha: Float = 1f): Color = Color(red.toFloat(), green.toFloat(), blue.toFloat(), alpha)

@Composable
private fun OrbSection() {
    val app = LocalApp.current
    engineTick()
    val e = app.billing.entitlements
    var picked by remember { mutableStateOf(app.prefs.getString(OrbSkin.storageKey) ?: "") }
    val legacyGolden = app.prefs.getString(OrbSkin.legacyGoldenKey)?.toBooleanStrictOrNull() ?: true
    val state = app.engine.state
    val current = OrbSkin.resolve(picked, legacyGolden, state, e.supporter, e.premium)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SettingsSection("Tap Orb") {
            OrbSkin.entries.forEach { skin ->
                val unlocked = skin.isUnlocked(state, e.supporter, e.premium)
                val selected = skin == current
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                        .clickable(enabled = unlocked) {
                            picked = skin.rawValue
                            app.prefs.putString(OrbSkin.storageKey, skin.rawValue)
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val core = (skin.core ?: state.currentTier.color).toColor()
                    val accent = skin.accent.toColor(0.35f)
                    Canvas(Modifier.size(26.dp).alpha(if (unlocked) 1f else 0.35f)) {
                        drawCircle(Brush.radialGradient(listOf(core, accent), center = center, radius = size.minDimension / 2f))
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(skin.title, style = DS.Typo.body, color = if (unlocked) Color.White else DS.secondary)
                        if (!unlocked || skin == OrbSkin.tier) {
                            Text(skin.requirement, style = DS.Typo.caption, color = DS.secondary)
                        }
                    }
                    if (selected) {
                        Icon(Icons.Filled.Check, contentDescription = "Selected", tint = ShopColors.purple, modifier = Modifier.size(20.dp))
                    } else if (!unlocked) {
                        Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = DS.secondary, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
        Text("Earn new orbs by reaching Absolute, collapsing cosmoi and completing weekly challenges.",
            style = DS.Typo.caption, color = DS.secondary, modifier = Modifier.padding(horizontal = DS.gutter + 4.dp))
    }
}

// endregion

// region Intents

private fun rateApp(context: Context) {
    if (!openUrl(context, Links.MARKET)) openUrl(context, Links.PLAY_WEB)
}

private fun shareApp(context: Context) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, Links.PLAY_WEB)
    }
    try {
        context.startActivity(Intent.createChooser(send, "Share Cosmica").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
        // nothing can share; ignore
    }
}

private fun contactSupport(context: Context) {
    val mail = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${Links.SUPPORT_EMAIL}")).apply {
        putExtra(Intent.EXTRA_SUBJECT, "Cosmica (Android ${BuildConfig.VERSION_NAME})")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(mail)
    } catch (e: Exception) {
        // no mail app; ignore
    }
}

// endregion
