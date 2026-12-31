package com.aitken.field

import com.aitken.storage.SafStorageAdapter
import java.time.ZoneId

/**
 * The rider's field folder: a folder they pick in the app and sync two ways with Syncthing.
 * The PC drops `reference_spots.csv` in; the phone puts photos into `photos/` and logs each one
 * in `photos/photos.csv`. This is a second, separate grant from the session backup folder on
 * purpose: that folder is the one-way record of rides, and nothing coming from the PC should be
 * able to land among the sessions.
 *
 * Writing here is the "explicit user action" the data architecture invariant allows: a photo is
 * only written when the rider attaches it, into a folder the rider chose.
 */
class SpotPhotoFolder(private val storage: SafStorageAdapter) {

    companion object {
        const val SPOTS_FILE = "reference_spots.csv"
        const val PHOTOS_DIR = "photos"
        const val LOG_FILE = "photos/photos.csv"
    }

    fun loadSpots(): SpotFileResult {
        if (!storage.isGranted()) return SpotFileResult(emptyList(), emptyList(), "No field folder chosen yet")
        val bytes = runCatching { storage.read(SPOTS_FILE) }.getOrNull()
            ?: return SpotFileResult(emptyList(), emptyList(), "No $SPOTS_FILE in the field folder yet")
        return ReferenceSpotsCsv.parse(String(bytes, Charsets.UTF_8))
    }

    /**
     * Saves one photo of [spot] under its descriptive name and logs it.
     * @return the file name used, or a failure saying why nothing was saved.
     */
    fun attach(
        spot: ReferenceSpot,
        bytes: ByteArray,
        mimeType: String?,
        originalName: String?,
        takenEpochMs: Long,
        timeSource: String,
        latitude: Double,
        longitude: Double,
        locationSource: String,
        session: String,
        attachedEpochMs: Long,
        zone: ZoneId
    ): Result<String> = runCatching {
        check(storage.isGranted()) { "No field folder chosen yet" }
        val existing = storage.list(PHOTOS_DIR).map { it.path.substringAfterLast('/') }.toSet()
        val name = SpotPhotoNaming.unique(
            SpotPhotoNaming.fileName(
                spot.id, latitude, longitude, takenEpochMs, zone, session,
                SpotPhotoNaming.extension(mimeType, originalName)
            )
        ) { it in existing }
        storage.write("$PHOTOS_DIR/$name", bytes)
        val logHasHeader = existing.contains("photos.csv")
        val row = SpotPhotoLog.row(
            SpotPhotoRecord(
                name, spot.id, latitude, longitude, locationSource, takenEpochMs, timeSource,
                SpotPhotoNaming.safePart(session), attachedEpochMs, spot.needs, spot.currentGuess, spot.note
            )
        )
        val text = (if (logHasHeader) "" else SpotPhotoLog.HEADER + "\n") + row + "\n"
        storage.append(LOG_FILE, text.toByteArray(Charsets.UTF_8))
        name
    }

    /** Photos logged so far per spot id, so the map can show which spots are already done. */
    fun photoCounts(): Map<String, Int> {
        val bytes = runCatching { storage.read(LOG_FILE) }.getOrNull() ?: return emptyMap()
        val lines = Csv.lines(String(bytes, Charsets.UTF_8))
        if (lines.isEmpty()) return emptyMap()
        val idCol = Csv.header(lines.first().second)["spot_id"] ?: return emptyMap()
        return lines.drop(1).mapNotNull { Csv.split(it.second).getOrNull(idCol) }.groupingBy { it }.eachCount()
    }
}
