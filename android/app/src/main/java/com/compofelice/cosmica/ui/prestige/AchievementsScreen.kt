package com.compofelice.cosmica.ui.prestige

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.compofelice.cosmica.game.Formatter
import com.compofelice.cosmica.game.model.Achievement
import com.compofelice.cosmica.game.model.AchievementCatalog
import com.compofelice.cosmica.game.model.AchievementTier
import com.compofelice.cosmica.ui.design.DS
import com.compofelice.cosmica.ui.design.DSLayer
import com.compofelice.cosmica.ui.design.dsCard

/**
 * Port of `AchievementsView` — read-only board of every achievement, in catalog order. Progress and
 * unlock state come straight from the live `GameState`.
 */
@Composable
fun AchievementsScreen(onBack: () -> Unit) {
    val engine = rememberEngine()
    val state = engine.state
    val total = AchievementCatalog.all.size
    val unlocked = state.unlockedAchievementIds.size
    val mult = AchievementCatalog.multiplier(state.unlockedAchievementIds)

    PrestigePage(
        title = "Achievements",
        onBack = onBack,
        background = { TopGlowBackground(IOS.orange.copy(alpha = 0.20f)) },
        spacing = 14.dp,
    ) {
        Column(Modifier.padding(top = 6.dp).dsCard(DSLayer.CORE), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(40.dp), contentAlignment = Alignment.Center) {
                    Icon(sfIcon("rosette"), contentDescription = null, tint = IOS.orange, modifier = Modifier.size(26.dp))
                }
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("$unlocked of $total unlocked", style = PT.headline, color = Color.White)
                    Text("Every achievement adds a permanent bonus. Mythic ones add the most.", style = PT.caption, color = DS.secondary)
                }
                Text("×${Formatter.fixed(mult, 3)}", style = PT.title3Bold, color = IOS.orange)
            }
            PBar(if (total > 0) unlocked.toDouble() / total.toDouble() else 0.0, IOS.orange)
        }
        AchievementCatalog.all.forEach { a ->
            AchievementRow(a, unlocked = state.unlockedAchievementIds.contains(a.id))
        }
    }
}

@Composable
private fun AchievementRow(achievement: Achievement, unlocked: Boolean) {
    val engine = rememberEngine()
    val tierColor = achievementTierColor(achievement.tier)
    Row(
        Modifier.thinRow(12.dp).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(46.dp)
                    .alpha(if (unlocked) 1f else 0.35f)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(tierColor.copy(alpha = 0.9f), tierColor.copy(alpha = 0.5f)))),
            )
            Icon(
                if (unlocked) sfIcon(achievement.symbol) else Icons.Filled.Lock, contentDescription = null,
                tint = if (unlocked) Color.White else DS.secondary, modifier = Modifier.size(22.dp),
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(achievement.title, style = PT.subheadlineBold, color = if (unlocked) Color.White else DS.secondary)
                Text(
                    achievement.tier.label, style = PT.caption2.copy(fontWeight = FontWeight.Bold), color = tierColor,
                    modifier = Modifier.clip(CircleShape).background(tierColor.copy(alpha = 0.25f)).padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            Text(achievement.detail, style = PT.caption, color = DS.secondary)
            if (!unlocked) {
                PBar(achievement.goal.progress(engine.state), tierColor, Modifier.padding(top = 2.dp))
            }
        }
        if (unlocked) {
            Text("+${Formatter.fixed(achievement.tier.bonus * 100, 1)}%", style = PT.caption2.copy(fontWeight = FontWeight.Bold), color = tierColor)
        }
    }
}

private fun achievementTierColor(tier: AchievementTier): Color = when (tier) {
    AchievementTier.bronze -> Color(0.80f, 0.55f, 0.30f)
    AchievementTier.silver -> Color(0.85f, 0.87f, 0.92f)
    AchievementTier.gold -> Color(1.00f, 0.82f, 0.30f)
    AchievementTier.platinum -> Color(0.75f, 0.90f, 1.00f)
    AchievementTier.mythic -> Color(1.00f, 0.55f, 0.90f)
}
