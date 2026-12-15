package com.compofelice.cosmica.ui.prestige

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Flare
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.compofelice.cosmica.AppModel
import com.compofelice.cosmica.LocalApp
import com.compofelice.cosmica.game.Big
import com.compofelice.cosmica.game.Formatter
import com.compofelice.cosmica.game.GameClock
import com.compofelice.cosmica.game.Progress
import com.compofelice.cosmica.game.engine.CosmosCalculator
import com.compofelice.cosmica.game.engine.PrestigeCalculator
import com.compofelice.cosmica.game.model.AchievementCatalog
import com.compofelice.cosmica.game.model.GameState
import com.compofelice.cosmica.game.model.Tier
import com.compofelice.cosmica.game.model.WondersCatalog
import com.compofelice.cosmica.store.ProductId
import com.compofelice.cosmica.ui.design.DS
import com.compofelice.cosmica.ui.design.DSLayer
import com.compofelice.cosmica.ui.design.DSLinkRow
import com.compofelice.cosmica.ui.design.dsCard
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Pages inside the Big Bang tab (iOS NavigationStack destinations). */
private enum class PrestigeRoute { TREE, ACHIEVEMENTS, WONDERS, TRUE_COSMOS, MULTIVERSE, OMNIVERSE, RIFTS }

/**
 * Port of `BigBangView` — the Big Bang tab hub. Navigation inside the tab is a tiny saveable back stack
 * (route names joined by ","), with the system back gesture popping it.
 */
@Composable
fun BigBangScreen(onOpenShop: () -> Unit) {
    var stackText by rememberSaveable { mutableStateOf("") }
    val stack: List<PrestigeRoute> =
        if (stackText.isEmpty()) emptyList()
        else stackText.split(",").mapNotNull { n -> PrestigeRoute.entries.firstOrNull { it.name == n } }

    val push: (PrestigeRoute) -> Unit = { r -> stackText = (stack + r).joinToString(",") { it.name } }
    val pop: () -> Unit = { stackText = stack.dropLast(1).joinToString(",") { it.name } }

    BackHandler(enabled = stack.isNotEmpty()) { pop() }

    when (stack.lastOrNull()) {
        null -> BigBangHub(onOpenShop = onOpenShop, open = push)
        PrestigeRoute.TREE -> CosmicTreeScreen(onBack = pop)
        PrestigeRoute.ACHIEVEMENTS -> AchievementsScreen(onBack = pop)
        PrestigeRoute.WONDERS -> WondersScreen(onBack = pop)
        PrestigeRoute.TRUE_COSMOS -> TrueCosmosScreen(onBack = pop, onOpenMultiverse = { push(PrestigeRoute.MULTIVERSE) })
        PrestigeRoute.MULTIVERSE -> MultiverseScreen(onBack = pop)
        PrestigeRoute.OMNIVERSE -> OmniverseScreen(onBack = pop, onOpenRifts = { push(PrestigeRoute.RIFTS) })
        PrestigeRoute.RIFTS -> RiftsScreen(onBack = pop)
    }
}

/** v3.0 Phase 3 / v3.1 — Auto-Big-Bang threshold options. */
private val autoBangThresholdOptions: List<Double> =
    listOf(10.0, 100.0, 1_000.0, 10_000.0, 100_000.0, 1e6, 1e8, 1e10, 1e12, 1e14, 1e16, 1e18)

@Composable
private fun BigBangHub(onOpenShop: () -> Unit, open: (PrestigeRoute) -> Unit) {
    val app = LocalApp.current
    val engine = rememberEngine()
    val state = engine.state
    var showConfirm by remember { mutableStateOf(false) }
    var collapse by remember { mutableStateOf(false) }

    val bgScale by animateFloatAsState(if (collapse) 0.1f else 1f, tween(1500, easing = FastOutLinearInEasing), label = "bgScale")

    PrestigePage(
        title = "Big Bang",
        onBack = null,
        largeTitle = true,
        background = {
            Canvas(Modifier.fillMaxSize()) {
                drawRect(Color.Black)
                val r = (380.dp.toPx() * bgScale).coerceAtLeast(1f)
                drawCircle(
                    Brush.radialGradient(listOf(IOS.purple.copy(alpha = 0.5f), Color.Transparent), center = center, radius = r),
                    radius = r, center = center, alpha = bgScale.coerceIn(0f, 1f),
                )
            }
        },
    ) {
        HubCurrencyBar()
        PrestigeOrb(collapse)
        StatsCard()
        TierCard()
        DSLinkRow(
            layer = DSLayer.BIG_BANG, icon = sfIcon("circle.hexagongrid.fill"), title = "Cosmic Tree",
            subtitle = "Spend ${Formatter.short(state.cosmicShards)} ◈ on permanent upgrades",
        ) { open(PrestigeRoute.TREE) }
        // WeeklyChallengeCard sits here on iOS; it belongs to another screen set and is not part of this package.
        DSLinkRow(
            layer = DSLayer.CORE, icon = sfIcon("rosette"), title = "Achievements",
            subtitle = "${state.unlockedAchievementIds.size} / ${AchievementCatalog.all.size} unlocked  ·  ×${Formatter.fixed(state.achievementMultiplier, 3)} permanent",
        ) { open(PrestigeRoute.ACHIEVEMENTS) }
        if (state.hasAbsoluteAscended) {
            DSLinkRow(
                layer = DSLayer.COSMOS, icon = sfIcon("infinity.circle.fill"), title = "True Cosmos",
                subtitle = if (state.cosmosCount > 0)
                    "${state.cosmosCount} cosmos collapsed  ·  ${Formatter.multiplier(state.realityFragmentMultiplier)} permanent"
                else "Collapse the universe for permanent Reality Fragments",
                badge = if (engine.canTrueCosmos) "+${Formatter.count(engine.availableFragments)}" else null,
            ) { open(PrestigeRoute.TRUE_COSMOS) }
        } else if (state.prestigeCount >= 1) {
            // v3.0.4 — before Absolute, show the layer as a goal instead of hiding it.
            TrueCosmosLockedCard()
        }
        if (state.cosmosCount >= 1) {
            DSLinkRow(
                layer = DSLayer.COSMOS, icon = sfIcon("building.columns.fill"), title = "Cosmic Wonders",
                subtitle = "${state.builtWonderIds.size} / ${WondersCatalog.all.size} built  ·  permanent across every reset",
            ) { open(PrestigeRoute.WONDERS) }
        }
        if (engine.multiverseUnlocked || state.multiverseCount > 0) {
            DSLinkRow(
                layer = DSLayer.MULTIVERSE, icon = sfIcon("circle.circle.fill"), title = "Multiverse",
                subtitle = "${Formatter.count(state.voidSparks)} Void Sparks  ·  ${Formatter.multiplier(state.voidSparkMultiplier)} permanent",
                badge = if (engine.canCollapseMultiverse) "+${Formatter.count(engine.availableSparks)}" else null,
            ) { open(PrestigeRoute.MULTIVERSE) }
        }
        if (engine.omniverseUnlocked) {
            DSLinkRow(
                layer = DSLayer.OMNIVERSE, icon = sfIcon("circle.hexagonpath.fill"), title = "Omniverse",
                subtitle = "${echoesText(state.echoes)}  ·  ${Formatter.multiplier(state.echoMultiplier)} everything",
                badge = if (engine.canCollapseOmniverse) "+${Formatter.count(engine.availableEchoes)}" else null,
            ) { open(PrestigeRoute.OMNIVERSE) }
        }
        if (engine.automation.isActive) {
            AutoBigBangCard()
        }
        if (engine.canPrestige) {
            GlowButton(
                text = "Big Bang — claim ${Formatter.short(engine.availableShards)} ◈",
                brush = Brush.horizontalGradient(listOf(IOS.purple, IOS.indigo)),
            ) { showConfirm = true }
        } else {
            Column(Modifier.dsCard(DSLayer.BIG_BANG), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "Reach ${Formatter.short(engine.bigBangUnlockAt)} ✦ lifetime to unlock Big Bang",
                    style = PT.subheadline, color = DS.secondary, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (showConfirm) {
        ConfirmDialog(
            title = "Reset the universe?",
            // Tier is earned per run, so it resets too (App Store review, Sep 19).
            message = "Resets generators, stardust and your tier. Cosmic Shards, Cosmic Tree upgrades and achievements are kept.",
            confirmText = "Big Bang (${Formatter.short(engine.availableShards)} ◈)",
            onConfirm = { triggerBigBang(app, { collapse = it }, onOpenShop) },
            onDismiss = { showConfirm = false },
        )
    }
}

/**
 * The manual Big Bang: 1.5 s collapse animation, then the reset. Afterwards either the boost nudge
 * (3rd / 7th / 15th prestige, eligible, no boost running) or the interstitial — never both, as on iOS.
 * The review ask after a manual Big Bang is made by AppModel's `onBigBang` hook, so it is not repeated here.
 * Runs on the app scope so leaving the tab mid-animation still completes the Big Bang.
 */
private fun triggerBigBang(app: AppModel, setCollapse: (Boolean) -> Unit, onOpenShop: () -> Unit) {
    setCollapse(true)
    app.scope.launch {
        delay(1500)
        val engine = app.engine
        engine.bigBang()
        setCollapse(false)
        val noActiveBoost = engine.state.boostMultiplier <= 1.0   // v4.0.3 — ad or paid
        val isBoostNudgePrestige = engine.state.prestigeCount in listOf(3, 7, 15) &&
            BoostNudge.eligible(app) && noActiveBoost
        if (isBoostNudgePrestige) {
            delay(2000)
            BoostNudge.recordShown(app)
            // iOS presents BoostNudgeSheet here; on Android the nudge opens the Shop (where the boost lives).
            onOpenShop()
        } else if (!engine.removeAdsOwned) {
            delay(2500)
            app.afterManualBigBang()
        }
    }
}

/** iOS `IAPManager.boostNudgeEligible` / `recordBoostNudgeShown` (same storage key, 7-day spacing). */
private object BoostNudge {
    private const val KEY = "cosmica.boost.nudge.lastShownAt"
    private const val BETWEEN_DAYS = 7.0

    fun eligible(app: AppModel): Boolean {
        if (app.engine.removeAdsOwned) return false
        if (app.price(ProductId.BOOST_24H) == null) return false
        val now = GameClock.now() / 1000.0
        val last = app.prefs.getString(KEY)?.toDoubleOrNull() ?: 0.0
        return last == 0.0 || now - last >= BETWEEN_DAYS * 86_400
    }

    fun recordShown(app: AppModel) {
        app.prefs.putString(KEY, (GameClock.now() / 1000.0).toString())
    }
}

/** "1 Echo", "42 Echoes" (iOS `OmniverseView.echoes`). */
internal fun echoesText(n: Big): String = "${Formatter.count(n)} ${if (n.compareTo(1) == 0) "Echo" else "Echoes"}"

// region Hub sections

/** Compact port of the iOS `CurrencyBar` header (Stardust hero, rate pill, shards chip, boost badge). */
@Composable
private fun HubCurrencyBar() {
    val engine = rememberEngine()
    val state = engine.state
    val tierColor = state.currentTier.color.toColor()
    Column(
        Modifier.fillMaxWidth().background(ThinMaterial).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = tierColor)
            Text(
                Formatter.short(state.stardust), fontSize = 30.sp, fontWeight = FontWeight.Black, color = Color.White,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
            )
            Text("✦", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.65f))
            Spacer(Modifier.weight(1f))
            Row(
                Modifier.clip(CircleShape).background(IOS.cyan.copy(alpha = 0.14f)).padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(Icons.Filled.Diamond, contentDescription = null, tint = IOS.cyan, modifier = Modifier.size(12.dp))
                Text(Formatter.short(state.cosmicShards), style = PT.subheadlineBold, color = Color.White, maxLines = 1)
                Text("◈", style = PT.caption2, color = DS.secondary)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(IOS.green.copy(alpha = 0.14f))
                    .border(1.dp, IOS.green.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(IOS.green))
                Text("+${Formatter.rate(state.stardustPerSecond)}", fontSize = 18.sp, fontWeight = FontWeight.Black, color = IOS.green)
                Text("/sec", style = PT.subheadlineBold, color = IOS.green.copy(alpha = 0.75f))
            }
            if (state.boostMultiplier > 1.0) {
                Row(
                    Modifier.clip(CircleShape).background(IOS.orange.copy(alpha = 0.14f)).padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Filled.Bolt, contentDescription = null, tint = IOS.orange, modifier = Modifier.size(12.dp))
                    Text("${GameState.boostText(state.boostMultiplier)} BOOST", style = PT.caption2.copy(fontWeight = FontWeight.Bold), color = IOS.orange)
                }
            }
        }
    }
}

@Composable
private fun PrestigeOrb(collapse: Boolean) {
    val scale by animateFloatAsState(if (collapse) 0.05f else 1f, tween(1400, easing = FastOutLinearInEasing), label = "orb")
    val iconAlpha by animateFloatAsState(if (collapse) 0f else 1f, tween(600), label = "orbIcon")
    Box(Modifier.padding(top = 16.dp).size(200.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(200.dp)
                .scale(scale)
                .shadow(30.dp, CircleShape, ambientColor = IOS.purple, spotColor = IOS.purple)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(IOS.purple, IOS.indigo, Color.Black))),
        )
        Icon(
            Icons.Filled.AutoAwesome, contentDescription = null, tint = Color.White,
            modifier = Modifier.size(56.dp).alpha(iconAlpha),
        )
    }
}

@Composable
private fun StatsCard() {
    val engine = rememberEngine()
    val state = engine.state
    val lifetime = state.lifetimeStardust
    val floor = engine.bigBangUnlockAt
    val progress = PrestigeCalculator.progressToNextShard(lifetime, floor)
    Column(Modifier.dsCard(DSLayer.BIG_BANG), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Prestige Reward", style = PT.headline, color = Color.White)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("If you Big Bang now", style = PT.subheadline, color = DS.secondary)
            Spacer(Modifier.weight(1f).width(8.dp))
            Text(
                "+${Formatter.short(engine.availableShards)} ◈", style = PT.title2Bold, color = IOS.cyan,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        if (engine.kindlingActive) {
            IconLabel(
                Icons.Filled.Whatshot,
                "Kindling: Big Bangs pay ×3 until you've earned ${Formatter.short(PrestigeCalculator.kindlingCap)} ◈ (${Formatter.short(state.lifetimeCosmicShards)} so far)",
                IOS.orange,
            )
        }
        PBar(progress, IOS.cyan)
        Row {
            Text(if (engine.canPrestige) "Next shard:" else "Big Bang unlocks at:", style = PT.caption, color = DS.secondary)
            Spacer(Modifier.weight(1f))
            Text(
                Formatter.short(PrestigeCalculator.nextShardThreshold(lifetime, floor)) + " ✦ lifetime",
                style = PT.caption, color = DS.secondary,
            )
        }
    }
}

@Composable
private fun TierCard() {
    val engine = rememberEngine()
    val state = engine.state
    val tier = state.currentTier
    val tierColor = tier.color.toColor()
    Column(Modifier.dsCard(DSLayer.BIG_BANG), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Current Tier", style = PT.headline, color = Color.White)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(44.dp), contentAlignment = Alignment.Center) {
                Icon(sfIcon(tier.symbol), contentDescription = null, tint = tierColor, modifier = Modifier.size(30.dp))
            }
            Spacer(Modifier.width(8.dp))
            Column {
                Text(tier.title, style = PT.title3Bold, color = Color.White)
                Text("×${Formatter.fixed(tier.multiplier, 2)} permanent earnings", style = PT.caption, color = DS.secondary)
            }
        }
        val next = tier.next()
        if (next != null) {
            // v3.1 — progress in powers of ten (tiers are ~1000× apart).
            PBar(Progress.logProgress(state.lifetimeStardust, tier.threshold, next.threshold), tierColor)
            // S-01 (PrimeTestLab): the numbers right under the bar, "522 of 100K ✦".
            Text(
                "${Formatter.short(state.lifetimeStardust)} of ${Formatter.short(next.threshold)} ✦",
                style = PT.subheadlineBold, color = Color.White,
            )
            Text("Next: ${next.title} at ${Formatter.short(next.threshold)} ✦ lifetime", style = PT.caption, color = DS.secondary)
            Text("Counts Stardust earned this run. Tier progress resets on Big Bang.", style = PT.caption2, color = DS.secondary)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    Icons.Filled.AllInclusive, contentDescription = null, tint = Color.White,
                    modifier = Modifier.size(14.dp).gradientTint(Brush.horizontalGradient(listOf(IOS.magenta, IOS.aqua, IOS.amber))),
                )
                Text(
                    if (state.hasAbsoluteAscended) "Absolute Observer — the ladder is complete." else "Maximum tier reached.",
                    style = PT.caption, color = tierColor,
                )
            }
        }
    }
}

/** v3.0.4 — locked preview of True Cosmos until the first Absolute. */
@Composable
private fun TrueCosmosLockedCard() {
    val engine = rememberEngine()
    val tier = engine.state.currentTier
    val tierCount = Tier.entries.size
    Column(Modifier.dsCard(DSLayer.BIG_BANG), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = DS.secondary, modifier = Modifier.size(18.dp))
            Text("True Cosmos", style = PT.headline, color = Color.White)
            Spacer(Modifier.weight(1f))
            Text(
                "LOCKED", style = PT.caption2.copy(fontWeight = FontWeight.Bold), color = DS.secondary,
                modifier = Modifier.clip(CircleShape).background(Color.White.copy(alpha = 0.1f)).padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
        Text(
            "The second prestige layer. Unlocks at the ${Tier.absolute.title} tier: ${Formatter.short(Tier.absolute.threshold)} ✦ lifetime in a single run.",
            style = PT.caption, color = DS.secondary,
        )
        PBar(tier.rawValue.toDouble() / (tierCount - 1).toDouble(), tier.color.toColor())
        Text(
            "You're at ${tier.title}, tier ${tier.rawValue + 1} of $tierCount. Then hold ${Formatter.short(CosmosCalculator.firstCosmosThreshold)} ◈ unspent to collapse the universe for Reality Fragments.",
            style = PT.caption2, color = DS.secondary,
        )
    }
}

/** v3.0 Phase 3 — Auto-Big-Bang panel, visible while Automation Core (or its trial) is active. */
@Composable
private fun AutoBigBangCard() {
    val engine = rememberEngine()
    val state = engine.state
    val enabled = state.autoBigBangEnabled
    val threshold = state.autoBigBangThreshold
    var menuOpen by remember { mutableStateOf(false) }
    val switchColors = SwitchDefaults.colors(checkedTrackColor = IOS.orange, checkedThumbColor = Color.White)

    Column(Modifier.dsCard(DSLayer.BIG_BANG), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.Flare, contentDescription = null, tint = IOS.orange)
            Text("Auto-Big-Bang", style = PT.headline, color = Color.White)
            Spacer(Modifier.weight(1f))
            Switch(checked = enabled, onCheckedChange = { engine.setAutoBigBangEnabled(it) }, colors = switchColors)
        }
        if (enabled) {
            Box {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .clickable { menuOpen = true }
                        .padding(vertical = 8.dp, horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("Fire when Big Bang grants", style = PT.subheadline, color = DS.secondary, modifier = Modifier.weight(1f))
                    Text("≥ ${Formatter.short(threshold)} ◈", style = PT.subheadlineBold, color = IOS.cyan)
                    Icon(Icons.Filled.UnfoldMore, contentDescription = null, tint = DS.secondary, modifier = Modifier.size(14.dp))
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    autoBangThresholdOptions.forEach { t ->
                        DropdownMenuItem(
                            text = { Text("${Formatter.short(t)} ◈") },
                            trailingIcon = if (Big(t) == threshold) {
                                { Icon(Icons.Filled.Check, contentDescription = "Selected") }
                            } else null,
                            onClick = {
                                engine.setAutoBigBangThreshold(Big(t))
                                menuOpen = false
                            },
                        )
                    }
                }
            }
            // v3.1 — only meaningful before the first Absolute.
            if (!state.hasAbsoluteAscended) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Hold until Absolute", style = PT.subheadline, color = Color.White)
                        Text(
                            "Pauses auto-Big-Bang so one run can reach the Absolute tier and unlock True Cosmos. Turns itself off after.",
                            style = PT.caption2, color = DS.secondary,
                        )
                    }
                    Switch(
                        checked = state.autoBigBangHoldForAbsolute,
                        onCheckedChange = { engine.setAutoBigBangHoldForAbsolute(it) },
                        colors = switchColors,
                    )
                }
            }
            Text(autoBangStatusText(engine.state, engine.availableShards), style = PT.caption, color = DS.secondary)
        } else {
            Text("Off — Big Bang stays a manual action.", style = PT.caption, color = DS.secondary)
        }
    }
}

/** Live status line under the threshold picker: waiting, ready, or recently fired. */
private fun autoBangStatusText(state: GameState, available: Big): String {
    val threshold = state.autoBigBangThreshold
    if (state.autoBigBangHoldForAbsolute && !state.hasAbsoluteAscended) {
        return "Holding for Absolute. This run: ${Formatter.short(state.lifetimeStardust)} of ${Formatter.short(Tier.absolute.threshold)} ✦."
    }
    if (available >= threshold) return "Ready — firing on the next tick."
    val last = state.lastAutoBangAt
    if (last != null) {
        val elapsed = (GameClock.now() - last) / 1000.0
        if (elapsed < 3600) {
            return "Last auto-fire: ${Formatter.duration(elapsed)} ago. Waiting for ${Formatter.short(threshold - available)} more ◈."
        }
    }
    return "Waiting for ${Formatter.short(threshold - available)} more ◈."
}

// endregion
