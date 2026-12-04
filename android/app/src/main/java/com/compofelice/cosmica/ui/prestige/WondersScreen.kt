package com.compofelice.cosmica.ui.prestige

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.compofelice.cosmica.LocalApp
import com.compofelice.cosmica.game.Formatter
import com.compofelice.cosmica.game.model.CosmicWonder
import com.compofelice.cosmica.game.model.WondersCatalog
import com.compofelice.cosmica.ui.design.DS
import com.compofelice.cosmica.ui.design.DSLayer
import com.compofelice.cosmica.ui.design.dsCard
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Port of `WondersView` — Cosmic Wonders, built with Cosmic Shards and permanent across every reset.
 */
@Composable
internal fun WondersScreen(onBack: () -> Unit) {
    val engine = rememberEngine()
    val built = engine.state.builtWonderIds.size
    val total = WondersCatalog.all.size
    PrestigePage(
        title = "Cosmic Wonders",
        onBack = onBack,
        background = { TopGlowBackground(IOS.pink.copy(alpha = 0.20f)) },
        spacing = 14.dp,
    ) {
        Column(Modifier.padding(top = 6.dp).dsCard(DSLayer.COSMOS), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(40.dp), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.AccountBalance, contentDescription = null, tint = IOS.pink, modifier = Modifier.size(26.dp))
                }
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("$built of $total built", style = PT.headline, color = Color.White)
                    Text("Permanent — Wonders survive every reset, and keep leveling up.", style = PT.caption, color = DS.secondary)
                }
            }
            PBar(if (total > 0) built.toDouble() / total.toDouble() else 0.0, IOS.pink)
        }
        WondersCatalog.all.forEach { w -> WonderRow(w) }
    }
}

@Composable
private fun WonderRow(wonder: CosmicWonder) {
    val app = LocalApp.current
    val engine = rememberEngine()
    val state = engine.state
    val level = state.wonderLevel(wonder.id)
    val built = level > 0
    val cost = engine.wonderCost(wonder.id)          // null = at max level
    val cosmosOk = state.cosmosCount >= wonder.cosmosRequired
    val shardsOk = cost != null && state.cosmicShards >= cost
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
        canBuy = cosmosOk && shardsOk,
        pills = {
            if (!built) {
                ReqPill("${state.cosmosCount} / ${wonder.cosmosRequired} Cosmoi", ok = cosmosOk, icon = Icons.Filled.AllInclusive)
            }
            if (cost != null) ReqPill("${Formatter.short(cost)} ◈", ok = shardsOk, icon = Icons.Filled.Diamond)
        },
        onBuild = {
            if (engine.buildWonder(wonder.id)) {
                // Happy moment: a mountain of shards spent on something permanent (ReviewPrompter rate-limits).
                // iOS also fires the tip nudge on the first Wonder; no Android tip flow yet.
                app.scope.launch {
                    delay(600)
                    app.requestReview("wonder_built")
                }
            }
        },
    )
}

/** Black with a soft radial glow from the top (Wonders / Achievements backgrounds). */
@Composable
internal fun TopGlowBackground(glow: Color) {
    Canvas(Modifier.fillMaxSize()) {
        drawRect(Color.Black)
        val c = Offset(size.width / 2f, 0f)
        val r = 380.dp.toPx()
        drawRect(Brush.radialGradient(listOf(glow, Color.Transparent), center = c, radius = r))
    }
}
