package com.compofelice.cosmica.ui.core

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.compofelice.cosmica.LocalApp
import com.compofelice.cosmica.game.Formatter
import com.compofelice.cosmica.game.model.GameState
import com.compofelice.cosmica.game.model.OrbSkin
import com.compofelice.cosmica.game.model.SeasonalTrails
import com.compofelice.cosmica.game.model.TrailEvent
import com.compofelice.cosmica.game.model.TrailStep
import com.compofelice.cosmica.game.secondsBetween
import com.compofelice.cosmica.ui.design.DS
import com.compofelice.cosmica.ui.design.DSLayer
import com.compofelice.cosmica.ui.design.dsCard

/** iOS `TrailEvent.orb`. */
private val TrailEvent.orb: OrbSkin get() = OrbSkin.fromRaw(orbId) ?: OrbSkin.tier

/**
 * Port of `SeasonalTrailBanner` (v4.0.4/4.0.5): one line on the Observatory. A preview of the next
 * trail before it opens, progress while it runs, hidden when none is left. Tapping opens the sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeasonalTrailBanner(modifier: Modifier = Modifier) {
    engineTick()
    val engine = LocalApp.current.engine
    val now = engine.clock()
    val ev = SeasonalTrails.featured(now) ?: return
    var shownId by rememberSaveable { mutableStateOf<String?>(null) }

    val s = engine.state
    val tint = ev.color
    val running = engine.trailEvent?.id == ev.id
    val open = ev.isOpen(now)
    val ready = running && ev.steps.any { engine.trailClaimable(it) }
    val right = when {
        !open -> "Opens in ${Formatter.duration(secondsBetween(ev.start, now))}"
        s.trailOrbsEarned.contains(ev.id) -> "Complete ✓"
        else -> "${if (running) SeasonalTrails.claimedCount(ev, s) else 0}/${ev.steps.size} · " +
            "${Formatter.duration(secondsBetween(ev.end, now))} left"
    }
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier
            .padding(horizontal = 16.dp)
            .padding(top = 2.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(tint.copy(alpha = 0.26f), tint.copy(alpha = 0.08f))))
            .border(1.dp, tint.copy(alpha = 0.5f), shape)
            .clickable { shownId = ev.id }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(sfIcon(ev.symbol), contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Text(ev.title, style = DS.Typo.body.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold), color = Color.White, maxLines = 1)
        if (ready) {
            Text(
                "CLAIM", style = DS.Typo.caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = Color.Black,
                modifier = Modifier.clip(CircleShape).background(tint).padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
        Spacer(Modifier.weight(1f))
        Text(right, style = DS.Typo.caption.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"), color = tint,
            maxLines = 1, textAlign = TextAlign.End)
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = DS.secondary, modifier = Modifier.size(16.dp))
    }

    val shown = shownId?.let { SeasonalTrails.event(it) }
    if (shown != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { shownId = null },
            sheetState = sheetState,
            containerColor = Color(0.06f, 0.05f, 0.20f),
            contentColor = Color.White,
        ) {
            SeasonalTrailSheet(event = shown, onDismiss = { shownId = null })
        }
    }
}

/** Port of `SeasonalTrailSheet`: five goals with Claim buttons, and the trail's orb. Content only. */
@Composable
fun SeasonalTrailSheet(event: TrailEvent, onDismiss: () -> Unit) {
    engineTick()
    TrackOpenSheet()
    val engine = LocalApp.current.engine
    val now = engine.clock()
    val s = engine.state
    val tint = event.color

    Column(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color(0.04f, 0.06f, 0.18f), Color(0.10f, 0.04f, 0.22f)))),
    ) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            Text(event.title, style = DS.Typo.headline, color = Color.White, maxLines = 1,
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 72.dp))
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.CenterEnd)) {
                Text("Done", style = DS.Typo.headline, color = SysColor.cyan)
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(sfIcon(event.symbol), contentDescription = null, tint = tint, modifier = Modifier.size(26.dp))
                    Text(if (event.isOpen(now)) event.openHeadline else event.comingHeadline,
                        style = DS.Typo.title.copy(fontSize = 20.sp), color = Color.White)
                }
                Text(
                    if (event.isOpen(now)) "Ends in ${Formatter.duration(secondsBetween(event.end, now))}"
                    else "Opens in ${Formatter.duration(secondsBetween(event.start, now))} and ${event.runsTo}",
                    style = DS.Typo.caption.copy(fontFeatureSettings = "tnum"), color = tint,
                )
                Text(event.pitch, style = DS.Typo.body.copy(fontSize = 15.sp), color = Color.White.copy(alpha = 0.85f))
            }

            if (event.isOpen(now) && engine.trailEvent?.id == event.id) {
                event.steps.forEach { step -> StepCard(step, s, tint) }
            } else {
                Column(Modifier.dsCard(DSLayer.CORE), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    event.steps.forEach { step ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.width(28.dp), contentAlignment = Alignment.Center) {
                                Icon(sfIcon(step.symbol), contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                            }
                            Text(SeasonalTrails.previewTitle(step, event), style = DS.Typo.body.copy(fontSize = 15.sp), color = Color.White)
                        }
                    }
                }
            }

            OrbCard(event, s, tint)

            Text(
                "Goals are sized to your progress when the trail opens and read lifetime counters, so a Big Bang never " +
                    "costs you progress. Goals you finish but don't claim are paid when the event ends.",
                style = DS.Typo.caption.copy(fontSize = 11.sp), color = DS.secondary,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}

@Composable
private fun StepCard(step: TrailStep, s: GameState, tint: Color) {
    val engine = LocalApp.current.engine
    val haptics = LocalHapticFeedback.current
    val met = SeasonalTrails.isMet(step, s)
    val claimed = SeasonalTrails.isClaimed(step, s)
    Column(Modifier.dsCard(DSLayer.CORE, highlighted = met && !claimed), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.width(30.dp), contentAlignment = Alignment.Center) {
                Icon(if (claimed) Icons.Filled.Verified else sfIcon(step.symbol), contentDescription = null,
                    tint = if (met) tint else Color.White, modifier = Modifier.size(22.dp))
            }
            Text(SeasonalTrails.title(step, s), style = DS.Typo.body.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold), color = Color.White)
        }
        when {
            claimed -> Text("Claimed", style = DS.Typo.caption.copy(fontWeight = FontWeight.Bold), color = SysColor.green)
            met -> Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.horizontalGradient(listOf(Color.White, tint)))
                    .clickable { if (engine.claimTrail(step) > 0) haptics.strong() },
                contentAlignment = Alignment.Center,
            ) {
                Text("Claim ${Formatter.short(engine.trailRewardShards)} ◈", style = DS.Typo.headline, color = Color.Black)
            }
            else -> {
                LinearProgressIndicator(
                    progress = { SeasonalTrails.progress(step, s).toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(), color = tint, trackColor = Color.White.copy(alpha = 0.12f),
                )
                Text(progressLabel(step, s), style = DS.Typo.caption.copy(fontFeatureSettings = "tnum"), color = DS.secondary)
            }
        }
    }
}

private fun progressLabel(step: TrailStep, s: GameState): String {
    val done = SeasonalTrails.doneAmount(step, s)
    val goal = SeasonalTrails.goalAmount(step, s)
    if (step == TrailStep.bestRun) return "This run: ${Formatter.short(done)} of ${Formatter.short(goal)} ✦"
    return "${Formatter.count(if (done < goal) done else goal)} of ${Formatter.count(goal)}"
}

@Composable
private fun OrbCard(event: TrailEvent, s: GameState, tint: Color) {
    val earned = s.trailOrbsEarned.contains(event.id)
    val orb = event.orb
    val core = orb.core?.toColor() ?: Color.White
    Row(
        Modifier.dsCard(DSLayer.CORE, highlighted = earned),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier
                .size(44.dp)
                .shadow(10.dp, CircleShape, ambientColor = tint.copy(alpha = 0.7f), spotColor = tint.copy(alpha = 0.7f))
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(core, orb.accent.toColor().copy(alpha = 0.35f)))),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(if (earned) "${event.orbName} orb earned" else "${event.orbName} orb", style = DS.Typo.headline, color = Color.White)
            Text(
                if (earned) "Pick it in Settings › Tap Orb. Yours to keep."
                else "Finish all five goals: ★ Challenge Star (+10% earnings, forever) and the ${event.orbName} orb.",
                style = DS.Typo.caption, color = DS.secondary,
            )
        }
    }
}
