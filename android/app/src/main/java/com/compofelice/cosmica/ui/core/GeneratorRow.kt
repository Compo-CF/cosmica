package com.compofelice.cosmica.ui.core

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.compofelice.cosmica.LocalApp
import com.compofelice.cosmica.game.Big
import com.compofelice.cosmica.game.Formatter
import com.compofelice.cosmica.game.content.CosmicTree
import com.compofelice.cosmica.game.model.Generator
import com.compofelice.cosmica.ui.design.DS
import com.compofelice.cosmica.ui.design.DSLayer

/** Global buy mode for the Observatory's generator rows (iOS `GeneratorBuyMode`, @AppStorage "generatorBuyMode"). */
enum class GeneratorBuyMode(val rawValue: String, val amount: Int?) {
    ONE("1", 1), FIVE("5", 5), TEN("10", 10), MAX("Max", null);

    companion object {
        fun fromRaw(raw: String?): GeneratorBuyMode = entries.firstOrNull { it.rawValue == raw } ?: ONE
    }
}

/** Port of `UI/Components/GeneratorRow.swift`. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeneratorRow(generatorId: String, buyMode: GeneratorBuyMode, modifier: Modifier = Modifier) {
    engineTick()
    val engine = LocalApp.current.engine
    val haptics = LocalHapticFeedback.current
    val state = engine.state
    val gen: Generator = state.generators.firstOrNull { it.id == generatorId } ?: return
    var showDetail by rememberSaveable { mutableStateOf(false) }

    // The first is always unlocked; others need the previous one owned.
    val unlocked = gen.index == 0 || (state.generators.firstOrNull { it.index == gen.index - 1 }?.count ?: 0L) >= 1L
    if (!unlocked) {
        LockedRow(modifier)
        return
    }

    val purchaseAmount: Int = buyMode.amount ?: maxOf(gen.maxAffordable(state.stardust), 1)
    val totalCost: Big = if (buyMode == GeneratorBuyMode.MAX) {
        val n = gen.maxAffordable(state.stardust)
        if (n > 0) gen.bulkCost(n) else gen.nextCost
    } else gen.bulkCost(purchaseAmount)
    val canAfford = state.stardust >= totalCost
    val autoBuyUnlocked = engine.automation.isActive &&
        CosmicTree.isGeneratorAutoBuyUnlocked(gen.index, state.cosmicSkillLevels)
    val autoBuyOn = state.autoBuyEnabled[gen.id] == true

    val shape = RoundedCornerShape(DS.radius)
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White.copy(alpha = 0.07f))
            .border(1.dp, DSLayer.CORE.accent.copy(alpha = if (canAfford) 0.45f else 0.12f), shape)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier.size(50.dp).clip(RoundedCornerShape(12.dp)).background(SysColor.purple.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(sfIcon(gen.symbol), contentDescription = null, tint = SysColor.purple, modifier = Modifier.size(28.dp))
        }

        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                // M-02: the name takes all the free width (it used to split it 50/50 with a Spacer, which
                // broke "Observatory" mid-word) and wraps only between words.
                WordSafeText(
                    gen.name, style = DS.Typo.headline, color = Color.White, maxLines = 2,
                    modifier = Modifier.weight(1f),
                )
                gen.specializationDetail?.let { spec ->
                    Icon(sfIcon(spec.symbol), contentDescription = spec.name, tint = SysColor.orange, modifier = Modifier.size(14.dp))
                }
                if (autoBuyUnlocked) {
                    Icon(
                        if (autoBuyOn) Icons.Filled.Settings else Icons.Outlined.Settings,
                        contentDescription = if (autoBuyOn) "Auto-buy on" else "Auto-buy off",
                        tint = if (autoBuyOn) SysColor.orange else DS.secondary,
                        modifier = Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                engine.setAutoBuy(gen.id, !autoBuyOn)
                                haptics.light()
                            },
                    )
                }
                Icon(
                    Icons.Outlined.Info, contentDescription = "Details", tint = DS.secondary,
                    modifier = Modifier.size(22.dp).clip(RoundedCornerShape(6.dp)).clickable { showDetail = true },
                )
                Text("${gen.count}", style = DS.Typo.number, color = DS.secondary, maxLines = 1, softWrap = false)
            }
            Text(
                "${Formatter.rate(gen.unitRate(state.upgrades))}/s each",
                style = DS.Typo.caption.copy(fontFeatureSettings = "tnum"), color = SysColor.green,
            )
        }

        // Buy button
        val btnShape = RoundedCornerShape(10.dp)
        Column(
            Modifier
                .widthIn(min = 74.dp)
                .clip(btnShape)
                .background(
                    if (canAfford) DSLayer.CORE.gradient
                    else Brush.horizontalGradient(listOf(Color.Gray.copy(alpha = 0.3f), Color.Gray.copy(alpha = 0.3f))),
                )
                .clickable(enabled = canAfford) {
                    if (engine.buy(gen.id, purchaseAmount)) haptics.light()
                }
                .padding(vertical = 8.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            val fg = if (canAfford) Color.Black else DS.secondary
            Text(
                if (buyMode == GeneratorBuyMode.MAX) "Max" else "Buy $purchaseAmount",
                style = DS.Typo.caption.copy(fontWeight = FontWeight.Bold), color = fg,
            )
            Text("${Formatter.short(totalCost)} ✦", style = DS.Typo.caption.copy(fontSize = 11.sp, fontFeatureSettings = "tnum"),
                color = fg, maxLines = 1)
        }
    }

    if (showDetail) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showDetail = false },
            sheetState = sheetState,
            containerColor = Color.Black,
            contentColor = Color.White,
        ) {
            GeneratorDetailSheet(generatorId = gen.id, onDismiss = { showDetail = false })
        }
    }
}

@Composable
private fun LockedRow(modifier: Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(50.dp), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = DS.secondary, modifier = Modifier.size(24.dp))
        }
        Text("Unlocks after buying the previous generator", style = DS.Typo.body.copy(fontSize = 14.sp), color = DS.secondary)
    }
}

/** Segmented pill selector for the global buy mode (iOS `BuyModePicker`). */
@Composable
fun BuyModePicker(mode: GeneratorBuyMode, onChange: (GeneratorBuyMode) -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    val outer = RoundedCornerShape(10.dp)
    Row(
        modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(outer)
            .background(Color.Black.copy(alpha = 0.35f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), outer)
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        GeneratorBuyMode.entries.forEach { m ->
            val selected = m == mode
            Box(
                Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 30.dp)
                    .heightIn(min = 30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (selected) SysColor.purple else Color.White.copy(alpha = 0.06f))
                    .clickable {
                        if (!selected) haptics.light()
                        onChange(m)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(m.rawValue, style = DS.Typo.caption.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                    color = if (selected) Color.White else DS.secondary)
            }
        }
    }
}

/** Remembers the buy mode, persisted in prefs like iOS @AppStorage. */
@Composable
fun rememberBuyMode(): Pair<GeneratorBuyMode, (GeneratorBuyMode) -> Unit> {
    val prefs = LocalApp.current.prefs
    var mode by remember { mutableStateOf(GeneratorBuyMode.fromRaw(prefs.getString(CorePrefs.BUY_MODE))) }
    return mode to { m: GeneratorBuyMode ->
        mode = m
        prefs.putString(CorePrefs.BUY_MODE, m.rawValue)
    }
}
