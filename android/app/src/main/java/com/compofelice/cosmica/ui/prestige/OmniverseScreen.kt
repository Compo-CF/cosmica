package com.compofelice.cosmica.ui.prestige

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Hexagon
import androidx.compose.material.icons.filled.Tornado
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.compofelice.cosmica.LocalApp
import com.compofelice.cosmica.game.Formatter
import com.compofelice.cosmica.game.engine.Dilation
import com.compofelice.cosmica.game.engine.OmniverseCalculator
import com.compofelice.cosmica.game.engine.OmniverseNode
import com.compofelice.cosmica.game.engine.OmniverseTree
import com.compofelice.cosmica.ui.design.DS
import com.compofelice.cosmica.ui.design.DSLayer
import com.compofelice.cosmica.ui.design.DSLayerBackground
import com.compofelice.cosmica.ui.design.DSPrimaryButton
import com.compofelice.cosmica.ui.design.DSSectionHeader
import com.compofelice.cosmica.ui.design.dsCard
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** iOS `OmniverseView.gold` / `.teal`. */
internal val OmniGold = Color(1.00f, 0.82f, 0.40f)
internal val OmniTeal = Color(0.35f, 0.95f, 0.85f)

/**
 * Port of `OmniverseView` (v4.0) — the fourth prestige layer. Collapsing trades the Multiverse for
 * Echoes; Echoes multiply everything and buy the Omniverse nodes.
 */
@Composable
internal fun OmniverseScreen(onBack: () -> Unit, onOpenRifts: () -> Unit) {
    val app = LocalApp.current
    val engine = rememberEngine()
    val state = engine.state
    var showConfirm by remember { mutableStateOf(false) }
    var collapse by remember { mutableStateOf(false) }
    val headScale by animateFloatAsState(if (collapse) 1.6f else 1f, tween(900), label = "oScale")
    val headAlpha by animateFloatAsState(if (collapse) 0.2f else 1f, tween(900), label = "oAlpha")

    PrestigePage(
        title = "Omniverse",
        onBack = onBack,
        background = { DSLayerBackground(DSLayer.OMNIVERSE) },
    ) {
        // Header
        Column(Modifier.padding(top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(
                Icons.Filled.Hexagon, contentDescription = null, tint = Color.White,
                modifier = Modifier
                    .size(72.dp)
                    .scale(headScale)
                    .alpha(headAlpha)
                    .gradientTint(Brush.linearGradient(listOf(OmniGold, OmniTeal))),
            )
            Text(echoesText(state.echoes), style = PT.title2Bold, color = Color.White)
            Text("${Formatter.multiplier(state.echoMultiplier)} everything you earn", style = PT.subheadline, color = OmniGold)
        }

        // Echo reward
        val best = state.omniverseBestSoFar
        OmniCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("If you collapse now", style = PT.subheadline, color = DS.secondary)
                Spacer(Modifier.weight(1f))
                Text("+${echoesText(engine.availableEchoes)}", style = PT.title3Bold, color = OmniGold)
            }
            PBar(OmniverseCalculator.progressToNextEcho(best), OmniGold)
            Text(
                "Best run this Omniverse: ${Formatter.short(best)} ✦. Every 100 orders of magnitude past 1.8e308 is ×10 Echoes.",
                style = PT.caption, color = DS.secondary,
            )
        }

        // Dilation
        val d = state.dilationStrength
        OmniCard {
            Text("Dilation", style = PT.headline, color = Color.White)
            Text(
                "Past 1.8e308, each ×10 of production counts for ${(d * 100).roundToInt()}%. Thin the Veil raises it to ${(Dilation.maxStrength * 100).roundToInt()}%.",
                style = PT.subheadline, color = DS.secondary,
            )
            PBar((d - Dilation.baseStrength) / (Dilation.maxStrength - Dilation.baseStrength), OmniTeal)
        }

        // Reset summary
        OmniCard {
            Text("A collapse resets", style = PT.headline, color = Color.White)
            Bullet("Void Sparks (Spark Memory keeps a share), Void Wonders, Reality Fragments")
            Bullet("Cosmic Shards, the Cosmic Tree, generators and the current run")
            Bullet("The Cosmos Goal ladder starts again from the first cosmos")
            Text("Kept", style = PT.headline, color = Color.White, modifier = Modifier.padding(top = 4.dp))
            Bullet("Echoes, Omniverse nodes, Cosmic Wonders, achievements, challenge stars, purchases")
        }

        if (engine.canCollapseOmniverse) {
            DSPrimaryButton(
                text = "Collapse the Omniverse — claim ${echoesText(engine.availableEchoes)}",
                layer = DSLayer.OMNIVERSE,
            ) { showConfirm = true }
        }

        // Nodes
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            DSSectionHeader(title = "Omniverse Nodes", note = echoesText(state.echoes), layer = DSLayer.OMNIVERSE)
            OmniverseTree.all.forEach { node -> OmniverseNodeRow(node) }
        }

        if (engine.riftsUnlocked) {
            Row(
                Modifier
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(ThinMaterial)
                    .clickable(onClick = onOpenRifts)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Filled.Tornado, contentDescription = null, tint = OmniTeal)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Rifts", style = PT.headline, color = Color.White)
                    Text(
                        engine.activeRift?.let { "In ${it.title}" } ?: "Challenge runs with permanent rewards",
                        style = PT.caption, color = DS.secondary,
                    )
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = DS.secondary)
            }
        }
    }

    if (showConfirm) {
        ConfirmDialog(
            title = "Collapse the Omniverse?",
            message = "Your Void Sparks, Void Wonders, Reality Fragments, Cosmic Shards, tree and run reset. Cosmic Wonders, Omniverse nodes and your purchases stay.",
            confirmText = "Collapse (${echoesText(engine.availableEchoes)})",
            onConfirm = {
                collapse = true
                app.scope.launch {
                    delay(1400)
                    app.engine.omniverseCollapse()
                    collapse = false
                }
            },
            onDismiss = { showConfirm = false },
        )
    }
}

@Composable
private fun OmniverseNodeRow(node: OmniverseNode) {
    val engine = rememberEngine()
    val level = engine.state.omniverseLevel(node.id)
    val cost = engine.omniverseNodeCost(node.id)
    val canBuy = cost != null && engine.state.echoes >= cost
    Row(
        Modifier.dsCard(DSLayer.OMNIVERSE, highlighted = canBuy),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(OmniGold.copy(alpha = if (level > 0) 0.9f else 0.3f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(sfIcon(node.symbol), contentDescription = null, tint = if (level > 0) Color.Black else DS.secondary, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(node.title, style = PT.headline, color = Color.White)
                if (node.maxLevel != 1 && level > 0) {
                    Text(
                        "Lv $level" + (if (node.maxLevel > 0) "/${node.maxLevel}" else ""),
                        style = PT.captionBold, color = OmniGold,
                    )
                }
            }
            Text(node.detail, style = PT.caption, color = DS.secondary)
        }
        if (cost != null) {
            Text(
                Formatter.count(cost),
                style = PT.captionBold,
                color = Color.Black,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (canBuy) OmniGold else Color.Gray.copy(alpha = 0.3f))
                    .clickable(enabled = canBuy, onClickLabel = "Buy ${node.title} for ${Formatter.count(cost)} Echoes") {
                        engine.buyOmniverseNode(node.id)
                    }
                    .padding(vertical = 6.dp, horizontal = 10.dp),
            )
        } else {
            Icon(Icons.Filled.Verified, contentDescription = "Maxed", tint = IOS.green)
        }
    }
}

@Composable
private fun OmniCard(content: @Composable () -> Unit) {
    Column(Modifier.dsCard(DSLayer.OMNIVERSE), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
}
