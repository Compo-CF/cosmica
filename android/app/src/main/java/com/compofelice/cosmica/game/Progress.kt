package com.compofelice.cosmica.game

import kotlin.math.log10

/** Port of `BigBangView.logProgress` (UI/BigBangView.swift): 0...1 progress on a log scale. */
object Progress {
    fun logProgress(value: Double, from: Double, to: Double): Double {
        val lo = from
        val hi = to
        if (!value.isFinite() || !(hi > 1)) return 0.0
        val l = log10(maxOf(lo, 1.0))
        val h = log10(hi)
        val v = log10(maxOf(value, 1.0))
        if (!(h > l)) return 0.0
        return minOf(maxOf((v - l) / (h - l), 0.0), 1.0)
    }

    /** v4.0 — same, for a `Big` lifetime. */
    fun logProgress(value: Big, from: Double, to: Double): Double {
        val lo = from
        val hi = to
        if (!(hi > 1)) return 0.0
        val l = log10(maxOf(lo, 1.0))
        val h = log10(hi)
        val v = Big.larger(value, Big.ONE).log10Value
        if (!(h > l)) return 0.0
        return minOf(maxOf((v - l) / (h - l), 0.0), 1.0)
    }
}
