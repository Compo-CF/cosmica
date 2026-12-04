package com.compofelice.cosmica.game.services

import com.compofelice.cosmica.game.*
import com.compofelice.cosmica.game.content.CosmicTree
import com.compofelice.cosmica.game.engine.OmniverseTree
import com.compofelice.cosmica.game.model.AchievementCatalog
import com.compofelice.cosmica.game.model.GameState
import com.compofelice.cosmica.game.model.VoidWonderCatalog
import com.compofelice.cosmica.game.model.WondersCatalog

/**
 * Port of `App/DemoMode.swift` `state(now:)`: a rich late-game save for store screenshots
 * (no iCloud, ads, or offline sheet should run with it). How demo mode is switched on is the
 * app's business (iOS used the `-cosmicaDemo` launch argument).
 */
object DemoState {
    fun state(now: Long = GameClock.now()): GameState {
        val s = GameState()
        s.firstLaunch = now
        s.lastSeen = now
        s.lastDailyClaim = now
        s.dailyStreak = 12
        for (i in s.generators.indices) s.generators[i].count = maxOf(25, 400 - i * 20).toLong()
        s.stardust = Big(mantissa = 4.2, exponent = 318.0)
        s.lifetimeStardust = Big(mantissa = 9.1, exponent = 321.0)
        s.cosmicShards = Big(mantissa = 3.3, exponent = 41.0)
        s.lifetimeCosmicShards = Big(mantissa = 8.0, exponent = 41.0)
        s.prestigeCount = 37
        s.totalBigBangs = 1_204
        s.totalTaps = 48_000
        s.absoluteAscendedAt = now - 20L * 86_400_000L
        s.absoluteCelebrationShown = true
        s.realityFragments = Big(4.4e6)
        s.lifetimeRealityFragments = Big(2.1e9)
        s.cosmosCount = 64
        s.cosmosSinceOmniverse = 9
        s.voidSparks = Big(186)
        s.lifetimeVoidSparks = Big(9_400)
        s.multiverseCount = 11
        s.echoes = Big(42)
        s.lifetimeEchoes = Big(170)
        s.omniverseCount = 4
        s.omniverseDoorOpen = true
        s.omniverseBestRun = Big(mantissa = 9.1, exponent = 321.0)
        // No autopilots: they would True Cosmos at launch and every screen would show 0.
        s.omniverseLevels = mutableMapOf(OmniverseTree.veilId to 3, OmniverseTree.sparkMemoryId to 1)
        s.cosmicSkillLevels = CosmicTree.skills.associate { it.id to it.maxLevel }.toMutableMap()
        for (w in WondersCatalog.all) {
            s.wonderLevels[w.id] = if (w.maxLevel == 1) 1 else 6
            s.builtWonderIds.add(w.id)
        }
        for (w in VoidWonderCatalog.all) s.wonderLevels[w.id] = 2
        s.unlockedAchievementIds = AchievementCatalog.all
            .take(AchievementCatalog.all.size - 6).map { it.id }.toMutableSet()
        s.challengeStars = 9
        return s
    }
}
