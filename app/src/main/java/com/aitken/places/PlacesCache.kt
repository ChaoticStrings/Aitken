package com.aitken.places

import com.aitken.storage.SafStorageAdapter
import java.io.File

/**
 * Keeps an app-private copy of the owner's `places.csv`, which lives in the backup folder
 * they picked (and Syncthing fills). Same pattern as `ClassifierConfigLoader`: [refresh] runs
 * off the recording path at session start and never throws; a missing, empty or ungranted
 * file leaves the last good copy in place, so a ride is still named on a day the folder isn't
 * reachable. Nothing here touches the network: the file arrives the way backups leave.
 */
class PlacesCache(
    private val storage: SafStorageAdapter,
    private val cacheFile: File,
    private val placesPath: String = PLACES_FILE
) {

    /** @return true if a fresh copy was taken. */
    fun refresh(): Boolean = runCatching {
        if (!storage.isGranted()) return false
        val bytes = storage.read(placesPath) ?: return false
        if (bytes.isEmpty()) return false
        // Write beside, then swap, so a ride stopping mid-copy never reads half a file.
        val tmp = File(cacheFile.parentFile, cacheFile.name + ".tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(cacheFile)) {
            cacheFile.delete()
            if (!tmp.renameTo(cacheFile)) return false
        }
        true
    }.getOrDefault(false)

    /** The cached places, or null if there has never been a usable file. */
    fun index(): PlaceIndex? = runCatching {
        if (!cacheFile.exists()) return null
        val parsed = PlacesCsv.parse(cacheFile.readText())
        if (parsed.places.isEmpty()) null else PlaceIndex(parsed.places)
    }.getOrNull()

    companion object {
        const val PLACES_FILE = "places.csv"
    }
}
