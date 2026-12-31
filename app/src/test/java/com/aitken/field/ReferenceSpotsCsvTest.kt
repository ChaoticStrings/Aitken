package com.aitken.field

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReferenceSpotsCsvTest {

    private val header =
        "schema_version,spot_id,latitude,longitude,radius_m,heading_deg,current_guess,needs,passes_wanted,priority,note"

    @Test
    fun `a full row parses into a spot`() {
        val r = ReferenceSpotsCsv.parse("$header\n1,C042,18.532355,73.834435,10,92,Pothole,both,4,1,tags split\n")
        assertEquals(0, r.skipped.size)
        val s = r.spots.single()
        assertEquals("C042", s.id)
        assertEquals(18.532355, s.latitude, 1e-9)
        assertEquals(73.834435, s.longitude, 1e-9)
        assertEquals(10.0, s.radiusM, 1e-9)
        assertEquals(92.0, s.headingDeg!!, 1e-9)
        assertEquals("Pothole", s.currentGuess)
        assertEquals(SpotNeed.BOTH, s.needs)
        assertEquals(4, s.passesWanted)
        assertEquals(1, s.priority)
        assertEquals("tags split", s.note)
    }

    @Test
    fun `blank optional fields take their defaults`() {
        val r = ReferenceSpotsCsv.parse("$header\n1,C007,18.48802,73.857248,,,,photo,,,\n")
        val s = r.spots.single()
        assertEquals(ReferenceSpotsCsv.DEFAULT_RADIUS_M, s.radiusM, 1e-9)
        assertNull(s.headingDeg)
        assertEquals("Unknown", s.currentGuess)
        assertEquals(0, s.passesWanted)
        assertEquals(2, s.priority)
        assertEquals("", s.note)
    }

    // pandas may write the columns in any order; the parser goes by name.
    @Test
    fun `columns are found by name, not position`() {
        val text = "needs,spot_id,longitude,latitude,schema_version\npasses,A1,73.8,18.5,1\n"
        val s = ReferenceSpotsCsv.parse(text).spots.single()
        assertEquals("A1", s.id)
        assertEquals(18.5, s.latitude, 1e-9)
        assertEquals(SpotNeed.PASSES, s.needs)
    }

    @Test
    fun `a file without a required column is rejected whole`() {
        val r = ReferenceSpotsCsv.parse("schema_version,spot_id,latitude,needs\n1,A,18.5,photo\n")
        assertTrue(r.spots.isEmpty())
        assertTrue(r.fileError!!.contains("longitude"))
    }

    @Test
    fun `an empty file is rejected with a reason`() {
        assertTrue(ReferenceSpotsCsv.parse("").fileError != null)
    }

    // Each bad row is skipped on its own and reported with its line number (header is line 1).
    @Test
    fun `bad rows are skipped one by one with a reason`() {
        val text = listOf(
            header,
            "2,V2,18.5,73.8,,,,photo,,,",            // line 2: unknown schema version
            "1,has space,18.5,73.8,,,,photo,,,",     // line 3: id would break file names
            "1,LAT,95.0,73.8,,,,photo,,,",           // line 4: latitude out of range
            "1,NEED,18.5,73.8,,,,look,,,",           // line 5: unknown need
            "1,NUM,18.5,abc,,,,photo,,,",            // line 6: longitude not a number
            "1,RAD,18.5,73.8,-3,,,photo,,,",         // line 7: radius must be > 0
            "1,HDG,18.5,73.8,,400,,photo,,,",        // line 8: heading out of range
            "1,OK,18.5,73.8,,,,photo,,,"             // line 9: fine
        ).joinToString("\n")
        val r = ReferenceSpotsCsv.parse(text)
        assertEquals(listOf("OK"), r.spots.map { it.id })
        assertEquals(listOf(2, 3, 4, 5, 6, 7, 8), r.skipped.map { it.lineNumber })
    }

    @Test
    fun `a repeated spot id keeps the first row`() {
        val text = "$header\n1,A,18.5,73.8,,,,photo,,,\n1,A,18.6,73.9,,,,passes,,,\n"
        val r = ReferenceSpotsCsv.parse(text)
        assertEquals(18.5, r.spots.single().latitude, 1e-9)
        assertEquals(3, r.skipped.single().lineNumber)
    }

    // pandas quotes a field that holds a comma; Excel on Windows adds a BOM and CRLF line ends.
    @Test
    fun `quoted fields, a BOM, CRLF and blank lines are all handled`() {
        val text = "\uFEFF$header\r\n\r\n1,A,18.5,73.8,,,Bump,photo,,,\"split, Pothole/Bump \"\"maybe\"\"\"\r\n"
        val s = ReferenceSpotsCsv.parse(text).spots.single()
        assertEquals("split, Pothole/Bump \"maybe\"", s.note)
        assertEquals("Bump", s.currentGuess)
    }

    @Test
    fun `needs and guesses are case-insensitive and a long note is cut to 80 characters`() {
        val long = "x".repeat(120)
        val s = ReferenceSpotsCsv.parse("$header\n1,A,18.5,73.8,,,speedbreaker,BOTH,,,$long\n").spots.single()
        assertEquals(SpotNeed.BOTH, s.needs)
        assertEquals("Speedbreaker", s.currentGuess)
        assertEquals(80, s.note.length)
    }

    @Test
    fun `priority outside 1 to 3 is clamped, negative passes become 0`() {
        val s = ReferenceSpotsCsv.parse("$header\n1,A,18.5,73.8,,,,passes,-2,9,\n").spots.single()
        assertEquals(3, s.priority)
        assertEquals(0, s.passesWanted)
    }
}
