package com.aitken.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aitken.field.SpotAlert
import com.aitken.field.SpotNeed
import com.aitken.field.SpotStage

/**
 * The ride warning for a reference spot. Large and high-contrast because it is read in a
 * glance at a handlebar mount, in sunlight, at speed: amber while the spot is ahead (time to
 * slow down, or line up the wheel), green once inside the spot's radius. The beep that comes
 * with it is played by the recording service. Tapping opens the map on that spot.
 */
@Composable
internal fun SpotAlertBanner(alert: SpotAlert, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val s = alert.spot
    val what = when (s.needs) {
        SpotNeed.PHOTO -> "PHOTO SPOT"
        SpotNeed.PASSES -> "PASS SPOT"
        SpotNeed.BOTH -> "PHOTO + PASS SPOT"
    }
    val passes = if (s.needs.wantsPasses && s.passesWanted > 0) " · pass ${alert.passesThisRide} of ${s.passesWanted}" else ""
    val (title, line) = when (alert.stage) {
        SpotStage.AHEAD -> "$what ${s.id} AHEAD" to
            ("%.0f m".format(alert.distanceM) + (alert.etaS?.let { " · %.0f s".format(it) } ?: "") + " · ${s.currentGuess}?$passes")
        SpotStage.AT -> (if (s.needs.wantsPhoto) "AT ${s.id}: STOP HERE" else "ON ${s.id} NOW") to
            ("${s.currentGuess}?$passes" + if (s.note.isNotEmpty()) " · ${s.note}" else "")
    }
    val ink = if (alert.stage == SpotStage.AT) Color.White else Color.Black
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(if (alert.stage == SpotStage.AT) Color(0xFF2E7D32) else Color(0xFFFF8F00), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(title, color = ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(line, color = ink, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 2)
    }
}
