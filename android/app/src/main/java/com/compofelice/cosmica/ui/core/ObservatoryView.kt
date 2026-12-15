package com.compofelice.cosmica.ui.core

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.compofelice.cosmica.LocalApp
import com.compofelice.cosmica.game.Big
import com.compofelice.cosmica.game.Formatter
import com.compofelice.cosmica.game.model.CosmicEvent
import com.compofelice.cosmica.game.model.GameState
import com.compofelice.cosmica.game.model.OrbSkin
import com.compofelice.cosmica.game.secondsBetween
import com.compofelice.cosmica.ui.design.DS
import com.compofelice.cosmica.ui.design.DSLayer
import com.compofelice.cosmica.ui.design.DSLayerBackground
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Port of `UI/ObservatoryView.swift`: the main screen. Currency HUD, tier strip, seasonal trail
 * banner, Cosmic Event banner, the tap orb (with the boost chip), the buy-mode picker and the
 * generator list. The banner ad lives in RootScreen above the navigation bar.
 */
@Composable
fun ObservatoryView() {
    engineTick()
    val engine = LocalApp.current.engine
    val state = engine.state
    val (buyMode, setBuyMode) = rememberBuyMode()

    Box(Modifier.fillMaxSize()) {
        DSLayerBackground(homeLayer(state))
        StarField()
        // v4.0.9 — banner overlap fix (iOS 1-star review "banner ads cover the upgrades completely").
        // The banner is in RootScreen's bottomBar, so it never draws over this screen, but on short
        // phones with event banners and a large font scale the fixed header + 170dp orb left the
        // generator list ~0dp tall: the banner sat right where the list should be. Now the orb
        // shrinks (down to MIN_ORB) so the buy picker + list keep MIN_LIST; if even that can't fit,
        // the whole screen scrolls as one list. The HUD chrome caps its font scale at 1.5.
        BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding()) {
            val d = LocalDensity.current
            var headerPx by remember { mutableIntStateOf(0) }
            // Smallest height seen = with the cycling banner showing, so the orb doesn't resize each cycle.
            val seen = remember { mutableStateOf(Dp.Infinity) }
            val height = maxHeight
            SideEffect { if (height < seen.value) seen.value = height }
            val compact = LocalCompactHeight.isCompact()
            val baseOrb: Dp = if (compact) 140.dp else 170.dp
            val vPad: Dp = if (compact) 8.dp else 12.dp
            val room = minOf(height, seen.value) - with(d) { headerPx.toDp() } - MIN_LIST - vPad * 2
            val orbSize = if (headerPx == 0) baseOrb else room.coerceIn(MIN_ORB, baseOrb)
            // Too short even with the smallest orb (small phone + big font + event banners): the whole
            // screen scrolls as one list instead, so the generators are never squeezed out.
            val fits = headerPx == 0 || room >= MIN_ORB
            val hudDensity = Density(d.density, minOf(d.fontScale, 1.5f))
            val header: @Composable () -> Unit = {
                CompositionLocalProvider(LocalDensity provides hudDensity) {
                    Column(Modifier.onSizeChanged { headerPx = it.height }) {
                        CurrencyBar()
                        TierStrip()
                        SeasonalTrailBanner()
                        state.activeEvent?.let { EventBanner(it) }
                    }
                }
            }
            val tapZone: @Composable () -> Unit = {
                CompositionLocalProvider(LocalDensity provides hudDensity) {
                    Box(Modifier.fillMaxWidth()) {
                        TapZone(orbSize, vPad)
                        BoostChip(Modifier.align(Alignment.TopEnd))
                    }
                }
            }
            val claimable = engine.challengeClaimable
            // iOS shows the Weekly Challenge on the Big Bang tab; on Android it sits in this list:
            // on top while a reward waits to be claimed, otherwise after the generators.
            val generators: LazyListScope.() -> Unit = {
                if (claimable) item(key = "challenge_top") { WeeklyChallengeCard() }
                items(state.generators.map { it.id }, key = { it }) { id ->
                    GeneratorRow(id, buyMode, Modifier.padding(horizontal = 16.dp))
                }
                if (!claimable) item(key = "challenge_bottom") { WeeklyChallengeCard() }
            }
            if (fits) {
                Column(Modifier.fillMaxSize()) {
                    header()
                    tapZone()
                    BuyModePicker(buyMode, setBuyMode)
                    LazyColumn(
                        Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        content = generators,
                    )
                }
            } else {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item(key = "hud") { header() }
                    item(key = "orb") { tapZone() }
                    item(key = "picker") { BuyModePicker(buyMode, setBuyMode) }
                    generators()
                }
            }
        }
    }
}

/** v4.0.9 — room the buy picker + generator list always keep, and the smallest the orb may get. */
private val MIN_LIST = 220.dp
private val MIN_ORB = 88.dp

/** v4.0: the sky takes the colour of the furthest layer reached. */
private fun homeLayer(s: GameState): DSLayer = when {
    s.omniverseDoorOpen -> DSLayer.OMNIVERSE
    s.multiverseCount > 0 -> DSLayer.MULTIVERSE
    s.cosmosCount > 0 -> DSLayer.COSMOS
    s.totalBigBangs > 0 -> DSLayer.BIG_BANG
    else -> DSLayer.CORE
}

/** The fixed extra starfield over the layer background (deterministic, so it never reshuffles). */
@Composable
private fun StarField() {
    val stars = remember {
        val rng = Random(0x0C051CA0)
        List(120) { floatArrayOf(rng.nextFloat(), rng.nextFloat(), 0.5f + rng.nextFloat() * 1.6f, 0.3f + rng.nextFloat() * 0.7f) }
    }
    Canvas(Modifier.fillMaxSize()) {
        stars.forEach { s ->
            drawCircle(Color.White.copy(alpha = s[3]), radius = s[2].dp.toPx() / 2f, center = Offset(s[0] * size.width, s[1] * size.height))
        }
    }
}

@Composable
private fun TierStrip() {
    engineTick()
    val engine = LocalApp.current.engine
    val tier = engine.state.currentTier
    val color = tier.color.toColor()
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(sfIcon(tier.symbol), contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        Text(tier.title, style = DS.Typo.body.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold), color = Color.White)
        if (engine.supporterOwned) {
            Row(
                Modifier.clip(CircleShape).background(SysColor.star).padding(horizontal = 7.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(Icons.Filled.Star, contentDescription = null, tint = Color.Black, modifier = Modifier.size(10.dp))
                Text("Supporter", style = DS.Typo.caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold), color = Color.Black)
            }
        }
        Spacer(Modifier.weight(1f))
        Text("×" + String.format(java.util.Locale.US, "%.2f", tier.multiplier),
            style = DS.Typo.caption.copy(fontWeight = FontWeight.Bold), color = color)
    }
}

/** Live banner while a Cosmic Event runs, with its countdown. */
@Composable
private fun EventBanner(event: CosmicEvent) {
    engineTick()
    val engine = LocalApp.current.engine
    val exp = engine.state.activeEventExpiresAt
    val secs = if (exp == null) 0.0 else maxOf(0.0, secondsBetween(exp, engine.clock()))
    val shape = RoundedCornerShape(10.dp)
    Row(
        Modifier
            .padding(horizontal = 16.dp)
            .padding(top = 2.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(SysColor.orange.copy(alpha = 0.28f), SysColor.red.copy(alpha = 0.14f))))
            .border(1.dp, SysColor.orange.copy(alpha = 0.5f), shape)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(sfIcon(event.symbol), contentDescription = null, tint = SysColor.orange, modifier = Modifier.size(20.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(event.name, style = DS.Typo.body.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold), color = Color.White)
            Text(event.detail, style = DS.Typo.caption, color = SysColor.orange)
        }
        Text(Formatter.duration(secs), style = DS.Typo.caption.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
            color = SysColor.orange)
    }
}

/**
 * v3.4.1 boost chip by the orb: the time left while a boost runs; otherwise, once a rewarded ad is
 * loaded and the player has 10+ generators, a free boost offer. Hidden when there's nothing to show.
 */
@Composable
private fun BoostChip(modifier: Modifier) {
    engineTick()
    val app = LocalApp.current
    val engine = app.engine
    val haptics = LocalHapticFeedback.current
    val state = engine.state
    val exp = state.adBoostExpiresAt
    val left = if (exp == null) 0.0 else maxOf(0.0, secondsBetween(exp, engine.clock()))
    if (left > 0) {
        Row(
            modifier
                .padding(end = 12.dp)
                .clip(CircleShape)
                .background(SysColor.yellow)
                .padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(Icons.Filled.Bolt, contentDescription = null, tint = Color.Black, modifier = Modifier.size(13.dp))
            Text("${GameState.boostText(state.boostMultiplier)} · ${Formatter.duration(left)}",
                style = DS.Typo.caption.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"), color = Color.Black)
        }
    } else if (app.rewardedReady && state.totalGeneratorsBought >= 10) {
        Row(
            modifier
                .padding(end = 12.dp)
                .clip(CircleShape)
                .background(SysColor.yellow.copy(alpha = 0.15f))
                .border(1.dp, SysColor.yellow.copy(alpha = 0.5f), CircleShape)
                .clickable {
                    app.watchAd("chip_boost") {
                        engine.grantAdBoost()
                        haptics.strong()
                    }
                }
                .padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(Icons.Filled.PlayCircle, contentDescription = null, tint = SysColor.yellow, modifier = Modifier.size(13.dp))
            Text("2× free · ${engine.boostLabel(3600.0)}", style = DS.Typo.caption.copy(fontWeight = FontWeight.SemiBold),
                color = SysColor.yellow)
        }
    }
}

private class Floater(val id: Long, val value: Big, val dx: Float)

/** The tap orb: radial glow in the skin / tier colour, sparkles glyph, and "+X" floaters on each tap. */
@Composable
private fun TapZone(orbSize: Dp, vPad: Dp) {
    engineTick()
    val app = LocalApp.current
    val engine = app.engine
    val haptics = LocalHapticFeedback.current
    val floats = remember { mutableStateListOf<Floater>() }
    val interaction = remember { MutableInteractionSource() }

    val skin = OrbSkin.resolve(
        picked = app.prefs.getString(OrbSkin.storageKey) ?: "",
        legacyGolden = app.prefs.getBool(OrbSkin.legacyGoldenKey, default = true),
        state = engine.state, supporter = engine.supporterOwned, premium = engine.premiumOwned,
    )
    val orbColor = skin.core?.toColor() ?: engine.state.currentTier.color.toColor()
    val skinned = skin != OrbSkin.tier
    val accent = skin.accent.toColor()

    Box(
        Modifier
            .fillMaxWidth()
            .clickable(interactionSource = interaction, indication = null) {
                val v = engine.manualTap()
                haptics.light()
                floats.add(Floater(System.nanoTime(), v, Random.nextFloat() * 80f - 40f))
            },
        contentAlignment = Alignment.Center,
    ) {
        // v4.0.9 — orb size comes from ObservatoryView (smaller on short screens so the list has room).
        val symbolSize: Dp = orbSize * (48f / 170f)
        Box(Modifier.padding(vertical = vPad).size(orbSize), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(orbSize)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            0f to orbColor.copy(alpha = 0.9f),
                            0.5f to (if (skinned) accent else orbColor).copy(alpha = 0.2f),
                            1f to Color.Transparent,
                        ),
                    ),
            )
            Icon(
                Icons.Filled.AutoAwesome, contentDescription = "Tap for Stardust",
                tint = if (skinned) Color.White.copy(alpha = 0.95f) else Color.White,
                modifier = Modifier
                    .size(symbolSize)
                    .shadow(if (skinned) 20.dp else 14.dp, CircleShape, clip = false, ambientColor = orbColor, spotColor = orbColor),
            )
            if (skinned) {
                // A soft accent wash over the glyph (iOS draws a white-to-accent gradient on the symbol).
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = accent.copy(alpha = 0.45f),
                    modifier = Modifier.size(symbolSize).offset(y = 1.dp))
            }
            floats.forEach { f ->
                androidx.compose.runtime.key(f.id) {
                    FloaterText(f, orbSize) { floats.remove(f) }
                }
            }
            // S-02 (PrimeTestLab): new players saw a glowing star and no instruction. A pulsing hint sits
            // over the bottom of the orb (no layout change) until the first 10 taps ever.
            if (engine.state.totalTaps < FIRST_RUN_TAP_HINT) TapHint(Modifier.align(Alignment.BottomCenter))
        }
    }
}

private const val FIRST_RUN_TAP_HINT = 10L

@Composable
private fun TapHint(modifier: Modifier) {
    val pulse = androidx.compose.animation.core.rememberInfiniteTransition(label = "tapHint")
    val a by pulse.animateFloat(
        initialValue = 0.55f, targetValue = 1f, label = "tapHintAlpha",
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            tween(900, easing = FastOutSlowInEasing), androidx.compose.animation.core.RepeatMode.Reverse,
        ),
    )
    Text(
        "Tap the orb to earn Stardust ✦",
        style = DS.Typo.caption.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
        color = Color.White, maxLines = 1, softWrap = false,
        modifier = modifier
            .wrapContentWidth(unbounded = true)
            .alpha(a)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.45f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

@Composable
private fun FloaterText(f: Floater, orbSize: Dp, onDone: () -> Unit) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
        onDone()
    }
    val p = progress.value
    val rise = (orbSize.value * 0.5f + 10f) + 40f * p
    Text(
        "+${Formatter.short(f.value)}",
        style = DS.Typo.title.copy(fontSize = 20.sp), color = Color.White,
        modifier = Modifier
            .offset { IntOffset((f.dx * density).roundToInt(), (-rise * density).roundToInt()) }
            .alpha(1f - p),
    )
}

/** Height-based "compact" check (iOS verticalSizeClass == .compact ≈ short screens / landscape). */
private object LocalCompactHeight {
    @Composable
    fun isCompact(): Boolean = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 700
}
