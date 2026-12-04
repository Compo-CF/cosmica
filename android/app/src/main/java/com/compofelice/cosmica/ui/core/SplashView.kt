package com.compofelice.cosmica.ui.core

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.compofelice.cosmica.BuildConfig
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Port of `UI/SplashView.swift` (v3.0.5): a point of light pulses, bursts (flash + shockwave), and the
 * particles settle into a slowly turning spiral galaxy while the wordmark fades in. RootScreen shows it
 * for ~1.7 s on a cold launch and fades it out.
 */
@Composable
fun SplashView(modifier: Modifier = Modifier) {
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) {
            withFrameNanos { now -> t = ((now - start) / 1e9).toFloat() }
        }
    }
    val time = t.toDouble()
    val wordIn = Splash.clamp((time - 0.6) / 0.4).toFloat()

    Box(modifier.fillMaxSize().background(Color.Black)) {
        Canvas(Modifier.fillMaxSize()) { Splash.draw(this, time) }

        Column(
            Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Spacer(Modifier.weight(1f))
            Text(
                "COSMICA",
                style = TextStyle(
                    fontSize = 40.sp, fontWeight = FontWeight.Black, color = Color.White,
                    letterSpacing = (8 + 22 * (1 - wordIn)).sp,
                    shadow = Shadow(SysColor.purple.copy(alpha = 0.8f), Offset.Zero, 36f),
                ),
                modifier = Modifier.alpha(wordIn),
            )
            Text(
                Splash.versionLine,
                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, fontFamily = FontFamily.Monospace,
                    color = Color.White.copy(alpha = 0.5f)),
                modifier = Modifier.alpha(Splash.clamp((time - 0.9) / 0.3).toFloat()),
            )
            Spacer(Modifier.height(90.dp))
        }

        // Burst flash
        val flash = (0.35 * Splash.pulse(time, Splash.BURST_AT, 0.12)).toFloat()
        if (flash > 0f) Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = flash)))
    }
}

private object Splash {
    /** Seconds into the animation when the point of light bursts. */
    const val BURST_AT = 0.25
    /** How long particles take to travel to their place in the galaxy. */
    const val SETTLE = 0.65

    /** "v4.0.7 (1)": versionName + versionCode of the running build. */
    val versionLine: String = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"

    class Particle(val x: Double, val y: Double, val size: Double, val brightness: Double, val color: Color)

    /** Same LCG and layout as iOS, so the galaxy matches. */
    val particles: List<Particle> = run {
        var seed = 0xC051CAL
        fun rand(): Double {
            seed = seed * 6364136223846793005L + 1442695040888963407L
            return (seed ushr 11).toDouble() / (1L shl 53).toDouble()
        }
        val pink = Triple(1.0, 0.43, 0.84)
        val purple = Triple(0.65, 0.41, 1.0)
        val cyan = Triple(0.31, 0.73, 0.9)
        fun mix(a: Triple<Double, Double, Double>, b: Triple<Double, Double, Double>, t: Double) = Color(
            (a.first + (b.first - a.first) * t).toFloat(),
            (a.second + (b.second - a.second) * t).toFloat(),
            (a.third + (b.third - a.third) * t).toFloat(),
        )
        List(320) { i ->
            val u = rand().pow(0.85)
            val theta = u * 2.6 * PI + (i % 2) * PI + (rand() - 0.5) * 0.5
            val r = 0.12 + 0.88 * u + (rand() - 0.5) * 0.08
            val knot = rand() < 0.08
            val color = if (knot) Color(1f, 0.9f, 0.97f)
            else if (u < 0.45) mix(pink, purple, u / 0.45) else mix(purple, cyan, (u - 0.45) / 0.55)
            val size = if (knot) 5 + rand() * 3 else 1.6 + rand() * 2.2
            val brightness = if (knot) 1.0 else 0.55 + rand() * 0.45
            Particle(r * cos(theta), r * sin(theta), size, brightness, color)
        }
    }

    fun draw(scope: DrawScope, t: Double) = with(scope) {
        val density = this.density
        val center = Offset(size.width / 2f, size.height * 0.42f)
        val radius = min(size.width, size.height) * 0.42
        val progress = clamp((t - BURST_AT) / SETTLE)
        val travel = easeOutBack(progress)
        val spin = t * 0.22

        // Shockwave ring (a tilted ellipse)
        if (t > BURST_AT && progress < 1) {
            val r = (radius * 1.35 * easeOut(progress)).toFloat()
            drawOval(
                color = Color(0.85f, 0.7f, 1f).copy(alpha = (0.7 * (1 - progress)).toFloat()),
                topLeft = Offset(center.x - r, center.y - r * 0.6f),
                size = Size(r * 2, r * 1.2f),
                style = Stroke(width = 3 * density),
            )
        }

        if (t > BURST_AT) {
            // Soft glow pass (iOS blurs this layer; here: bigger, fainter dots), then the sharp pass.
            drawParticles(this, center, radius, travel, spin, scale = 2.2 * density, alpha = 0.22)
            drawParticles(this, center, radius, travel, spin, scale = 1.0 * density, alpha = 1.0)
        }

        // Core: a point that pulses before the burst, then the galaxy's bright heart.
        val before = clamp(t / BURST_AT)
        val coreR = (if (t < BURST_AT) 4 + 6 * before else 10 + 26 * easeOut(progress)) * density
        val coreA = if (t < BURST_AT) 0.6 + 0.4 * sin(before * PI * 3) else 0.95
        val a = coreA.toFloat().coerceIn(0f, 1f)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(1f, 0.95f, 0.85f).copy(alpha = a), Color(1f, 0.6f, 0.85f).copy(alpha = a * 0.5f), Color.Transparent),
                center = center, radius = (coreR * 2.5).toFloat().coerceAtLeast(1f),
            ),
            radius = (coreR * 2.5).toFloat(),
            center = center,
        )
    }

    private fun drawParticles(scope: DrawScope, center: Offset, radius: Double, travel: Double, spin: Double,
                              scale: Double, alpha: Double) {
        val c = cos(spin)
        val s = sin(spin)
        for (p in particles) {
            val x = p.x * radius * travel
            val y = p.y * radius * travel
            val rx = x * c - y * s
            val ry = (x * s + y * c) * 0.55
            val d = p.size * scale
            scope.drawCircle(
                color = p.color.copy(alpha = (alpha * p.brightness).toFloat().coerceIn(0f, 1f)),
                radius = (d / 2).toFloat(),
                center = Offset((center.x + rx).toFloat(), (center.y + ry).toFloat()),
            )
        }
    }

    fun clamp(x: Double): Double = min(max(x, 0.0), 1.0)
    private fun easeOut(x: Double): Double = 1 - (1 - x).pow(3)
    private fun easeOutBack(x: Double): Double {
        val c1 = 1.4
        val c3 = c1 + 1
        return 1 + c3 * (x - 1).pow(3) + c1 * (x - 1).pow(2)
    }
    fun pulse(t: Double, at: Double, width: Double): Double = if (t < at) 0.0 else max(0.0, 1 - (t - at) / width)
}
