package com.compofelice.cosmica.ui.prestige

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Hexagon
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.compofelice.cosmica.LocalApp
import com.compofelice.cosmica.game.engine.GameEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// region Absolute Ascension

/**
 * Port of `AbsoluteAscensionView` — the end-of-the-ladder moment, shown once when lifetime Stardust first
 * crosses Absolute (1e36). Content only: the caller presents it full screen and passes [onDismiss].
 * Calls `engine.acknowledgeAscension()` when the player continues (and, as a safety net, if the content
 * leaves composition without the button being pressed). iOS blocks swipe-to-dismiss; callers should
 * likewise not dismiss on outside tap / back.
 */
@Composable
fun AbsoluteAscensionSheet(onDismiss: () -> Unit) {
    val engine = LocalApp.current.engine
    var acknowledged by remember { mutableStateOf(false) }
    val ack: () -> Unit = {
        if (!acknowledged) {
            acknowledged = true
            engine.acknowledgeAscension()
            engine.notifyChanged()
        }
    }
    DisposableEffect(Unit) { onDispose { if (!acknowledged) { acknowledged = true; engine.acknowledgeAscension(); engine.notifyChanged() } } }

    // Sequenced reveal (title 0.4 s, body 1.6 s, reward 2.8 s spring, button 4.0 s).
    val title = remember { Animatable(0f) }
    val body = remember { Animatable(0f) }
    val reward = remember { Animatable(0f) }
    val button = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { delay(400); title.animateTo(1f, tween(900)) }
        launch { delay(1600); body.animateTo(1f, tween(900)) }
        launch { delay(2800); reward.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow)) }
        launch { delay(4000); button.animateTo(1f, tween(700)) }
    }

    val spin = rememberInfiniteTransition(label = "absolute")
    val bgAngle by spin.animateFloat(0f, 360f, infiniteRepeatable(tween(60_000, easing = LinearEasing), RepeatMode.Restart), label = "bg")
    val symAngle by spin.animateFloat(0f, 360f, infiniteRepeatable(tween(30_000, easing = LinearEasing), RepeatMode.Restart), label = "sym")
    val stars = remember { absoluteStars() }

    Box(Modifier.fillMaxSize()) {
        // Iridescent conic background + deterministic starfield.
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Color.Black)
            rotate(bgAngle) {
                drawCircle(
                    Brush.sweepGradient(listOf(IOS.magenta, IOS.violet, IOS.aqua, IOS.amber, IOS.magenta), center = center),
                    radius = size.maxDimension, center = center, alpha = 0.22f,
                )
            }
            // Soften the conic seams (stand-in for the iOS blur).
            drawRect(Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)), center = center, radius = size.maxDimension * 0.7f))
            stars.forEach { s ->
                drawCircle(Color.White.copy(alpha = s.alpha), radius = s.r.dp.toPx() / 2f, center = Offset(s.x * size.width, s.y * size.height))
            }
        }

        Column(
            Modifier.fillMaxSize().navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Spacer(Modifier.weight(1f))
            // Rotating infinity with a glow.
            Box(Modifier.padding(bottom = 8.dp).size(240.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    drawCircle(Brush.radialGradient(listOf(IOS.magenta.copy(alpha = 0.6f), Color.Transparent), center = center, radius = size.minDimension / 2f))
                }
                Icon(
                    Icons.Filled.AllInclusive, contentDescription = null, tint = Color.White,
                    modifier = Modifier
                        .size(130.dp)
                        .rotate(symAngle)
                        .gradientTint(Brush.linearGradient(listOf(IOS.magenta, IOS.aqua, IOS.amber))),
                )
            }
            Text(
                "ABSOLUTE OBSERVER",
                fontSize = 32.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp,
                textAlign = TextAlign.Center, color = Color.White,
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .alpha(title.value)
                    .scale(0.85f + 0.15f * title.value)
                    .gradientTint(Brush.horizontalGradient(listOf(Color.White, Color(1.0f, 0.8f, 0.95f), Color(0.85f, 0.9f, 1.0f)))),
            )
            Column(Modifier.alpha(body.value), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "You have witnessed the origin behind the origin.",
                    fontSize = 20.sp, fontWeight = FontWeight.Medium, color = Color.White.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 40.dp),
                )
                Text(
                    "Every star you named. Every wave of Stardust you gathered. All of it led here — to the observer looking back at everything.",
                    style = PT.callout, color = Color.White.copy(alpha = 0.65f),
                    textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 40.dp).padding(top = 4.dp),
                )
            }
            Row(
                Modifier
                    .padding(top = 8.dp)
                    .padding(horizontal = 24.dp)
                    .fillMaxWidth()
                    .alpha(reward.value.coerceIn(0f, 1f))
                    .scale(0.85f + 0.15f * reward.value)
                    .background(
                        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.06f))),
                        RoundedCornerShape(14.dp),
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(Icons.Filled.Diamond, contentDescription = null, tint = IOS.cyan, modifier = Modifier.size(30.dp))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("+${GameEngine.absoluteAscensionShardBonus} Cosmic Shards ◈", style = PT.title3Bold, color = Color.White)
                    Text("A one-time recognition. Yours to keep.", style = PT.caption, color = Color.White.copy(alpha = 0.7f))
                }
            }
            Spacer(Modifier.weight(1f))
            Box(Modifier.alpha(button.value).padding(horizontal = 8.dp).padding(bottom = 32.dp)) {
                GlowButton(
                    text = "Continue Observing",
                    brush = Brush.horizontalGradient(listOf(IOS.magenta, Color(0.55f, 0.20f, 0.95f))),
                ) {
                    if (button.value > 0.5f) {
                        ack()
                        onDismiss()
                    }
                }
            }
        }
    }
}

private class AbsStar(val x: Float, val y: Float, val r: Float, val alpha: Float)

/** Deterministic starfield (same seed every time, like the iOS SplitMix64 sky). */
private fun absoluteStars(): List<AbsStar> {
    val rng = kotlin.random.Random(0x1B5EC0DE)
    return List(180) {
        AbsStar(
            x = rng.nextFloat(), y = rng.nextFloat(),
            r = 0.5f + rng.nextFloat() * 2.0f, alpha = 0.5f + rng.nextFloat() * 0.5f,
        )
    }
}

// endregion

// region Omniverse door

/**
 * Port of `OmniverseDoorView` (v4.0) — the moment a run first passes 1.8e308. Content only; the caller
 * presents it. Acknowledges the door (`engine.acknowledgeOmniverseDoor()`) when the player continues or
 * when the content leaves composition, as iOS does in `onDisappear`.
 */
@Composable
fun OmniverseDoorSheet(onDismiss: () -> Unit) {
    val engine = LocalApp.current.engine
    var acknowledged by remember { mutableStateOf(false) }
    DisposableEffect(Unit) {
        onDispose { if (!acknowledged) { acknowledged = true; engine.acknowledgeOmniverseDoor() } }
    }

    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessVeryLow)) }
    val p = shown.value

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.radialGradient(listOf(Color(0.25f, 0.18f, 0.04f), Color.Black), radius = 1400f)),
    ) {
        Column(
            Modifier.fillMaxSize().navigationBarsPadding().alpha(p.coerceIn(0f, 1f)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            Spacer(Modifier.weight(1f))
            Icon(
                Icons.Filled.Hexagon, contentDescription = null, tint = Color.White,
                modifier = Modifier
                    .size(104.dp)
                    .rotate(-90f * (1f - p))
                    .scale(0.4f + 0.6f * p)
                    .gradientTint(Brush.linearGradient(listOf(OmniGold, OmniTeal))),
            )
            Text(
                "BEYOND THE CEILING",
                fontSize = 30.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp,
                color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 16.dp),
            )
            Text(
                "1.8e308 was where the numbers used to stop. Yours just kept going.",
                fontSize = 20.sp, fontWeight = FontWeight.Medium, color = Color.White.copy(alpha = 0.85f),
                textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 36.dp),
            )
            Text(
                "The Omniverse is open. Collapse it to turn the Multiverse into Echoes: each one multiplies everything you earn, and they thin the veil that slows growth out here.",
                style = PT.callout, color = Color.White.copy(alpha = 0.65f),
                textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 36.dp),
            )
            Spacer(Modifier.weight(1f))
            Box(Modifier.padding(horizontal = 8.dp).padding(bottom = 32.dp)) {
                GlowButton(
                    text = "Into the Omniverse",
                    brush = Brush.horizontalGradient(listOf(OmniGold, OmniTeal)),
                    textColor = Color.Black,
                ) {
                    if (!acknowledged) { acknowledged = true; engine.acknowledgeOmniverseDoor() }
                    onDismiss()
                }
            }
            Spacer(Modifier.height(0.dp))
        }
    }
}

// endregion
