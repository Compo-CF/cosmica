package com.compofelice.cosmica.ui.core

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.compofelice.cosmica.LocalApp
import com.compofelice.cosmica.game.Big
import com.compofelice.cosmica.game.Formatter
import com.compofelice.cosmica.game.model.ChallengeKind
import com.compofelice.cosmica.game.model.GameState
import com.compofelice.cosmica.game.model.WeeklyChallenge
import com.compofelice.cosmica.game.secondsBetween
import com.compofelice.cosmica.ui.design.DS
import com.compofelice.cosmica.ui.design.DSLayer
import com.compofelice.cosmica.ui.design.dsCard

/**
 * Port of `UI/WeeklyChallengeCard.swift` (v3.2): this week's challenge, progress, reward and Claim.
 * iOS shows it on the Big Bang tab; the card applies its own horizontal gutter (dsCard).
 */
@Composable
fun WeeklyChallengeCard(modifier: Modifier = Modifier) {
    engineTick()
    val engine = LocalApp.current.engine
    val c = engine.challenge ?: return
    val haptics = LocalHapticFeedback.current
    val state = engine.state
    val done = state.challengeCompleted
    val claimed = state.challengeClaimed
    var claimedShards by remember { mutableStateOf<Big?>(null) }

    Column(modifier.dsCard(DSLayer.CORE, highlighted = done && !claimed), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.Stars, contentDescription = null, tint = SysColor.star, modifier = Modifier.size(20.dp))
            Text("Weekly Challenge", style = DS.Typo.headline, color = Color.White)
            Spacer(Modifier.weight(1f))
            val left = maxOf(0.0, secondsBetween(WeeklyChallenge.weekEnd(c.week), engine.clock()))
            Text(
                if (claimed) "Next in ${Formatter.duration(left)}" else "Ends in ${Formatter.duration(left)}",
                style = DS.Typo.caption.copy(fontFeatureSettings = "tnum"), color = DS.secondary,
            )
        }

        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.width(34.dp), contentAlignment = Alignment.Center) {
                Icon(sfIcon(c.symbol), contentDescription = null, tint = if (done) SysColor.star else Color.White,
                    modifier = Modifier.size(26.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(c.title, style = DS.Typo.body.copy(fontWeight = FontWeight.Bold), color = Color.White)
                Text(c.detail, style = DS.Typo.caption, color = DS.secondary)
            }
        }

        if (!done) {
            LinearProgressIndicator(
                progress = { c.progress(state).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
                color = SysColor.star, trackColor = Color.White.copy(alpha = 0.12f),
            )
            Text(progressLabel(c, state), style = DS.Typo.caption.copy(fontFeatureSettings = "tnum"), color = DS.secondary)
        }

        when {
            claimed -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.Verified, contentDescription = null, tint = SysColor.green, modifier = Modifier.size(16.dp))
                Text(
                    claimedShards?.let { "Claimed: ★ +1 and +${Formatter.short(it)} ◈" } ?: "Claimed. A new challenge starts Monday.",
                    style = DS.Typo.caption.copy(fontWeight = FontWeight.Bold), color = SysColor.green,
                )
            }
            done -> Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.horizontalGradient(listOf(SysColor.yellow, SysColor.orange)))
                    .clickable {
                        val shards = engine.claimChallenge()
                        if (shards > 0) { claimedShards = shards; haptics.strong() }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text("Claim ★ Challenge Star + ${Formatter.short(engine.challengeRewardShards)} ◈",
                    style = DS.Typo.headline, color = Color.Black)
            }
            else -> Text(
                "Reward: ★ Challenge Star (+10% earnings, forever) and ${Formatter.short(engine.challengeRewardShards)} ◈",
                style = DS.Typo.caption, color = DS.secondary,
            )
        }

        if (state.challengeStars > 0) {
            var line = "★ ${state.challengeStars} earned  ·  ${Formatter.multiplier(state.challengeMultiplier)} permanent"
            if (state.challengeStreak > 1) line += "  ·  ${state.challengeStreak}-week streak"
            Text(line, style = DS.Typo.caption.copy(fontSize = 11.sp), color = SysColor.star)
        }
    }
}

private fun progressLabel(c: WeeklyChallenge, state: GameState): String {
    if (c.kind == ChallengeKind.beatBestRun) {
        return "This run: ${Formatter.short(c.doneAmount(state))} of ${Formatter.short(c.goalAmount)} ✦"
    }
    val done = c.doneAmount(state)
    val shown = if (done < c.goalAmount) done else c.goalAmount
    return "${Formatter.count(shown)} of ${Formatter.count(c.goalAmount)}"
}
