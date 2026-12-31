package com.aitken.places

import com.aitken.location.GpsFix
import kotlin.math.abs

/**
 * The first and last trustworthy GPS fixes of a ride, which [SessionNamer] turns into place
 * names. "Trustworthy" is an accuracy of 50 m or better: the first fixes after a cold start
 * are often hundreds of metres off, enough to name the wrong neighbourhood. A fix with no
 * accuracy reported is taken as is. (0, 0) is a provider's "no position", never a ride.
 */
class RideEndpoints(private val maxAccuracyM: Float = 50f) {

    var start: GpsFix? = null
        private set
    var stop: GpsFix? = null
        private set

    fun onFix(fix: GpsFix) {
        val acc = fix.accuracyMeters
        if (acc != null && acc > maxAccuracyM) return
        if (abs(fix.latitude) < 1e-6 && abs(fix.longitude) < 1e-6) return
        if (start == null) start = fix
        stop = fix
    }
}
