package com.aitken.field

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tags carry no position of their own: labels.csv has sensor-clock times, gps.csv maps that
 * clock to lat/lon at ~1 Hz. These tests use fixes 1 s apart, each 0.0001° further north, so a
 * time t seconds past 100 s sits at latitude 18.5 + 0.0001·(t − 100).
 */
class SessionFeaturesTest {

    private val s = 1_000_000_000L

    private val gps = buildString {
        append("schema_version,timestamp_sensor_ns,latitude,longitude,speed_mps,accuracy_m\n")
        for (k in 0..4) append("1,${(100 + k) * s},${18.5 + 0.0001 * k},73.8,10.0,3.0\n")
    }

    private val labelsHeader = "schema_version,timestamp_sensor_ns,kind,segment_start_ns,label,tap_offset_ms,epoch_ms\n"
    private val segmentsHeader = "schema_version,start_ns,duration_ns,peak_m,rms_m,speed_mps,epoch_ms\n"

    // A matched tap snaps back to its segment's start (100.5 s), not the late tap (102 s).
    @Test
    fun `a matched tag sits where its segment started`() {
        val labels = labelsHeader + "1,${102 * s},POINT,${100 * s + s / 2},Pothole,1500,0\n"
        val f = SessionFeatures.locate("ride", labels, null, gps).features.single()
        assertEquals(18.50005, f.latitude, 1e-9)
        assertEquals("Pothole", f.label)
        assertTrue(f.snappedToSegment)
    }

    // Unmatched tap at 103 s: segments starting in [99 s, 103 s] are 99.5 (peak 3), 100.25 (peak 5)
    // and 102 (peak 2); 103.5 s starts after the tap. The biggest, 100.25 s, is the hit:
    // latitude 18.5 + 0.0001·0.25 = 18.500025. Same rule as Devdrop road-profile/features.py.
    @Test
    fun `an unmatched tag goes to the biggest segment in the 4 s before the tap`() {
        val labels = labelsHeader + "1,${103 * s},POINT,,Bump,,0\n"
        val segments = segmentsHeader +
            "1,${99 * s + s / 2},1,3.0,1,10,0\n" +
            "1,${100 * s + s / 4},1,5.0,1,10,0\n" +
            "1,${102 * s},1,2.0,1,10,0\n" +
            "1,${103 * s + s / 2},1,9.0,1,10,0\n"
        val f = SessionFeatures.locate("ride", labels, segments, gps).features.single()
        assertEquals(18.500025, f.latitude, 1e-9)
        assertTrue(f.snappedToSegment)
    }

    @Test
    fun `an unmatched tag with no segment nearby stays at the tap time and says so`() {
        val labels = labelsHeader + "1,${103 * s},POINT,,Bump,,0\n"
        val f = SessionFeatures.locate("ride", labels, segmentsHeader, gps).features.single()
        assertEquals(18.5003, f.latitude, 1e-9)
        assertFalse(f.snappedToSegment)
    }

    // Rough stretches are ranges, not spots; they are not drawn as markers.
    @Test
    fun `range tags are left out`() {
        val labels = labelsHeader +
            "1,${101 * s},RANGE_START,,Rough stretch,,0\n" +
            "1,${103 * s},RANGE_END,,Rough stretch,,0\n"
        assertTrue(SessionFeatures.locate("ride", labels, null, gps).features.isEmpty())
    }

    // A tag in a 30 s GPS gap (tunnel, lost fix) or outside the fixes can't be placed honestly.
    @Test
    fun `tags in a GPS gap or outside the fixes are counted as unlocated`() {
        val gappy = "schema_version,timestamp_sensor_ns,latitude,longitude,speed_mps,accuracy_m\n" +
            "1,${100 * s},18.5,73.8,10,3\n1,${130 * s},18.503,73.8,10,3\n"
        val labels = labelsHeader +
            "1,${115 * s},POINT,,Pothole,,0\n" +
            "1,${90 * s},POINT,,Pothole,,0\n" +
            "1,${135 * s},POINT,,Pothole,,0\n"
        val r = SessionFeatures.locate("ride", labels, null, gappy)
        assertTrue(r.features.isEmpty())
        assertEquals(3, r.unlocated)
    }

    @Test
    fun `fixes with blank coordinates and garbage rows are ignored`() {
        val messy = gps + "1,${105 * s},,,,\nnot,a,row\n"
        val labels = labelsHeader + "1,${104 * s},POINT,,Speedbreaker,,0\ngarbage\n"
        val r = SessionFeatures.locate("ride", labels, null, messy)
        assertEquals(18.5004, r.features.single().latitude, 1e-9)
    }

    @Test
    fun `the session time span comes from the first and last fix`() {
        val r = SessionFeatures.locate("ride", labelsHeader, null, gps)
        assertEquals(4_000L, r.gpsDurationMs)
    }
}
