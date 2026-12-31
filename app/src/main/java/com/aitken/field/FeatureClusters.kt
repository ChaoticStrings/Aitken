package com.aitken.field

/**
 * Tags from many rides that land on the same spot, drawn as one marker.
 *
 * @property counts tags per label, e.g. {Pothole=3, Bump=1}: disagreement is information
 *   (fingerprint v1 found the rider's own tags agree only 64 % of the time).
 * @property rides distinct sessions that tagged it: more rides, more trust.
 */
data class FeatureCluster(
    val latitude: Double,
    val longitude: Double,
    val label: String,
    val counts: Map<String, Int>,
    val rides: Int,
    val members: List<TaggedFeature>
) {
    val total: Int get() = members.size
}

/**
 * Greedy 20 m clustering, the same rule as Devdrop `road-profile/catalog.py` (a seed takes every
 * unassigned tag within 20 m of it, in input order). Kept identical so a marker in the app and a
 * cluster in the PC catalogue are the same set of tags.
 */
object FeatureClusters {

    const val RADIUS_M = 20.0
    /** Tie-break order: the class a rider most needs to know about wins. */
    private val DANGER = listOf("Pothole", "Speedbreaker", "Bump")

    fun cluster(features: List<TaggedFeature>, radiusM: Double = RADIUS_M): List<FeatureCluster> {
        val assigned = BooleanArray(features.size)
        val out = mutableListOf<FeatureCluster>()
        for (i in features.indices) {
            if (assigned[i]) continue
            val seed = features[i]
            val members = features.indices.filter { j ->
                !assigned[j] && Geo.distanceM(seed.latitude, seed.longitude, features[j].latitude, features[j].longitude) < radiusM
            }
            members.forEach { assigned[it] = true }
            val group = members.map { features[it] }
            val counts = group.groupingBy { it.label }.eachCount().toSortedMap()
            val top = counts.values.max()
            val label = counts.filterValues { it == top }.keys.minBy { DANGER.indexOf(it).let { k -> if (k < 0) DANGER.size else k } }
            out.add(
                FeatureCluster(
                    latitude = group.map { it.latitude }.average(),
                    longitude = group.map { it.longitude }.average(),
                    label = label,
                    counts = counts,
                    rides = group.map { it.session }.distinct().size,
                    members = group
                )
            )
        }
        return out
    }
}
