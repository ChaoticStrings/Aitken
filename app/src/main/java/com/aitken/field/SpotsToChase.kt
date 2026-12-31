package com.aitken.field

/**
 * Which spots the ride warning should still fire for. A photo already in the field folder
 * satisfies the photo part; passes are not counted across rides on the phone (the PC
 * recomputes `passes_wanted` from the synced sessions when it regenerates the file).
 */
object SpotsToChase {
    fun remaining(spots: List<ReferenceSpot>, photoCounts: Map<String, Int>): List<ReferenceSpot> =
        spots.mapNotNull { s ->
            val photographed = (photoCounts[s.id] ?: 0) > 0
            when {
                !photographed -> s
                s.needs == SpotNeed.PHOTO -> null
                else -> s.copy(needs = SpotNeed.PASSES)
            }
        }
}
