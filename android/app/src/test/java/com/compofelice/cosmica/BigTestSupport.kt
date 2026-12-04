package com.compofelice.cosmica

import com.compofelice.cosmica.game.*
import com.compofelice.cosmica.game.engine.GameEngine
import com.compofelice.cosmica.game.model.GameState
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import kotlin.math.abs

// Port of CosmicaTests/BigTestSupport.swift: assertions comparing a `Big` with a Double, so the
// tests read like the Swift ones.

/** Big vs Double, equal to 12 significant digits. */
fun assertEq(a: Big, b: Double, message: String = "") {
    val tolerance = maxOf(abs(b), a.magnitude.double) * 1e-12
    assertTrue("$a is not $b. $message", (a - Big(b)).magnitude <= Big(tolerance))
}

fun assertEq(a: Big?, b: Double, message: String = "") {
    if (a == null) {
        fail("null is not $b. $message")
        return
    }
    assertEq(a, b, message)
}

fun assertEq(a: Big, b: Double, accuracy: Double, message: String = "") {
    assertEquals(message, b, a.double, accuracy)
}

fun assertEq(a: Big, b: Big, accuracy: Double, message: String = "") {
    assertEquals(message, b.double, a.double, accuracy)
}

/** `accuracy` as a Big (e.g. `rate * 1e-9`). */
fun assertEq(a: Big, b: Big, accuracy: Big, message: String = "") {
    assertTrue("$a vs $b (±$accuracy). $message", (a - b).magnitude <= accuracy.magnitude)
}

fun assertEq(a: Double, b: Double, accuracy: Double, message: String = "") {
    assertEquals(message, b, a, accuracy)
}

fun assertGt(a: Big, b: Double, message: String = "") = assertTrue("$a is not > $b. $message", a > b)
fun assertGte(a: Big, b: Double, message: String = "") = assertTrue("$a is not >= $b. $message", a >= b)
fun assertLt(a: Big, b: Double, message: String = "") = assertTrue("$a is not < $b. $message", a < b)
fun assertLte(a: Big, b: Double, message: String = "") = assertTrue("$a is not <= $b. $message", a <= b)
fun assertGt(a: Big, b: Big, message: String = "") = assertTrue("$a is not > $b. $message", a > b)
fun assertGte(a: Big, b: Big, message: String = "") = assertTrue("$a is not >= $b. $message", a >= b)
fun assertLt(a: Big, b: Big, message: String = "") = assertTrue("$a is not < $b. $message", a < b)
fun assertLte(a: Big, b: Big, message: String = "") = assertTrue("$a is not <= $b. $message", a <= b)

/** Test-only: "didn't run away to Big.MAX" (Big has no infinity). */
val Big.isFiniteBig: Boolean get() = this < Big.MAX && this > -Big.MAX

/** Swift tests build `GameEngine(state: s, persistence: Persistence.inMemory())` from a struct copy. */
fun engine(s: GameState): GameEngine = GameEngine(s.deepCopy(), null)

/** Swift `Date()`; `Date().addingTimeInterval(t)` is `nowMs() + ms(t)`. */
fun nowMs(): Long = GameClock.now()

/** Seconds to milliseconds. */
fun ms(seconds: Double): Long = secondsToMs(seconds)
fun ms(seconds: Int): Long = secondsToMs(seconds.toDouble())

/** A save's JSON with some keys removed (an older save that predates them). */
fun jsonWithout(s: GameState, vararg keys: String): String {
    val obj = GameState.json.parseToJsonElement(s.toJson()).jsonObject
    return JsonObject(obj.filterKeys { it !in keys }).toString()
}
