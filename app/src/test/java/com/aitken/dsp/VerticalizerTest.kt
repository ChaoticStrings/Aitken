package com.aitken.dsp

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.sqrt

/**
 * Restored in cleanup slice S1 (see [GravityEstimatorTest]). The property that matters is
 * orientation invariance (architecture invariant reasoning in
 * `docs/project/decisions/T2-architecture-invariants.md`): however the phone sits in its mount, the
 * same bump must give the same vertical reading.
 */
class VerticalizerTest {

    private val v = Verticalizer()
    private val eps = 1e-4f

    @Test
    fun `the same bump reads the same whichever way the phone is mounted`() {
        // Flat on its back, gravity along +z; the bump adds 2 m/s^2 along gravity.
        val flat = v.verticalComponent(floatArrayOf(0f, 0f, 11.81f), floatArrayOf(0f, 0f, 9.81f))
        // Upright in portrait, gravity along +y.
        val portrait = v.verticalComponent(floatArrayOf(0f, 11.81f, 0f), floatArrayOf(0f, 9.81f, 0f))
        // Tilted 45 degrees between y and z: each axis carries 1/sqrt(2) of everything.
        val k = (1 / sqrt(2.0)).toFloat()
        val tilted = v.verticalComponent(
            floatArrayOf(0f, 11.81f * k, 11.81f * k),
            floatArrayOf(0f, 9.81f * k, 9.81f * k)
        )
        assertEquals(11.81f, flat, eps)
        assertEquals(11.81f, portrait, eps)
        assertEquals(11.81f, tilted, eps)
    }

    @Test
    fun `acceleration across gravity contributes nothing`() {
        // A sideways jolt (x) on a phone whose gravity is along z.
        assertEquals(0f, v.verticalComponent(floatArrayOf(5f, 0f, 0f), floatArrayOf(0f, 0f, 9.81f)), eps)
    }

    @Test
    fun `the result is signed, so a drop below gravity reads as less than 9_81`() {
        assertEquals(-3f, v.verticalComponent(floatArrayOf(0f, 0f, -3f), floatArrayOf(0f, 0f, 9.81f)), eps)
    }

    @Test
    fun `the length of the gravity estimate does not scale the result`() {
        // Only gravity's direction is used: a half-length estimate gives the same answer.
        assertEquals(
            v.verticalComponent(floatArrayOf(1f, 2f, 9f), floatArrayOf(0f, 0f, 9.81f)),
            v.verticalComponent(floatArrayOf(1f, 2f, 9f), floatArrayOf(0f, 0f, 4.9f)),
            eps
        )
    }

    @Test
    fun `a zero gravity estimate gives zero instead of dividing by zero`() {
        assertEquals(0f, v.verticalComponent(floatArrayOf(1f, 2f, 3f), floatArrayOf(0f, 0f, 0f)), 0f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects a gravity estimate without exactly three axes`() {
        v.verticalComponent(floatArrayOf(1f, 2f, 3f), floatArrayOf(0f, 9.81f))
    }
}
