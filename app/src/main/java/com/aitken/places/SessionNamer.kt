package com.aitken.places

import com.aitken.location.GpsFix
import java.io.File
import java.text.Normalizer

/**
 * Names a finished session's folder by where the ride started and stopped:
 * `session_20261231_081500_Kothrud-to-Baner`.
 *
 * The timestamp stays first, unchanged, because everything downstream keys on it: Atlas reads
 * the ride's date and its short id from it (`parseSessionDate`, `shortId` in workbench.html),
 * folders still sort by time, and two rides can't collide. The places are appended, so an
 * old reader just sees a longer name. `_` and `-` are structural here, so place words are
 * joined CamelCase. With no places file, or neither end within reach of a place, the name
 * is the timestamp alone, exactly as before this existed.
 */
object SessionNamer {

    /** Stands in for an end of the ride that no place reaches, when the other end has a name. */
    const val UNPLACED = "Unplaced"

    private const val MAX_PLACE_CHARS = 24

    fun name(baseName: String, start: GpsFix?, stop: GpsFix?, index: PlaceIndex?): String {
        if (index == null) return baseName
        val from = start?.let { index.nearest(it.latitude, it.longitude) }?.let { slug(it.name) }.orEmpty()
        val to = stop?.let { index.nearest(it.latitude, it.longitude) }?.let { slug(it.name) }.orEmpty()
        if (from.isEmpty() && to.isEmpty()) return baseName
        return "${baseName}_${from.ifEmpty { UNPLACED }}-to-${to.ifEmpty { UNPLACED }}"
    }

    /**
     * A place name as one folder-safe word: accents dropped (Kōregaon → Koregaon), anything
     * not a Latin letter or digit treated as a word break, words CamelCased, at most 24
     * characters. Runs of 4+ digits are dropped: a 6-digit PIN code would become the last
     * 6-digit run in the name, which Atlas takes as the session's short id.
     */
    fun slug(placeName: String): String {
        val ascii = Normalizer.normalize(placeName, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
        return ascii.split(Regex("[^A-Za-z0-9]+"))
            .map { it.replace(Regex("\\d{4,}"), "") }
            .filter { it.isNotEmpty() }
            .joinToString("") { it.replaceFirstChar(Char::uppercaseChar) }
            .take(MAX_PLACE_CHARS)
    }

    /**
     * Renames the closed session folder; returns the folder as it now is. Called after every
     * file is closed and before the backup copies it, so the backup folder (and Syncthing)
     * only ever sees the final name. If the rename can't happen (a folder of that name
     * exists, or the filesystem refuses) the session keeps its timestamp name: a ride with a
     * plain name is fine, a ride overwritten is not.
     */
    fun rename(sessionDir: File, newName: String): File {
        if (newName == sessionDir.name) return sessionDir
        val target = File(sessionDir.parentFile, newName)
        if (target.exists()) return sessionDir
        return if (sessionDir.renameTo(target)) target else sessionDir
    }
}
