package com.compofelice.cosmica.ui.core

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.compofelice.cosmica.LocalApp
import com.compofelice.cosmica.game.Formatter
import com.compofelice.cosmica.game.model.Generator
import com.compofelice.cosmica.game.model.GeneratorSpecCatalog
import com.compofelice.cosmica.game.model.GeneratorSpecialization
import com.compofelice.cosmica.ui.design.DS

/**
 * Port of `UI/GeneratorDetailSheet.swift`: stats for one generator and, once enough are owned, the
 * specialization pick for this run. Content only; the caller wraps it in a ModalBottomSheet.
 */
@Composable
fun GeneratorDetailSheet(generatorId: String, onDismiss: () -> Unit) {
    engineTick()
    TrackOpenSheet()
    val engine = LocalApp.current.engine
    val gen = engine.state.generators.firstOrNull { it.id == generatorId }

    Column(Modifier.fillMaxWidth()) {
        // Top bar (iOS inline navigation title + Done)
        Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            Text(
                gen?.name ?: "Generator", style = DS.Typo.headline, color = Color.White,
                textAlign = TextAlign.Center, modifier = Modifier.align(Alignment.Center).padding(horizontal = 72.dp),
                maxLines = 1,
            )
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.CenterEnd)) {
                Text("Done", color = SysColor.cyan, style = DS.Typo.headline)
            }
        }
        if (gen == null) {
            Text("Generator not found", color = DS.secondary, modifier = Modifier.padding(24.dp))
        } else Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Header(gen)
            StatBlock(gen)
            SpecializationSection(gen)
        }
    }
}

@Composable
private fun Header(gen: Generator) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(
            Modifier.size(66.dp).clip(RoundedCornerShape(14.dp)).background(SysColor.purple.copy(alpha = 0.20f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(sfIcon(gen.symbol), contentDescription = null, tint = SysColor.purple, modifier = Modifier.size(34.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Tier ${gen.index + 1} generator", style = DS.Typo.body.copy(fontWeight = FontWeight.Bold), color = Color.White)
            gen.specializationDetail?.let { spec ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(sfIcon(spec.symbol), contentDescription = null, tint = SysColor.orange, modifier = Modifier.size(14.dp))
                    Text(spec.name, style = DS.Typo.caption.copy(fontWeight = FontWeight.Bold), color = SysColor.orange)
                }
            }
        }
    }
}

@Composable
private fun StatBlock(gen: Generator) {
    val upgrades = LocalApp.current.engine.state.upgrades
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        DetailStatRow("Owned", "${gen.count}")
        DetailStatRow("Per-unit rate", "${Formatter.short(gen.unitRate(upgrades))}/s")
        DetailStatRow("Total rate", "${Formatter.short(gen.ratePerSecond(upgrades))}/s")
        DetailStatRow("Next cost", "${Formatter.short(gen.nextCost)} ✦")
    }
}

@Composable
private fun DetailStatRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = DS.Typo.body.copy(fontSize = 15.sp), color = DS.secondary)
        Spacer(Modifier.weight(1f))
        Text(value, style = DS.Typo.number, color = Color.White)
    }
}

@Composable
private fun SpecializationSection(gen: Generator) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.AutoFixHigh, contentDescription = null, tint = SysColor.orange, modifier = Modifier.size(20.dp))
            Text("Specialization", style = DS.Typo.headline, color = Color.White)
        }
        val current = gen.specializationDetail
        when {
            current != null -> {
                SpecCard(gen.id, current, chosen = true, canPick = false)
                Text("Locked in until the next Big Bang.", style = DS.Typo.caption, color = DS.secondary)
            }
            gen.count < GeneratorSpecCatalog.ownershipRequirement -> {
                LockedCard((GeneratorSpecCatalog.ownershipRequirement - gen.count).toInt())
            }
            else -> {
                Text("Pick one archetype for ${gen.name} — locked until you Big Bang.", style = DS.Typo.caption, color = DS.secondary)
                GeneratorSpecCatalog.specs.forEach { spec -> SpecCard(gen.id, spec, chosen = false, canPick = true) }
            }
        }
    }
}

@Composable
private fun LockedCard(needed: Int) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Filled.Lock, contentDescription = null, tint = DS.secondary)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Specialization locked", style = DS.Typo.body.copy(fontWeight = FontWeight.Bold), color = Color.White)
            Text("Build $needed more to unlock a permanent archetype for this run.", style = DS.Typo.caption, color = DS.secondary)
        }
    }
}

@Composable
private fun SpecCard(generatorId: String, spec: GeneratorSpecialization, chosen: Boolean, canPick: Boolean) {
    val engine = LocalApp.current.engine
    val haptics = LocalHapticFeedback.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (chosen) SysColor.orange.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(sfIcon(spec.symbol), contentDescription = null, tint = if (chosen) SysColor.orange else Color.White,
                modifier = Modifier.size(24.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(spec.name, style = DS.Typo.body.copy(fontWeight = FontWeight.Bold), color = Color.White)
            Text(spec.detail, style = DS.Typo.caption, color = DS.secondary)
            Text(spec.flavor, style = DS.Typo.caption.copy(fontSize = 11.sp, fontStyle = FontStyle.Italic),
                color = Color.White.copy(alpha = 0.5f))
        }
        if (chosen) {
            Icon(Icons.Filled.Verified, contentDescription = "Chosen", tint = SysColor.orange)
        } else if (canPick) {
            Text(
                "Commit",
                style = DS.Typo.caption.copy(fontWeight = FontWeight.Bold), color = Color.Black,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(SysColor.orange)
                    .clickable {
                        if (engine.specialize(generatorId, spec.id)) haptics.strong() else haptics.light()
                    }
                    .padding(vertical = 7.dp, horizontal = 12.dp),
            )
        }
    }
}
