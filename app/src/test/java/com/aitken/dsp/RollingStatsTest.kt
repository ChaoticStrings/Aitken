package com.aitken.dsp

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.sqrt

/**
 * Restored in cleanup slice S1 (see [GravityEstimatorTest]). The window counts *samples*, unlike
 * [com.aitken.segment.SlidingMean], which counts time. The deviation is the population one
 * (divide by n), as `sensor.csv`'s `roll_std_dev` column has always recorded it.
 */
class RollingStatsTest {

    private val eps = 1e-5f

    @Test
    fun `before the window fills, statistics cover only the samples seen`() {
        val r = RollingStats(windowSamples = 3)
        r.push(2f).let { assertEquals(2f, it.mean, eps); assertEquals(0f, it.std, eps) }
        // {2, 4}: mean 3, population variance 1
        r.push(4f).let { assertEquals(3f, it.mean, eps); assertEquals(1f, it.std, eps) }
    }

    @Test
    fun `the oldest sample leaves once the window is full`() {
        val r = RollingStats(windowSamples = 3)
        r.push(2f); r.push(4f); r.push(6f)
        // {4, 6, 8}: mean 6, population variance (4 + 0 + 4) / 3
        val s = r.push(8f)
        assertEquals(6f, s.mean, eps)
        assertEquals(sqrt(8f / 3f), s.std, eps)
    }

    @Test
    fun `a constant signal has zero deviation, never NaN from float rounding`() {
        // sumSq/n - mean^2 can go slightly negative in float arithmetic; it is clamped at 0.
        val r = RollingStats(windowSamples = 20)
        var last = r.push(9.81f)
        repeat(50) { last = r.push(9.81f) }
        assertEquals(9.81f, last.mean, 1e-4f)
        assertEquals(0f, last.std, 1e-3f)
    }

    @Test
    fun `reset starts a fresh window`() {
        val r = RollingStats(windowSamples = 3)
        r.push(100f); r.push(200f)
        r.reset()
        r.push(1f).let { assertEquals(1f, it.mean, eps); assertEquals(0f, it.std, eps) }
    }
}
