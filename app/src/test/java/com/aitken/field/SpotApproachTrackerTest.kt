package com.aitken.field

import com.aitken.location.GpsFix
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Geometry used throughout: the rider rides due north along longitude 73.8 from latitude 18.5 at
 * 10 m/s, one fix a second. 10 m is 10 / 111 194.9 = 0.00008993° of latitude. The spot sits at
 * 18.501, which is 111.2 m north of the start, so after k fixes it is 111.2 − 10k metres away.
 *
 * Warning distance = max(50 m, speed · 8 s) = max(50, 80) = 80 m at 10 m/s: that leaves 1.5 s
 * to react (15 m) plus braking from 36 km/h at 2.5 m/s² (20 m) with room to spare for a stop.
 */
class SpotApproachTrackerTest {

    private val step = 10.0 / 111_194.9
    private val s = 1_000_000_000L

    private fun spot(
        id: String = "S",
        lat: Double = 18.501,
        needs: SpotNeed = SpotNeed.PHOTO,
        heading: Double? = null,
        radius: Double = 15.0
    ) = ReferenceSpot(id, lat, 73.8, radius, heading, "Pothole", needs, 0, 2, "")

    private fun fix(k: Int, lat: Double, speed: Float? = 10f) = GpsFix(k * s, lat, 73.8, speed, 3f)

    private fun rideNorth(tracker: SpotApproachTracker, fixes: Int, from: Int = 0): List<SpotUpdate> =
        (from until from + fixes).map { k -> tracker.onFix(fix(k, 18.5 + step * k)) }

    @Test
    fun `warns once at 80 m, arrives inside the radius, clears once past`() {
        val u = rideNorth(SpotApproachTracker(listOf(spot())), 13)
        // k=0: no course yet. k=1..3: 101, 91, 81 m, still beyond 80 m.
        (0..3).forEach { assertNull("fix $it", u[it].alert) }
        // k=4: 71.2 m ahead, 7.1 s away.
        assertEquals(SpotStage.AHEAD, u[4].alert!!.stage)
        assertEquals(71.2, u[4].alert!!.distanceM, 0.1)
        assertEquals(7.12, u[4].alert!!.etaS!!, 0.01)
        assertEquals(SpotCue.WARN, u[4].cue)
        (5..9).forEach { assertNull("only one warning beep, fix $it", u[it].cue) }
        // k=10: 11.2 m, inside the 15 m radius.
        assertEquals(SpotStage.AT, u[10].alert!!.stage)
        assertEquals(SpotCue.ARRIVE, u[10].cue)
        assertEquals(SpotStage.AT, u[11].alert!!.stage)
        // k=12: 8.8 m past and behind: nothing left to warn about.
        assertNull(u[12].alert)
    }

    @Test
    fun `riding away from a spot never warns`() {
        val t = SpotApproachTracker(listOf(spot(lat = 18.499)))
        val u = (0 until 10).map { k -> t.onFix(fix(k, 18.5 + step * k)) }
        u.forEach { assertNull(it.alert) }
    }

    // Fingerprint v1 only learns from passes in the spot's main direction (±60°).
    @Test
    fun `a passes-only spot ignores riders going the other way`() {
        val u = rideNorth(SpotApproachTracker(listOf(spot(needs = SpotNeed.PASSES, heading = 180.0))), 12)
        u.forEach { assertNull(it.alert) }
    }

    @Test
    fun `a photo spot warns from any direction, but a wrong-way pass is not counted`() {
        val u = rideNorth(SpotApproachTracker(listOf(spot(needs = SpotNeed.BOTH, heading = 180.0))), 12)
        assertEquals(SpotCue.WARN, u[4].cue)
        assertEquals(0, u[10].alert!!.passesThisRide)
    }

    @Test
    fun `a pass in the right direction is counted`() {
        val u = rideNorth(SpotApproachTracker(listOf(spot(needs = SpotNeed.PASSES, heading = 10.0))), 12)
        assertEquals(1, u[10].alert!!.passesThisRide)
    }

    // At 3 m/s, 8 s is only 24 m: the 50 m floor gives time to look up and decide.
    @Test
    fun `slow riding still warns 50 m ahead`() {
        val slowStep = 3.0 / 111_194.9
        val t = SpotApproachTracker(listOf(spot(lat = 18.5 + 0.0006))) // 66.7 m north
        val u = (0 until 8).map { k -> t.onFix(GpsFix(k * s, 18.5 + slowStep * k, 73.8, 3f, 3f)) }
        // k=5: 66.7 − 15 = 51.7 m, not yet. k=6: 48.7 m, warn.
        assertNull(u[5].alert)
        assertEquals(SpotCue.WARN, u[6].cue)
    }

    @Test
    fun `the nearest spot ahead wins`() {
        val near = spot(id = "NEAR", lat = 18.5005)  // 55.6 m
        val far = spot(id = "FAR", lat = 18.5007)    // 77.8 m
        val u = rideNorth(SpotApproachTracker(listOf(far, near)), 2)
        assertEquals("NEAR", u[1].alert!!.spot.id)
    }

    // Northbound over the spot, 150 m on, a U-turn, then southbound back over it.
    @Test
    fun `coming back for another pass warns again and counts it`() {
        val t = SpotApproachTracker(listOf(spot(needs = SpotNeed.PASSES)))
        rideNorth(t, 27) // last fix k=26 at 260 m, 148.8 m past the spot
        val back = (0 until 30).map { j -> t.onFix(fix(27 + j, 18.5 + step * (25 - j))) }
        assertEquals(1, back.count { it.cue == SpotCue.WARN })
        assertEquals(2, back.mapNotNull { it.alert }.maxOf { it.passesThisRide })
    }

    // Standing still, GPS wanders a metre or two; that must not turn into a direction or a beep.
    @Test
    fun `GPS jitter while stopped neither sets a direction nor beeps`() {
        val t = SpotApproachTracker(listOf(spot(lat = 18.5005)))
        val jitter = listOf(0.0, 1.0, -1.0, 0.5, -0.5).map { it / 111_194.9 }
        val u = jitter.mapIndexed { k, d -> t.onFix(GpsFix(k * s, 18.5 + d, 73.8, 0f, 5f)) }
        u.forEach { assertNull(it.cue) }
    }

    @Test
    fun `missing speed falls back to distance over time between fixes`() {
        val t = SpotApproachTracker(listOf(spot()))
        val u = (0..4).map { k -> t.onFix(fix(k, 18.5 + step * k, speed = null)) }
        assertEquals(7.12, u[4].alert!!.etaS!!, 0.05)
    }

    // PAUSE stops GPS; on RESUME the rider may have moved (pushed the scooter, turned round at a
    // petrol pump). The first fix after resume must not take its direction from the pre-pause
    // position: that bearing is meaningless and here would point straight at the spot.
    @Test
    fun `after a pause the direction is learnt afresh`() {
        val t = SpotApproachTracker(listOf(spot(lat = 18.5005))) // 55.6 m north of the start
        rideNorth(t, 2) // last fix at 10 m north: course north
        t.restartCourse()
        // Resumed 33.4 m north of the start, 22.2 m short of the spot: outside its 15 m radius.
        // With the old anchor this fix would read "heading north, spot ahead" and show AHEAD.
        val resumed = t.onFix(GpsFix(100 * s, 18.5003, 73.8, 10f, 3f))
        assertNull(resumed.alert)
    }
}
