package com.compofelice.cosmica.ui.prestige

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Adjust
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.BlurCircular
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Camera
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Flare
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Hexagon
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HourglassFull
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.SettingsSuggest
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material.icons.filled.Tornado
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.compofelice.cosmica.LocalApp
import com.compofelice.cosmica.game.engine.GameEngine
import com.compofelice.cosmica.game.model.Rgb
import com.compofelice.cosmica.ui.design.DS

/**
 * Shared bits for the prestige screens (Big Bang tab): engine observation, SF Symbol -> Material icon
 * mapping, the SwiftUI system colours the iOS views use, a progress bar, the top bar and dialogs.
 */

/** Engine for this composable, re-read every time `engine.version` ticks (the read subscribes the caller's scope). */
@Composable
internal fun rememberEngine(): GameEngine {
    val engine = LocalApp.current.engine
    @Suppress("UNUSED_VARIABLE")
    val tick = engine.version.collectAsStateWithLifecycle().value
    return engine
}

/** SwiftUI system colours on a dark background (iOS dark-mode values). */
internal object IOS {
    val cyan = Color(0xFF64D2FF)
    val orange = Color(0xFFFF9F0A)
    val purple = Color(0xFFBF5AF2)
    val indigo = Color(0xFF5E5CE6)
    val green = Color(0xFF30D158)
    val red = Color(0xFFFF453A)
    val pink = Color(0xFFFF375F)
    val gray = Color(0xFF8E8E93)

    /** The iridescent palette shared by Absolute Ascension and True Cosmos. */
    val magenta = Color(1.0f, 0.55f, 0.90f)
    val violet = Color(0.55f, 0.20f, 0.95f)
    val aqua = Color(0.30f, 0.90f, 1.00f)
    val amber = Color(1.0f, 0.72f, 0.20f)
}

/** "Ultra thin material" stand-in. */
internal val ThinMaterial = Color.White.copy(alpha = 0.08f)

internal fun Rgb.toColor(): Color = Color(red.toFloat(), green.toFloat(), blue.toFloat())

/** "#RRGGBB" / "RRGGBB" -> Color (iOS `Color(hex:)`). */
internal fun hexColor(hex: String): Color {
    val h = hex.filter { it.isLetterOrDigit() }
    val v = h.toLongOrNull(16) ?: 0xFFFFFFL
    val r = ((v shr 16) and 0xFF).toInt()
    val g = ((v shr 8) and 0xFF).toInt()
    val b = (v and 0xFF).toInt()
    return Color(r, g, b)
}

/** Closest Material icon for an iOS SF Symbol name. */
internal fun sfIcon(name: String): ImageVector = when (name) {
    "sparkles" -> Icons.Filled.AutoAwesome
    "sparkle" -> Icons.Filled.Star
    "infinity", "infinity.circle", "infinity.circle.fill" -> Icons.Filled.AllInclusive
    "burst.fill" -> Icons.Filled.Flare
    "scope" -> Icons.Filled.GpsFixed
    "hand.tap.fill" -> Icons.Filled.TouchApp
    "diamond.fill", "rhombus.fill" -> Icons.Filled.Diamond
    "star.circle.fill" -> Icons.Filled.Stars
    "moon.stars" -> Icons.Filled.NightsStay
    "moon.zzz.fill" -> Icons.Filled.Bedtime
    "circle.hexagonpath.fill", "hexagon.righthalf.filled" -> Icons.Filled.Hexagon
    "seal.fill", "checkmark.seal.fill" -> Icons.Filled.Verified
    "leaf.fill", "leaf.circle.fill" -> Icons.Filled.Eco
    "gearshape.2.fill" -> Icons.Filled.SettingsSuggest
    "gearshape.arrow.triangle.2.circlepath" -> Icons.Filled.Autorenew
    "circle.dotted.and.circle" -> Icons.Filled.BlurCircular
    "aqi.medium" -> Icons.Filled.Grain
    "waveform" -> Icons.Filled.GraphicEq
    "tornado" -> Icons.Filled.Tornado
    "sunrise" -> Icons.Filled.WbTwilight
    "speaker.slash" -> Icons.Filled.VolumeOff
    "sparkle.magnifyingglass" -> Icons.Filled.TravelExplore
    "shippingbox.fill" -> Icons.Filled.Inventory2
    "hourglass.circle.fill" -> Icons.Filled.HourglassFull
    "hand.raised" -> Icons.Filled.PanTool
    "hammer.circle.fill" -> Icons.Filled.Construction
    "globe.europe.africa.fill" -> Icons.Filled.Public
    "flame.fill" -> Icons.Filled.Whatshot
    "flame.circle.fill" -> Icons.Filled.LocalFireDepartment
    "eye.fill" -> Icons.Filled.Visibility
    "crown.fill" -> Icons.Filled.WorkspacePremium
    "cpu.fill" -> Icons.Filled.Memory
    "cloud.fog" -> Icons.Filled.Cloud
    "clock.arrow.circlepath" -> Icons.Filled.History
    "circle.hexagongrid", "circle.hexagongrid.fill", "circle.hexagongrid.circle.fill" -> Icons.Filled.Hub
    "circle.circle.fill" -> Icons.Filled.Adjust
    "camera.aperture" -> Icons.Filled.Camera
    "building.columns.fill" -> Icons.Filled.AccountBalance
    "bolt.fill", "bolt.badge.clock.fill" -> Icons.Filled.Bolt
    "binoculars" -> Icons.Filled.Explore
    "atom" -> Icons.Filled.Science
    "map" -> Icons.Filled.Map
    "rosette" -> Icons.Filled.MilitaryTech
    "lock.fill" -> Icons.Filled.Lock
    "arrow.counterclockwise.circle.fill" -> Icons.Filled.Restore
    "cart.fill" -> Icons.Filled.ShoppingCart
    "wand.and.stars" -> Icons.Filled.AutoFixHigh
    else -> Icons.Filled.AutoAwesome
}

/** Paints the content (text, icon) with [brush], like SwiftUI `.foregroundStyle(LinearGradient)`. */
internal fun Modifier.gradientTint(brush: Brush): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(brush, blendMode = BlendMode.SrcAtop)
    }

/** A thin rounded progress bar (SwiftUI `ProgressView(value:)` with `.tint`). */
@Composable
internal fun PBar(progress: Double, color: Color, modifier: Modifier = Modifier) {
    val p = if (progress.isNaN()) 0f else progress.coerceIn(0.0, 1.0).toFloat()
    Box(
        modifier
            .fillMaxWidth()
            .height(5.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.12f)),
    ) {
        Box(Modifier.fillMaxWidth(p).height(5.dp).clip(CircleShape).background(color))
    }
}

/** Small icon + text label (SwiftUI `Label`). */
@Composable
internal fun IconLabel(icon: ImageVector, text: String, color: Color, fontSize: Int = 12, bold: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size((fontSize + 3).dp))
        Text(text, color = color, fontSize = fontSize.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
    }
}

/** Text styles approximating the SwiftUI ones the iOS views use. */
internal object PT {
    val headline = DS.Typo.headline
    val subheadline = DS.Typo.body.copy(fontSize = 15.sp)
    val subheadlineBold = DS.Typo.body.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold)
    val caption = DS.Typo.caption
    val captionBold = DS.Typo.caption.copy(fontWeight = FontWeight.Bold)
    val caption2 = DS.Typo.caption.copy(fontSize = 11.sp)
    val caption2Italic = DS.Typo.caption.copy(fontSize = 11.sp, fontStyle = FontStyle.Italic)
    val title2Bold = DS.Typo.title
    val title3Bold = DS.Typo.title.copy(fontSize = 20.sp)
    val callout = DS.Typo.body.copy(fontSize = 16.sp)
}

/**
 * A pushed screen inside the Big Bang tab: fixed top bar (back arrow + title) over [background],
 * scrolling content below.
 */
@Composable
internal fun PrestigePage(
    title: String,
    onBack: (() -> Unit)?,
    background: @Composable () -> Unit,
    spacing: Dp = 22.dp,
    largeTitle: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        background()
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.85f))
                    .statusBarsPadding()
                    .heightIn(min = 52.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                } else {
                    Spacer(Modifier.width(12.dp))
                }
                Text(
                    title,
                    style = if (largeTitle) DS.Typo.hero.copy(fontSize = 30.sp) else DS.Typo.headline,
                    color = Color.White,
                    modifier = Modifier.weight(1f),
                    textAlign = if (largeTitle || onBack == null) TextAlign.Start else TextAlign.Center,
                )
                if (onBack != null) Spacer(Modifier.width(48.dp))
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(spacing),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                content()
            }
        }
    }
}

/** Two-button confirmation (SwiftUI `.confirmationDialog` with a destructive action). */
@Composable
internal fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = true,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1C1726),
        titleContentColor = Color.White,
        textContentColor = DS.secondary,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = { onDismiss(); onConfirm() }) {
                Text(confirmText, color = if (destructive) IOS.red else IOS.cyan, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = Color.White) }
        },
    )
}

/** Big rounded gradient action button with a glow (the iOS collapse / Big Bang buttons). */
@Composable
internal fun GlowButton(text: String, brush: Brush, textColor: Color = Color.White, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(brush)
            .clickable(onClick = onClick)
            .heightIn(min = 54.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = PT.headline, color = textColor, textAlign = TextAlign.Center)
    }
}

/** Green / red requirement capsule (Wonders, Void Wonders). */
@Composable
internal fun ReqPill(text: String, ok: Boolean, icon: ImageVector? = null) {
    val c = if (ok) IOS.green else IOS.red
    Row(
        Modifier.clip(CircleShape).background(c.copy(alpha = 0.18f)).padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = c, modifier = Modifier.size(11.dp))
        Text(text, style = PT.caption2, color = c)
    }
}

/**
 * The shared Wonder card (Cosmic Wonders and Void Wonders have the same layout on iOS):
 * coloured badge, title + level, current effect, flavour, next-level line, requirement pills, build button.
 */
@Composable
internal fun WonderCard(
    title: String,
    symbol: String,
    color: Color,
    level: Int,
    maxLevel: Int,
    effectNow: String,
    effectNext: String,
    flavor: String,
    hasCost: Boolean,
    canBuy: Boolean,
    pills: @Composable () -> Unit,
    onBuild: () -> Unit,
) {
    val built = level > 0
    Column(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(ThinMaterial)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.size(46.dp).clip(CircleShape).background(color.copy(alpha = if (built) 0.9f else 0.35f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (built) sfIcon(symbol) else Icons.Filled.Lock, contentDescription = null,
                    tint = if (built) Color.White else DS.secondary, modifier = Modifier.size(22.dp),
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(title, style = PT.headline, color = Color.White)
                    if (built && maxLevel != 1) Text("Lv $level", style = PT.captionBold, color = color)
                }
                Text(effectNow, style = PT.caption, color = color)
            }
            if (built && !hasCost) {
                Icon(Icons.Filled.Verified, contentDescription = "Maxed", tint = IOS.green, modifier = Modifier.size(24.dp))
            }
        }
        Text(flavor, style = PT.caption2Italic, color = DS.secondary)
        if (hasCost) {
            if (built) Text("Next: $effectNext", style = PT.caption2, color = DS.secondary)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pills()
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (canBuy) color else Color.Gray.copy(alpha = 0.25f))
                    .clickable(enabled = canBuy, onClick = onBuild)
                    .heightIn(min = 40.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (canBuy) (if (built) "Upgrade to Lv ${level + 1}" else "Build") else "Locked",
                    style = PT.subheadlineBold, color = if (canBuy) Color.White else DS.secondary,
                )
            }
        }
    }
}

/** Rounded translucent row background used by the tree / achievement rows. */
internal fun Modifier.thinRow(radius: Dp = 14.dp): Modifier = this
    .padding(horizontal = 16.dp)
    .fillMaxWidth()
    .clip(RoundedCornerShape(radius))
    .background(ThinMaterial)

/** Hairline border helper. */
internal fun Modifier.hairline(color: Color, radius: Dp): Modifier = border(1.dp, color, RoundedCornerShape(radius))
