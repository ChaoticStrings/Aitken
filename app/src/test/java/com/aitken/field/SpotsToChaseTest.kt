package com.aitken.field

import org.junit.Assert.assertEquals
import org.junit.Test

class SpotsToChaseTest {

    private fun spot(id: String, needs: SpotNeed) = ReferenceSpot(id, 18.5, 73.8, 10.0, null, "Bump", needs, 3, 2, "")

    // A photographed photo-only spot stops beeping; a photographed "both" spot still wants passes.
    @Test
    fun `spots already photographed only stay on for the passes they still need`() {
        val spots = listOf(spot("P", SpotNeed.PHOTO), spot("B", SpotNeed.BOTH), spot("Q", SpotNeed.PASSES), spot("N", SpotNeed.PHOTO))
        val left = SpotsToChase.remaining(spots, mapOf("P" to 1, "B" to 2))
        assertEquals(listOf("B" to SpotNeed.PASSES, "Q" to SpotNeed.PASSES, "N" to SpotNeed.PHOTO), left.map { it.id to it.needs })
    }
}
