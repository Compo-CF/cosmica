package com.compofelice.cosmica.ui.core

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.compofelice.cosmica.LocalApp
import com.compofelice.cosmica.game.Big
import com.compofelice.cosmica.game.Formatter
import com.compofelice.cosmica.game.engine.OfflineAccrual
import com.compofelice.cosmica.ui.design.DS
import com.compofelice.cosmica.ui.design.DSLayer
import com.compofelice.cosmica.ui.design.DSPrimaryButton

/**
 * Port of `UI/DailyRewardView.swift`: the streak, the 7-day track, the pending reward, an optional
 * ×2 for a rewarded ad, and Claim. Content only; RootScreen presents it in a bottom sheet.
 */
@Composable
fun DailyRewardView(onClaim: () -> Unit) {
    engineTick()
    val app = LocalApp.current
    val engine = app.engine
    val haptics = LocalHapticFeedback.current
    val reward = engine.previewDailyReward()

    fun claim(multiplier: Double) {
        if (!engine.dailyRewardAvailable) { onClaim(); return }
        engine.claimDaily(multiplier)
        haptics.strong()
        onClaim()
    }

    Column(
        Modifier.fillMaxWidth().padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Icon(Icons.Filled.CardGiftcard, contentDescription = null, tint = SysColor.cyan,
            modifier = Modifier.padding(top = 8.dp).size(56.dp))
        Text("Daily Signal", style = DS.Typo.title, color = Color.White)
        Text("Day ${reward.day} of 7  ·  ${reward.streak}-day streak", style = DS.Typo.body, color = DS.secondary)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (d in 1..7) {
                Box(Modifier.size(12.dp).clip(CircleShape)
                    .background(if (d <= reward.day) SysColor.cyan else Color.White.copy(alpha = 0.15f)))
            }
        }

        Text(
            reward.summary,
            style = TextStyle(
                fontSize = 26.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
                brush = Brush.horizontalGradient(listOf(SysColor.cyan, SysColor.purple)),
            ),
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        Spacer(Modifier.height(8.dp))

        // Optional ×2 for a rewarded ad. The plain Claim stays the big button.
        AdOfferButton(
            label = if (app.rewardedReady) "Watch Ad · Claim ×2" else "Ad loading…",
            enabled = app.rewardedReady,
        ) {
            // AdManager runs the reward after the ad closes, so claiming (which closes this sheet) is safe here.
            app.watchAd("daily_double") { claim(2.0) }
        }

        DSPrimaryButton("Claim", layer = DSLayer.COSMOS) { claim(1.0) }
    }
}

/** The grey "Watch Ad · …" button shared by the daily and welcome-back sheets. */
@Composable
internal fun AdOfferButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .heightIn(min = 46.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = if (enabled) 0.12f else 0.06f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val fg = if (enabled) Color.White else DS.secondary
        Icon(Icons.Filled.PlayCircle, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
        Text(label, style = DS.Typo.body.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold), color = fg,
            textAlign = TextAlign.Center, modifier = Modifier.padding(start = 6.dp))
    }
}

/**
 * Port of `OfflineWelcomeBackSheet` (RootView.swift): what was earned while away, and when the absence
 * ran past the cap, a rewarded ad that pays the rest (up to the ad catch-up cap). Content only.
 */
@Composable
fun WelcomeBackSheet(summary: OfflineAccrual.Result, onDismiss: () -> Unit) {
    engineTick()
    val app = LocalApp.current
    val engine = app.engine
    val haptics = LocalHapticFeedback.current
    var adEarned by remember { mutableStateOf<Big?>(null) }

    Column(
        Modifier.fillMaxWidth().padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Icon(Icons.Filled.NightsStay, contentDescription = null, tint = SysColor.purple,
            modifier = Modifier.padding(top = 8.dp).size(60.dp))
        Text("Welcome back, observer", style = DS.Typo.title, color = Color.White)
        Text("While you were away (${Formatter.duration(summary.secondsCounted)})", style = DS.Typo.body, color = DS.secondary)
        Text(
            "+${Formatter.short(summary.stardustEarned + (adEarned ?: Big.ZERO))} ✦",
            style = TextStyle(
                fontSize = 44.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
                brush = Brush.horizontalGradient(listOf(SysColor.purple, SysColor.blue)),
            ),
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        val earned = adEarned
        if (earned != null) {
            Text("+${Formatter.short(earned)} ✦ more from your time away",
                style = DS.Typo.caption.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold), color = SysColor.green)
        } else if (summary.wasCapped) {
            val extra = engine.offlineCatchUpAmount(engine.adCatchUpCap)
            Text(
                "Capped at ${Formatter.duration(summary.capUsed)} of ${Formatter.duration(summary.secondsElapsed)} away.",
                style = DS.Typo.caption.copy(fontSize = 13.sp), color = DS.secondary, textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            if (extra > 0) {
                AdOfferButton(
                    label = if (app.rewardedReady)
                        "Watch Ad · +${Formatter.short(extra)} ✦ (up to ${Formatter.duration(engine.adCatchUpCap)})"
                    else "Ad loading…",
                    enabled = app.rewardedReady,
                ) {
                    app.watchAd("welcome_back") {
                        adEarned = engine.applyOfflineCatchUp(engine.adCatchUpCap).stardustEarned
                        haptics.strong()
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        DSPrimaryButton("Continue", layer = DSLayer.CORE, onClick = onDismiss)
    }
}
