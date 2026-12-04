package com.compofelice.cosmica.ui.core

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.AllInclusive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Flare
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stars
import androidx.compose.material.icons.filled.Whatshot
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.compofelice.cosmica.ui.design.DS
import kotlinx.coroutines.launch

private class WnBullet(val icon: ImageVector, val text: String)
private class WnCard(
    val eyebrow: String, val title: String, val subtitle: String, val icon: ImageVector,
    val tint: List<Color>, val bullets: List<WnBullet>, val footnote: String,
)

/** Android 4.0.7 content: a short primer on the 4.0 systems (iOS keeps a longer 3.x history). */
private val whatsNewCards = listOf(
    WnCard(
        eyebrow = "New in 4.0", title = "The Omniverse",
        subtitle = "No more ceiling. Your universe keeps going.",
        icon = Icons.Filled.AllInclusive, tint = listOf(Color(1f, 0.80f, 0.38f), SysColor.orange),
        bullets = listOf(
            WnBullet(Icons.Filled.AllInclusive, "Pass the old limit and the Omniverse opens: collapse it for Echoes and a new tree of permanent bonuses."),
            WnBullet(Icons.Filled.Whatshot, "Rifts: challenge runs with their own rules and lasting rewards, after your first Omniverse Collapse."),
            WnBullet(Icons.Filled.AutoAwesome, "A fresh look: every prestige layer has its own colours, all the way from the Big Bang to the Omniverse."),
        ),
        footnote = "Everything you've built still counts. The new layers stack on top.",
    ),
    WnCard(
        eyebrow = "Limited-time events", title = "Seasonal Trails",
        subtitle = "Five goals, sized to how you play.",
        icon = Icons.Filled.AcUnit, tint = listOf(Color(0.55f, 0.85f, 1f), SysColor.indigo),
        bullets = listOf(
            WnBullet(Icons.Filled.AcUnit, "Winter Solstice Trail (Dec 13 - Jan 10) and Binary Stars (Jan 15 - Feb 14)."),
            WnBullet(Icons.Filled.Stars, "Each goal pays a Big Bang's worth of Cosmic Shards. Finish all five for a Challenge Star and an event-only orb."),
            WnBullet(Icons.Filled.CalendarToday, "Plus a Weekly Challenge every Monday on the Big Bang tab: +10% earnings, forever, for each star."),
        ),
        footnote = "The trail banner on the Observatory shows what's coming next.",
    ),
    WnCard(
        eyebrow = "Play your way", title = "Boosts & Automation",
        subtitle = "Let the universe run itself.",
        icon = Icons.Filled.Settings, tint = listOf(SysColor.orange, SysColor.yellow),
        bullets = listOf(
            WnBullet(Icons.Filled.Bolt, "Free 2× boosts from short ads bank up to 8 hours, and stack with the 24-hour boost from the Shop."),
            WnBullet(Icons.Filled.Settings, "Automation Core: auto-buy generators, auto Big Bang at your threshold, and auto-spend shards."),
            WnBullet(Icons.Filled.History, "A free 30-minute Time Warp once a day in the Shop."),
            WnBullet(Icons.Filled.Flare, "Your progress earns while you're away, and the welcome-back screen can catch up the rest."),
        ),
        footnote = "Try Automation free for a few hours by watching an ad in the Shop.",
    ),
)

/**
 * Port of `UI/WhatsNewSheet.swift`: paged "what's new" cards with Skip and Next / Get Started.
 * Content only; RootScreen shows it once (pref `hasSeenWhatsNew_android_4_0`).
 */
@Composable
fun WhatsNewSheet(onDismiss: () -> Unit) {
    val pager = rememberPagerState(pageCount = { whatsNewCards.size })
    val scope = rememberCoroutineScope()
    val index = pager.currentPage
    val last = whatsNewCards.size - 1

    Column(
        Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.92f)
            .background(Color.Black)
            .background(Brush.radialGradient(listOf(SysColor.purple.copy(alpha = 0.35f), Color.Transparent))),
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("What's New", style = DS.Typo.headline, color = Color.White)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onDismiss) { Text("Skip", style = DS.Typo.body, color = DS.secondary) }
        }

        HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { i -> CardPage(whatsNewCards[i]) }

        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.Center) {
            whatsNewCards.indices.forEach { i ->
                Box(Modifier.padding(horizontal = 4.dp).size(8.dp).clip(CircleShape)
                    .background(if (i == index) Color.White else Color.White.copy(alpha = 0.3f)))
            }
        }

        Row(
            Modifier
                .padding(horizontal = 20.dp)
                .padding(top = 4.dp, bottom = 24.dp)
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.horizontalGradient(listOf(SysColor.purple, SysColor.indigo)))
                .clickable {
                    if (index < last) scope.launch { pager.animateScrollToPage(index + 1) } else onDismiss()
                },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(if (index < last) "Next" else "Get Started", style = DS.Typo.headline, color = Color.White)
            if (index < last) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Color.White)
            }
        }
    }
}

@Composable
private fun CardPage(c: WnCard) {
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Box(
            Modifier
                .padding(top = 12.dp)
                .size(96.dp)
                .shadow(22.dp, CircleShape, ambientColor = c.tint.first(), spotColor = c.tint.first())
                .clip(CircleShape)
                .background(Brush.linearGradient(c.tint)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(c.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(44.dp))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(c.eyebrow.uppercase(), style = DS.Typo.caption.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp),
                color = DS.secondary, textAlign = TextAlign.Center)
            Text(c.title, style = DS.Typo.hero, color = Color.White, textAlign = TextAlign.Center)
            Text(c.subtitle, style = DS.Typo.headline.copy(fontWeight = FontWeight.Normal, fontSize = 19.sp), color = DS.secondary,
                textAlign = TextAlign.Center)
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            c.bullets.forEach { b ->
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.width(24.dp).padding(top = 2.dp), contentAlignment = Alignment.Center) {
                        Icon(b.icon, contentDescription = null, tint = c.tint.first(), modifier = Modifier.size(18.dp))
                    }
                    Text(b.text, style = DS.Typo.body.copy(fontSize = 15.sp), color = Color.White)
                }
            }
        }
        if (c.footnote.isNotEmpty()) {
            Text(c.footnote, style = DS.Typo.caption.copy(fontSize = 13.sp), color = DS.secondary, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.size(30.dp))
    }
}
