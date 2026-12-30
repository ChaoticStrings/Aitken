package com.aitken.dsp

import kotlin.math.sqrt

/**
 * Turns a 3-axis reading into one number: acceleration along the gravity direction from
 * [GravityEstimator], in m/s². That makes the signal the same whatever angle the phone sits at
 * in its mount (architecture invariant, T2).
 *
 * At rest the result is about +9.81 (an accelerometer reads +g upwards). A bump is a
 * departure from that, so severity is measured as `abs(vertical − 9.81)`, never as
 * `abs(vertical)`: recorder V1.0 used the raw value, and a quarter of its segments were scored
 * wrong.
 *
 * Pure Kotlin.
 */
class Verticalizer {

    /**
     * @param accel x, y, z accelerometer reading in m/s².
     * @param gravity x, y, z gravity estimate in m/s², same axes. Only its direction is used.
     * @return signed vertical acceleration in m/s². 0 when [gravity] has no direction (all
     *   zeros, as before any reading), rather than dividing by zero.
     */
    fun verticalComponent(accel: FloatArray, gravity: FloatArray): Float {
        require(accel.size == 3) { "accel must have 3 elements" }
        require(gravity.size == 3) { "gravity must have 3 elements" }

        val norm = sqrt(
            gravity[0] * gravity[0] +
                gravity[1] * gravity[1] +
                gravity[2] * gravity[2]
        )

        if (norm < 1e-6f) return 0f

        return (accel[0] * gravity[0] + accel[1] * gravity[1] + accel[2] * gravity[2]) / norm
    }
}
