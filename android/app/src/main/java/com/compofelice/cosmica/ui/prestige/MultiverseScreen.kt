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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.compofelice.cosmica.LocalApp
import com.compofelice.cosmica.game.Formatter
import com.compofelice.cosmica.game.engine.MultiverseCalculator
import com.compofelice.cosmica.game.model.VoidWonder
import com.compofelice.cosmica.game.model.VoidWonderCatalog
import com.compofelice.cosmica.ui.design.DS
import com.compofelice.cosmica.ui.design.DSLayer
import com.compofelice.cosmica.ui.design.DSLayerBackground
import com.compofelice.cosmica.ui.design.dsCard
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max

private val Violet = Color(0.55f, 0.45f, 1.00f)
private val Ember = Color(1.00f, 0.48f, 0.27f)

/**
 * Port of `MultiverseView` (v3.4) — the third prestige layer. Trades every Reality Fragment, plus
 * everything a True Cosmos resets, for permanent Void Sparks; sparks also buy the Void Wonders.
 */
@Composable
internal fun MultiverseScreen(onBack: () -> Unit) {
    val app = LocalApp.current
    val engine = rememberEngine()
    val state = engine.state
    var showConfirm by remember { mutableStateOf(false) }
    var collapse by remember { mutableStateOf(false) }

    val spin = rememberInfiniteTransition(label = "void")
    val ringAngle by spin.animateFloat(0f, -360f, infiniteRepeatable(tween(60_000, easing = LinearEasing), RepeatMode.Restart), label = "ring")
    val cScale by animateFloatAsState(if (collapse) 0.05f else 1f, tween(1300, easing = FastOutLinearInEasing), label = "mScale")
    val cAlpha by animateFloatAsState(if (collapse) 0f else 1f, tween(1300, easing = FastOutLinearInEasing), label = "mAlpha")

    PrestigePage(
        title = "Multiverse",
        onBack = onBack,
        background = {
            Box(Modifier.fillMaxSize()) {
                DSLayerBackground(DSLayer.MULTIVERSE)
                Canvas(Modifier.fillMaxSize().scale(max(cScale, 0.1f)).alpha(cAlpha)) {
                    val r = 420.dp.toPx()
                    drawCircle(
                        Brush.radialGradient(listOf(Violet.copy(alpha = 0.35f), Ember.copy(alpha = 0.10f), Color.Transparent), center = center, radius = r),
                        radius = r, center = center,
                    )
                }
            }
        },
    ) {
        // Void orb
        Box(Modifier.padding(top = 12.dp).size(230.dp).scale(cScale).alpha(cAlpha), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val outer = size.minDimension / 2f
                drawCircle(
                    Brush.radialGradient(
                        0.0f to Color.Black, 0.14f to Color.Black, 0.6f to Violet.copy(alpha = 0.6f), 1.0f to Color.Transparent,
                        center = center, radius = outer,
                    ),
                    radius = outer,
                )
                val ringR = 65.dp.toPx() - 3.dp.toPx()
                // Glow under the ring.
                drawCircle(Ember.copy(alpha = 0.25f), radius = ringR + 8.dp.toPx(), style = Stroke(14.dp.toPx()))
                rotate(ringAngle) {
                    drawCircle(
                        Brush.sweepGradient(listOf(Ember, Violet, Ember), center = center),
                        radius = ringR, style = Stroke(6.dp.toPx()),
                    )
                }
            }
        }

        SparkRewardCard()

        MvCard {
            Text("Permanent Power", style = PT.headline, color = Color.White)
            MvRow("Stardust", Formatter.multiplier(state.voidSparkMultiplier))
            MvRow("Reality Fragments", Formatter.multiplier(state.voidFragmentMultiplier))
            MvRow("Void Sparks held", Formatter.count(state.voidSparks))
            MvRow("Multiverses collapsed", "${state.multiverseCount}")
        }

        MvCard {
            IconLabel(sfIcon("arrow.counterclockwise.circle.fill"), "What resets", Color.White, fontSize = 15, bold = true)
            Bullet("All Reality Fragments")
            Bullet("Everything a True Cosmos resets: shards, tree, generators, upgrades")
            Box(Modifier.padding(top = 6.dp)) {
                IconLabel(Icons.Filled.Verified, "What survives", Color.White, fontSize = 15, bold = true)
            }
            Bullet("Void Sparks and Void Wonders")
            Bullet("Cosmic Wonders and your cosmos count")
            Bullet("Achievements, challenge stars, Absolute Observer, purchases")
        }

        if (engine.canCollapseMultiverse) {
            GlowButton(
                text = "Collapse the Multiverse — claim ${Formatter.count(engine.availableSparks)} sparks",
                brush = Brush.horizontalGradient(listOf(Violet, Ember)),
            ) { showConfirm = true }
        } else {
            MvCard {
                if (!engine.multiverseUnlocked) {
                    Text(
                        "Collapse ${MultiverseCalculator.cosmosRequired} cosmoi to open the Multiverse (${state.cosmosCount} so far).",
                        style = PT.subheadline, color = DS.secondary,
                    )
                    PBar(
                        minOf(state.cosmosCount, MultiverseCalculator.cosmosRequired).toDouble() / MultiverseCalculator.cosmosRequired.toDouble(),
                        Violet,
                    )
                } else {
                    Text(
                        "Hold ${Formatter.short(MultiverseCalculator.firstFragments)} Reality Fragments to collapse for Void Sparks.",
                        style = PT.subheadline, color = DS.secondary,
                    )
                }
            }
        }

        if (state.multiverseCount > 0) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Void Wonders", style = PT.headline, color = Color.White)
                    Spacer(Modifier.weight(1f))
                    Text("${Formatter.count(state.voidSparks)} sparks", style = PT.caption, color = DS.secondary)
                }
                Text(
                    "Spent sparks stop adding their Stardust bonus. Wonders are permanent.",
                    style = PT.caption2, color = DS.secondary,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                )
                VoidWonderCatalog.all.forEach { w -> VoidWonderRow(w) }
            }
        }
    }

    if (showConfirm) {
        ConfirmDialog(
            title = "Collapse the multiverse?",
            message = "Trades every Reality Fragment, Cosmic Shard, tree level, generator and upgrade for permanent Void Sparks. Wonders, achievements, challenge stars and purchases are kept.",
            confirmText = "Collapse (${Formatter.count(engine.availableSparks)} Void Sparks)",
            onConfirm = {
                collapse = true
                app.scope.launch {
                    delay(1400)
                    app.engine.multiverseCollapse()
                    collapse = false
                }
            },
            onDismiss = { showConfirm = false },
        )
    }
}

@Composable
private fun SparkRewardCard() {
    val engine = rememberEngine()
    val f = engine.state.realityFragments
    MvCard {
        Text("Void Sparks", style = PT.headline, color = Color.White)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("If you collapse now", style = PT.subheadline, color = DS.secondary)
            Spacer(Modifier.weight(1f))
            Text(
                "+${Formatter.count(engine.availableSparks)}", style = PT.title2Bold, color = Color.White,
                modifier = Modifier.gradientTint(Brush.horizontalGradient(listOf(Violet, Ember))),
            )
        }
        PBar(MultiverseCalculator.progressToNextSpark(f), Violet)
        Row {
            Text("Fragments: ${Formatter.short(f)}", style = PT.caption, color = DS.secondary)
            Spacer(Modifier.weight(1f))
            Text("Next spark: ${Formatter.short(MultiverseCalculator.nextSparkThreshold(f))}", style = PT.caption, color = DS.secondary)
        }
        Text(
            "Each unspent Void Spark adds +${(MultiverseCalculator.stardustPerSpark * 100).toInt()}% Stardust, forever. Sparks also raise the Reality Fragments every True Cosmos pays: ${Formatter.multiplier(engine.state.voidFragmentMultiplier)} right now (it grows with the square root of your sparks). Expect a dip after a big collapse: it takes a few cosmoi to climb past where you were.",
            style = PT.caption2, color = DS.secondary,
        )
    }
}

@Composable
private fun VoidWonderRow(wonder: VoidWonder) {
    val engine = rememberEngine()
    val state = engine.state
    val level = state.wonderLevel(wonder.id)
    val cost = engine.voidWonderCost(wonder.id)
    val gateOk = state.multiverseCount >= wonder.multiverseRequired
    val sparksOk = cost != null && state.voidSparks >= cost
    WonderCard(
        title = wonder.title,
        symbol = wonder.symbol,
        color = hexColor(wonder.colorHex),
        level = level,
        maxLevel = wonder.maxLevel,
        effectNow = wonder.effect(level),
        effectNext = wonder.effect(level + 1),
        flavor = wonder.flavor,
        hasCost = cost != null,
        canBuy = gateOk && sparksOk,
        pills = {
            if (!gateOk) ReqPill("${state.multiverseCount} / ${wonder.multiverseRequired} multiverses", ok = false)
            if (cost != null) ReqPill("${Formatter.count(cost)} sparks", ok = sparksOk)
        },
        onBuild = { engine.buildVoidWonder(wonder.id) },
    )
}

@Composable
private fun MvCard(content: @Composable () -> Unit) {
    Column(Modifier.dsCard(DSLayer.MULTIVERSE), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
}

@Composable
private fun MvRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = PT.subheadline, color = DS.secondary)
        Spacer(Modifier.weight(1f))
        Text(value, style = PT.subheadlineBold, color = Color.White)
    }
}

@Composable
internal fun Bullet(text: String) {
    Text("• $text", style = PT.caption, color = DS.secondary)
}
