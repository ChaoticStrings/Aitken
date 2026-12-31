package com.aitken.places

import com.aitken.location.GpsFix
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SessionNamerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val base = "session_20261231_081500"
    private val index = PlaceIndex(
        listOf(
            Place("Kothrud", 18.50, 73.80, null),
            Place("Baner", 18.56, 73.80, null),
            Place("Shivaji Nagar", 18.62, 73.80, null)
        )
    )

    private fun fix(lat: Double) = GpsFix(0L, lat, 73.80, 5f, 8f)

    @Test
    fun `start and stop places follow the timestamp`() {
        assertEquals("${base}_Kothrud-to-Baner", SessionNamer.name(base, fix(18.501), fix(18.559), index))
    }

    @Test
    fun `a round trip names the same place twice`() {
        assertEquals("${base}_Kothrud-to-Kothrud", SessionNamer.name(base, fix(18.501), fix(18.502), index))
    }

    @Test
    fun `an end with no place in reach is Unplaced, and with neither end placed the name stays the timestamp`() {
        assertEquals("${base}_Kothrud-to-Unplaced", SessionNamer.name(base, fix(18.501), fix(19.5), index))
        assertEquals(base, SessionNamer.name(base, fix(19.5), fix(19.6), index))
        assertEquals(base, SessionNamer.name(base, null, null, index))
        assertEquals(base, SessionNamer.name(base, fix(18.501), fix(18.559), null)) // no places file
    }

    @Test
    fun `place names become safe folder words`() {
        assertEquals("ShivajiNagar", SessionNamer.slug("Shivaji Nagar"))
        assertEquals("PimpriChinchwad", SessionNamer.slug("Pimpri-Chinchwad"))
        assertEquals("HinjawadiPhase2", SessionNamer.slug("Hinjawadi phase 2"))
        assertEquals("Koregaon", SessionNamer.slug("Kōregaon"))          // accents dropped
        assertEquals("Pin", SessionNamer.slug("Pin 411045"))             // see the Atlas test below
        assertEquals("HomeEtc", SessionNamer.slug("home/../../etc"))     // no path tricks
        assertEquals(24, SessionNamer.slug("Aaaaaaaaaa Bbbbbbbbbb Cccccccccc").length)
        assertEquals("", SessionNamer.slug("पुणे"))                       // no Latin letters at all
    }

    @Test
    fun `a place whose name has no usable letters counts as unplaced`() {
        val devanagari = PlaceIndex(listOf(Place("पुणे", 18.50, 73.80, null)))
        assertEquals(base, SessionNamer.name(base, fix(18.501), fix(18.502), devanagari))
    }

    @Test
    fun `Atlas still reads the date and the short id from a place name`() {
        // Same patterns as parseSessionDate and shortId in Prototype/workbench.html. A run of
        // six digits in a place (a PIN code) would steal the short id, hence slug drops 4+ digit runs.
        val name = SessionNamer.name(base, fix(18.501), fix(18.559), index)
        val date = Regex("session[_-]?(\\d{4})(\\d{2})(\\d{2})[_-](\\d{2})(\\d{2})(\\d{2})", RegexOption.IGNORE_CASE).find(name)
        assertEquals(listOf("2026", "12", "31", "08", "15", "00"), date!!.groupValues.drop(1))
        val shortId = Regex("(\\d{6})(?!.*\\d{6})").find(name)!!.groupValues[1]
        assertEquals("081500", shortId)
    }

    @Test
    fun `rename moves the closed session folder with its files`() {
        val dir = File(tempFolder.root, base).apply { mkdirs() }
        File(dir, "gps.csv").writeText("x")
        val renamed = SessionNamer.rename(dir, "${base}_Kothrud-to-Baner")
        assertEquals("${base}_Kothrud-to-Baner", renamed.name)
        assertEquals("x", File(renamed, "gps.csv").readText())
        assertFalse(dir.exists())
    }

    @Test
    fun `rename never overwrites an existing folder and keeps the timestamp name instead`() {
        val dir = File(tempFolder.root, base).apply { mkdirs() }
        File(tempFolder.root, "${base}_Kothrud-to-Baner").mkdirs()
        val result = SessionNamer.rename(dir, "${base}_Kothrud-to-Baner")
        assertEquals(dir, result)
        assertTrue(dir.exists())
        assertEquals(dir, SessionNamer.rename(dir, base)) // same name: nothing to do
    }
}
