package com.compofelice.cosmica

import com.compofelice.cosmica.game.*
import com.compofelice.cosmica.game.engine.CostCurve
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Port of CostCurveTests.swift. */
class CostCurveTests {

    @Test
    fun singleCost_growsGeometrically() {
        assertEq(CostCurve.cost(10.0, 1.07, 0), 10.0, accuracy = 1e-9)
        assertEq(CostCurve.cost(10.0, 1.07, 1), 10.7, accuracy = 1e-9)
        assertEq(CostCurve.cost(10.0, 1.07, 10), 19.6715, accuracy = 1e-3)
    }

    @Test
    fun bulkCost_zeroBuying_returnsZero() {
        assertEquals(Big.ZERO, CostCurve.bulkCost(10.0, 1.07, 5, 0))
    }

    @Test
    fun bulkCost_one_equalsSingleCost() {
        assertEq(
            CostCurve.bulkCost(100.0, 1.10, 3, 1),
            CostCurve.cost(100.0, 1.10, 3),
            accuracy = 1e-9,
        )
    }

    @Test
    fun bulkCost_summation_matchesIndividualCosts() {
        val base = 100.0
        val growth = 1.12
        val owned = 0L
        val n = 10
        val bulk = CostCurve.bulkCost(base, growth, owned, n)
        val manual = (0 until n).fold(Big.ZERO) { acc, i -> acc + CostCurve.cost(base, growth, owned + i) }
        assertEq(bulk, manual, accuracy = bulk.double * 1e-9)
    }

    @Test
    fun bulkCost_growthOne_isLinear() {
        val bulk = CostCurve.bulkCost(50.0, 1.0, 5, 7)
        assertEq(bulk, 50.0 * 7, accuracy = 1e-9)
    }

    @Test
    fun maxAffordable_zeroBudget_returnsZero() {
        assertEquals(0, CostCurve.maxAffordable(10.0, 1.07, 0, Big.ZERO))
    }

    @Test
    fun maxAffordable_budgetEqualsBulkCost_returnsN() {
        val base = 10.0
        val growth = 1.07
        val owned = 0L
        val n = 25
        val budget = CostCurve.bulkCost(base, growth, owned, n)
        val computed = CostCurve.maxAffordable(base, growth, owned, budget)
        // Allow off-by-one from log/floor rounding.
        assertTrue("Expected ${n - 1} or $n, got $computed", computed == n - 1 || computed == n)
    }

    private data class Case(val base: Double, val growth: Double, val owned: Long, val budget: Double)

    @Test
    fun maxAffordable_inverts_bulkCost() {
        val cases = listOf(
            Case(10.0, 1.07, 0, 1_000.0),
            Case(100.0, 1.10, 5, 1e6),
            Case(1e6, 1.15, 0, 1e9),
        )
        for (c in cases) {
            val n = CostCurve.maxAffordable(c.base, c.growth, c.owned, Big(c.budget))
            val cost = CostCurve.bulkCost(c.base, c.growth, c.owned, n)
            val nextCost = CostCurve.bulkCost(c.base, c.growth, c.owned, n + 1)
            assertLte(cost, c.budget, "n=$n cost $cost exceeded budget ${c.budget}")
            assertGt(nextCost, c.budget, "n+1=${n + 1} cost $nextCost did not exceed budget ${c.budget}")
        }
    }
}
