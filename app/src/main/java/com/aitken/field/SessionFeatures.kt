package com.aitken.field

/**
 * A rider's tag placed on the map.
 *
 * @property snappedToSegment true when the position comes from a detected segment (the hit
 *   itself); false when it is the tap time, which is 1–3 s late, so 10–40 m past the feature.
 */
data class TaggedFeature(
    val session: String,
    val label: String,
    val latitude: Double,
    val longitude: Double,
    val snappedToSegment: Boolean
)

/**
 * @property unlocated tags that had no GPS fix close enough in time to place them.
 * @property gpsDurationMs time from the first to the last fix, used to find which ride a photo
 *   belongs to without trusting the session folder's name (which another change may rename).
 */
data class LocatedTags(val features: List<TaggedFeature>, val unlocated: Int, val gpsDurationMs: Long)

/**
 * Places one session's POINT tags on the map from its own files (`labels.csv`, `segments.csv`,
 * `gps.csv`, all schema 1, all on the same sensor clock in ns).
 *
 * Where a tag sits follows Devdrop `road-profile/features.py`, so the app's markers line up with
 * the PC catalogue the reference spots come from:
 * - matched tag: at its segment's start (the hit; the tap came 1–3 s later),
 * - unmatched tag: at the start of the biggest segment (by `peak_m`) that began in the 4 s
 *   before the tap, which is how late a tap can be,
 * - neither: at the tap time, flagged as approximate.
 * Position is interpolated between the two fixes around that time. Gaps over 10 s (a lost fix)
 * and times outside the fixes are not guessed across: such tags are only counted.
 */
object SessionFeatures {

    private const val NS_PER_S = 1_000_000_000L
    private const val TAP_LOOKBACK_NS = 4 * NS_PER_S
    private const val MAX_GPS_GAP_NS = 10 * NS_PER_S

    private class Fix(val tNs: Long, val lat: Double, val lon: Double)
    private class Seg(val startNs: Long, val peakM: Double)

    fun locate(session: String, labelsCsv: String, segmentsCsv: String?, gpsCsv: String): LocatedTags {
        val fixes = rows(gpsCsv).mapNotNull { r ->
            val t = r("timestamp_sensor_ns").toLongOrNull()
            val lat = r("latitude").toDoubleOrNull()
            val lon = r("longitude").toDoubleOrNull()
            if (t == null || lat == null || lon == null) null else Fix(t, lat, lon)
        }.sortedBy { it.tNs }
        val segments = segmentsCsv?.let { csv ->
            rows(csv).mapNotNull { r ->
                val start = r("start_ns").toLongOrNull()
                val peak = r("peak_m").toDoubleOrNull()
                if (start == null || peak == null) null else Seg(start, peak)
            }
        }.orEmpty()

        val features = mutableListOf<TaggedFeature>()
        var unlocated = 0
        for (r in rows(labelsCsv)) {
            if (r("kind") != "POINT") continue
            val tap = r("timestamp_sensor_ns").toLongOrNull() ?: continue
            val label = r("label")
            if (label.isEmpty()) continue
            val matched = r("segment_start_ns").toLongOrNull()
            val fallback = segments
                .filter { it.startNs in (tap - TAP_LOOKBACK_NS)..tap }
                .maxByOrNull { it.peakM }?.startNs
            val at = matched ?: fallback ?: tap
            val pos = interpolate(fixes, at)
            if (pos == null) unlocated++ else features.add(
                TaggedFeature(session, label, pos.first, pos.second, snappedToSegment = matched != null || fallback != null)
            )
        }
        val duration = if (fixes.size < 2) 0L else (fixes.last().tNs - fixes.first().tNs) / 1_000_000L
        return LocatedTags(features, unlocated, duration)
    }

    private fun interpolate(fixes: List<Fix>, tNs: Long): Pair<Double, Double>? {
        if (fixes.isEmpty() || tNs < fixes.first().tNs || tNs > fixes.last().tNs) return null
        var i = fixes.binarySearch { it.tNs.compareTo(tNs) }
        if (i >= 0) return fixes[i].lat to fixes[i].lon
        i = -i - 1 // first fix after tNs
        val a = fixes[i - 1]
        val b = fixes[i]
        if (b.tNs - a.tNs > MAX_GPS_GAP_NS) return null
        val w = (tNs - a.tNs).toDouble() / (b.tNs - a.tNs)
        return (a.lat + (b.lat - a.lat) * w) to (a.lon + (b.lon - a.lon) * w)
    }

    /** Rows as name → value lookups; rows with a different column count than the header are dropped. */
    private fun rows(csv: String): List<(String) -> String> {
        val lines = Csv.lines(csv)
        if (lines.isEmpty()) return emptyList()
        val col = Csv.header(lines.first().second)
        return lines.drop(1).mapNotNull { (_, line) ->
            val f = Csv.split(line)
            if (f.size != col.size) null else { name: String -> col[name]?.let { f[it].trim() }.orEmpty() }
        }
    }
}
