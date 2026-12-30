package com.aitken.dsp

import kotlin.math.sqrt

/**
 * Where "down" is, in the phone's own axes: an exponential low-pass of the raw accelerometer,
 * in m/s². [Verticalizer] projects each reading onto it, which is what lets the phone sit in its
 * handlebar mount at any angle (architecture invariant, T2).
 *
 * The filter cannot tell gravity from any other slow acceleration. At 100 Hz, alpha 0.90 is a
 * time constant of about 0.1 s, so braking, launching and long bends lean the estimate and
 * leak into the vertical signal; the calibrator excludes those stretches using GPS speed
 * instead (see [com.aitken.segment.LongitudinalMotionWatcher]). Mount rattle also makes the
 * estimate wobble by a few degrees while standing still.
 *
 * The first reading seeds the estimate, so the output is never a ramp up from zero.
 *
 * Alpha is part of what the detector parity checks pin: changing it changes every vertical
 * value, so `DetectorParityTest` goes red (`docs/detector/README.md`).
 *
 * Pure Kotlin.
 *
 * @param alpha weight of the previous estimate, 0..1. 0.90: each reading contributes 10 %.
 * @param warmupSamples readings before [isWarmed]. 50 is 0.5 s at 100 Hz. The recording
 *   pipeline does not read [isWarmed]; it waits a fixed second instead (`MIN_WARMUP_MS`).
 */
class GravityEstimator(
    private val alpha: Float = 0.90f,
    private val warmupSamples: Int = 50
) {

    private var gravity = FloatArray(3) { 0f }
    private var sampleCount = 0

    /** True once [warmupSamples] readings have gone in. */
    val isWarmed: Boolean
        get() = sampleCount >= warmupSamples

    /** Forget the estimate; the next reading seeds it again. */
    fun reset() {
        gravity = FloatArray(3) { 0f }
        sampleCount = 0
    }

    /**
     * Fold in one accelerometer reading.
     *
     * @param accel x, y, z in m/s², the phone's axes.
     * @return the new estimate, x, y, z in m/s². A copy, so the caller may keep it.
     */
    fun update(accel: FloatArray): FloatArray {
        require(accel.size == 3) { "accel must have 3 elements" }

        if (sampleCount == 0) {
            gravity[0] = accel[0]
            gravity[1] = accel[1]
            gravity[2] = accel[2]
        } else {
            gravity[0] = alpha * gravity[0] + (1f - alpha) * accel[0]
            gravity[1] = alpha * gravity[1] + (1f - alpha) * accel[1]
            gravity[2] = alpha * gravity[2] + (1f - alpha) * accel[2]
        }

        sampleCount++
        return gravity.clone()
    }

    /** Length of the current estimate in m/s²: about 9.8 while the estimate is settled. */
    fun magnitude(): Float {
        return sqrt(gravity[0] * gravity[0] + gravity[1] * gravity[1] + gravity[2] * gravity[2])
    }
}
