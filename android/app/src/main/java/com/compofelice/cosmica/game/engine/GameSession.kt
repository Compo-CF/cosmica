package com.compofelice.cosmica.game.engine

import com.compofelice.cosmica.game.Big
import com.compofelice.cosmica.game.model.GameState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlin.coroutines.coroutineContext

/**
 * The app-lifecycle orchestration iOS kept in `CosmicaApp.swift` (scene phases, offline settle,
 * cloud adopt) and the 10 Hz timer `GameEngine.start()` owned. Plain Kotlin; the Activity /
 * ProcessLifecycleOwner calls these methods.
 *
 * Order on cold launch (iOS): load save -> billing reports entitlements
 * (`engine.applyEntitlements`) -> [launch] (pays the absence, starts the tick) -> cloud sync.
 */
class GameSession(val engine: GameEngine) {
    companion object {
        /** v4.0.2 — shortest absence (seconds) that gets the welcome-back sheet; shorter ones pay quietly. */
        const val welcomeBackMinSeconds: Double = 60.0

        /** Tick rate of the loop, Hz (iOS: 10). */
        const val tickHz: Double = 10.0
    }

    private val _offlineSummary = MutableStateFlow<OfflineAccrual.Result?>(null)

    /**
     * The welcome-back sheet's payload: set after a real absence (>= [welcomeBackMinSeconds]).
     * iOS shows the sheet only when `stardustEarned > 0`; clear it with [dismissOfflineSummary].
     */
    val offlineSummary: StateFlow<OfflineAccrual.Result?> = _offlineSummary.asStateFlow()

    /** True after [launch]; a foreground before that does nothing (iOS `launched`). */
    var launched: Boolean = false
        private set

    /** Demo mode: no offline settle (iOS `DemoMode.isActive`). */
    var demoMode: Boolean = false

    fun dismissOfflineSummary() {
        _offlineSummary.value = null
    }

    /** Cold launch, after entitlements were applied: pay the absence, start the tick. */
    fun launch() {
        if (demoMode) {
            engine.start()
            return
        }
        settleOffline()
        launched = true
        engine.start()
    }

    /** iOS `.active`: a warm resume pays the absence too (v4.0.2), then the tick restarts. */
    fun onForeground() {
        if (launched && engine.offlinePending && !demoMode) settleOffline()
        engine.start()
    }

    /** iOS `.inactive` (a system sheet / notification shade): save only. */
    fun onInactive() {
        engine.save()
    }

    /** iOS `.background`: stamp `lastSeen`, save and stop the tick; the absence is paid on return. */
    fun onBackground() {
        engine.enterBackground()
    }

    /**
     * Adopt a save from cloud backup when it holds more lasting progress
     * (`remote.isAhead(engine.state)`). Re-apply entitlements first (they are per account, not
     * per save) by passing [reapplyEntitlements]; then the time since that save was last active is
     * paid. Returns true when the remote save was adopted.
     */
    fun adoptIfAhead(remote: GameState, reapplyEntitlements: (GameEngine) -> Unit = {}): Boolean {
        if (!remote.isAhead(engine.state)) return false
        adopt(remote, reapplyEntitlements)
        return true
    }

    /** Replace the local save with `remote` and pay the time since it was last active. */
    fun adopt(remote: GameState, reapplyEntitlements: (GameEngine) -> Unit = {}) {
        engine.state = remote
        reapplyEntitlements(engine)
        // v4.0.2 — no save() first (it would stamp lastSeen = now and pay "0s"). applyOffline saves.
        val r = engine.applyOffline()
        _offlineSummary.value = if (r.secondsElapsed >= welcomeBackMinSeconds) r else null
    }

    private fun settleOffline() {
        val r = engine.applyOffline()
        if (r.secondsElapsed >= welcomeBackMinSeconds) _offlineSummary.value = r
    }

    /** True when the summary should show (iOS also waits for splash / onboarding). */
    val shouldShowOfflineSummary: Boolean
        get() {
            val s = _offlineSummary.value ?: return false
            return s.stardustEarned > Big.ZERO
        }

    /**
     * The 10 Hz tick. Launch it from a lifecycle-scoped coroutine, e.g.
     * `lifecycleScope.launch { repeatOnLifecycle(STARTED) { session.runTickLoop() } }`.
     * Ticks only while the engine is running (between start and stop).
     */
    suspend fun runTickLoop() {
        val intervalMs = (1000.0 / tickHz).toLong()
        while (coroutineContext.isActive) {
            engine.tickFromClock()
            delay(intervalMs)
        }
    }
}
