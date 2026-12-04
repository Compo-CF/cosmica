package com.compofelice.cosmica.ui.core

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Adjust
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BubbleChart
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flare
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SettingsInputAntenna
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.compofelice.cosmica.LocalApp
import com.compofelice.cosmica.game.model.Rgb
import com.compofelice.cosmica.game.model.TrailEvent
import com.compofelice.cosmica.game.model.TrailRGB
import com.compofelice.cosmica.game.services.KeyValueStore

/**
 * Subscribes the calling composable to engine changes (`engine.version`) and returns the version.
 * Call it in every composable that reads `engine.state`, so it recomposes on each tick / mutation.
 */
@Composable
fun engineTick(): Long = LocalApp.current.engine.version.collectAsStateWithLifecycle().value

/** SwiftUI `Color(red:green:blue:)` from the engine's colour types. */
fun Rgb.toColor(): Color = Color(red.toFloat(), green.toFloat(), blue.toFloat())
fun TrailRGB.toColor(): Color = Color(r.toFloat(), g.toFloat(), b.toFloat())
val TrailEvent.color: Color get() = tint.toColor()

/** iOS system colours (dark appearance). */
object SysColor {
    val orange = Color(0xFFFF9F0A)
    val yellow = Color(0xFFFFD60A)
    val green = Color(0xFF30D158)
    val cyan = Color(0xFF64D2FF)
    val blue = Color(0xFF0A84FF)
    val indigo = Color(0xFF5E5CE6)
    val purple = Color(0xFFBF5AF2)
    val pink = Color(0xFFFF375F)
    val red = Color(0xFFFF453A)
    /** The Observatory / challenge star gold (iOS `Color(red: 1.0, green: 0.80, blue: 0.32)`). */
    val star = Color(1.0f, 0.80f, 0.32f)
}

/** SF Symbol name (as stored in the engine catalogs) to the closest Material icon. */
fun sfIcon(name: String): ImageVector = when (name) {
    "binoculars", "eye.fill" -> Icons.Filled.Visibility
    "building.2" -> Icons.Filled.Apartment
    "antenna.radiowaves.left.and.right" -> Icons.Filled.SettingsInputAntenna
    "scope" -> Icons.Filled.GpsFixed
    "moon.stars", "moon.stars.fill" -> Icons.Filled.NightsStay
    "sparkles" -> Icons.Filled.AutoAwesome
    "sun.max" -> Icons.Filled.WbSunny
    "tornado" -> Icons.Filled.Air
    "globe.americas.fill", "globe.europe.africa.fill" -> Icons.Filled.Public
    "circle.hexagongrid", "circle.hexagongrid.fill" -> Icons.Filled.BubbleChart
    "cube.transparent.fill" -> Icons.Filled.ViewInAr
    "waveform.path", "waveform.path.ecg" -> Icons.Filled.GraphicEq
    "flame.fill" -> Icons.Filled.LocalFireDepartment
    "flame.circle.fill" -> Icons.Filled.Whatshot
    "burst.fill" -> Icons.Filled.Flare
    "clock.arrow.circlepath" -> Icons.Filled.History
    "tag.fill" -> Icons.Filled.LocalOffer
    "airplane.departure" -> Icons.Filled.FlightTakeoff
    "sparkle.magnifyingglass" -> Icons.Filled.Search
    "circle.dotted.and.circle", "circle.circle.fill" -> Icons.Filled.Adjust
    "atom" -> Icons.Filled.Science
    "map" -> Icons.Filled.Map
    "crown.fill" -> Icons.Filled.EmojiEvents
    "seal.fill", "checkmark.seal.fill" -> Icons.Filled.Verified
    "infinity.circle.fill" -> Icons.Filled.AllInclusive
    "calendar" -> Icons.Filled.CalendarToday
    "hand.tap.fill" -> Icons.Filled.TouchApp
    "star.circle.fill" -> Icons.Filled.Stars
    "chart.line.uptrend.xyaxis" -> Icons.AutoMirrored.Filled.TrendingUp
    "snowflake" -> Icons.Filled.AcUnit
    "wand.and.stars", "wand.and.stars.inverse" -> Icons.Filled.AutoFixHigh
    "gift.fill" -> Icons.Filled.CardGiftcard
    else -> Icons.Filled.AutoAwesome
}

/** The ◈ diamond chip glyph (SF `diamond.fill`), drawn as a rotated square. */
@Composable
fun ShardDiamond(color: Color = SysColor.cyan, size: Dp = 9.dp) {
    Box(Modifier.size(size).rotate(45f).background(color))
}

/** Light tap haptic (iOS `haptics.tap()` / `.purchase()` / `.upgrade()`). */
fun HapticFeedback.light() = performHapticFeedback(HapticFeedbackType.TextHandleMove)
/** Stronger haptic for a commit / claim moment. */
fun HapticFeedback.strong() = performHapticFeedback(HapticFeedbackType.LongPress)

// region Prefs (iOS @AppStorage)

object CorePrefs {
    const val HAS_SEEN_ONBOARDING = "hasSeenOnboarding"
    const val HAS_SEEN_WHATS_NEW = "hasSeenWhatsNew_android_4_0"
    const val BUY_MODE = "generatorBuyMode"
    /** iOS IAPManager.boostNudgeLastShownKey (epoch seconds). */
    const val BOOST_NUDGE_LAST_SHOWN = "cosmica.boost.nudge.lastShownAt"
}

fun KeyValueStore.getBool(key: String, default: Boolean = false): Boolean =
    getString(key)?.toBooleanStrictOrNull() ?: default

fun KeyValueStore.putBool(key: String, value: Boolean) = putString(key, value.toString())

// endregion

// region Open-sheet tracker

/**
 * Counts sheets this package presents on its own (generator detail, seasonal trail), so RootScreen's
 * timed sheets (trial-end offer) wait instead of stacking on top (iOS checked the top view controller).
 */
object OpenSheets {
    var count by mutableIntStateOf(0)
        private set

    internal fun inc() { count += 1 }
    internal fun dec() { count = maxOf(0, count - 1) }
}

/** Call inside a sheet's content: counts it as open while it is composed. */
@Composable
fun TrackOpenSheet() {
    DisposableEffect(Unit) {
        OpenSheets.inc()
        onDispose { OpenSheets.dec() }
    }
}

// endregion
