package com.compofelice.cosmica.ui.core

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Flare
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.compofelice.cosmica.ui.design.DS
import kotlinx.coroutines.launch

private class OnboardingPage(val icon: ImageVector, val color: Color, val title: String, val body: String)

private val onboardingPages = listOf(
    OnboardingPage(
        Icons.Filled.AutoAwesome, Color(0.62f, 0.33f, 0.89f), "Welcome to Cosmica",
        "You're an astronomer charting the universe. Tap the cosmic orb to earn Stardust ✦ — your fundamental currency.",
    ),
    OnboardingPage(
        Icons.Filled.GpsFixed, Color(0.30f, 0.70f, 0.95f), "Build Your Observatory",
        "Spend Stardust on telescopes, probes, and megastructures. Each one earns Stardust automatically — even when the app is closed.",
    ),
    OnboardingPage(
        Icons.Filled.Flare, Color(0.95f, 0.55f, 0.30f), "Big Bang to Ascend",
        "Your first Big Bang unlocks at 10B lifetime Stardust — reset your generators in exchange for Cosmic Shards ◈, " +
            "each granting permanent +2% earnings forever. The longer you wait, the more shards you get.",
    ),
    OnboardingPage(
        Icons.Filled.ShoppingCart, Color(0.40f, 0.85f, 0.50f), "Boost Your Discovery",
        "The Shop offers temporary 2× boosts and offline catch-ups — earned by watching short ads or purchased directly. Have fun, observer.",
    ),
)

/**
 * Port of `UI/OnboardingView.swift`: four paged cards explaining the core loop. [onFinish] sets
 * `hasSeenOnboarding` (RootScreen). No ATT on Android; ad consent is handled by UMP in AdManager.
 * Back can't dismiss it (iOS interactiveDismissDisabled).
 */
@Composable
fun OnboardingView(onFinish: () -> Unit) {
    val pager = rememberPagerState(pageCount = { onboardingPages.size })
    val scope = rememberCoroutineScope()
    val page = pager.currentPage
    val last = onboardingPages.size - 1
    BackHandler(enabled = true) {
        if (page > 0) scope.launch { pager.animateScrollToPage(page - 1) }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color.Black, Color(0.04f, 0f, 0.16f), Color.Black)))
            // Swallow taps so nothing underneath reacts.
            .clickable(enabled = true, indication = null, interactionSource = null) {},
    ) {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { i -> PageCard(onboardingPages[i]) }

            // Page dots
            Row(
                Modifier.fillMaxWidth().padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
                onboardingPages.indices.forEach { i ->
                    Box(
                        Modifier
                            .padding(horizontal = 4.dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (i == page) Color.White else Color.White.copy(alpha = 0.3f)),
                    )
                }
            }

            val color = onboardingPages[page].color
            Box(
                Modifier
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp)
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.horizontalGradient(listOf(color, color.copy(alpha = 0.7f))))
                    .clickable {
                        if (page < last) scope.launch { pager.animateScrollToPage(page + 1) } else onFinish()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(if (page == last) "Start Playing" else "Next", style = DS.Typo.headline, color = Color.White)
            }
        }

        if (page < last) {
            TextButton(onClick = onFinish, modifier = Modifier.align(Alignment.TopEnd).systemBarsPadding().padding(8.dp)) {
                Text("Skip", style = DS.Typo.body, color = DS.secondary)
            }
        }
    }
}

@Composable
private fun PageCard(p: OnboardingPage) {
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Spacer(Modifier.weight(1f))
        Box(Modifier.size(240.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(240.dp)
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(p.color.copy(alpha = 0.8f), p.color.copy(alpha = 0f)))),
            )
            Icon(
                p.icon, contentDescription = null, tint = Color.White,
                modifier = Modifier.size(80.dp).shadow(20.dp, CircleShape, ambientColor = p.color, spotColor = p.color, clip = false),
            )
        }
        Text(p.title, style = DS.Typo.hero, color = Color.White, textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp))
        Text(p.body, style = DS.Typo.body.copy(fontSize = 17.sp), color = Color.White.copy(alpha = 0.85f),
            textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 32.dp))
        Spacer(Modifier.weight(2f))
    }
}
