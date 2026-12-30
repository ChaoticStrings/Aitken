package com.aitken.app

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The settings screen edits a [SettingsDraft] and saves `draft.toTunables()`. These tests pin
 * the one thing that can silently lose a rider's setting: the conversion between slider values
 * and [Tunables].
 */
class SettingsDraftTest {

    @Test
    fun `opening and saving settings without touching a slider changes nothing`() {
        val stored = Tunables(
            calibrationDurationMs = 12_000L, stdFactor = 3.5f, floorStd = 0.8f, endQuietMs = 700L,
            minSegmentDurationMs = 40L, turnYawThresholdRadS = 1.25f, mildSeverityDeviation = 6f,
            moderateSeverityDeviation = 18f, tagDebounceMs = 600L, longSegmentWarningMs = 25_000L,
            rollingWindowMs = 1_500L, roughSensitivity = 2f, roughPatchDistanceM = 4.2f
        )
        assertEquals(stored, SettingsDraft.from(stored).toTunables())
    }

    @Test
    fun `the defaults survive a save`() {
        assertEquals(Tunables(), SettingsDraft.from(Tunables()).toTunables())
    }

    @Test
    fun `a stored noise floor outside the slider's range is pulled into it`() {
        // The slider spans 0.1..3 m/s²; settings saved before the floor rose from 0.05 to 0.5
        // (detector v2) can still hold 0.05.
        assertEquals(0.1f, SettingsDraft.from(Tunables(floorStd = 0.05f)).toTunables().floorStd)
    }

    @Test
    fun `the rough patch distance is snapped to a rider-friendly step`() {
        val draft = SettingsDraft.from(Tunables()).copy(patchSlider = LogScale.metresToSlider(12.34f))
        assertEquals(12f, draft.toTunables().roughPatchDistanceM)
    }

    @Test
    fun `slider values come back in the units Tunables stores`() {
        val t = SettingsDraft.from(Tunables())
            .copy(calibrationSec = 7f, longSegmentWarningSec = 30f, endQuietMs = 300f)
            .toTunables()
        assertEquals(7_000L, t.calibrationDurationMs)
        assertEquals(30_000L, t.longSegmentWarningMs)
        assertEquals(300L, t.endQuietMs)
    }
}
