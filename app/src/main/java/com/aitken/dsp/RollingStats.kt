package com.aitken.dsp

import kotlin.math.sqrt

/**
 * Mean and population standard deviation (divide by n) of the last [windowSamples] vertical
 * readings, in m/s². At the phone's 100 Hz the default 20 samples is 0.2 s.
 *
 * It fills `sensor.csv`'s `roll_std_dev` column, which Review plots as "Rolling std dev". It
 * was the v1 detector's trigger (`docs/detector/v1/`); the v2 detector does not read it, and
 * uses the time-based [com.aitken.segment.SlidingMean] for roughness instead.
 *
 * Both statistics are recomputed from the window on every push, in two passes, rather than
 * kept as running sums. Vertical sits near 9.81 m/s², so in float32 `sumSq/n − mean²`
 * cancels two numbers near 96 to find a variance near 0.0025, and an hour of adding and
 * subtracting from the sums drifts further: a true 0.048 m/s² once read as 0.012. Twenty
 * samples per push is cheap at 100 Hz. Before the window fills, the statistics cover only the
 * samples seen so far.
 *
 * Pure Kotlin.
 */
class RollingStats(
    private val windowSamples: Int = 20
) {

    private val buffer = ArrayDeque<Float>()

    /** One push's result, both in m/s². */
    data class Stats(
        val mean: Float,
        val std: Float
    )

    /** Add [value] (vertical acceleration, m/s²) and return the window's statistics. */
    fun push(value: Float): Stats {
        buffer.addLast(value)
        if (buffer.size > windowSamples) buffer.removeFirst()

        var sum = 0.0
        for (v in buffer) sum += v
        val mean = sum / buffer.size
        var sumSqDev = 0.0
        for (v in buffer) sumSqDev += (v - mean) * (v - mean)
        return Stats(mean.toFloat(), sqrt(sumSqDev / buffer.size).toFloat())
    }

    /** Empty the window, as at the start of a session. */
    fun reset() {
        buffer.clear()
    }
}
