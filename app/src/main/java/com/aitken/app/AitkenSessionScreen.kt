package com.aitken.app

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aitken.recording.AitkenRecordingService
import com.aitken.sensor.AccelerometerInfo
import com.aitken.sensor.AndroidSensorStream
import com.aitken.storage.SharedPreferencesSafFolderGrant
import com.aitken.storage.StorageGrantScreen

/**
 * Luna's one screen (tickets 11 and 20; `docs/application/TICKET_20_VERIFICATION.md`). It
 * decides what is shown and wires the pieces together; the pieces live in their own files:
 *
 * - **Idle** ([IdleControls]): one big START SESSION button, the calibration preset picker and
 *   SETTINGS. Deliberately not auto-start (confirmed with Vision): one deliberate tap before
 *   setting off, never a surprise recording.
 * - **Recording**: the M/D graph ([MdGraph]) above the ride controls in `RecordingControls.kt`
 *   ([TagButtons]): three tag buttons, the live D reading, SETTINGS, PAUSE/RESUME and STOP
 *   SESSION. While calibrating, [CalibratingBanner] replaces the status line and taps are
 *   discarded. While paused, [PausedPanel] (in `PauseControls.kt`) replaces the graph.
 * - The settings screen, the field map ([FieldMapScreen]) and the one-time backup-folder prompt
 *   replace it entirely while open. The map opens from MAP (idle), the header's MAP (recording)
 *   or a tap on the reference spot warning ([SpotAlertBanner]), which takes the place of the
 *   status line while a spot is ahead: a spot to stop for matters more in that moment.
 *
 * Every touch target is sized for riding, not sitting at a desk (see `BigTagButton`).
 * Portrait lock and dark theme are set in the manifest and Activity, not here.
 */
@Composable
fun AitkenSessionScreen() {
    val context = LocalContext.current
    val isRecording by AitkenUiState.isRecording
    val phaseLabel by AitkenUiState.phaseLabel
    val isPaused by AitkenUiState.isPaused
    var showSettings by remember { mutableStateOf(false) }
    var showMap by remember { mutableStateOf(false) }
    var mapFocusSpotId by remember { mutableStateOf<String?>(null) }
    val storageGrant = remember { SharedPreferencesSafFolderGrant(context) }
    // Computed once per app process, not re-checked on every recomposition --
    // "one-time prompt on first launch if ungranted" (ticket 24), not a nag
    // that reappears every time Settings closes. Suppressed if a session is
    // already running in the background (AitkenRecordingService outlives the
    // Activity) -- reopening mid-ride should land on the ride, not a prompt.
    var showStorageGrant by remember { mutableStateOf(storageGrant.grantedUri() == null && !isRecording) }

    if (showStorageGrant) {
        StorageGrantScreen(grant = storageGrant, onBack = { showStorageGrant = false })
        return
    }

    if (showMap) {
        FieldMapScreen(onBack = { showMap = false; mapFocusSpotId = null }, focusSpotId = mapFocusSpotId)
        return
    }

    if (showSettings) {
        SettingsScreen(onBack = { showSettings = false }, onOpenStorageGrant = { showStorageGrant = true })
        return
    }

    // Settings apply on next session start, not live mid-session -- same
    // convention as Prototype 1's SettingsPanel ("Applies on next START
    // SESSION"). Loaded once per composition, not on every recomposition.
    val tunables = remember(isRecording) { SettingsStore.load(context) }
    // Idle-screen state: which saved calibration the next session starts from.
    var presets by remember(isRecording) { mutableStateOf(PresetStore.load(context)) }
    var selectedPresetId by remember(isRecording) { mutableStateOf(PresetStore.selectedId(context)) }
    // Read straight from SensorManager so the idle screen can show the sensor too.
    val idleSensorInfo = remember { AndroidSensorStream.queryAccelerometerInfo(context) }
    val sessionSensorInfo by AitkenUiState.accelInfo
    val sensorInfo = sessionSensorInfo ?: idleSensorInfo

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0E1116))
            .systemBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("AITKEN", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            if (isRecording) {
                Text(
                    "MAP",
                    color = Color(0xFF4FC3F7),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { showMap = true }.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
            Text(
                if (isRecording) "● $phaseLabel" else "○ IDLE",
                color = when {
                    !isRecording -> Color(0xFF78909C)
                    phaseLabel == "CALIBRATING" || isPaused -> Color(0xFFFFA726)
                    else -> Color(0xFF4FC3F7)
                },
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }

        SensorInfoLine(sensorInfo, clipCount = if (isRecording) AitkenUiState.clipCount.value else null)

        if (!isRecording) {
            IdleControls(
                modifier = Modifier.weight(1f),
                presets = presets,
                selectedPresetId = selectedPresetId,
                onSelectPreset = { id ->
                    PresetStore.select(context, id)
                    selectedPresetId = id
                },
                onStart = {
                    context.startForegroundService(Intent(context, AitkenRecordingService::class.java))
                },
                onOpenSettings = { showSettings = true },
                onOpenMap = { showMap = true }
            )
        } else {
            if (isPaused) {
                PausedPanel(modifier = Modifier.weight(0.42f).fillMaxWidth())
            } else {
                MdGraph(modifier = Modifier.weight(0.42f).fillMaxWidth(), tunables = tunables)
            }

            if (phaseLabel == "CALIBRATING" && !isPaused) {
                val calibrationProgress by AitkenUiState.calibrationProgress
                val calibrationPaused by AitkenUiState.calibrationPaused
                val usingPreset by AitkenUiState.usingPreset
                CalibratingBanner(progress = calibrationProgress, paused = calibrationPaused, presetName = usingPreset)
            } else {
                val lastTagResult by AitkenUiState.lastTagResult
                val openSegmentDurationMs by AitkenUiState.openSegmentDurationMs
                val longSegmentWarningMs = tunables.longSegmentWarningMs
                val spotAlert by AitkenUiState.spotAlert
                // Recommended pipeline fix #5 (the 4 Sep 2026 ride analysis):
                // flag a stuck-open segment live, in place of the normal status
                // line, rather than only discovering the 56s/104s/311s pattern
                // later from the data.
                if (spotAlert != null) {
                    SpotAlertBanner(spotAlert!!) {
                        mapFocusSpotId = spotAlert?.spot?.id
                        showMap = true
                    }
                } else if (openSegmentDurationMs != null && openSegmentDurationMs!! >= longSegmentWarningMs) {
                    Text(
                        "⚠ Segment open ${openSegmentDurationMs!! / 1000}s — road may not be reading smooth again",
                        color = Color(0xFFFFA726),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    // A confidence indicator belongs here once auto-tagging exists.
                    SaveCalibrationRow(statusText = lastTagResult ?: "Ride safe.")
                }
            }

            TagButtons(
                modifier = Modifier.weight(0.58f).fillMaxWidth(),
                context = context,
                onOpenSettings = { showSettings = true },
                // Discarded outright, not queued -- a tap during CALIBRATING has no
                // detector to match against yet (ticket 22).
                // Paused mid-calibration there is still nothing to match, so the same rule holds.
                tagsEnabled = phaseLabel != "CALIBRATING" && AitkenUiState.calibration.value != null
            )
        }
    }
}

/**
 * One compact line under the title: the accelerometer's vendor and name, its
 * saturation ceiling (`Sensor.getMaximumRange()`), and the highest M the
 * sensor can register before an upward hit clips — M-scale from the
 * Workbench prototype ([MScale]). While recording, also counts how many
 * samples have hit that ceiling.
 */
@Composable
private fun SensorInfoLine(info: AccelerometerInfo?, clipCount: Int?) {
    if (info == null) {
        Text("Accelerometer info unavailable", color = Color(0xFF546E7A), fontSize = 12.sp)
        return
    }
    val maxM = MScale.peakToM(info.ceilingDeviationUpMs2)
    val who = listOf(info.vendor, info.name).filter { it.isNotBlank() }.joinToString(" ")
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(who.ifEmpty { "Accelerometer" }, color = Color(0xFF90A4AE), fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Ceiling ±%.1f m/s²".format(info.maxRangeMs2), color = Color(0xFFCFD8DC), fontSize = 13.sp)
            Text("Max M %.1f".format(maxM), color = Color(0xFFCFD8DC), fontSize = 13.sp)
            if (clipCount != null) {
                Text(
                    "Clipped ×$clipCount",
                    color = if (clipCount > 0) Color(0xFFFFA726) else Color(0xFF546E7A),
                    fontSize = 13.sp,
                    fontWeight = if (clipCount > 0) FontWeight.Bold else FontWeight.Normal
                )
            }
        }
    }
}
