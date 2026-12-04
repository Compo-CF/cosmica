package com.compofelice.cosmica.ui.core

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.compofelice.cosmica.LocalApp
import com.compofelice.cosmica.game.Formatter
import com.compofelice.cosmica.game.model.Upgrade
import com.compofelice.cosmica.ui.design.DS
import com.compofelice.cosmica.ui.design.DSLayer
import com.compofelice.cosmica.ui.design.DSLayerBackground

/** Port of `UI/UpgradesView.swift`: available upgrades (cheapest first) and purchased ones. */
@Composable
fun UpgradesView() {
    engineTick()
    val engine = LocalApp.current.engine
    val state = engine.state
    val available = state.upgrades.filter { !it.purchased && it.isUnlocked(state.generators) }.sortedBy { it.cost }
    val purchased = state.upgrades.filter { it.purchased }

    Box(Modifier.fillMaxSize()) {
        DSLayerBackground(DSLayer.CORE)
        LazyColumn(
            Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "title") {
                Text("Upgrades", style = DS.Typo.hero, color = Color.White,
                    modifier = Modifier.padding(horizontal = 16.dp).padding(top = 12.dp, bottom = 4.dp))
            }
            item(key = "bar") { CurrencyBar(translucent = false) }
            if (available.isNotEmpty()) {
                item(key = "h_available") { SectionTitle("Available") }
                items(available, key = { "a_" + it.id }) { up -> UpgradeRow(up, locked = false) }
            }
            if (purchased.isNotEmpty()) {
                item(key = "h_purchased") { SectionTitle("Purchased") }
                items(purchased, key = { "p_" + it.id }) { up -> UpgradeRow(up, locked = true) }
            }
            if (available.isEmpty() && purchased.isEmpty()) {
                item(key = "empty") {
                    Text("Buy more generators to unlock upgrades.", style = DS.Typo.body, color = DS.secondary,
                        modifier = Modifier.padding(16.dp))
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(title, style = DS.Typo.headline, color = Color.White,
        modifier = Modifier.padding(horizontal = 16.dp).padding(top = 10.dp))
}

@Composable
private fun UpgradeRow(up: Upgrade, locked: Boolean) {
    engineTick()
    val engine = LocalApp.current.engine
    val haptics = LocalHapticFeedback.current
    val affordable = engine.state.stardust >= up.cost
    Row(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(32.dp), contentAlignment = Alignment.Center) {
            Icon(if (up.isGlobal) Icons.Filled.Public else Icons.Filled.AutoFixHigh, contentDescription = null,
                tint = SysColor.purple, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f).padding(start = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(up.name, style = DS.Typo.body.copy(fontWeight = FontWeight.Bold), color = Color.White)
            val mult = String.format(java.util.Locale.US, "%.1f", up.multiplier)
            Text(if (up.isGlobal) "Global ×$mult" else "×$mult", style = DS.Typo.caption, color = DS.secondary)
        }
        if (locked) {
            Icon(Icons.Filled.Verified, contentDescription = "Purchased", tint = SysColor.green)
        } else {
            Text(
                "${Formatter.short(up.cost)} ✦",
                style = DS.Typo.caption.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                color = Color.White,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        if (affordable) DSLayer.CORE.gradient
                        else Brush.horizontalGradient(listOf(Color.Gray.copy(alpha = 0.3f), Color.Gray.copy(alpha = 0.3f))),
                    )
                    .clickable(enabled = affordable) { if (engine.buyUpgrade(up.id)) haptics.light() }
                    .padding(vertical = 6.dp, horizontal = 10.dp),
            )
        }
    }
}
