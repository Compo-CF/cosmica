package com.compofelice.cosmica.game.engine

import com.compofelice.cosmica.game.*
import kotlin.math.abs
import kotlin.math.log10

/**
 * Port of `Game/Engine/CostCurve.swift`: the geometric cost curve used by every generator.
 * v4.0 — costs are `Big`, computed in log space. `owned` is a Long (Swift Int is 64-bit).
 */
object CostCurve {
    /** Cost of the next single purchase given how many are already owned: base * growth^n. */
    fun cost(base: Double, growth: Double, owned: Long): Big =
        Big.power(growth, owned.toDouble()) * base

    /** Total cost to buy `buying` more units in one transaction (geometric series). */
    fun bulkCost(base: Double, growth: Double, owned: Long, buying: Int): Big {
        if (!(buying > 0)) return Big.ZERO
        val first = cost(base, growth, owned)
        if (abs(growth - 1.0) < 1e-9) {
            return first * buying.toDouble()
        }
        return first * ((Big.power(growth, buying.toDouble()) - 1) / (growth - 1.0))
    }

    /** Max additional units affordable with `budget`, given current owned count. */
    fun maxAffordable(base: Double, growth: Double, owned: Long, budget: Big): Int {
        if (!(budget > 0 && base > 0)) return 0
        val first = cost(base, growth, owned)
        if (budget < first) return 0
        if (abs(growth - 1.0) < 1e-9) {
            return clampedCount((budget / first).double)
        }
        val inner = budget * (growth - 1.0) / first + 1
        return clampedCount(inner.log10Value / log10(growth))
    }

    /** Whole units, never more than a billion at once. */
    private fun clampedCount(n: Double): Int {
        if (!(n.isFinite() && n > 0)) return 0
        return minOf(n, 1e9).toInt()
    }
}
