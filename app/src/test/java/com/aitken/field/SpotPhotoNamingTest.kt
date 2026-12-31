package com.aitken.field

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class SpotPhotoNamingTest {

    private val ist = ZoneId.of("Asia/Kolkata")
    private fun epoch(y: Int, mo: Int, d: Int, h: Int, mi: Int, s: Int) =
        ZonedDateTime.of(y, mo, d, h, mi, s, 0, ist).toInstant().toEpochMilli()

    // spot _ lat _ lon _ local time _ session, so a folder listing sorts by spot, then place, then time.
    @Test
    fun `a photo name carries spot, place, local time and session`() {
        val name = SpotPhotoNaming.fileName(
            spotId = "C042", latitude = 18.5323549, longitude = 73.8344351,
            takenEpochMs = epoch(2026, 12, 31, 14, 25, 30), zone = ist,
            session = "session_20261231_141002", extension = "jpg"
        )
        assertEquals("C042_18.532355_73.834435_20261231-142530_session_20261231_141002.jpg", name)
    }

    // A phone set to a comma-decimal language must not produce "18,532355" in a file name.
    @Test
    fun `coordinates always use a dot and keep their sign`() {
        val name = SpotPhotoNaming.fileName("A", -33.8688, 151.2093, 0L, ZoneId.of("UTC"), "s", "png")
        assertEquals("A_-33.868800_151.209300_19700101-000000_s.png", name)
    }

    // Session names may soon be place names ("Kothrud → Baner, Pune"): keep file names portable.
    @Test
    fun `odd characters in a session name become dashes and long names are cut`() {
        assertEquals("Kothrud-Baner-Pune", SpotPhotoNaming.safePart("Kothrud → Baner, Pune"))
        assertEquals(40, SpotPhotoNaming.safePart("x".repeat(100)).length)
        assertEquals("nosession", SpotPhotoNaming.safePart("  "))
    }

    @Test
    fun `a taken name gets a counter instead of overwriting`() {
        val taken = setOf("A.jpg", "A_2.jpg")
        assertEquals("A_3.jpg", SpotPhotoNaming.unique("A.jpg") { it in taken })
        assertEquals("B.jpg", SpotPhotoNaming.unique("B.jpg") { it in taken })
    }

    @Test
    fun `the extension comes from the type, then the original name, then defaults to jpg`() {
        assertEquals("jpg", SpotPhotoNaming.extension("image/jpeg", "IMG_1.JPG"))
        assertEquals("heic", SpotPhotoNaming.extension("image/heic", null))
        assertEquals("png", SpotPhotoNaming.extension(null, "shot.PNG"))
        assertEquals("jpg", SpotPhotoNaming.extension(null, "noext"))
        assertEquals("jpg", SpotPhotoNaming.extension("application/octet-stream", "weird.exe!"))
    }

    // EXIF DateTimeOriginal is local wall-clock time with no zone; OffsetTimeOriginal (Android 10+
    // cameras usually write it) says which zone.
    @Test
    fun `EXIF capture time is read with its offset, or else in the phone's zone`() {
        assertEquals(epoch(2026, 12, 31, 14, 25, 30), SpotPhotoNaming.parseExifTime("2026:12:31 14:25:30", "+05:30", ZoneId.of("UTC")))
        assertEquals(epoch(2026, 12, 31, 14, 25, 30), SpotPhotoNaming.parseExifTime("2026:12:31 14:25:30", null, ist))
        assertNull(SpotPhotoNaming.parseExifTime("0000:00:00 00:00:00", null, ist))
        assertNull(SpotPhotoNaming.parseExifTime("yesterday", null, ist))
        assertNull(SpotPhotoNaming.parseExifTime(null, null, ist))
    }

    private val spans = listOf(
        SessionSpan("morning", epoch(2026, 12, 31, 9, 0, 0), epoch(2026, 12, 31, 9, 40, 0)),
        SessionSpan("lunch", epoch(2026, 12, 31, 13, 0, 0), epoch(2026, 12, 31, 13, 30, 0))
    )

    @Test
    fun `a photo belongs to the ride it was taken during`() {
        assertEquals("morning", SpotPhotoNaming.sessionFor(epoch(2026, 12, 31, 9, 20, 0), spans))
    }

    // Stopped the recording, then walked back to photograph the spot: still that ride's photo.
    @Test
    fun `a photo up to 30 minutes after a ride belongs to that ride`() {
        assertEquals("lunch", SpotPhotoNaming.sessionFor(epoch(2026, 12, 31, 13, 55, 0), spans))
        assertEquals("nosession", SpotPhotoNaming.sessionFor(epoch(2026, 12, 31, 14, 5, 0), spans))
        assertEquals("nosession", SpotPhotoNaming.sessionFor(epoch(2026, 12, 31, 8, 0, 0), spans))
    }

    @Test
    fun `the photo log row escapes text and carries its schema version`() {
        val row = SpotPhotoLog.row(
            SpotPhotoRecord(
                file = "A.jpg", spotId = "A", latitude = 18.5, longitude = 73.8, locationSource = "spot",
                takenEpochMs = 1L, timeSource = "exif", session = "s", attachedEpochMs = 2L,
                needs = SpotNeed.BOTH, currentGuess = "Pothole", note = "left edge, \"deep\""
            )
        )
        assertEquals("1,A.jpg,A,18.500000,73.800000,spot,1,exif,s,2,both,Pothole,\"left edge, \"\"deep\"\"\"", row)
        assertEquals(SpotPhotoLog.HEADER.split(',').size, 13)
    }
}

class SpotPhotoPositionTest {

    private val spot = ReferenceSpot("A", 18.5, 73.8, 10.0, null, "Pothole", SpotNeed.PHOTO, 0, 2, "")

    // Standing 30 m from the spot taking the photo: the phone's own fix says where the camera was.
    @Test
    fun `a fix near the spot is used as the photo's position`() {
        val fix = com.aitken.location.GpsFix(0L, 18.50027, 73.8, 0f, 4f) // 30 m north
        val p = SpotPhotoNaming.photoPosition(spot, fix)
        assertEquals("fix", p.source)
        assertEquals(18.50027, p.latitude, 1e-9)
    }

    // Attaching at home, or a fix from the other end of town: fall back to the spot itself.
    @Test
    fun `no fix, or a fix far from the spot, falls back to the spot centre`() {
        assertEquals("spot", SpotPhotoNaming.photoPosition(spot, null).source)
        val far = com.aitken.location.GpsFix(0L, 18.51, 73.8, 0f, 4f) // 1.1 km
        val p = SpotPhotoNaming.photoPosition(spot, far)
        assertEquals("spot", p.source)
        assertEquals(18.5, p.latitude, 1e-9)
    }
}
