package com.aitken.field

import com.aitken.location.GpsFix

/** How close the rider is to the spot being flagged. */
enum class SpotStage {
    /** Coming up: inside the warning distance and in front of the rider. */
    AHEAD,
    /** Inside the spot's radius now. */
    AT
}

/** A one-off sound to play. Null on every other fix, so the rider hears each cue once. */
enum class SpotCue { WARN, ARRIVE }

/**
 * @property etaS seconds to the spot at the current speed; null when (nearly) stopped.
 * @property passesThisRide passes over this spot in its main direction since the tracker started.
 */
data class SpotAlert(
    val spot: ReferenceSpot,
    val stage: SpotStage,
    val distanceM: Double,
    val etaS: Double?,
    val passesThisRide: Int
)

data class SpotUpdate(val alert: SpotAlert?, val cue: SpotCue?)

/**
 * Turns the ride's GPS fixes into "reference spot coming up" warnings, early enough to slow down
 * and stop for a photo, or to line up the wheel for a pass. Pure logic, fed from the recording
 * service's own fixes; needs no network and never touches the recording path's files.
 *
 * Warning distance is `max(minLeadM, speed · leadTimeS)`. With the defaults (8 s, 50 m): at
 * 40 km/h (11.1 m/s) that is 89 m, which covers 1.5 s to react (17 m) plus braking to a stop at
 * a gentle 2.5 m/s² (25 m) with half left over to choose where to stop; at 15 km/h it is 50 m.
 *
 * Direction of travel comes from the fixes themselves: a new course is taken only once the
 * rider has moved [minCourseStepM] from the last anchor, so GPS wander of a few metres while
 * stopped at a signal never points the "ahead" cone anywhere. A spot is "ahead" when its bearing
 * is within [coneDeg] of that course.
 *
 * A spot that only wants passes, with a heading, is ignored when riding against it: fingerprint
 * v1 learns only from passes within ±60° of the spot's main direction. Photo spots warn from any
 * direction, but a wrong-way pass over them is not counted.
 *
 * After a warning or arrival a spot stays quiet until the rider is [rearmExtraM] beyond the
 * warning distance from it, so a U-turn for a second pass warns again but loitering does not.
 */
class SpotApproachTracker(
    private val spots: List<ReferenceSpot>,
    private val leadTimeS: Double = 8.0,
    private val minLeadM: Double = 50.0,
    private val coneDeg: Double = 45.0,
    private val headingToleranceDeg: Double = 60.0,
    private val minCourseStepM: Double = 5.0,
    private val rearmExtraM: Double = 50.0
) {
    private class State {
        var warned = false
        var arrived = false
        var lastDistanceM = Double.MAX_VALUE
        var passes = 0
    }

    private val states = spots.associate { it.id to State() }
    private var anchor: GpsFix? = null
    private var previous: GpsFix? = null
    private var courseDeg: Double? = null

    fun onFix(fix: GpsFix): SpotUpdate {
        val speed = speedOf(fix)
        updateCourse(fix)
        previous = fix
        val course = courseDeg
        val warnM = maxOf(minLeadM, speed * leadTimeS)

        var best: SpotAlert? = null
        var cue: SpotCue? = null
        for (spot in spots) {
            val st = states.getValue(spot.id)
            val d = Geo.distanceM(fix.latitude, fix.longitude, spot.latitude, spot.longitude)
            val closing = d <= st.lastDistanceM
            st.lastDistanceM = d
            if (d > warnM + rearmExtraM) {
                st.warned = false; st.arrived = false
            }
            val rightWay = spot.headingDeg == null ||
                (course != null && Geo.angleDiffDeg(course, spot.headingDeg) <= headingToleranceDeg)
            if (spot.needs == SpotNeed.PASSES && !rightWay) continue
            val ahead = course != null &&
                Geo.angleDiffDeg(course, Geo.bearingDeg(fix.latitude, fix.longitude, spot.latitude, spot.longitude)) <= coneDeg

            val stage = when {
                d <= spot.radiusM && (ahead || closing) -> SpotStage.AT
                ahead && d <= warnM -> SpotStage.AHEAD
                else -> null
            } ?: continue

            var spotCue: SpotCue? = null
            if (stage == SpotStage.AT && !st.arrived) {
                st.arrived = true; st.warned = true
                if (spot.needs.wantsPasses && rightWay) st.passes++
                spotCue = SpotCue.ARRIVE
            } else if (stage == SpotStage.AHEAD && !st.warned) {
                st.warned = true
                spotCue = SpotCue.WARN
            }
            val alert = SpotAlert(spot, stage, d, if (speed >= 1.0) d / speed else null, st.passes)
            if (best == null || d < best.distanceM) {
                best = alert
            }
            if (spotCue != null && (cue == null || spotCue == SpotCue.ARRIVE)) cue = spotCue
        }
        return SpotUpdate(best, cue)
    }

    /**
     * Forget the direction of travel, keeping each spot's warned/arrived state and pass count.
     * Called on PAUSE: after a stop the rider may have turned round, and a course computed from
     * the pre-pause position would aim the "ahead" cone anywhere.
     */
    fun restartCourse() {
        anchor = null
        previous = null
        courseDeg = null
    }

    private fun speedOf(fix: GpsFix): Double {
        fix.speedMps?.let { return it.toDouble() }
        val p = previous ?: return 0.0
        val dt = (fix.timestampNs - p.timestampNs) / 1e9
        if (dt <= 0) return 0.0
        return Geo.distanceM(p.latitude, p.longitude, fix.latitude, fix.longitude) / dt
    }

    private fun updateCourse(fix: GpsFix) {
        val a = anchor
        if (a == null) {
            anchor = fix; return
        }
        if (Geo.distanceM(a.latitude, a.longitude, fix.latitude, fix.longitude) >= minCourseStepM) {
            courseDeg = Geo.bearingDeg(a.latitude, a.longitude, fix.latitude, fix.longitude)
            anchor = fix
        }
    }
}
