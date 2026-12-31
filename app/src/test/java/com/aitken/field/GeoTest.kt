package com.aitken.field

import org.junit.Assert.assertEquals
import org.junit.Test

class GeoTest {

    // One degree of latitude is R·π/180 = 6 371 000 · 0.0174533 = 111 194.9 m, so 0.0001° is 11.12 m.
    @Test
    fun `a ten-thousandth of a degree north is about 11 metres`() {
        assertEquals(11.12, Geo.distanceM(18.5, 73.8, 18.5001, 73.8), 0.01)
    }

    // East-west the same step shrinks by cos(latitude): 11.12 · cos(18.5°) = 11.12 · 0.94832 = 10.545 m.
    @Test
    fun `east-west distance shrinks with latitude`() {
        assertEquals(10.545, Geo.distanceM(18.5, 73.8, 18.5, 73.8001), 0.01)
    }

    @Test
    fun `bearings are clockwise from north`() {
        assertEquals(0.0, Geo.bearingDeg(18.5, 73.8, 18.501, 73.8), 0.01)
        assertEquals(90.0, Geo.bearingDeg(18.5, 73.8, 18.5, 73.801), 0.01)
        assertEquals(180.0, Geo.bearingDeg(18.5, 73.8, 18.499, 73.8), 0.01)
        assertEquals(270.0, Geo.bearingDeg(18.5, 73.8, 18.5, 73.799), 0.01)
    }

    // 350° and 10° are 20° apart across north, not 340°.
    @Test
    fun `angle difference wraps through north`() {
        assertEquals(20.0, Geo.angleDiffDeg(350.0, 10.0), 1e-9)
        assertEquals(20.0, Geo.angleDiffDeg(10.0, 350.0), 1e-9)
        assertEquals(180.0, Geo.angleDiffDeg(0.0, 180.0), 1e-9)
        assertEquals(0.0, Geo.angleDiffDeg(720.0, 0.0), 1e-9)
    }
}
