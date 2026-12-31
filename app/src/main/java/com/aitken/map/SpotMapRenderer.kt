package com.aitken.map

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.aitken.field.FeatureCluster
import com.aitken.field.ReferenceSpot
import com.aitken.location.GpsFix

/**
 * What the field map draws: every tagged place from the rides on the phone, the reference
 * spots from the PC, and the rider.
 *
 * @property photoCounts photos already in the field folder per spot id; a photographed
 *   photo-only spot is drawn as done.
 * @property focusSpotId spot to centre on (set when the ride warning banner is tapped).
 */
data class MapMarkers(
    val clusters: List<FeatureCluster>,
    val spots: List<ReferenceSpot>,
    val photoCounts: Map<String, Int>,
    val rider: GpsFix?,
    val focusSpotId: String?
)

/** What the rider tapped on the map. */
sealed interface MapTap {
    data class Spot(val id: String) : MapTap
    /** Index into [MapMarkers.clusters]. */
    data class Cluster(val index: Int) : MapTap
    data object Nothing : MapTap
}

/** Whether the base map could be drawn. OFFLINE: markers on a plain background, no roads. */
enum class MapStatus { LOADING, ONLINE, OFFLINE }

/**
 * Map rendering seam, one of the three things the architecture invariants allow behind an
 * interface (T2). The field map screen only knows this; [MapLibreSpotMapRenderer] is today's
 * implementation, and a different map library (or an offline one) is a swap of this one object.
 */
interface SpotMapRenderer {
    @Composable
    fun Render(markers: MapMarkers, onTap: (MapTap) -> Unit, onStatus: (MapStatus) -> Unit, modifier: Modifier)
}
