package com.aitken.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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
import com.aitken.segment.CalibrationPreset

/**
 * The idle half of the session screen: START SESSION, the calibration preset for the next
 * session ([PresetPicker]), MAP (the field map, [FieldMapScreen]) and SETTINGS. START only asks the foreground service to start; the
 * screen switches to recording when the service reports it through [AitkenUiState].
 */
@Composable
internal fun IdleControls(
    modifier: Modifier = Modifier,
    presets: List<CalibrationPreset>,
    selectedPresetId: String?,
    onSelectPreset: (String?) -> Unit,
    onStart: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenMap: () -> Unit
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Button(
            onClick = onStart,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E88E5)),
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth().height(200.dp)
        ) {
            Text(
                "START\nSESSION",
                fontSize = 36.sp,
                // Text inherits the theme's 24 sp line height, which made the two 36 sp lines
                // overlap on the owner's phone; a line height must be at least the font size.
                lineHeight = 40.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                color = Color.White
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        PresetPicker(presets = presets, selectedId = selectedPresetId, onSelect = onSelectPreset)
        Spacer(modifier = Modifier.height(16.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(
                onClick = onOpenMap,
                modifier = Modifier.weight(1f).height(72.dp)
            ) {
                Text("MAP", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = onOpenSettings,
                modifier = Modifier.weight(1f).height(72.dp)
            ) {
                Text("SETTINGS", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * Dropdown choosing what the next session calibrates from: a fresh
 * calibration (the default — measure the first stretch of the ride), or a
 * saved preset, which skips calibration entirely. Selection persists, so a
 * rider who always uses the same mount picks it once.
 */
@Composable
private fun PresetPicker(presets: List<CalibrationPreset>, selectedId: String?, onSelect: (String?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val selected = presets.firstOrNull { it.id == selectedId }
    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth().height(64.dp)
        ) {
            Text(
                "CALIBRATION: ${selected?.name ?: "Fresh"}  ▾",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("Fresh calibration (measure at start)") },
                onClick = { onSelect(null); expanded = false }
            )
            presets.forEach { p ->
                DropdownMenuItem(
                    text = { Text("${p.name}  ·  M %.1f  ·  D %.1f".format(p.mThreshold, p.dThreshold)) },
                    onClick = { onSelect(p.id); expanded = false }
                )
            }
        }
    }
}
