package com.compofelice.cosmica.ui.prestige

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.compofelice.cosmica.game.Big
import com.compofelice.cosmica.game.Formatter
import com.compofelice.cosmica.game.engine.Rift
import com.compofelice.cosmica.game.engine.RiftCatalog
import com.compofelice.cosmica.ui.design.DS
import com.compofelice.cosmica.ui.design.DSLayer
import com.compofelice.cosmica.ui.design.DSLayerBackground
import com.compofelice.cosmica.ui.design.dsCard

/** Port of `RiftsView` (v4.0) — challenge runs with one rule each and a permanent reward per tier. */
@Composable
internal fun RiftsScreen(onBack: () -> Unit) {
    val engine = rememberEngine()
    var confirmId by remember { mutableStateOf<String?>(null) }

    PrestigePage(
        title = "Rifts",
        onBack = onBack,
        background = { DSLayerBackground(DSLayer.OMNIVERSE) },
        spacing = 16.dp,
    ) {
        Text(
            "Each Rift starts a fresh run under one rule. Reach its goal in that run to complete the next tier and keep its reward forever. Goals follow your best run, so they stay a challenge.",
            style = PT.subheadline, color = DS.secondary,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 16.dp),
        )
        engine.activeRift?.let { ActiveRiftCard(it) }
        RiftCatalog.all.forEach { rift -> RiftRow(rift, onEnter = { confirmId = rift.id }) }
    }

    val pending = confirmId
    if (pending != null) {
        ConfirmDialog(
            title = "Enter the Rift?",
            message = "Your current run's Stardust and generators reset, as with a Big Bang (no shards are paid). Shards, the tree and every layer above are kept.",
            confirmText = "Enter (resets this run)",
            destructive = false,
            onConfirm = { engine.enterRift(pending) },
            onDismiss = { confirmId = null },
        )
    }

    val completed = engine.completedRiftId
    if (completed != null) {
        val rift = RiftCatalog.rift(completed)
        AlertDialog(
            onDismissRequest = { engine.acknowledgeRiftCompletion() },
            containerColor = Color(0xFF1C1726),
            titleContentColor = Color.White,
            textContentColor = DS.secondary,
            title = { Text("Rift complete") },
            text = { Text(rift?.let { "${it.title}: ${it.reward}" } ?: "") },
            confirmButton = {
                TextButton(onClick = { engine.acknowledgeRiftCompletion() }) { Text("OK", color = OmniTeal) }
            },
        )
    }
}

@Composable
private fun ActiveRiftCard(rift: Rift) {
    val engine = rememberEngine()
    val state = engine.state
    val now = Big.larger(state.lifetimeStardust, Big.ONE).log10Value
    val goal = state.riftGoalLog
    Column(Modifier.dsCard(DSLayer.OMNIVERSE, highlighted = true), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        IconLabel(sfIcon(rift.symbol), "In the ${rift.title} Rift", OmniTeal, fontSize = 17, bold = true)
        Text(rift.rule, style = PT.subheadline, color = Color.White)
        PBar(if (goal > 0) minOf(1.0, now / goal) else 0.0, OmniTeal)
        Text(
            "This run: ${Formatter.short(state.lifetimeStardust)} ✦ of ${Formatter.short(Big.fromLog10(goal))} ✦",
            style = PT.caption, color = DS.secondary,
        )
        Text(
            "Leave the Rift", style = PT.captionBold, color = IOS.red,
            modifier = Modifier.clickable { engine.leaveRift() }.padding(vertical = 4.dp),
        )
    }
}

@Composable
private fun RiftRow(rift: Rift, onEnter: () -> Unit) {
    val engine = rememberEngine()
    val state = engine.state
    val tier = state.riftTier(rift.id)
    val goal = engine.riftGoalLog(rift.id)
    val busy = state.activeRiftId != null
    Column(Modifier.dsCard(DSLayer.OMNIVERSE), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.width(32.dp), contentAlignment = Alignment.Center) {
                Icon(sfIcon(rift.symbol), contentDescription = null, tint = OmniGold, modifier = Modifier.size(22.dp))
            }
            Text(rift.title, style = PT.headline, color = Color.White)
            Spacer(Modifier.weight(1f))
            Row(
                Modifier.semantics { contentDescription = "$tier of ${RiftCatalog.maxTier} tiers complete" },
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                repeat(RiftCatalog.maxTier) { i ->
                    Box(Modifier.size(9.dp).clip(CircleShape).background(if (i < tier) OmniGold else Color.Gray.copy(alpha = 0.35f)))
                }
            }
        }
        Text("Rule: ${rift.rule}", style = PT.caption, color = DS.secondary)
        Text("Reward: ${rift.reward}", style = PT.caption, color = OmniGold)
        if (goal != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Tier ${tier + 1} goal: ${Formatter.short(Big.fromLog10(goal))} ✦ in one run",
                    style = PT.caption, color = DS.secondary, modifier = Modifier.weight(1f),
                )
                if (state.activeRiftId != rift.id) {
                    Text(
                        "Enter", style = PT.captionBold, color = Color.Black,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (busy) Color.Gray.copy(alpha = 0.3f) else OmniTeal)
                            .clickable(enabled = !busy, onClick = onEnter)
                            .padding(vertical = 6.dp, horizontal = 12.dp),
                    )
                }
            }
        } else {
            IconLabel(Icons.Filled.Verified, "All tiers complete", IOS.green, bold = true)
        }
    }
}
