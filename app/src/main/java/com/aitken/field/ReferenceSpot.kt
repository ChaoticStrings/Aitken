package com.aitken.field

/** What the rider should collect at a reference spot. */
enum class SpotNeed(val csv: String) {
    /** Stop and photograph it, from any direction. */
    PHOTO("photo"),
    /** Ride over it again, in its main direction, so fingerprinting gets more passes. */
    PASSES("passes"),
    BOTH("both");

    val wantsPhoto: Boolean get() = this != PASSES
    val wantsPasses: Boolean get() = this != PHOTO
}

/**
 * One spot the PC-side analysis (Devdrop `fingerprint/`) wants the rider to photograph or ride
 * again, read from `reference_spots.csv`. Format: `docs/application/REFERENCE_SPOTS_FORMAT.md`.
 *
 * @property id stable short id; it goes into photo file names, so the PC can join photos back.
 * @property radiusM how far a pass may miss the centre and still count (metres).
 * @property headingDeg main direction of travel of the passes the analysis uses, clockwise from
 *   north; null means any direction.
 * @property priority 1 is most wanted, 3 least.
 */
data class ReferenceSpot(
    val id: String,
    val latitude: Double,
    val longitude: Double,
    val radiusM: Double,
    val headingDeg: Double?,
    val currentGuess: String,
    val needs: SpotNeed,
    val passesWanted: Int,
    val priority: Int,
    val note: String
)

/** A row that was not used, with the file's own line number (the header is line 1). */
data class SkippedRow(val lineNumber: Int, val reason: String)

/** Result of reading a spot file: the good spots, the rows skipped, or why the whole file failed. */
data class SpotFileResult(
    val spots: List<ReferenceSpot>,
    val skipped: List<SkippedRow>,
    val fileError: String? = null
)

/**
 * Reads `reference_spots.csv` (schema 1). The file is hand-editable on the PC, so this is
 * forgiving where a guess is safe (blank optional fields, case, column order, a BOM) and strict
 * where a wrong value would mislead on the road (a spot in the wrong place, or an id that would
 * break photo file names): such rows are skipped and reported, never "fixed".
 */
object ReferenceSpotsCsv {

    const val SCHEMA_VERSION = 1
    /** The catalogue clusters within 20 m and fingerprinting finds passes within 10 m; 15 m sits between. */
    const val DEFAULT_RADIUS_M = 15.0
    const val MAX_NOTE_CHARS = 80
    private val REQUIRED = listOf("schema_version", "spot_id", "latitude", "longitude", "needs")
    private val ID = Regex("[A-Za-z0-9_-]{1,16}")
    private val GUESSES = listOf("Pothole", "Bump", "Speedbreaker", "Unknown")

    fun parse(text: String): SpotFileResult {
        val lines = Csv.lines(text)
        if (lines.isEmpty()) return SpotFileResult(emptyList(), emptyList(), "The spot file is empty")
        val col = Csv.header(lines.first().second)
        val missing = REQUIRED.filter { it !in col }
        if (missing.isNotEmpty()) {
            return SpotFileResult(emptyList(), emptyList(), "The spot file has no column: ${missing.joinToString()}")
        }
        val spots = mutableListOf<ReferenceSpot>()
        val skipped = mutableListOf<SkippedRow>()
        val seen = HashSet<String>()
        for ((lineNo, line) in lines.drop(1)) {
            val f = Csv.split(line)
            fun get(name: String): String = col[name]?.let { f.getOrNull(it) }?.trim().orEmpty()
            val reason = rowProblem(::get, seen)
            if (reason != null) {
                skipped.add(SkippedRow(lineNo, reason)); continue
            }
            val id = get("spot_id")
            seen.add(id)
            spots.add(
                ReferenceSpot(
                    id = id,
                    latitude = get("latitude").toDouble(),
                    longitude = get("longitude").toDouble(),
                    radiusM = get("radius_m").toDoubleOrNull() ?: DEFAULT_RADIUS_M,
                    headingDeg = get("heading_deg").toDoubleOrNull(),
                    currentGuess = guess(get("current_guess")),
                    needs = SpotNeed.entries.first { it.csv == get("needs").lowercase() },
                    passesWanted = (get("passes_wanted").toIntOrNull() ?: 0).coerceAtLeast(0),
                    priority = (get("priority").toIntOrNull() ?: 2).coerceIn(1, 3),
                    note = get("note").take(MAX_NOTE_CHARS)
                )
            )
        }
        return SpotFileResult(spots, skipped)
    }

    private fun rowProblem(get: (String) -> String, seen: Set<String>): String? {
        if (get("schema_version").toIntOrNull() != SCHEMA_VERSION) return "schema_version is not $SCHEMA_VERSION"
        val id = get("spot_id")
        if (!ID.matches(id)) return "spot_id must be 1–16 letters, digits, _ or -"
        if (id in seen) return "spot_id $id appears twice"
        val lat = get("latitude").toDoubleOrNull() ?: return "latitude is not a number"
        val lon = get("longitude").toDoubleOrNull() ?: return "longitude is not a number"
        if (lat !in -90.0..90.0) return "latitude out of range"
        if (lon !in -180.0..180.0) return "longitude out of range"
        val radius = get("radius_m")
        if (radius.isNotEmpty() && (radius.toDoubleOrNull() ?: -1.0) <= 0.0) return "radius_m must be above 0"
        val heading = get("heading_deg")
        if (heading.isNotEmpty() && (heading.toDoubleOrNull() ?: -1.0) !in 0.0..360.0) return "heading_deg must be 0–360"
        if (SpotNeed.entries.none { it.csv == get("needs").lowercase() }) return "needs must be photo, passes or both"
        return null
    }

    private fun guess(raw: String): String =
        if (raw.isEmpty()) "Unknown" else GUESSES.firstOrNull { it.equals(raw, ignoreCase = true) } ?: raw
}
