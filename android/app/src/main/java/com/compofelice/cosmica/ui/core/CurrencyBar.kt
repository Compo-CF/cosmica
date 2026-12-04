package com.compofelice.cosmica.ui.core

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.compofelice.cosmica.LocalApp
import com.compofelice.cosmica.game.Big
import com.compofelice.cosmica.game.Formatter
import com.compofelice.cosmica.game.model.GameState
import com.compofelice.cosmica.ui.design.DS

/**
 * Port of `UI/Components/CurrencyBar.swift`: the always-visible header. Big Stardust total, a green
 * "+X /sec" pill with a pulsing dot, the Cosmic Shards chip and the boost badge.
 */
@Composable
fun CurrencyBar(modifier: Modifier = Modifier, translucent: Boolean = true) {
    engineTick()
    val engine = LocalApp.current.engine
    val state = engine.state
    val tier = state.currentTier
    val tierColor = tier.color.toColor()
    val rate = state.stardustPerSecond
    val stardustText = Formatter.short(state.stardust)
    Column(
        modifier
            .fillMaxWidth()
            .background(if (translucent) Color.White.copy(alpha = 0.07f) else Color.Transparent)
            .drawBehind {
                drawLine(tierColor.copy(alpha = 0.3f), Offset(0f, size.height - 0.5f), Offset(size.width, size.height - 0.5f), 1.dp.toPx())
            }
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 10.dp)
            .semantics {
                contentDescription = "$stardustText Stardust, earning ${Formatter.short(rate)} per second, " +
                    "${Formatter.short(state.cosmicShards)} Cosmic Shards"
            },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Row 1: Stardust hero + shards chip
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = tierColor, modifier = Modifier.size(22.dp))
            Text(
                stardustText,
                style = TextStyle(fontSize = heroSize(stardustText), fontWeight = FontWeight.Black, fontFeatureSettings = "tnum"),
                color = Color.White, maxLines = 1, softWrap = false,
                modifier = Modifier.weight(1f, fill = false),
            )
            Text("✦", style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold), color = Color.White.copy(alpha = 0.65f))
            Spacer(Modifier.weight(1f))
            ShardsChip(state.cosmicShards)
        }
        // Row 2: rate pill + boost badge
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RatePill(rate)
            if (state.boostMultiplier > 1.0) BoostBadge(state.boostMultiplier)
        }
    }
}

/** The hero shrinks for long numbers instead of wrapping (iOS minimumScaleFactor 0.4). */
private fun heroSize(text: String) = when {
    text.length <= 8 -> 34.sp
    text.length <= 11 -> 28.sp
    text.length <= 14 -> 22.sp
    else -> 16.sp
}

@Composable
private fun RatePill(rate: Big) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        Modifier
            .clip(shape)
            .background(SysColor.green.copy(alpha = 0.14f))
            .border(1.dp, SysColor.green.copy(alpha = 0.35f), shape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PulsingDot(SysColor.green)
        Text(
            "+${Formatter.short(rate)}",
            style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Black, fontFeatureSettings = "tnum"),
            color = SysColor.green, maxLines = 1,
        )
        Text("/sec", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold), color = SysColor.green.copy(alpha = 0.75f))
    }
}

@Composable
private fun ShardsChip(shards: Big) {
    Row(
        Modifier
            .clip(CircleShape)
            .background(SysColor.cyan.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ShardDiamond(SysColor.cyan, 8.dp)
        Spacer(Modifier.width(1.dp))
        Text(Formatter.short(shards), style = DS.Typo.number, color = Color.White, maxLines = 1, softWrap = false)
        Text("◈", style = DS.Typo.caption.copy(fontSize = 11.sp), color = DS.secondary)
    }
}

@Composable
private fun BoostBadge(multiplier: Double) {
    Row(
        Modifier
            .clip(CircleShape)
            .background(SysColor.orange.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(Icons.Filled.Bolt, contentDescription = null, tint = SysColor.orange, modifier = Modifier.size(12.dp))
        Text("${GameState.boostText(multiplier)} BOOST", style = DS.Typo.caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
            color = SysColor.orange)
    }
}

/** A small dot that pulses twice a second: "the game is running". */
@Composable
private fun PulsingDot(color: Color) {
    val transition = rememberInfiniteTransition(label = "dot")
    val phase by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "dotPhase",
    )
    Box(
        Modifier
            .size(8.dp)
            .shadow((2 + 4 * (1 - phase)).dp, CircleShape, ambientColor = color, spotColor = color)
            .alpha(1f - 0.45f * phase)
            .clip(CircleShape)
            .background(color),
    )
}
