package com.aitken.places

import com.aitken.storage.FakeSafStorageAdapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * places.csv lives in the owner's backup folder (synced by Syncthing). The app keeps a copy
 * in its own storage, so a ride is still named when the folder grant is lost or the file is
 * missing that day, and naming at stop never waits on SAF.
 */
class PlacesCacheTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val csv = "name,lat,lon\nKothrud,18.5,73.8\n"

    @Test
    fun `refresh copies places csv from the backup folder, and the index reads the copy`() {
        val storage = FakeSafStorageAdapter().apply { write("places.csv", csv.toByteArray()) }
        val cache = PlacesCache(storage, File(tempFolder.root, "places.csv"))
        assertTrue(cache.refresh())
        storage.delete("places.csv")
        assertEquals("Kothrud", cache.index()!!.nearest(18.5, 73.8)?.name)
    }

    @Test
    fun `a missing, empty or ungranted file keeps the last good copy`() {
        val storage = FakeSafStorageAdapter().apply { write("places.csv", csv.toByteArray()) }
        val cache = PlacesCache(storage, File(tempFolder.root, "places.csv"))
        cache.refresh()

        storage.write("places.csv", ByteArray(0))
        assertFalse(cache.refresh())
        storage.delete("places.csv")
        assertFalse(cache.refresh())
        storage.setGranted(false)
        assertFalse(cache.refresh())
        assertEquals("Kothrud", cache.index()!!.nearest(18.5, 73.8)?.name)
    }

    @Test
    fun `with no copy ever made there is no index, and naming falls back to the timestamp`() {
        val cache = PlacesCache(FakeSafStorageAdapter(granted = false), File(tempFolder.root, "places.csv"))
        assertNull(cache.index())
    }
}
