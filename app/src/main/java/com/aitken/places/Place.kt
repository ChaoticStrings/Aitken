package com.aitken.places

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A named point from the owner's `places.csv`: a neighbourhood from GeoNames, or a spot of
 * their own ("Home", "Petrol pump"). [radiusM] is how far the name reaches (metres); null
 * means [PlaceIndex.DEFAULT_RADIUS_M].
 */
data class Place(val name: String, val lat: Double, val lon: Double, val radiusM: Double?)

/**
 * Coarse, offline reverse geocoding for session folder names: the nearest place whose reach
 * covers the point. Brute force on purpose: it runs twice per ride (start and stop), and a
 * whole state's worth of GeoNames places (~50,000) is a few milliseconds of arithmetic, which
 * a spatial index would only complicate.
 *
 * "Nearest within reach" rather than "nearest": a ride that starts on a highway far from
 * anything listed should say Unplaced, not borrow the name of a village 20 km away.
 */
class PlaceIndex(private val places: List<Place>) {

    fun nearest(lat: Double, lon: Double): Place? {
        var best: Place? = null
        var bestM = Double.MAX_VALUE
        for (p in places) {
            val d = distanceM(lat, lon, p.lat, p.lon)
            if (d <= (p.radiusM ?: DEFAULT_RADIUS_M) && d < bestM) {
                best = p
                bestM = d
            }
        }
        return best
    }

    companion object {
        /** Neighbourhoods in an Indian city sit 1–3 km apart in GeoNames; 3 km reaches the next one over. */
        const val DEFAULT_RADIUS_M = 3_000.0

        private const val EARTH_RADIUS_M = 6_371_008.8

        /** Haversine great-circle distance in metres. */
        fun distanceM(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val p1 = Math.toRadians(lat1)
            val p2 = Math.toRadians(lat2)
            val dp = p2 - p1
            val dl = Math.toRadians(lon2 - lon1)
            val h = sin(dp / 2) * sin(dp / 2) + cos(p1) * cos(p2) * sin(dl / 2) * sin(dl / 2)
            return 2 * EARTH_RADIUS_M * asin(sqrt(h.coerceIn(0.0, 1.0)))
        }
    }
}

/** What [PlacesCsv.parse] could read, and how many rows it had to skip. */
data class ParsedPlaces(val places: List<Place>, val skippedRows: Int)

/**
 * Reads `places.csv`: `name,lat,lon[,radius_m]`, one place per line, header optional, `#`
 * comments and blank lines allowed. The owner edits this file by hand, so a broken row is
 * skipped and counted, never fatal: one typo must not cost every later ride its name. Names
 * can't contain commas (no quoting); `tools/places/build_places.py` writes them that way.
 */
object PlacesCsv {

    fun parse(text: String): ParsedPlaces {
        val places = ArrayList<Place>()
        var skipped = 0
        text.removePrefix("\uFEFF").lineSequence().forEachIndexed { i, raw ->
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEachIndexed
            val cells = line.split(',').map { it.trim() }
            if (i == 0 && cells.firstOrNull()?.lowercase() == "name") return@forEachIndexed
            val place = toPlace(cells)
            if (place == null) skipped++ else places.add(place)
        }
        return ParsedPlaces(places, skipped)
    }

    private fun toPlace(cells: List<String>): Place? {
        if (cells.size < 3) return null
        val name = cells[0].takeIf { it.isNotEmpty() } ?: return null
        val lat = cells[1].toDoubleOrNull()?.takeIf { it in -90.0..90.0 } ?: return null
        val lon = cells[2].toDoubleOrNull()?.takeIf { it in -180.0..180.0 } ?: return null
        val radius = cells.getOrNull(3)?.takeIf { it.isNotEmpty() }?.let { r -> r.toDoubleOrNull()?.takeIf { it > 0 } ?: return null }
        return Place(name, lat, lon, radius)
    }
}
