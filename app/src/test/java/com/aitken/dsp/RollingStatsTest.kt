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
        // A naive sumSq/n - mean^2 goes slightly negative in float arithmetic and gives NaN.
        val r = RollingStats(windowSamples = 20)
        var last = r.push(9.81f)
        repeat(50) { last = r.push(9.81f) }
        assertEquals(9.81f, last.mean, 1e-4f)
        assertEquals(0f, last.std, 1e-3f)
    }

    @Test
    fun `a quiet road after an hour of riding still reads its true deviation`() {
        // Vertical sits near 9.81 m/s², so a running sum-of-squares in float32 loses the small
        // variance to cancellation (96.2 − 96.2) and to drift from an hour of add-and-subtract.
        // Measured on a simulated quiet road: 0.012 read for a true 0.048 m/s². 360,000 samples
        // is one hour at 100 Hz.
        val r = RollingStats(windowSamples = 20)
        val rnd = java.util.Random(1)
        val window = ArrayDeque<Double>()
        var last = r.push(9.81f)
        repeat(360_000) { i ->
            val noise = if ((i / 6_000) % 2 == 0) 0.3 else 0.05
            val v = (9.81 + rnd.nextGaussian() * noise).toFloat()
            last = r.push(v)
            window.addLast(v.toDouble()); if (window.size > 20) window.removeFirst()
        }
        val mean = window.average()
        val trueStd = sqrt(window.sumOf { (it - mean) * (it - mean) } / window.size)
        assertEquals(trueStd.toFloat(), last.std, 1e-3f)
    }

    @Test
    fun `reset starts a fresh window`() {
        val r = RollingStats(windowSamples = 3)
        r.push(100f); r.push(200f)
        r.reset()
        r.push(1f).let { assertEquals(1f, it.mean, eps); assertEquals(0f, it.std, eps) }
    }
}
