package com.aitken.app

import android.content.Context
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import com.aitken.field.ReferenceSpot
import com.aitken.field.SessionSpan
import com.aitken.field.SpotPhotoFolder
import com.aitken.field.SpotPhotoNaming
import java.io.File
import java.time.ZoneId

/**
 * Turns a photo from the camera or the file picker into a named file in the field folder.
 * The naming and logging rules are in [SpotPhotoNaming] and [SpotPhotoFolder] (unit-tested);
 * this file only does the Android reading.
 *
 * Pitfall: Android strips GPS from a photo's EXIF when another app hands it over without the
 * ACCESS_MEDIA_LOCATION permission, so a picked photo's own location can't be trusted to be
 * there. The position comes from the phone's live fix (camera, while recording) or the spot.
 */
internal object FieldPhotoIntake {

    private const val CAMERA_DIR = "field_camera"
    private const val CAMERA_FILE = "capture.jpg"

    /** Where the camera app writes; a FileProvider URI because camera apps reject other schemes. */
    fun cameraUri(context: Context): Uri {
        val dir = File(context.cacheDir, CAMERA_DIR).apply { mkdirs() }
        val file = File(dir, CAMERA_FILE)
        return FileProvider.getUriForFile(context, "${context.packageName}.fieldphotos", file)
    }

    fun saveFromCamera(context: Context, folder: SpotPhotoFolder, spot: ReferenceSpot, spans: List<SessionSpan>): Result<String> {
        val file = File(File(context.cacheDir, CAMERA_DIR), CAMERA_FILE)
        if (!file.isFile || file.length() == 0L) return Result.failure(IllegalStateException("The camera returned no photo"))
        val now = System.currentTimeMillis()
        val pos = SpotPhotoNaming.photoPosition(spot, if (AitkenUiState.isRecording.value) AitkenUiState.lastFix.value else null)
        val result = folder.attach(
            spot = spot, bytes = file.readBytes(), mimeType = "image/jpeg", originalName = CAMERA_FILE,
            takenEpochMs = now, timeSource = "camera", latitude = pos.latitude, longitude = pos.longitude,
            locationSource = pos.source,
            session = AitkenUiState.sessionName.value ?: SpotPhotoNaming.sessionFor(now, spans),
            attachedEpochMs = now, zone = ZoneId.systemDefault()
        )
        file.delete()
        return result
    }

    fun saveFromPicker(context: Context, uri: Uri, folder: SpotPhotoFolder, spot: ReferenceSpot, spans: List<SessionSpan>): Result<String> =
        runCatching {
            val resolver = context.contentResolver
            val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: error("Could not read the picked file")
            val doc = DocumentFile.fromSingleUri(context, uri)
            val zone = ZoneId.systemDefault()
            val exifTime = runCatching {
                val exif = bytes.inputStream().use { ExifInterface(it) }
                SpotPhotoNaming.parseExifTime(
                    exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL),
                    exif.getAttribute(ExifInterface.TAG_OFFSET_TIME_ORIGINAL),
                    zone
                )
            }.getOrNull()
            val modified = doc?.lastModified()?.takeIf { it > 0 }
            val now = System.currentTimeMillis()
            val (taken, timeSource) = when {
                exifTime != null -> exifTime to "exif"
                modified != null -> modified to "file"
                else -> now to "attach"
            }
            folder.attach(
                spot = spot, bytes = bytes, mimeType = resolver.getType(uri), originalName = doc?.name,
                takenEpochMs = taken, timeSource = timeSource, latitude = spot.latitude, longitude = spot.longitude,
                locationSource = "spot", session = SpotPhotoNaming.sessionFor(taken, spans),
                attachedEpochMs = now, zone = zone
            ).getOrThrow()
        }
}
