package com.aitken.dsp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Restored in cleanup slice S1 (see [GravityEstimatorTest]). The filter assumes a fixed sample
 * period; the Prototype's `recomputeJerk` deliberately uses measured dt instead, so a difference
 * between the two columns exposes sample-rate drift. That difference is intended, not a parity bug.
 */
class JerkFilterTest {

    @Test
    fun `stays silent until the window plus one sample has arrived`() {
        val f = JerkFilter(windowSamples = 4, dtSeconds = 0.01f)
        repeat(4) { assertNull(f.push(9.81f)) }
        // Fifth sample: the window spans 4 intervals of 0.01 s.
        assertEquals(0f, f.push(9.81f)!!, 1e-6f)
    }

    @Test
    fun `jerk is the change across the window divided by its duration`() {
        val f = JerkFilter(windowSamples = 2, dtSeconds = 0.01f)
        f.push(0f)
        f.push(1f)
        // (4 - 0) / (2 * 0.01 s) = 200 m/s^3
        assertEquals(200f, f.push(4f)!!, 1e-3f)
        // The window slides: (2 - 1) / 0.02 = 50 m/s^3
        assertEquals(50f, f.push(2f)!!, 1e-3f)
        // A falling signal gives negative jerk: (0 - 4) / 0.02 = -200 m/s^3
        assertEquals(-200f, f.push(0f)!!, 1e-3f)
    }

    @Test
    fun `reset empties the window`() {
        val f = JerkFilter(windowSamples = 1, dtSeconds = 0.01f)
        f.push(0f)
        f.push(1f)
        f.reset()
        assertNull(f.push(5f))
    }
}
