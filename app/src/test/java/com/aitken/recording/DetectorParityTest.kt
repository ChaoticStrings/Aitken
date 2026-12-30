package com.aitken.recording

import com.aitken.app.Tunables
import com.aitken.location.GpsFix
import com.aitken.segment.CalibrationResult
import com.aitken.segment.ClosedSegment
import com.aitken.segment.RoughPatch
import com.aitken.sensor.SensorStream
import com.aitken.tagging.TagMatcher
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.math.abs

/**
 * Detector parity, Kotlin side (cleanup slice S1, `docs/verification/CLEANUP_S1.md`).
 *
 * The detector exists in three copies: this app (the reference), the Prototype's `DSP MIRROR` and
 * `tools/replay/detector_v2_replay.py`. This test runs the real [RecordingPipeline], with the
 * default [Tunables], over the one real ride in the repository (`fixtures/session_trimmed_90s`)
 * and compares what it detects with the committed golden file
 * `fixtures/session_trimmed_90s/expected/detector.json`. The Python replay and the Prototype
 * compare themselves with the same file, so the three copies agree exactly when all three
 * checks pass.
 *
 * Changing detection on purpose? Regenerate the golden file, then make the other two copies
 * match it:
 *
 * ```
 * ./gradlew testDebugUnitTest -PupdateDetectorGolden=true --tests '*DetectorParityTest*'
 * ```
 *
 * How the recorded files are replayed (the other copies follow the same rules):
 *  - Samples go in in file order. `turning` is `abs(gyro_z) >= turnYawThresholdRadS`, an empty
 *    gyro reading counting as 0, exactly as `AitkenRecordingService` computes it live.
 *  - A GPS fix is delivered just before the first sensor sample whose timestamp is at or after
 *    the fix's own `timestamp_sensor_ns`. The pipeline stamps it with the previous sample's time,
 *    as it does on the phone. Fixes before the first sample are dropped by the pipeline itself
 *    (no sensor time yet), so they are skipped here too.
 *  - The session ends after the last sample, which force-closes an open segment and patch.
 *
 * Floats are written with Kotlin's shortest round-trip `toString`, so the file is byte-stable
 * across JVMs (IEEE float arithmetic has been strict on the JVM since Java 17).
 */
class DetectorParityTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val fixtureDir: File = File(
        System.getProperty("aitken.fixturesDir")
            ?: error("aitken.fixturesDir is not set; run this test through Gradle (see app/build.gradle.kts)"),
        "session_trimmed_90s"
    )
    private val goldenFile = File(fixtureDir, "expected/detector.json")
    private val update = System.getProperty("aitken.updateDetectorGolden") == "true"

    @Test
    fun `the Kotlin pipeline still detects exactly what the golden file records`() {
        val actual = render(replay())
        if (update) {
            goldenFile.writeText(actual)
            println("Rewrote ${goldenFile.path}")
            return
        }
        check(goldenFile.exists()) { "No golden file at ${goldenFile.path}; run with -PupdateDetectorGolden=true" }
        assertEquals(
            "Kotlin detection drifted from ${goldenFile.name}. If the change is intended, regenerate it " +
                "(see this class's KDoc) and update DSP MIRROR and tools/replay to match.",
            goldenFile.readText(),
            actual
        )
    }

    private class Outcome(
        val tunables: Tunables,
        val calibration: CalibrationResult,
        val segments: List<ClosedSegment>,
        val patches: List<RoughPatch>
    )

    private fun replay(): Outcome {
        val tunables = Tunables()
        val sensor = readCsv(File(fixtureDir, "sensor.csv"))
        val gps = readCsv(File(fixtureDir, "gps.csv"))

        var calibration: CalibrationResult? = null
        val segments = ArrayList<ClosedSegment>()
        val patches = ArrayList<RoughPatch>()
        // Built exactly as AitkenRecordingService builds it, minus the Android UI callbacks.
        val pipeline = RecordingPipeline(
            recorder = SessionRecorder(tempFolder.root),
            tagMatcher = TagMatcher(),
            onCalibrationDone = { calibration = it },
            calibrator = com.aitken.segment.NoiseFloorCalibrator(
                calibrationDurationMs = tunables.calibrationDurationMs,
                rollingWindowMs = tunables.rollingWindowMs,
                peakFactor = tunables.stdFactor,
                roughFactor = tunables.roughSensitivity,
                floor = tunables.floorStd
            ),
            rollingWindowMs = tunables.rollingWindowMs,
            roughPatchDistanceM = tunables.roughPatchDistanceM,
            endQuietMs = tunables.endQuietMs,
            minSegmentDurationMs = tunables.minSegmentDurationMs,
            onSegmentClosedForUi = { segments.add(it) },
            onPatchClosed = { patches.add(it) }
        )

        var gpsIndex = 0
        var firstSample = true
        for (row in sensor) {
            val ts = row.getValue("timestamp_sensor_ns").toLong()
            while (gpsIndex < gps.size && gps[gpsIndex].getValue("timestamp_sensor_ns").toLong() <= ts) {
                val fix = gps[gpsIndex++]
                if (firstSample) continue
                pipeline.onGpsFix(
                    GpsFix(
                        timestampNs = fix.getValue("timestamp_sensor_ns").toLong(),
                        latitude = fix.getValue("latitude").toDouble(),
                        longitude = fix.getValue("longitude").toDouble(),
                        speedMps = fix.getValue("speed_mps").toFloatOrNull(),
                        accuracyMeters = fix.getValue("accuracy_m").toFloatOrNull()
                    )
                )
            }
            firstSample = false
            val sample = SensorStream.SensorSample(
                timestampNs = ts,
                accelX = row.getValue("accel_x_ms2").toFloat(),
                accelY = row.getValue("accel_y_ms2").toFloat(),
                accelZ = row.getValue("accel_z_ms2").toFloat(),
                gyroX = row.getValue("gyro_x_rads").toFloatOrNull(),
                gyroY = row.getValue("gyro_y_rads").toFloatOrNull(),
                gyroZ = row.getValue("gyro_z_rads").toFloatOrNull()
            )
            val turning = abs(sample.gyroZ ?: 0f) >= tunables.turnYawThresholdRadS
            pipeline.onSensorSample(sample, turning)
        }
        pipeline.endSession()

        return Outcome(
            tunables,
            checkNotNull(calibration) { "calibration never finished on the fixture" },
            segments,
            patches
        )
    }

    /** Hand-written JSON, one record per line, so a drift shows up as a readable line diff. */
    private fun render(o: Outcome): String {
        val t = o.tunables
        val c = o.calibration
        val sb = StringBuilder()
        sb.append("{\n")
        sb.append("  \"about\": \"Kotlin RecordingPipeline (the reference) on session_trimmed_90s with default Tunables. ")
        sb.append("Written by app/src/test/java/com/aitken/recording/DetectorParityTest.kt; do not edit by hand.\",\n")
        sb.append("  \"parameters\": {")
        sb.append("\"calibrationDurationMs\": ${t.calibrationDurationMs}, ")
        sb.append("\"peakFactor\": ${t.stdFactor}, ")
        sb.append("\"roughFactor\": ${t.roughSensitivity}, ")
        sb.append("\"floor\": ${t.floorStd}, ")
        sb.append("\"rollingWindowMs\": ${t.rollingWindowMs}, ")
        sb.append("\"endQuietMs\": ${t.endQuietMs}, ")
        sb.append("\"minSegmentDurationMs\": ${t.minSegmentDurationMs}, ")
        sb.append("\"turnYawThresholdRadS\": ${t.turnYawThresholdRadS}, ")
        sb.append("\"roughPatchDistanceM\": ${t.roughPatchDistanceM}},\n")
        sb.append("  \"calibration\": {")
        sb.append("\"mThreshold\": ${c.mThreshold}, ")
        sb.append("\"dThreshold\": ${c.dThreshold}, ")
        sb.append("\"meanPeak\": ${c.meanPeak}, ")
        sb.append("\"peakCount\": ${c.peakCount}, ")
        sb.append("\"maxRoughness\": ${c.maxRoughness}, ")
        sb.append("\"windowFilled\": ${c.windowFilled}, ")
        sb.append("\"cleanMs\": ${c.cleanMs}, ")
        sb.append("\"elapsedMs\": ${c.elapsedMs}},\n")
        sb.append("  \"segments\": [\n")
        sb.append(o.segments.joinToString(",\n") {
            "    {\"startNs\": ${it.startNs}, \"durationNs\": ${it.durationNs}, \"peakM\": ${it.peakM}, \"rmsM\": ${it.rmsM}}"
        })
        sb.append("\n  ],\n")
        sb.append("  \"patches\": [\n")
        sb.append(o.patches.joinToString(",\n") {
            "    {\"startNs\": ${it.startNs}, \"endNs\": ${it.endNs}, \"lengthM\": ${it.lengthM}, " +
                "\"segmentCount\": ${it.segmentCount}, \"peakM\": ${it.peakM}, \"maxD\": ${it.maxD}, " +
                "\"trigger\": \"${it.trigger}\"}"
        })
        sb.append("\n  ]\n")
        sb.append("}\n")
        return sb.toString()
    }

    /** The fixture's CSVs have no quoting or embedded commas, so a plain split is enough. */
    private fun readCsv(file: File): List<Map<String, String>> {
        val lines = file.readLines().filter { it.isNotBlank() }
        val header = lines.first().split(',')
        return lines.drop(1).map { line ->
            val cells = line.split(',')
            header.indices.associate { header[it] to cells.getOrElse(it) { "" } }
        }
    }
}
