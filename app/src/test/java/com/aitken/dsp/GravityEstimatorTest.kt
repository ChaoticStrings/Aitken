package com.aitken.dsp

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Restored in cleanup slice S1: ticket 01 listed this test as ported, but it never reached the
 * repository. Inputs are hand-traced; every value below can be checked on paper with alpha 0.9.
 */
class GravityEstimatorTest {

    private val eps = 1e-5f

    @Test
    fun `first sample seeds the estimate exactly, so a phone at rest reads its own gravity at once`() {
        val g = GravityEstimator()
        assertArrayEquals(floatArrayOf(1f, 2f, 9f), g.update(floatArrayOf(1f, 2f, 9f)), eps)
    }

    @Test
    fun `later samples move the estimate by one tenth of the difference`() {
        // Default alpha on purpose: 0.90 (about a 0.1 s time constant at 100 Hz) is what
        // LongitudinalMotionWatcher's reasoning and the detector parity golden file assume.
        val g = GravityEstimator()
        g.update(floatArrayOf(0f, 0f, 10f))
        // 0.9 * 10 + 0.1 * 0 = 9.0 on z; 0.9 * 0 + 0.1 * 10 = 1.0 on x
        assertArrayEquals(floatArrayOf(1f, 0f, 9f), g.update(floatArrayOf(10f, 0f, 0f)), eps)
        // 0.9 * 9 + 0.1 * 0 = 8.1 on z; 0.9 * 1 + 0.1 * 10 = 1.9 on x
        assertArrayEquals(floatArrayOf(1.9f, 0f, 8.1f), g.update(floatArrayOf(10f, 0f, 0f)), eps)
    }

    @Test
    fun `isWarmed turns true on the warm-up sample count and reset clears it`() {
        val g = GravityEstimator(warmupSamples = 3)
        g.update(floatArrayOf(0f, 0f, 9.81f))
        g.update(floatArrayOf(0f, 0f, 9.81f))
        assertFalse(g.isWarmed)
        g.update(floatArrayOf(0f, 0f, 9.81f))
        assertTrue(g.isWarmed)

        g.reset()
        assertFalse(g.isWarmed)
        // After reset the next sample seeds again instead of blending with the old estimate.
        assertArrayEquals(floatArrayOf(3f, 4f, 0f), g.update(floatArrayOf(3f, 4f, 0f)), eps)
    }

    @Test
    fun `magnitude is the length of the current estimate`() {
        val g = GravityEstimator()
        g.update(floatArrayOf(3f, 4f, 0f))
        assertEquals(5f, g.magnitude(), eps)
    }

    @Test
    fun `update returns a copy, so a caller cannot corrupt the estimate`() {
        val g = GravityEstimator()
        val returned = g.update(floatArrayOf(0f, 0f, 10f))
        returned[2] = -999f
        // Had the caller's write leaked in, z would be 0.9 * -999 + 1 here.
        assertArrayEquals(floatArrayOf(0f, 0f, 10f), g.update(floatArrayOf(0f, 0f, 10f)), eps)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects a reading without exactly three axes`() {
        GravityEstimator().update(floatArrayOf(1f, 2f))
    }
}
