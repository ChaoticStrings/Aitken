package com.aitken.field

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot

/**
 * Flat-earth (equirectangular) distance and bearing. Every use here is within a few hundred
 * metres, where the error against a great-circle formula is far below phone GPS noise (3–10 m),
 * and it is the same projection the Devdrop analysis (`road-profile/passes.py`) clusters with,
 * so the app and the analysis agree on which passes are "the same spot".
 */
object Geo {

    /** Mean Earth radius in metres, as in the Devdrop scripts. */
    const val EARTH_RADIUS_M = 6_371_000.0

    private fun dxDy(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Pair<Double, Double> {
        val meanLat = Math.toRadians((lat1 + lat2) / 2)
        val dx = Math.toRadians(lon2 - lon1) * cos(meanLat) * EARTH_RADIUS_M
        val dy = Math.toRadians(lat2 - lat1) * EARTH_RADIUS_M
        return dx to dy
    }

    /** Metres between two WGS84 points. */
    fun distanceM(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val (dx, dy) = dxDy(lat1, lon1, lat2, lon2)
        return hypot(dx, dy)
    }

    /** Degrees clockwise from north, 0 until 360, to go from point 1 to point 2. */
    fun bearingDeg(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val (dx, dy) = dxDy(lat1, lon1, lat2, lon2)
        return (Math.toDegrees(atan2(dx, dy)) + 360.0) % 360.0
    }

    /** Smallest angle between two bearings, 0 to 180°: 350° and 10° are 20° apart. */
    fun angleDiffDeg(a: Double, b: Double): Double {
        val d = ((a - b) % 360.0 + 360.0) % 360.0
        return if (d > 180.0) 360.0 - d else d
    }
}
