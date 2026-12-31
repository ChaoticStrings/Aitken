package com.aitken.field

import org.junit.Assert.assertEquals
import org.junit.Test

class FeatureClustersTest {

    // 0.0001° of latitude = 11.12 m (GeoTest).
    private fun f(label: String, northSteps: Double, session: String = "s1") =
        TaggedFeature(session, label, 18.5 + 0.0001 * northSteps, 73.8, snappedToSegment = true)

    // Greedy, like Devdrop road-profile/catalog.py: A seeds a cluster; B at 16.7 m joins;
    // C at 33.4 m is past 20 m from A, so it seeds its own even though it is 16.7 m from B.
    @Test
    fun `features within 20 m of a seed share a marker`() {
        val out = FeatureClusters.cluster(listOf(f("Pothole", 0.0), f("Pothole", 1.5), f("Bump", 3.0)))
        assertEquals(listOf(2, 1), out.map { it.total })
        assertEquals(18.500075, out[0].latitude, 1e-9)
    }

    @Test
    fun `a marker takes the majority label and counts distinct rides`() {
        val c = FeatureClusters.cluster(
            listOf(f("Bump", 0.0, "a"), f("Pothole", 0.1, "b"), f("Pothole", 0.2, "b"))
        ).single()
        assertEquals("Pothole", c.label)
        assertEquals(mapOf("Bump" to 1, "Pothole" to 2), c.counts)
        assertEquals(2, c.rides)
    }

    // On a tie the marker shows the class that matters most to a rider: pothole, then speedbreaker.
    @Test
    fun `a tie goes to the more dangerous label`() {
        assertEquals("Pothole", FeatureClusters.cluster(listOf(f("Bump", 0.0), f("Pothole", 0.1))).single().label)
        assertEquals("Speedbreaker", FeatureClusters.cluster(listOf(f("Bump", 0.0), f("Speedbreaker", 0.1))).single().label)
    }
}
