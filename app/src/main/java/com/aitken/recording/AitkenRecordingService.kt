package com.aitken.recording

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.IBinder
import com.aitken.app.AitkenUiState
import com.aitken.app.PresetStore
import com.aitken.app.SettingsStore
import com.aitken.app.Tunables
import com.aitken.backup.BackupAgent
import com.aitken.classifier.ClassifierConfigLoader
import com.aitken.field.SpotApproachTracker
import com.aitken.field.SpotCue
import com.aitken.field.SpotPhotoFolder
import com.aitken.field.SpotsToChase
import com.aitken.location.AndroidGpsProvider
import com.aitken.places.PlacesCache
import com.aitken.places.SessionNamer
import com.aitken.segment.CalibrationPreset
import com.aitken.segment.NoiseFloorCalibrator
import com.aitken.sensor.AndroidSensorStream
import com.aitken.storage.AndroidSafStorageAdapter
import com.aitken.storage.SharedPreferencesSafFolderGrant
import com.aitken.tagging.TagKind
import com.aitken.tagging.TagMatch
import com.aitken.tagging.TagMatcher
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

// AndroidManifest.xml declares this service by its fully-qualified name on purpose: the build
// namespace is com.chaotic.aitken but this package is com.aitken.recording, so a relative
// ".recording.AitkenRecordingService" would resolve against the namespace and not be found.

/**
 * Foreground service hosting a continuous recording session (ticket 10).
 * Declared as a `location`-type foreground service, per T4's research —
 * Android 14+ requires both the FGS type declaration and
 * ACCESS_BACKGROUND_LOCATION for continuous location access while the app
 * isn't visible. minSdk is 29 here, so the type-aware
 * `startForeground(id, notification, type)` overload (added in API 29) is
 * always available — no version branch needed.
 *
 * No network call exists anywhere on this path — [AndroidSensorStream],
 * [AndroidGpsProvider], and [SessionRecorder] are all local. The only
 * network-adjacent code in the whole app (SAF backup/config sync) lives in
 * `BackupAgent`/`ClassifierConfigLoader` (tickets 07/08). Both are wired in
 * here (ticket 12) but never on the sensor/GPS/recording path itself: a
 * closed session's backup and the opportunistic config check each run on
 * their own throwaway [Thread], started only after [startSession] has
 * already begun (config check) or [RecordingPipeline.endSession] has
 * already flushed and closed the session's files (backup) — satisfies
 * architecture invariant 4 (no-network-required, scoped to Aitken's
 * recording path) and `BackupAgent`/`ClassifierConfigLoader`'s own
 * documented "never blocks or gates recording" guarantee.
 *
 * Turn suppression uses [Tunables.turnYawThresholdRadS], loaded fresh from
 * [SettingsStore] at the start of every session — a rider can change it
 * (and every other tunable) in the settings screen between rides without
 * needing a rebuild. Live sensor values and closed segments are pushed to
 * [AitkenUiState] as they happen, so the session screen's M/D graph has
 * something to draw; this service never reads [AitkenUiState] itself, only
 * writes to it — a foreground service outliving the Activity's lifecycle
 * shouldn't depend on anything the UI layer owns.
 */
class AitkenRecordingService : Service() {

    private var pipeline: RecordingPipeline? = null
    private var sensorStream: AndroidSensorStream? = null
    private var gpsProvider: AndroidGpsProvider? = null
    private var backupAgent: BackupAgent? = null
    private var placesCache: PlacesCache? = null
    private var sessionDir: File? = null
    private var activeRollingWindowMs: Long = 1_000L
    private var activeTurnYawThresholdRadS: Float = 0f
    private var liveSampleCounter = 0
    /** Set from a background thread once the field folder's spot file is read; null = no warnings. */
    @Volatile private var spotTracker: SpotApproachTracker? = null
    private var toneGenerator: ToneGenerator? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, buildNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        startSession()
        return START_STICKY
    }

    override fun onDestroy() {
        stopSession()
        instance = null
        super.onDestroy()
    }

    private fun startSession() {
        AitkenUiState.reset()
        val tunables = SettingsStore.load(this)

        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val dir = File(sessionsRoot(this), "session_$stamp")
        dir.mkdirs()
        sessionDir = dir
        AitkenUiState.sessionName.value = dir.name

        val storage = AndroidSafStorageAdapter(this, SharedPreferencesSafFolderGrant(this))
        backupAgent = BackupAgent(storage)
        // Opportunistic, off the recording path (ticket 12) -- best-effort;
        // nothing reads the result yet (future auto-tagging will), this just
        // keeps the cache warm for when something does. A missing grant or
        // stale/never-synced config never gates this or any other session,
        // per ClassifierConfigLoader's own "always falls back to cache"
        // guarantee -- nothing here waits on this thread.
        Thread { ClassifierConfigLoader(storage).checkForUpdate() }.start()
        // Same pattern for the owner's places.csv, which names the folder at stop.
        val places = PlacesCache(storage, File(filesDir, PlacesCache.PLACES_FILE))
        placesCache = places
        Thread { places.refresh() }.start()

        startSpotWarnings()

        val recorder = SessionRecorder(dir)
        val tagMatcher = TagMatcher()

        val accelerometer = AndroidSensorStream.queryAccelerometerInfo(this)
        AitkenUiState.accelInfo.value = accelerometer

        // A saved preset skips calibration. Its D threshold is only valid for
        // the sliding-window width it was measured with, so it brings its own.
        val preset = PresetStore.selected(this)
        val rollingWindowMs = preset?.rollingWindowMs ?: tunables.rollingWindowMs
        activeRollingWindowMs = rollingWindowMs
        activeTurnYawThresholdRadS = tunables.turnYawThresholdRadS
        AitkenUiState.usingPreset.value = preset?.name

        val calibrator = NoiseFloorCalibrator(
            calibrationDurationMs = tunables.calibrationDurationMs,
            rollingWindowMs = rollingWindowMs,
            peakFactor = tunables.stdFactor,
            roughFactor = tunables.roughSensitivity,
            floor = tunables.floorStd
        )
        val newPipeline = RecordingPipeline(
            recorder = recorder,
            tagMatcher = tagMatcher,
            onCalibrationDone = { result ->
                AitkenUiState.phaseLabel.value = "RECORDING"
                AitkenUiState.calibration.value = result
                AitkenUiState.calibrationPaused.value = false
                // the 4 Sep 2026 ride analysis §4: record which Tunables were
                // active and what they actually calibrated to, so a session's
                // detection behavior is reconstructable from its own files
                // afterward instead of requiring a forensic replay.
                recorder.writeConfig(tunables, result, rollingWindowMs, accelerometer)
            },
            calibrator = calibrator,
            preset = preset,
            rollingWindowMs = rollingWindowMs,
            roughPatchDistanceM = tunables.roughPatchDistanceM,
            endQuietMs = tunables.endQuietMs,
            minSegmentDurationMs = tunables.minSegmentDurationMs,
            accelerometer = accelerometer,
            onLiveSample = { sample ->
                AitkenUiState.pushSample(sample)
                if (sample.clipped) AitkenUiState.clipCount.value = AitkenUiState.clipCount.value + 1
                // ~20 Hz, rounded to 0.1 -- the D readout recomposes only when its displayed digit changes
                if (++liveSampleCounter % 5 == 0) {
                    AitkenUiState.liveRoughness.value = Math.round(sample.roughness * 10f) / 10f
                }
            },
            onSegmentClosedForUi = { segment -> AitkenUiState.pushSegment(segment) },
            onCalibrationProgress = { fraction -> AitkenUiState.calibrationProgress.value = fraction },
            onCalibrationPaused = { paused -> AitkenUiState.calibrationPaused.value = paused },
            onPatchOpened = { AitkenUiState.patchActive.value = true },
            onPatchClosed = {
                AitkenUiState.patchActive.value = false
                AitkenUiState.patchCount.value = AitkenUiState.patchCount.value + 1
            },
            // Live-editable mid-ride (ticket 21) -- re-read on every tap rather than
            // snapshotted once like the rest of `tunables` above.
            tagDebounceMs = { SettingsStore.load(this).tagDebounceMs },
            onDetectionResumed = { AitkenUiState.phaseLabel.value = "RECORDING" }
        )
        pipeline = newPipeline
        AitkenUiState.phaseLabel.value = "CALIBRATING"
        AitkenUiState.isRecording.value = true
        startStreams(newPipeline, tunables.turnYawThresholdRadS)
    }

    /**
     * Starts GPS and the sensors feeding [target]. Fresh instances every time: a stopped
     * [AndroidSensorStream] has quit its HandlerThread and can't be started again.
     */
    private fun startStreams(target: RecordingPipeline, turnYawThresholdRadS: Float) {
        val gps = AndroidGpsProvider(this)
        gpsProvider = gps
        gps.start { fix ->
            target.onGpsFix(fix)
            AitkenUiState.lastFix.value = fix
            onFixForSpots(fix)
        }

        val sensors = AndroidSensorStream(this)
        sensorStream = sensors
        sensors.start { sample ->
            val turning = abs(sample.gyroZ ?: 0f) >= turnYawThresholdRadS
            target.onSensorSample(sample, turning)
            // Recommended pipeline fix #5 (the 4 Sep 2026 ride analysis): surface
            // a still-open segment's live duration so the session screen can flag
            // it before it ever reaches the 56s/104s/311s territory the doc found.
            val open = target.currentOpenSegment()
            AitkenUiState.openSegmentDurationMs.value = open?.let { (it.lastSignalNs - it.startNs) / 1_000_000L }
        }
    }

    private fun stopStreams() {
        sensorStream?.stop()
        gpsProvider?.stop()
        sensorStream = null
        gpsProvider = null
    }

    /**
     * Pauses the ride for a long stop. Sensors and GPS are switched off (a 20-minute chat
     * at 100 Hz is ~120,000 rows of a parked scooter, and GPS is the main battery cost),
     * the foreground service and notification stay, and the session's files stay open.
     */
    fun pauseSession() {
        val p = pipeline ?: return
        if (!p.pause()) return
        stopStreams()
        AitkenUiState.isPaused.value = true
        AitkenUiState.openSegmentDurationMs.value = null
        AitkenUiState.patchActive.value = false
        // GPS is off, so a spot warning would freeze on its last distance.
        AitkenUiState.spotAlert.value = null
        // And the rider may turn round while stopped: relearn the direction from fresh fixes.
        spotTracker?.restartCourse()
        AitkenUiState.phaseLabel.value = "PAUSED"
        updateNotification("Aitken is paused")
    }

    /** Resumes after [pauseSession]: a short warm-up, then detection with the same thresholds. */
    fun resumeSession() {
        val p = pipeline ?: return
        if (!p.resume()) return
        AitkenUiState.isPaused.value = false
        // No calibration yet means the pause came mid-calibration, which starts over.
        AitkenUiState.phaseLabel.value = if (AitkenUiState.calibration.value == null) "CALIBRATING" else "RESUMING"
        startStreams(p, activeTurnYawThresholdRadS)
        updateNotification("Aitken is recording")
    }

    private fun stopSession() {
        stopStreams()
        val endpoints = pipeline?.rideEndpoints
        pipeline?.endSession() // force-closes any open segment, then flushes and closes the files
        pipeline = null
        AitkenUiState.isPaused.value = false

        // Only after endSession() above has closed the files: the folder is renamed by its
        // start and stop places, then BackupAgent reads it straight off disk, so the backup
        // (and Syncthing) only ever sees the final name. Best-effort and off the main thread
        // (ticket 12): a failed rename keeps the timestamp name, and a -1 (ungranted) or
        // partial-copy backup is accepted silently, same as BackupAgent's own documented
        // behavior; ticket 24 is what makes "ungranted" rare, not this call.
        val dir = sessionDir
        val agent = backupAgent
        val places = placesCache
        if (dir != null) {
            Thread {
                val name = SessionNamer.name(dir.name, endpoints?.start, endpoints?.stop, places?.index())
                val finalDir = SessionNamer.rename(dir, name)
                agent?.enqueueBackup(finalDir)
            }.start()
        }
        sessionDir = null
        backupAgent = null
        placesCache = null
        spotTracker = null
        toneGenerator?.release()
        toneGenerator = null
        AitkenUiState.spotAlert.value = null
        AitkenUiState.sessionName.value = null

        AitkenUiState.isRecording.value = false
        AitkenUiState.phaseLabel.value = "IDLE"
    }

    /**
     * Reads the field folder's reference spots off the recording path (its own thread, local
     * storage only) and arms the ride warnings. Spots already photographed drop out
     * ([SpotsToChase]). A missing folder or file just means no warnings this ride; it never
     * delays or stops recording. The spot list is read once per session: a new file synced in
     * mid-ride is picked up at the next START.
     */
    private fun startSpotWarnings() {
        spotTracker = null
        Thread {
            runCatching {
                val folder = SpotPhotoFolder(
                    AndroidSafStorageAdapter(this, SharedPreferencesSafFolderGrant(this, SharedPreferencesSafFolderGrant.FIELD_FOLDER_KEY))
                )
                val spots = SpotsToChase.remaining(folder.loadSpots().spots, folder.photoCounts())
                AitkenUiState.spotsTracked.value = spots.size.takeIf { it > 0 }
                if (spots.isNotEmpty()) spotTracker = SpotApproachTracker(spots)
            }
        }.start()
    }

    /**
     * Runs on every GPS fix (1 Hz). Wrapped so a bug in the warning logic can never reach the
     * recording pipeline, which has already taken the fix above.
     *
     * Sound goes to the media stream: the rider sets its volume with the phone's keys, and Do
     * Not Disturb doesn't silence it. WARN is two short beeps (spot ~8 s ahead), ARRIVE one
     * long tone (inside the spot's radius now).
     */
    private fun onFixForSpots(fix: com.aitken.location.GpsFix) {
        val tracker = spotTracker ?: return
        runCatching {
            val update = tracker.onFix(fix)
            AitkenUiState.spotAlert.value = update.alert
            val cue = update.cue ?: return
            val tones = toneGenerator ?: ToneGenerator(AudioManager.STREAM_MUSIC, 100).also { toneGenerator = it }
            when (cue) {
                SpotCue.WARN -> tones.startTone(ToneGenerator.TONE_PROP_BEEP2, 400)
                SpotCue.ARRIVE -> tones.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 600)
            }
        }
    }

    /** Exposes the manual-tagging call for the UI to invoke — see [RecordingPipeline.tag]. */
    fun tag(kind: TagKind, label: String) {
        val result = pipeline?.tag(kind, label)
        AitkenUiState.lastTagResult.value = when (result) {
            is TagMatch.Matched -> "$label matched (${result.tapOffsetMs}ms late)"
            is TagMatch.Unmatched -> "$label — no segment found"
            null -> "$label — no sensor data yet"
        }
    }

    /**
     * Saves the calibration this session just measured as a named preset the
     * next session can start from. Returns null if there is nothing to save:
     * calibration hasn't finished, or this session itself came from a preset.
     */
    fun saveCalibrationPreset(name: String): CalibrationPreset? {
        val result = AitkenUiState.calibration.value ?: return null
        if (result.presetName != null) return null
        val now = System.currentTimeMillis()
        val preset = CalibrationPreset(
            id = now.toString(),
            name = name.trim().ifEmpty { "Preset" },
            mThreshold = result.mThreshold,
            dThreshold = result.dThreshold,
            rollingWindowMs = activeRollingWindowMs,
            createdEpochMs = now
        )
        PresetStore.add(this, preset)
        return preset
    }

    private fun updateNotification(title: String) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, buildNotification(title))
    }

    private fun buildNotification(title: String = "Aitken is recording"): Notification {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Recording", NotificationManager.IMPORTANCE_LOW)
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setSmallIcon(android.R.drawable.ic_menu_compass) // TODO [build]: swap for a real launcher-derived icon
            .build()
    }

    companion object {
        private const val NOTIFICATION_ID = 1
        private const val CHANNEL_ID = "aitken_recording"

        /**
         * Same-process reference the UI layer calls [tag] through. Not a
         * bound service / Binder / AIDL — this never crosses processes, so
         * a plain nullable static reference is the simplest thing that
         * works, set in [onCreate] and cleared in [onDestroy]. Null means
         * no session is currently running; callers should treat that the
         * same way [tag] treats "no sensor data yet."
         */
        var instance: AitkenRecordingService? = null
            private set

        /**
         * Where sessions are recorded (app-private external storage). The field map reads the
         * same folder to draw every tagged place, so both must agree on it.
         */
        fun sessionsRoot(context: Context): File = context.getExternalFilesDir(null) ?: context.filesDir
    }
}
