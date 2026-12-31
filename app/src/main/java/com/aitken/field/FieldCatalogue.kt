package com.aitken.field

import java.io.File

/**
 * Everything the field map needs from the rides on the phone.
 * @property unlocated tags that could not be placed (no GPS fix near them in time).
 */
data class FieldScan(
    val clusters: List<FeatureCluster>,
    val spans: List<SessionSpan>,
    val sessionsRead: Int,
    val unlocated: Int
)

/**
 * Reads every recorded session under the app's session root (plain files; the recording service
 * writes there first and backs up afterwards). Only `labels.csv`, `segments.csv` and `gps.csv`
 * are read, a few hundred kB per ride; `sensor.csv` (tens of MB) is never opened.
 *
 * A folder counts as a session when it holds `labels.csv` and `gps.csv`, whatever its name.
 * A session that fails to read is skipped, never fatal: the map should open even if one old
 * ride is damaged.
 */
object FieldCatalogue {

    fun scan(root: File): FieldScan {
        val dirs = root.listFiles()?.filter { it.isDirectory }?.sortedBy { it.name }.orEmpty()
        val features = mutableListOf<TaggedFeature>()
        val spans = mutableListOf<SessionSpan>()
        var read = 0
        var unlocated = 0
        for (dir in dirs) {
            val labels = File(dir, "labels.csv")
            val gps = File(dir, "gps.csv")
            if (!labels.isFile || !gps.isFile) continue
            val located = runCatching {
                SessionFeatures.locate(
                    dir.name, labels.readText(),
                    File(dir, "segments.csv").takeIf { it.isFile }?.readText(),
                    gps.readText()
                )
            }.getOrNull() ?: continue
            read++
            unlocated += located.unlocated
            features += located.features
            val end = gps.lastModified()
            if (end > 0) spans += SessionSpan(dir.name, end - located.gpsDurationMs, end)
        }
        return FieldScan(FeatureClusters.cluster(features), spans, read, unlocated)
    }
}
