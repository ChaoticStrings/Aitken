package com.aitken.app

/**
 * The settings screen's sliders, in the units each slider shows (seconds where the label says
 * seconds, a 0..1 position for the logarithmic rough-patch distance), and the conversion to and
 * from [Tunables].
 *
 * Kept apart from the Compose screen so the conversion can be tested on the JVM: it is the one
 * place a rider's setting can be lost without any error. [toTunables] copies onto the
 * [Tunables] the screen opened with, so a field that has no slider yet keeps its stored value
 * instead of falling back to its default.
 *
 * Pure Kotlin.
 */
data class SettingsDraft(
    private val opened: Tunables,
    val calibrationSec: Float,
    val stdFactor: Float,
    /** m/s². The slider spans 0.1..3; an older stored value below that is pulled up to 0.1. */
    val floorStd: Float,
    val endQuietMs: Float,
    val minSegmentMs: Float,
    val turnThreshold: Float,
    val mildDeviation: Float,
    val moderateDeviation: Float,
    val tagDebounceMs: Float,
    val longSegmentWarningSec: Float,
    val rollingWindowMs: Float,
    val roughSensitivity: Float,
    /** 0..1 slider position; [LogScale] maps it onto 1..100 m and snaps it on save. */
    val patchSlider: Float
) {

    /** The settings to store: the opened [Tunables] with every slider's value written over it. */
    fun toTunables(): Tunables = opened.copy(
        calibrationDurationMs = (calibrationSec * 1000).toLong(),
        stdFactor = stdFactor,
        floorStd = floorStd,
        endQuietMs = endQuietMs.toLong(),
        minSegmentDurationMs = minSegmentMs.toLong(),
        turnYawThresholdRadS = turnThreshold,
        mildSeverityDeviation = mildDeviation,
        moderateSeverityDeviation = moderateDeviation,
        tagDebounceMs = tagDebounceMs.toLong(),
        longSegmentWarningMs = (longSegmentWarningSec * 1000).toLong(),
        rollingWindowMs = rollingWindowMs.toLong(),
        roughSensitivity = roughSensitivity,
        roughPatchDistanceM = LogScale.snap(LogScale.sliderToMetres(patchSlider))
    )

    companion object {
        /** The sliders' starting positions for stored settings [t]. */
        fun from(t: Tunables) = SettingsDraft(
            opened = t,
            calibrationSec = t.calibrationDurationMs / 1000f,
            stdFactor = t.stdFactor,
            floorStd = t.floorStd.coerceIn(0.1f, 3f),
            endQuietMs = t.endQuietMs.toFloat(),
            minSegmentMs = t.minSegmentDurationMs.toFloat(),
            turnThreshold = t.turnYawThresholdRadS,
            mildDeviation = t.mildSeverityDeviation,
            moderateDeviation = t.moderateSeverityDeviation,
            tagDebounceMs = t.tagDebounceMs.toFloat(),
            longSegmentWarningSec = t.longSegmentWarningMs / 1000f,
            rollingWindowMs = t.rollingWindowMs.toFloat(),
            roughSensitivity = t.roughSensitivity,
            patchSlider = LogScale.metresToSlider(t.roughPatchDistanceM)
        )
    }
}
