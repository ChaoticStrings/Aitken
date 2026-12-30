package com.aitken.dsp

/**
 * Jerk, the rate of change of vertical acceleration, in m/s³: the difference across the last
 * [windowSamples] intervals, divided by their nominal duration.
 *
 * It fills `sensor.csv`'s `jerk_ms3` column for Review's "Jerk (on-device)" view; no detector
 * reads it. (Prototype 1, before Luna, triggered on jerk; see `Tunables`.)
 *
 * Time is counted in samples, not from timestamps: the duration is `windowSamples ×
 * dtSeconds`. The phone is asked for 100 Hz (`AndroidSensorStream`), but Android treats that
 * as a hint, so if a phone delivers faster or slower the jerk scales with it: Prototype 1's
 * audit measured a phone at 125.45 Hz, where this reads about 20 % low (see `Tunables`); the
 * owner's current phone delivers 100.45 Hz on the fixture ride, so it is close. Review's
 * recomputed jerk divides by the real timestamps instead, so a gap between the two views is
 * how to spot a phone that is off its nominal rate.
 *
 * Pure Kotlin.
 *
 * @param windowSamples intervals to difference across. 4 is 40 ms at 100 Hz: short enough to
 *   keep a pothole's edge, long enough to smooth single-sample noise.
 * @param dtSeconds nominal sample period in seconds. 0.01 for 100 Hz.
 */
class JerkFilter(
    private val windowSamples: Int = 4,
    private val dtSeconds: Float = 0.01f
) {

    private val buffer = ArrayDeque<Float>()

    /**
     * Add one vertical reading, in m/s².
     *
     * @return signed jerk in m/s³, or null for the first [windowSamples] readings (written as an
     *   empty cell in `jerk_ms3`).
     */
    fun push(vertical: Float): Float? {
        buffer.addLast(vertical)

        if (buffer.size < windowSamples + 1) {
            return null
        }

        while (buffer.size > windowSamples + 1) {
            buffer.removeFirst()
        }

        val first = buffer.first()
        val last = buffer.last()
        return (last - first) / (windowSamples * dtSeconds)
    }

    /** Empty the window, as at the start of a session. */
    fun reset() {
        buffer.clear()
    }
}
