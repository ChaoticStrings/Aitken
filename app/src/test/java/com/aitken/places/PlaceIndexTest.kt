package com.aitken.places

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Places sit on one meridian so distances are easy to trace by hand: 0.01° of latitude is
 * 1,112 m (mean Earth radius 6,371,009 m), whatever the latitude.
 */
class PlaceIndexTest {

    private val csv = """
        name,lat,lon,radius_m
        # comment lines and blank lines are skipped

        Alpha,18.50,73.80
        Beta,18.52,73.80
    """.trimIndent()

    @Test
    fun `parses name lat lon and an optional radius, skipping comments, blanks and broken rows`() {
        val parsed = PlacesCsv.parse(
            "\uFEFFname,lat,lon,radius_m\r\nAlpha,18.5,73.8\r\n# note\r\n\r\nHome,18.51,73.81,200\r\n" +
                "NoCoords,,\r\nBadLat,95,73.8\r\n,18.5,73.8\r\nWords,abc,73.8\r\n"
        )
        assertEquals(listOf("Alpha", "Home"), parsed.places.map { it.name })
        assertEquals(200.0, parsed.places[1].radiusM!!, 1e-9)
        assertNull(parsed.places[0].radiusM)
        assertEquals(4, parsed.skippedRows) // no coords, latitude out of range, empty name, not a number
    }

    @Test
    fun `reads what tools-places-build_places py writes, including an empty radius cell`() {
        val parsed = PlacesCsv.parse("name,lat,lon,radius_m\nHome,18.50000,73.80000,150\nBetaner,18.52000,73.80000,\n")
        assertEquals(listOf("Home" to 150.0, "Betaner" to null), parsed.places.map { it.name to it.radiusM })
        assertEquals(0, parsed.skippedRows)
    }

    @Test
    fun `a file without the header row is read the same way`() {
        assertEquals(listOf("Alpha"), PlacesCsv.parse("Alpha,18.5,73.8\n").places.map { it.name })
    }

    @Test
    fun `the nearest place within reach names the point`() {
        val index = PlaceIndex(PlacesCsv.parse(csv).places)
        assertEquals("Alpha", index.nearest(18.505, 73.80)?.name) // 556 m from Alpha, 1,668 m from Beta
        assertEquals("Beta", index.nearest(18.515, 73.80)?.name)  // 556 m from Beta
    }

    @Test
    fun `a point farther than the default 3 km from every place has no name`() {
        val index = PlaceIndex(PlacesCsv.parse(csv).places)
        assertEquals("Beta", index.nearest(18.546, 73.80)?.name) // 2,891 m
        assertNull(index.nearest(18.55, 73.80))                  // 3,336 m
    }

    @Test
    fun `a place's own radius limits it, so a small Home never swallows the neighbourhood around it`() {
        val index = PlaceIndex(
            listOf(Place("Home", 18.500, 73.80, radiusM = 200.0), Place("Town", 18.510, 73.80, radiusM = null))
        )
        assertEquals("Home", index.nearest(18.5015, 73.80)?.name) // 167 m from Home
        assertEquals("Town", index.nearest(18.503, 73.80)?.name)  // 334 m from Home: out of its 200 m
    }

    @Test
    fun `an empty index names nothing`() {
        assertNull(PlaceIndex(emptyList()).nearest(18.5, 73.8))
    }
}
