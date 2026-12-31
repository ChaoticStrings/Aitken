package com.aitken.app

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.aitken.recording.AitkenRecordingService
import com.aitken.tagging.TagKind

/**
 * Shown instead of the tag-result row while calibrating — explains what is
 * happening and how much longer it will take. Progress counts *clean*
 * calibration time, so it stalls (and the banner says why) whenever the
 * vehicle is turning or accelerating/braking: those stretches are excluded
 * from the measurement rather than corrupting it. With a saved preset there
 * is nothing to measure, only sensors to settle.
 */
@Composable
internal fun CalibratingBanner(modifier: Modifier = Modifier, progress: Float, paused: Boolean, presetName: String?) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            when {
                presetName != null -> "Applying preset “$presetName” — letting the sensors settle"
                paused -> "Turning or changing speed — calibration paused, hold steady"
                else -> "Hold steady on smooth road — measuring your mount's baseline vibration"
            },
            color = if (paused && presetName == null) Color(0xFFFFA726) else Color(0xFFCFD8DC),
            fontSize = 14.sp
        )
        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(8.dp),
            color = Color(0xFFFFA726),
            trackColor = Color(0xFF263238)
        )
    }
}

/**
 * Status line, plus — once a *fresh* calibration has finished — a SAVE
 * PRESET button that stores its M/D thresholds (and the sliding-window width
 * they were measured with) under a name the rider can edit. Hidden for a
 * session that itself started from a preset, and after saving.
 */
@Composable
internal fun SaveCalibrationRow(statusText: String) {
    val calibration by AitkenUiState.calibration
    var showDialog by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val canSave = calibration != null && calibration?.presetName == null && !saved

    if (showDialog) {
        var name by remember {
            mutableStateOf("Preset " + SimpleDateFormat("d MMM HH:mm", Locale.US).format(Date()))
        }
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("Save calibration as preset") },
            text = {
                OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = {
                    showDialog = false
                    val preset = AitkenRecordingService.instance?.saveCalibrationPreset(name)
                    if (preset != null) {
                        saved = true
                        message = "Saved preset “${preset.name}”"
                    }
                }) { Text("SAVE", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showDialog = false }) { Text("CANCEL") } }
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            message ?: statusText,
            color = Color(0xFFCFD8DC),
            fontSize = 15.sp,
            modifier = Modifier.weight(1f)
        )
        if (canSave) {
            OutlinedButton(onClick = { showDialog = true }) {
                Text("SAVE PRESET", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * The ride controls under the graph, in three rows of riding-size targets: POTHOLE, BUMP and
 * SPEED BREAKER tag the segment just ridden over (late taps snap back, see
 * [com.aitken.tagging.TagMatcher]); [DReadout] shows roughness where the old rough-stretch
 * button was; then SETTINGS, PAUSE/RESUME ([PauseResumeButton]) and STOP SESSION, the last two
 * asking for confirmation before they stop recording.
 *
 * @param tagsEnabled false while calibrating: a tap then has no detector to match against, so
 *   it is discarded rather than queued (ticket 22).
 */
@Composable
internal fun TagButtons(
    modifier: Modifier = Modifier,
    context: Context,
    onOpenSettings: () -> Unit,
    tagsEnabled: Boolean = true
) {
    // Prevention over cure (the 4 Sep 2026 ride analysis §3, as scoped for
    // Luna): the whole reason §1's calibration-fragility bug had a real
    // second session to compare against is that an unfortunately-timed
    // bump landed on this exact button mid-ride, ending 124056 early and
    // forcing 125553 to calibrate while already moving. A confirm step
    // can't fix calibration fragility itself, but it stops the accidental
    // tap that keeps causing it in the first place -- cheaper and more
    // direct than detecting or compensating for the split after the fact.
    var showStopConfirm by remember { mutableStateOf(false) }

    fun tap(label: String, kind: TagKind) {
        AitkenRecordingService.instance?.tag(kind, label)
    }

    if (showStopConfirm) {
        AlertDialog(
            onDismissRequest = { showStopConfirm = false },
            title = { Text("Confirm stop session?") },
            text = { Text("This ends the ride and closes out the recording. You can't resume it afterward.") },
            confirmButton = {
                TextButton(onClick = {
                    showStopConfirm = false
                    context.stopService(Intent(context, AitkenRecordingService::class.java))
                }) {
                    Text("STOP SESSION", color = Color(0xFFEF5350), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showStopConfirm = false }) {
                    Text("CANCEL")
                }
            }
        )
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BigTagButton("POTHOLE", Color(0xFFEF5350), Modifier.weight(1f), enabled = tagsEnabled) {
                tap("Pothole", TagKind.POINT)
            }
            BigTagButton("BUMP", Color(0xFF66BB6A), Modifier.weight(1f), enabled = tagsEnabled) {
                tap("Bump", TagKind.POINT)
            }
        }
        Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BigTagButton("SPEED\nBREAKER", Color(0xFFFFA726), Modifier.weight(1f), enabled = tagsEnabled) {
                tap("Speedbreaker", TagKind.POINT)
            }
            DReadout(modifier = Modifier.weight(1f).fillMaxHeight())
        }
        Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onOpenSettings,
                modifier = Modifier.weight(0.8f).fillMaxHeight()
            ) {
                // 14 sp, not 18: the row now holds three buttons and "SETTINGS" must fit on one line.
                Text("SETTINGS", fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            PauseResumeButton(modifier = Modifier.weight(1f))
            Button(
                // No longer stops immediately on tap -- see showStopConfirm above.
                onClick = { showStopConfirm = true },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB71C1C)),
                modifier = Modifier.weight(1f).fillMaxHeight()
            ) {
                Text(
                    "STOP\nSESSION",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = Color.White
                )
            }
        }
    }
}

/**
 * Takes the place of the old START/END ROUGH STRETCH button: rough patches
 * register themselves now (distance-based), so there is nothing to tap.
 * Shows the live D reading — the sliding-window roughness, the same value as
 * the yellow line on the graph — against its calibrated threshold, and lights
 * up while a rough patch is being recorded.
 */
@Composable
private fun DReadout(modifier: Modifier = Modifier) {
    val calibration by AitkenUiState.calibration
    val roughness by AitkenUiState.liveRoughness
    val patchActive by AitkenUiState.patchActive
    val patchCount by AitkenUiState.patchCount
    val threshold = calibration?.dThreshold
    val above = threshold != null && roughness >= threshold
    val fill = when {
        patchActive -> Color(0xFF8D4B00)
        above -> Color(0xFF5D4E00)
        else -> Color(0xFF1C2530)
    }
    Column(
        modifier = modifier.background(fill, RoundedCornerShape(18.dp)).padding(8.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("D", color = Color(0xFFFFEB3B), fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text("%.1f".format(roughness), color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Bold)
        Text(
            if (threshold != null) "threshold %.1f".format(threshold) else "—",
            color = Color(0xFFB0BEC5),
            fontSize = 13.sp
        )
        Text(
            if (patchActive) "ROUGH PATCH" else "patches: $patchCount",
            color = if (patchActive) Color(0xFFFFEB3B) else Color(0xFF78909C),
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * A touch target sized for riding, not sitting at a desk: fills its whole
 * row-cell (roughly a quarter of screen width, a third of remaining
 * height on most phones — comfortably over 100dp in both dimensions on
 * typical hardware), high-contrast fill color, bold oversized text. No
 * touch target in this screen is smaller than this.
 */
@Composable
private fun BigTagButton(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(containerColor = color),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.fillMaxHeight()
    ) {
        Text(text, fontSize = 19.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = Color.White)
    }
}
