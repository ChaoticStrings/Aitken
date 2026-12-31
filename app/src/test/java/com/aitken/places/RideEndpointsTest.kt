package com.aitken.places

import com.aitken.location.GpsFix
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RideEndpointsTest {

    private fun fix(t: Long, lat: Double, acc: Float?) = GpsFix(t, lat, 73.8, 0f, acc)

    @Test
    fun `start is the first fix good to 50 m and stop the last one`() {
        val e = RideEndpoints()
        e.onFix(fix(1, 18.0, 120f)) // cold-start fix, kilometres off: skipped
        e.onFix(fix(2, 18.1, 40f))
        e.onFix(fix(3, 18.2, 12f))
        e.onFix(fix(4, 18.3, 90f))  // a bad fix at the end doesn't move the stop
        assertEquals(18.1, e.start!!.latitude, 0.0)
        assertEquals(18.2, e.stop!!.latitude, 0.0)
    }

    @Test
    fun `a fix with no accuracy is accepted, null island is not`() {
        val e = RideEndpoints()
        e.onFix(GpsFix(1, 0.0, 0.0, 0f, 5f))
        e.onFix(fix(2, 18.1, null))
        assertEquals(18.1, e.start!!.latitude, 0.0)
    }

    @Test
    fun `no good fix leaves both ends unknown`() {
        val e = RideEndpoints()
        e.onFix(fix(1, 18.0, 300f))
        assertNull(e.start)
        assertNull(e.stop)
    }
}
