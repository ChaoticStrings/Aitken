package com.aitken.field

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FieldCatalogueTest {

    @get:Rule val tmp = TemporaryFolder()
    private val s = 1_000_000_000L

    private fun session(name: String, label: String, lat: Double, withGps: Boolean = true, endEpochMs: Long = 10_000_000L): File {
        val dir = tmp.newFolder(name)
        File(dir, "labels.csv").writeText(
            "schema_version,timestamp_sensor_ns,kind,segment_start_ns,label,tap_offset_ms,epoch_ms\n" +
                "1,${101 * s},POINT,,$label,,0\n"
        )
        if (withGps) {
            val gps = File(dir, "gps.csv")
            gps.writeText(
                "schema_version,timestamp_sensor_ns,latitude,longitude,speed_mps,accuracy_m\n" +
                    "1,${100 * s},$lat,73.8,10,3\n1,${102 * s},${lat + 0.0002},73.8,10,3\n"
            )
            gps.setLastModified(endEpochMs)
        }
        return dir
    }

    // Session folders are found by their files, not their names: another change is about to
    // rename them after the places a ride starts and ends.
    @Test
    fun `every folder with labels and gps is read, whatever it is called`() {
        session("session_20261201_090000", "Pothole", 18.5)
        session("Kothrud to Baner", "Pothole", 18.50001)
        session("no-gps", "Bump", 18.6, withGps = false)
        File(tmp.root, "loose.csv").writeText("x")
        val scan = FieldCatalogue.scan(tmp.root)
        assertEquals(2, scan.sessionsRead)
        assertEquals(1, scan.clusters.size)
        assertEquals(2, scan.clusters.single().rides)
    }

    // gps.csv is written to the end of the ride, so its last-modified time is the ride's end;
    // the fixes span 2 s, so the ride started 2 s before that.
    @Test
    fun `each ride's wall-clock span comes from its gps file`() {
        session("ride", "Bump", 18.5, endEpochMs = 50_000_000L)
        val span = FieldCatalogue.scan(tmp.root).spans.single()
        assertEquals("ride", span.name)
        assertEquals(50_000_000L, span.endEpochMs)
        assertEquals(50_000_000L - 2_000L, span.startEpochMs)
    }

    @Test
    fun `a missing folder gives an empty catalogue`() {
        assertEquals(0, FieldCatalogue.scan(File(tmp.root, "nope")).sessionsRead)
    }
}
