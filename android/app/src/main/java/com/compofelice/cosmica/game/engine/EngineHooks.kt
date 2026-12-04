package com.compofelice.cosmica.game.engine

import com.compofelice.cosmica.game.Big
import com.compofelice.cosmica.game.model.Achievement
import com.compofelice.cosmica.game.model.CosmicEvent

/**
 * Side-effect callbacks the engine fires (sounds, haptics, Play Games, analytics, review prompts).
 * Every method has a no-op default; override only what you need. All are called synchronously on
 * the thread that drove the engine (the main thread in the app).
 *
 * iOS fired most of these effects from the views (e.g. `BigBangView.triggerBigBang()` played the
 * sound and asked `ReviewPrompter`); here the engine reports the event and the UI layer decides.
 */
interface EngineHooks {
    /** A Big Bang paid `shards`. `auto` = fired by the auto-Big-Bang automation. */
    fun onBigBang(shards: Big, auto: Boolean) {}
    /** A True Cosmos paid `fragments`. `auto` = Cosmic Autopilot. */
    fun onTrueCosmos(fragments: Big, auto: Boolean) {}
    /** A Multiverse Collapse paid `sparks`. `auto` = Void Autopilot. */
    fun onMultiverseCollapse(sparks: Big, auto: Boolean) {}
    fun onOmniverseCollapse(echoes: Big) {}
    /** The first crossing of Absolute (the +500 shard grant has been applied). */
    fun onAbsoluteAscension() {}
    /** The Omniverse door opened (lifetime crossed 1.8e308 for the first time). */
    fun onOmniverseDoorOpened() {}
    /** A Rift tier was completed. */
    fun onRiftTierCompleted(riftId: String, tier: Int) {}
    /** Achievements newly unlocked this check (already saved). */
    fun onAchievementsUnlocked(achievements: List<Achievement>) {}
    fun onCosmicEventStarted(event: CosmicEvent) {}
    /** Weekly challenge goal reached (latched; not yet claimed). */
    fun onChallengeCompleted() {}
    /** Writing the save failed (iOS ignored this with `try?`). */
    fun onSaveFailed(error: Throwable) {}
}

/** The default: does nothing. */
object NoEngineHooks : EngineHooks
