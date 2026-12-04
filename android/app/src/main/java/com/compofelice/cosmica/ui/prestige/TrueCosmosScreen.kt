package com.compofelice.cosmica.ui.prestige

import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.compofelice.cosmica.LocalApp
import com.compofelice.cosmica.game.Formatter
import com.compofelice.cosmica.game.engine.CosmosCalculator
import com.compofelice.cosmica.game.engine.MultiverseCalculator
import com.compofelice.cosmica.ui.design.DS
import com.compofelice.cosmica.ui.design.DSLayer
import com.compofelice.cosmica.ui.design.DSLayerBackground
import com.compofelice.cosmica.ui.design.dsCard
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max

private val PinkCyan = Brush.horizontalGradient(listOf(IOS.magenta, IOS.aqua))
private val Iridescent = listOf(IOS.magenta, IOS.violet, IOS.aqua, IOS.amber, IOS.magenta)

/**
 * Port of `TrueCosmosView` — the meta-prestige. Trades every shard, tree level, generator and upgrade
 * for permanent Reality Fragments (+5% each, forever).
 */
@Composable
internal fun TrueCosmosScreen(onBack: () -> Unit, onOpenMultiverse: () -> Unit) {
    val app = LocalApp.current
    val engine = rememberEngine()
    val state = engine.state
    var showConfirm by remember { mutableStateOf(false) }
    var collapse by remember { mutableStateOf(false) }

    val spin = rememberInfiniteTransition(label = "cosmos")
    val bgAngle by spin.animateFloat(0f, 360f, infiniteRepeatable(tween(90_000, easing = LinearEasing), RepeatMode.Restart), label = "bgAngle")
    val orbAngle by spin.animateFloat(0f, 360f, infiniteRepeatable(tween(40_000, easing = LinearEasing), RepeatMode.Restart), label = "orbAngle")
    val collapseScale by animateFloatAsState(if (collapse) 0.05f else 1f, tween(1300, easing = FastOutLinearInEasing), label = "cScale")
    val collapseAlpha by animateFloatAsState(if (collapse) 0f else 1f, tween(1300, easing = FastOutLinearInEasing), label = "cAlpha")

    PrestigePage(
        title = "True Cosmos",
        onBack = onBack,
        background = {
            Box(Modifier.fillMaxSize()) {
                DSLayerBackground(DSLayer.COSMOS)
                Canvas(Modifier.fillMaxSize().scale(max(collapseScale, 0.1f)).alpha(collapseAlpha)) {
                    val r = size.maxDimension
                    rotate(bgAngle) {
                        drawCircle(Brush.sweepGradient(Iridescent, center = center), radius = r, center = center, alpha = 0.12f)
                    }
                }
            }
        },
    ) {
        // Orb
        Box(Modifier.size(240.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(
                    Brush.radialGradient(
                        listOf(IOS.magenta.copy(alpha = 0.7f), IOS.violet.copy(alpha = 0.3f), Color.Transparent),
                        center = center, radius = size.minDimension / 2f,
                    ),
                )
            }
            Icon(
                Icons.Filled.AllInclusive, contentDescription = null, tint = Color.White,
                modifier = Modifier
                    .size(110.dp)
                    .scale(collapseScale)
                    .alpha(collapseAlpha)
                    .rotate(orbAngle)
                    .gradientTint(Brush.linearGradient(listOf(IOS.magenta, IOS.aqua, IOS.amber))),
            )
        }

        if (state.hasAbsoluteAscended && state.cosmosCount > 0) CosmosGoalCard()
        FragmentRewardCard()

        // Permanent power
        Column(Modifier.dsCard(DSLayer.COSMOS), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Permanent Power", style = PT.headline, color = Color.White)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(40.dp), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.AllInclusive, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp).gradientTint(PinkCyan))
                }
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(Formatter.multiplier(state.realityFragmentMultiplier), style = PT.title3Bold, color = Color.White)
                    Text("from ${Formatter.count(state.realityFragments)} Reality Fragments", style = PT.caption, color = DS.secondary)
                }
            }
        }

        // Cosmoi collapsed
        val count = state.cosmosCount
        Column(Modifier.dsCard(DSLayer.COSMOS), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Star, contentDescription = null, tint = IOS.orange, modifier = Modifier.size(18.dp))
                Text("Cosmoi Collapsed", style = PT.headline, color = Color.White)
                Spacer(Modifier.weight(1f))
                Text("$count", style = PT.title2Bold, color = Color.White)
            }
            Text(
                when {
                    count == 0 -> "Your first Cosmos awaits."
                    count == 1 -> "Realm-Walker. One universe collapsed and reborn."
                    count < 10 -> "The pattern is becoming clear."
                    else -> "The pattern is you."
                },
                style = PT.caption, color = DS.secondary,
            )
        }

        ResetSummaryCard()

        if (engine.canTrueCosmos) {
            GlowButton(
                text = "Collapse the Cosmos — claim ${Formatter.count(engine.availableFragments)} fragments",
                brush = Brush.horizontalGradient(listOf(IOS.magenta, IOS.violet)),
            ) { showConfirm = true }
        } else {
            Column(
                Modifier.dsCard(DSLayer.COSMOS),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val center = Modifier.fillMaxWidth()
                when {
                    !state.hasAbsoluteAscended ->
                        Text("Reach Absolute Observer to unlock True Cosmos", style = PT.subheadline, color = DS.secondary, textAlign = TextAlign.Center, modifier = center)
                    !engine.cosmosGoalMet -> {
                        Text("Reach this cosmos's goal first: one run to ${Formatter.short(engine.cosmosGoal)} ✦", style = PT.subheadline, color = DS.secondary, textAlign = TextAlign.Center, modifier = center)
                        Text("Best run this cosmos: ${Formatter.short(state.cosmosBestSoFar)} ✦", style = PT.caption, color = DS.secondary, textAlign = TextAlign.Center, modifier = center)
                    }
                    else -> {
                        Text("Need ${Formatter.short(CosmosCalculator.firstCosmosThreshold)} ◈ Cosmic Shards for your first Cosmos", style = PT.subheadline, color = DS.secondary, textAlign = TextAlign.Center, modifier = center)
                        Text("Current: ${Formatter.short(state.cosmicShards)} ◈", style = PT.caption, color = DS.secondary, textAlign = TextAlign.Center, modifier = center)
                    }
                }
            }
        }

        // v3.4 — the third layer, previewed from 5 cosmoi, open at 10.
        if (state.cosmosCount >= 5 || state.multiverseCount > 0) {
            val violet = Color(0.55f, 0.45f, 1.00f)
            Row(
                Modifier.clickable(onClick = onOpenMultiverse).dsCard(DSLayer.COSMOS),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(if (engine.multiverseUnlocked) sfIcon("circle.circle.fill") else Icons.Filled.Lock, contentDescription = null, tint = violet)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Multiverse Collapse", style = PT.headline, color = Color.White)
                    Text(
                        if (engine.multiverseUnlocked) "Trade Reality Fragments for permanent Void Sparks"
                        else "Opens at ${MultiverseCalculator.cosmosRequired} cosmoi (${state.cosmosCount} so far)",
                        style = PT.caption, color = DS.secondary,
                    )
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = DS.secondary)
            }
        }
    }

    if (showConfirm) {
        ConfirmDialog(
            title = "Collapse this cosmos?",
            message = "Trades every Cosmic Shard, every tree level, every generator, and every upgrade for permanent Reality Fragments. Your Absolute Observer title is kept.",
            confirmText = "Collapse (${Formatter.count(engine.availableFragments)} fragments)",
            onConfirm = {
                collapse = true
                // App scope: the collapse completes even if the player leaves the screen mid-animation.
                // The review ask is made by AppModel's onTrueCosmos hook. iOS's first-cosmos tip nudge
                // (IAPManager.pendingTipTrigger) has no Android equivalent yet.
                app.scope.launch {
                    delay(1400)
                    app.engine.trueCosmos()
                    collapse = false
                }
            },
            onDismiss = { showConfirm = false },
        )
    }
}

/** v3.4.1 — each cosmos after the first asks for one big run before it can collapse. */
@Composable
private fun CosmosGoalCard() {
    val engine = rememberEngine()
    val goal = engine.cosmosGoal
    val best = engine.state.cosmosBestSoFar
    val met = engine.cosmosGoalMet
    // Log-scale progress: the goal is orders of magnitude, not a sum.
    val progress: Double =
        if (met || !(best > 1) || !(goal > 1)) (if (met) 1.0 else 0.0)
        else (best.log10Value / goal.log10Value).coerceIn(0.0, 1.0)
    Column(Modifier.dsCard(DSLayer.COSMOS), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Cosmos Goal", style = PT.headline, color = Color.White)
            Spacer(Modifier.weight(1f))
            if (met) IconLabel(Icons.Filled.Verified, "Reached", IOS.green, bold = true)
        }
        Text("One run in this cosmos must reach ${Formatter.short(goal)} ✦ before it can collapse.", style = PT.subheadline, color = DS.secondary)
        PBar(progress, if (met) IOS.green else IOS.aqua)
        Text("Best run this cosmos: ${Formatter.short(best)} ✦", style = PT.caption, color = DS.secondary)
    }
}

@Composable
private fun FragmentRewardCard() {
    val engine = rememberEngine()
    val shards = engine.state.cosmicShards
    Column(Modifier.dsCard(DSLayer.COSMOS), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Reality Fragments", style = PT.headline, color = Color.White)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("If you Cosmos now", style = PT.subheadline, color = DS.secondary)
            Spacer(Modifier.weight(1f))
            Text("+${Formatter.count(engine.availableFragments)}", style = PT.title2Bold, color = Color.White, modifier = Modifier.gradientTint(PinkCyan))
        }
        PBar(CosmosCalculator.progressToNextFragment(shards), IOS.magenta)
        Row {
            Text("Current: ${Formatter.short(shards)} ◈", style = PT.caption, color = DS.secondary)
            Spacer(Modifier.weight(1f))
            Text("Next fragment: ${Formatter.short(CosmosCalculator.nextFragmentThreshold(shards))} ◈", style = PT.caption, color = DS.secondary)
        }
        Text("Each Fragment permanently multiplies earnings by +5%. Fragments never reset.", style = PT.caption2, color = DS.secondary)
    }
}

@Composable
private fun ResetSummaryCard() {
    val engine = rememberEngine()
    val carry = engine.state.voidShardCarryFraction
    Column(Modifier.dsCard(DSLayer.COSMOS), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(sfIcon("arrow.counterclockwise.circle.fill"), contentDescription = null, tint = IOS.red.copy(alpha = 0.75f), modifier = Modifier.size(18.dp))
            Text("What resets", style = PT.subheadlineBold, color = Color.White)
        }
        ResetRow("diamond.fill", "All Cosmic Shards")
        ResetRow("sparkles", "All Stardust and lifetime record")
        ResetRow("wand.and.stars", "All Cosmic Tree levels")
        ResetRow("scope", "All generators and upgrades")
        Row(
            Modifier.fillMaxWidth().padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Filled.Verified, contentDescription = null, tint = IOS.green, modifier = Modifier.size(18.dp))
            Text("What survives", style = PT.subheadlineBold, color = Color.White)
        }
        ResetRow("infinity.circle.fill", "Reality Fragments (+5% each, permanent)")
        if (carry > 0) ResetRow("leaf.circle.fill", "${(carry * 100).toInt()}% of your Cosmic Shards (Null Seed)")
        ResetRow("sparkle", "Absolute Observer title")
        ResetRow("cart.fill", "IAP purchases (Remove Ads, etc.)")
    }
}

@Composable
private fun ResetRow(symbol: String, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.width(22.dp), contentAlignment = Alignment.Center) {
            Icon(sfIcon(symbol), contentDescription = null, tint = DS.secondary, modifier = Modifier.size(16.dp))
        }
        Text(text, style = PT.caption, color = DS.secondary)
    }
}
