package com.aitken.field

import com.aitken.storage.FakeSafStorageAdapter
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class SpotPhotoFolderTest {

    private val utc = ZoneId.of("UTC")
    private val spot = ReferenceSpot("C042", 18.5, 73.8, 10.0, 90.0, "Pothole", SpotNeed.BOTH, 2, 1, "deep, left")

    private fun attach(folder: SpotPhotoFolder, bytes: ByteArray = byteArrayOf(1, 2, 3)) = folder.attach(
        spot = spot, bytes = bytes, mimeType = "image/jpeg", originalName = "IMG_1.jpg",
        takenEpochMs = 0L, timeSource = "exif", latitude = spot.latitude, longitude = spot.longitude,
        locationSource = "spot", session = "ride", attachedEpochMs = 5L, zone = utc
    )

    @Test
    fun `a photo lands in photos with its name and one log row under a header`() {
        val storage = FakeSafStorageAdapter()
        val name = attach(SpotPhotoFolder(storage)).getOrThrow()
        assertEquals("C042_18.500000_73.800000_19700101-000000_ride.jpg", name)
        assertArrayEquals(byteArrayOf(1, 2, 3), storage.read("photos/$name"))
        val log = String(storage.read("photos/photos.csv")!!).trimEnd().lines()
        assertEquals(SpotPhotoLog.HEADER, log[0])
        assertTrue(log[1].startsWith("1,$name,C042,"))
    }

    // Two photos of one spot in the same second (burst, or attach twice) must both survive.
    @Test
    fun `a second photo with the same name is kept beside the first`() {
        val storage = FakeSafStorageAdapter()
        val folder = SpotPhotoFolder(storage)
        attach(folder, byteArrayOf(1))
        val second = attach(folder, byteArrayOf(2)).getOrThrow()
        assertTrue(second.endsWith("_ride_2.jpg"))
        assertArrayEquals(byteArrayOf(1), storage.read("photos/C042_18.500000_73.800000_19700101-000000_ride.jpg"))
        val log = String(storage.read("photos/photos.csv")!!).trimEnd().lines()
        assertEquals(3, log.size)
        assertEquals(1, log.count { it == SpotPhotoLog.HEADER })
    }

    @Test
    fun `without a field folder nothing is written and the reason is given`() {
        val storage = FakeSafStorageAdapter(granted = false)
        val r = attach(SpotPhotoFolder(storage))
        assertTrue(r.isFailure)
        assertNull(storage.read("photos/photos.csv"))
    }

    @Test
    fun `spots load from the folder, and a missing file says what to do`() {
        val storage = FakeSafStorageAdapter()
        assertTrue(SpotPhotoFolder(storage).loadSpots().fileError!!.contains(SpotPhotoFolder.SPOTS_FILE))
        storage.write(SpotPhotoFolder.SPOTS_FILE, "schema_version,spot_id,latitude,longitude,needs\n1,A,18.5,73.8,photo\n".toByteArray())
        assertEquals("A", SpotPhotoFolder(storage).loadSpots().spots.single().id)
        assertTrue(SpotPhotoFolder(FakeSafStorageAdapter(granted = false)).loadSpots().fileError != null)
    }

    @Test
    fun `photos already in the folder are counted per spot`() {
        val storage = FakeSafStorageAdapter()
        val folder = SpotPhotoFolder(storage)
        attach(folder); attach(folder)
        assertEquals(mapOf("C042" to 2), folder.photoCounts())
    }
}
