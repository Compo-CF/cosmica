package com.compofelice.cosmica.ui.design

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin

/**
 * Port of the iOS v4.0 design system (`UI/Design/DS.swift`): one card / button / row vocabulary and a
 * colour world per prestige layer. Big Bang violet, Cosmos cyan, Multiverse indigo, Omniverse gold.
 * Screens should use these instead of styling their own.
 */
enum class DSLayer(val accent: Color, val accent2: Color, val depth: Color) {
    CORE(Color(0.93f, 0.36f, 0.95f), Color(1.00f, 0.55f, 0.35f), Color(0.06f, 0.03f, 0.10f)),
    BIG_BANG(Color(0.72f, 0.45f, 1.00f), Color(1.00f, 0.45f, 0.70f), Color(0.09f, 0.03f, 0.14f)),
    COSMOS(Color(0.30f, 0.88f, 1.00f), Color(0.60f, 0.55f, 1.00f), Color(0.02f, 0.07f, 0.12f)),
    MULTIVERSE(Color(0.52f, 0.46f, 1.00f), Color(1.00f, 0.48f, 0.27f), Color(0.05f, 0.04f, 0.14f)),
    OMNIVERSE(Color(1.00f, 0.80f, 0.38f), Color(0.35f, 0.95f, 0.85f), Color(0.11f, 0.08f, 0.02f));

    val gradient: Brush get() = Brush.horizontalGradient(listOf(accent, accent2))
}

object DS {
    object Space { val xs = 4.dp; val s = 8.dp; val m = 12.dp; val l = 16.dp; val xl = 24.dp }
    val radius = 16.dp
    val gutter = 16.dp

    /** Secondary / tertiary text greys (SwiftUI .secondary / .tertiary on dark). */
    val secondary = Color(0xFFA9A3B8)
    val tertiary = Color(0xFF6E6880)
    /** Stardust / shards / gold glyph colours used across the HUD. */
    val stardust = Color(0xFFF2D27A)
    val shards = Color(0xFFB98CFF)
    val gold = Color(0xFFFFC94D)

    /** Rounded-ish type scale (Android has no SF Rounded; system sans, heavier weights). */
    object Typo {
        val hero = TextStyle(fontSize = 34.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.SansSerif)
        val title = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.SansSerif)
        val headline = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.SansSerif)
        val body = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal)
        val caption = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Normal)
        val number = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.SansSerif,
            fontFeatureSettings = "tnum")
    }
}

/** App theme: dark Material3 wrapped in a Surface so text never renders black-on-dark (S-Tier build 6 lesson). */
@Composable
fun CosmicaTheme(content: @Composable () -> Unit) {
    val scheme = darkColorScheme(
        primary = DSLayer.CORE.accent, secondary = DSLayer.CORE.accent2,
        background = DSLayer.CORE.depth, surface = Color(0xFF1A1426), onSurface = Color.White, onBackground = Color.White,
    )
    MaterialTheme(colorScheme = scheme) {
        Surface(color = DSLayer.CORE.depth, contentColor = Color.White, modifier = Modifier.fillMaxSize()) { content() }
    }
}

// region Card

/** The one card style: translucent fill + a faint wash and hairline in the layer's accent. */
fun Modifier.dsCard(layer: DSLayer = DSLayer.CORE, highlighted: Boolean = false): Modifier {
    val shape = RoundedCornerShape(DS.radius)
    return this
        .padding(horizontal = DS.gutter)
        .fillMaxWidth()
        .clip(shape)
        .background(Color.White.copy(alpha = 0.06f))
        .background(Brush.linearGradient(listOf(layer.accent.copy(alpha = if (highlighted) 0.22f else 0.10f), Color.Transparent)))
        .border(1.dp, layer.accent.copy(alpha = if (highlighted) 0.55f else 0.18f), shape)
        .padding(DS.Space.l)
}

@Composable
fun DSCard(layer: DSLayer = DSLayer.CORE, highlighted: Boolean = false, modifier: Modifier = Modifier,
           content: @Composable () -> Unit) {
    Column(modifier.dsCard(layer, highlighted), verticalArrangement = Arrangement.spacedBy(DS.Space.s)) { content() }
}

// endregion

// region Buttons

/** Full-width primary action in the layer's gradient. */
@Composable
fun DSPrimaryButton(text: String, layer: DSLayer = DSLayer.CORE, enabled: Boolean = true, modifier: Modifier = Modifier,
                    onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, spring(dampingRatio = 0.7f), label = "press")
    val shape = RoundedCornerShape(DS.radius)
    Box(
        modifier
            .padding(horizontal = DS.gutter)
            .fillMaxWidth()
            .scale(scale)
            .shadow(if (enabled) (if (pressed) 4.dp else 12.dp) else 0.dp, shape, ambientColor = layer.accent, spotColor = layer.accent)
            .clip(shape)
            .background(if (enabled) layer.gradient else Brush.horizontalGradient(listOf(Color.Gray.copy(alpha = 0.3f), Color.Gray.copy(alpha = 0.3f))))
            .clickable(interactionSource = source, indication = null, enabled = enabled, onClick = onClick)
            .heightIn(min = 54.dp)
            .padding(horizontal = DS.Space.m, vertical = DS.Space.s),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = DS.Typo.headline, color = if (enabled) Color.Black else DS.secondary, textAlign = TextAlign.Center)
    }
}

/** Compact price / buy pill. */
@Composable
fun DSPillButton(text: String, layer: DSLayer = DSLayer.CORE, enabled: Boolean = true, modifier: Modifier = Modifier,
                 onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, spring(dampingRatio = 0.7f), label = "pill")
    Box(
        modifier
            .scale(scale)
            .clip(CircleShape)
            .background(if (enabled) layer.gradient else Brush.horizontalGradient(listOf(Color.Gray.copy(alpha = 0.28f), Color.Gray.copy(alpha = 0.28f))))
            .clickable(interactionSource = source, indication = null, enabled = enabled, onClick = onClick)
            .padding(vertical = 7.dp, horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = DS.Typo.number, color = if (enabled) Color.Black else DS.secondary)
    }
}

// endregion

// region Rows & headers

/** Section title with an optional trailing note. */
@Composable
fun DSSectionHeader(title: String, note: String? = null, layer: DSLayer = DSLayer.CORE) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = DS.gutter).padding(top = DS.Space.s),
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(title, style = DS.Typo.title, color = Color.White)
        Spacer(Modifier.weight(1f))
        if (note != null) Text(note, style = DS.Typo.caption, color = layer.accent)
    }
}

/** Navigation row into a layer: glowing icon, title, one-line status, optional badge. */
@Composable
fun DSLinkRow(layer: DSLayer, icon: ImageVector, title: String, subtitle: String, badge: String? = null,
              onClick: () -> Unit) {
    Row(
        Modifier.clickable(onClick = onClick).dsCard(layer),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(DS.Space.m),
    ) {
        Box(Modifier.size(42.dp).clip(CircleShape).background(layer.accent.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = layer.accent, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = DS.Typo.headline, color = Color.White)
            Text(subtitle, style = DS.Typo.caption, color = DS.secondary, maxLines = 2)
        }
        if (badge != null) {
            Text(
                badge, style = DS.Typo.caption.copy(fontWeight = FontWeight.Bold), color = layer.accent,
                modifier = Modifier.clip(CircleShape).background(layer.accent.copy(alpha = 0.22f)).padding(vertical = 3.dp, horizontal = 8.dp),
            )
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = DS.tertiary)
    }
}

/** Label / value line inside a card. */
@Composable
fun DSStatRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = DS.Typo.body, color = DS.secondary)
        Spacer(Modifier.weight(1f).width(DS.Space.s))
        Text(value, style = DS.Typo.number, color = Color.White)
    }
}

// endregion

// region Layer background

/** Slowly drifting nebula in the layer's colours over deep space (deterministic stars, gentle twinkle). */
@Composable
fun DSLayerBackground(layer: DSLayer, modifier: Modifier = Modifier, animate: Boolean = true) {
    var t by remember { mutableFloatStateOf(0f) }
    if (animate) {
        LaunchedEffect(Unit) {
            val start = System.nanoTime()
            while (true) {
                kotlinx.coroutines.delay(50)
                t = ((System.nanoTime() - start) / 1e9).toFloat()
            }
        }
    }
    val stars = remember { DSStars.generate(7L, 70) }
    Canvas(modifier.fillMaxSize()) {
        drawRect(layer.depth)
        val c1 = Offset(size.width * (0.25f + 0.08f * sin(t / 9f)), size.height * (0.18f + 0.05f * cos(t / 11f)))
        drawRect(Brush.radialGradient(listOf(layer.accent.copy(alpha = 0.28f), Color.Transparent), center = c1, radius = 420.dp.toPx()))
        val c2 = Offset(size.width * (0.85f + 0.06f * cos(t / 13f)), size.height * (0.75f + 0.06f * sin(t / 7f)))
        drawRect(Brush.radialGradient(listOf(layer.accent2.copy(alpha = 0.18f), Color.Transparent), center = c2, radius = 380.dp.toPx()))
        stars.forEachIndexed { i, s ->
            val a = 0.25f + 0.45f * (0.5f + 0.5f * sin(t * (0.6f + (i % 5) * 0.15f) + s.phase))
            drawCircle(Color.White.copy(alpha = a), radius = s.r.dp.toPx() / 2f, center = Offset(s.x * size.width, s.y * size.height))
        }
    }
}

private object DSStars {
    class Star(val x: Float, val y: Float, val r: Float, val phase: Float)

    /** SplitMix64, same sequence as the iOS DSSplitMix so the sky matches. */
    fun generate(seed: Long, count: Int): List<Star> {
        var state = seed
        fun next(): Double {
            state += -0x61c8864680b583ebL
            var z = state
            z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
            z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
            return ((z xor (z ushr 31)) ushr 11).toDouble() / (1L shl 53).toDouble()
        }
        return List(count) {
            val x = next().toFloat(); val y = next().toFloat()
            val r = (0.6 + next() * 1.4).toFloat(); val phase = (next() * 6.28).toFloat()
            Star(x, y, r, phase)
        }
    }
}

// endregion
