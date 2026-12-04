package com.compofelice.cosmica.ui.prestige

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.compofelice.cosmica.game.Big
import com.compofelice.cosmica.game.Formatter
import com.compofelice.cosmica.game.content.CosmicSkill
import com.compofelice.cosmica.game.content.CosmicTree
import com.compofelice.cosmica.ui.design.DS
import com.compofelice.cosmica.ui.design.DSLayer
import com.compofelice.cosmica.ui.design.DSLayerBackground

/** v3.3 — Stellar rank gold. */
private val Stellar = Color(1.0f, 0.80f, 0.32f)

/**
 * Port of `CosmicTreeView` — spend Cosmic Shards on permanent, level-able upgrades. Unspent shards are a
 * passive +2% each, so every level is an invest-or-hoard choice.
 */
@Composable
internal fun CosmicTreeScreen(onBack: () -> Unit) {
    val engine = rememberEngine()
    PrestigePage(
        title = "Cosmic Tree",
        onBack = onBack,
        background = { DSLayerBackground(DSLayer.BIG_BANG) },
        spacing = 12.dp,
    ) {
        Column(
            Modifier.padding(top = 8.dp).thinRow(12.dp).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Diamond, contentDescription = null, tint = IOS.cyan, modifier = Modifier.size(18.dp))
                Text("${Formatter.short(engine.state.cosmicShards)} ◈ Cosmic Shards", style = PT.headline, color = Color.White)
                Spacer(Modifier.weight(1f))
                Text("Passive: ${Formatter.multiplier(engine.state.shardMultiplier)}", style = PT.caption, color = DS.secondary)
            }
            Text(
                "Each un-spent Shard gives +2% earnings. Spending them here reduces that passive bonus.",
                style = PT.caption2, color = DS.secondary,
            )
        }
        CosmicTree.skills.forEach { skill -> SkillRow(skill) }
    }
}

@Composable
private fun SkillRow(skill: CosmicSkill) {
    val engine = rememberEngine()
    val level = engine.cosmicSkillLevel(skill.id)
    val ranks = maxOf(0, level - skill.maxLevel)
    val regularDone = level >= skill.maxLevel
    val maxed = regularDone && !skill.hasRanks
    val cost: Big? = engine.cosmicSkillCost(skill.id)
    val canAfford = cost != null && cost <= engine.state.cosmicShards
    // v3.3 — past max, production nodes keep going as Stellar ranks (gold).
    val tint = if (regularDone && skill.hasRanks) Stellar else IOS.cyan

    Row(
        Modifier.thinRow(14.dp).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(tint.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(sfIcon(skill.symbol), contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(skill.name, style = PT.subheadlineBold, color = Color.White, modifier = Modifier.weight(1f))
                Text(
                    if (ranks > 0) "Lv ${skill.maxLevel} · ★$ranks" else "Lv ${minOf(level, skill.maxLevel)}/${skill.maxLevel}",
                    style = PT.captionBold,
                    color = if (maxed) IOS.green else if (ranks > 0) Stellar else DS.secondary,
                )
            }
            Text(skill.detail, style = PT.caption, color = DS.secondary)
            val rank = skill.rankMultiplier
            if (regularDone && rank != null) {
                Text(
                    "Stellar rank: ×${Formatter.fixed(rank, 2)} per rank (4× the cost each time)",
                    style = PT.caption2, color = Stellar,
                )
            } else {
                PBar(minOf(level, skill.maxLevel).toDouble() / maxOf(1, skill.maxLevel).toDouble(), IOS.cyan, Modifier.padding(top = 2.dp))
            }
        }
        if (maxed) {
            Icon(Icons.Filled.Verified, contentDescription = "Maxed", tint = IOS.green)
        } else {
            Text(
                "${Formatter.short(cost ?: Big.ZERO)} ◈",
                style = PT.captionBold,
                color = Color.Black,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (canAfford) tint else Color.Gray.copy(alpha = 0.3f))
                    .clickable(enabled = canAfford) { engine.buyCosmicSkill(skill.id) }
                    .padding(vertical = 6.dp, horizontal = 10.dp),
            )
        }
    }
}
