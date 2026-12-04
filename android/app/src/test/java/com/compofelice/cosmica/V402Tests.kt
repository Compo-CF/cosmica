package com.compofelice.cosmica

import com.compofelice.cosmica.game.*
import com.compofelice.cosmica.game.model.GameState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v4.0.2 — offline earnings said "away 0s". Any save() between launch and applyOffline() moved
 * `lastSeen` to now, and a warm resume never paid the absence at all. Port of V402Tests.swift.
 */
class V402Tests {
    private fun away(hours: Double): GameState {
        val s = GameState()
        s.generators[0].count = 50
        s.lastSeen = nowMs() - ms(hours * 3600)
        return s
    }

    /** Seconds from now to [t] (Swift `timeIntervalSinceNow`). */
    private fun sinceNow(t: Long): Double = secondsBetween(t, nowMs())

    @Test
    fun aSaveBeforeTheOfflinePayout_keepsTheAbsence() {
        val e = engine(away(hours = 2.0))
        assertTrue(e.offlinePending)
        e.save()   // e.g. the Doubler entitlement landing during billing start-up
        val r = e.applyOffline()
        assertEquals(2.0 * 3600, r.secondsElapsed, 5.0)
        assertGt(r.stardustEarned, 0.0)
        assertFalse(e.offlinePending)
    }

    @Test
    fun afterThePayout_savesStampLastSeenAgain() {
        val e = engine(away(hours = 2.0))
        e.applyOffline()
        e.state.lastSeen = nowMs() - ms(600)
        e.save()
        assertEquals(0.0, sinceNow(e.state.lastSeen), 5.0)
    }

    @Test
    fun backgrounding_stampsNow_thenAWarmResumePaysTheTimeAway() {
        val e = engine(away(hours = 0.0))
        e.applyOffline()
        e.enterBackground()
        assertTrue(e.offlinePending)
        assertEquals(0.0, sinceNow(e.state.lastSeen), 5.0)

        // Three hours pass while the app sits suspended; a save on the way back in must not swallow them.
        e.state.lastSeen = nowMs() - ms(3 * 3600)
        e.save()
        val r = e.applyOffline()
        assertEquals(3.0 * 3600, r.secondsElapsed, 5.0)
        assertGt(r.stardustEarned, 0.0)
        assertFalse(e.offlinePending)
    }

    @Test
    fun adoptingACloudSave_paysFromThatSavesLastSeen() {
        val e = engine(away(hours = 0.0))
        e.applyOffline()
        e.state = away(hours = 5.0)   // cloud save is ahead
        val r = e.applyOffline()
        assertEquals(5.0 * 3600, r.secondsElapsed, 5.0)
        assertEquals(5.0 * 3600, r.secondsCounted, 5.0)   // under the 8h base cap
        assertGt(r.stardustEarned, 0.0)
    }
}
