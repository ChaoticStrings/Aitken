package com.aitken.field

import com.aitken.location.GpsFix
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Where a photo was taken, and how we know: "fix" (the phone's GPS) or "spot" (the spot's centre). */
data class PhotoPosition(val latitude: Double, val longitude: Double, val source: String)

/** A recorded ride's wall-clock span, in epoch ms. */
data class SessionSpan(val name: String, val startEpochMs: Long, val endEpochMs: Long)

/**
 * File names for reference-spot photos, built so the PC can sort and join them without opening
 * the files: `<spot>_<lat>_<lon>_<yyyyMMdd-HHmmss>_<session>.<ext>`.
 *
 * Pitfalls this guards against:
 * - A phone language with comma decimals would print "18,532355": coordinates use [Locale.US].
 * - Session names may become place names (another change is renaming sessions by start and end
 *   place): anything outside `[A-Za-z0-9_-]` becomes a dash, so names stay safe on every
 *   filesystem and in Syncthing.
 * - EXIF time has no zone of its own: `OffsetTimeOriginal` is used when the camera wrote it,
 *   else the phone's zone.
 */
object SpotPhotoNaming {

    const val NO_SESSION = "nosession"
    const val MAX_PART_CHARS = 40
    /** Stopping the recording, then walking back to photograph the spot, still counts as that ride. */
    const val AFTER_RIDE_GRACE_MS = 30 * 60 * 1000L

    private val STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss", Locale.US)
    private val EXIF = DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss", Locale.US)
    private val SAFE_EXT = Regex("[a-z0-9]{1,5}")

    fun fileName(
        spotId: String,
        latitude: Double,
        longitude: Double,
        takenEpochMs: Long,
        zone: ZoneId,
        session: String,
        extension: String
    ): String {
        val stamp = STAMP.format(java.time.Instant.ofEpochMilli(takenEpochMs).atZone(zone))
        val lat = String.format(Locale.US, "%.6f", latitude)
        val lon = String.format(Locale.US, "%.6f", longitude)
        return "${safePart(spotId)}_${lat}_${lon}_${stamp}_${safePart(session)}.$extension"
    }

    fun safePart(raw: String): String =
        raw.replace(Regex("[^A-Za-z0-9_-]+"), "-").trim('-').take(MAX_PART_CHARS).ifEmpty { NO_SESSION }

    /** [name], or `name_2.ext`, `name_3.ext`… — never overwrite an earlier photo. */
    fun unique(name: String, exists: (String) -> Boolean): String {
        if (!exists(name)) return name
        val base = name.substringBeforeLast('.')
        val ext = name.substringAfterLast('.', "")
        var n = 2
        while (true) {
            val candidate = if (ext.isEmpty()) "${base}_$n" else "${base}_$n.$ext"
            if (!exists(candidate)) return candidate
            n++
        }
    }

    fun extension(mimeType: String?, originalName: String?): String {
        val fromMime = when (mimeType?.lowercase()) {
            "image/jpeg", "image/jpg" -> "jpg"
            "image/png" -> "png"
            "image/heic" -> "heic"
            "image/heif" -> "heif"
            "image/webp" -> "webp"
            else -> null
        }
        if (fromMime != null) return fromMime
        val fromName = originalName?.substringAfterLast('.', "")?.lowercase()
        return if (fromName != null && SAFE_EXT.matches(fromName) && fromName != originalName.lowercase()) fromName else "jpg"
    }

    /** EXIF `DateTimeOriginal` (+ optional `OffsetTimeOriginal`, e.g. "+05:30") as epoch ms, or null if unusable. */
    fun parseExifTime(dateTime: String?, offset: String?, zone: ZoneId): Long? {
        if (dateTime == null) return null
        val local = runCatching { LocalDateTime.parse(dateTime.trim(), EXIF) }.getOrNull() ?: return null
        val off = offset?.let { runCatching { ZoneOffset.of(it.trim()) }.getOrNull() }
        return (if (off != null) local.atOffset(off).toInstant() else local.atZone(zone).toInstant()).toEpochMilli()
    }

    /** A fix further than this from the spot is from somewhere else (riding on, or a stale fix). */
    const val MAX_FIX_DISTANCE_M = 150.0

    /** The phone's fix if it is plausibly at the spot, else the spot's own centre. */
    fun photoPosition(spot: ReferenceSpot, fix: GpsFix?): PhotoPosition {
        if (fix != null && Geo.distanceM(fix.latitude, fix.longitude, spot.latitude, spot.longitude) <= MAX_FIX_DISTANCE_M) {
            return PhotoPosition(fix.latitude, fix.longitude, "fix")
        }
        return PhotoPosition(spot.latitude, spot.longitude, "spot")
    }

    /** The ride a photo taken at [takenEpochMs] belongs to, or [NO_SESSION]. */
    fun sessionFor(takenEpochMs: Long, spans: List<SessionSpan>): String {
        spans.firstOrNull { takenEpochMs in it.startEpochMs..it.endEpochMs }?.let { return it.name }
        return spans
            .filter { takenEpochMs > it.endEpochMs && takenEpochMs - it.endEpochMs <= AFTER_RIDE_GRACE_MS }
            .maxByOrNull { it.endEpochMs }?.name ?: NO_SESSION
    }
}

/**
 * One attached photo, as logged in `photos/photos.csv`.
 *
 * @property locationSource "fix" (phone GPS when the photo was taken in the app) or "spot" (the
 *   spot's own centre, used when the photo carries no trustworthy position).
 * @property timeSource "camera" (taken in the app), "exif", "file" (last-modified) or "attach".
 */
data class SpotPhotoRecord(
    val file: String,
    val spotId: String,
    val latitude: Double,
    val longitude: Double,
    val locationSource: String,
    val takenEpochMs: Long,
    val timeSource: String,
    val session: String,
    val attachedEpochMs: Long,
    val needs: SpotNeed,
    val currentGuess: String,
    val note: String
)

/**
 * `photos/photos.csv`: one appended row per photo, its own `schema_version` per row like every
 * session file, so the PC can read the folder even if a photo was renamed by hand.
 */
object SpotPhotoLog {
    const val SCHEMA_VERSION = 1
    const val HEADER = "schema_version,file,spot_id,latitude,longitude,location_source,taken_epoch_ms," +
        "time_source,session,attached_epoch_ms,needs,current_guess,note"

    fun row(r: SpotPhotoRecord): String = listOf(
        SCHEMA_VERSION.toString(), Csv.escape(r.file), Csv.escape(r.spotId),
        String.format(Locale.US, "%.6f", r.latitude), String.format(Locale.US, "%.6f", r.longitude),
        r.locationSource, r.takenEpochMs.toString(), r.timeSource, Csv.escape(r.session),
        r.attachedEpochMs.toString(), r.needs.csv, Csv.escape(r.currentGuess), Csv.escape(r.note)
    ).joinToString(",")
}
