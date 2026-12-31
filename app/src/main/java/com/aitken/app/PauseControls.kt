package com.aitken.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aitken.recording.AitkenRecordingService

/**
 * PAUSE / RESUME for long stops (a petrol pump, meeting a friend), so one ride stays one
 * session. Pausing asks for confirmation, like STOP: the same handlebar knock that once ended
 * a session early (the 4 Sep 2026 ride analysis §3) would otherwise silently stop recording
 * mid-ride, and a pause that nobody notices loses road, not just a button press. RESUME needs
 * no confirmation: an accidental resume only records a few extra seconds of standing still.
 */
@Composable
internal fun PauseResumeButton(modifier: Modifier = Modifier) {
    val isPaused by AitkenUiState.isPaused
    var showConfirm by remember { mutableStateOf(false) }

    if (showConfirm) {
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            title = { Text("Pause recording?") },
            text = { Text("Nothing is recorded until you tap RESUME. The ride stays one session.") },
            confirmButton = {
                TextButton(onClick = {
                    showConfirm = false
                    AitkenRecordingService.instance?.pauseSession()
                }) { Text("PAUSE", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showConfirm = false }) { Text("CANCEL") } }
        )
    }

    Button(
        onClick = {
            if (isPaused) AitkenRecordingService.instance?.resumeSession() else showConfirm = true
        },
        colors = ButtonDefaults.buttonColors(containerColor = if (isPaused) Color(0xFF1E88E5) else Color(0xFF455A64)),
        modifier = modifier.fillMaxHeight()
    ) {
        Text(
            if (isPaused) "RESUME" else "PAUSE",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            color = Color.White
        )
    }
}

/**
 * Takes the graph's place while paused. The graph would only show a frozen line, so this says
 * what is (and isn't) happening instead, with a RESUME target big enough to hit with gloves.
 * Tag buttons stay live below it: stopping is exactly when both hands are free to tag the
 * pothole just ridden over, and the tap still snaps back to it.
 */
@Composable
internal fun PausedPanel(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(Color(0xFF1C2530), RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("PAUSED", color = Color(0xFFFFA726), fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text(
            "Sensors and GPS are off. Tag the last bump now if you missed it.",
            color = Color(0xFFCFD8DC),
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )
        PauseResumeButton(modifier = Modifier.fillMaxWidth().weight(1f))
    }
}
