package com.aitken.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The M/D graph: a live scrolling waveform of vertical acceleration (M, as
 * a continuous signal) above a bar-strip of recent segment durations (D,
 * one bar per segment, colored by [severityOf]'s placeholder tiers).
 *
 * Layers, back to front, all on [GraphScale]'s symmetric-log axis:
 *  - **Clipped spectrum**: translucent amber beyond the sensor's saturation
 *    ceiling (`Sensor.getMaximumRange()`), with a brighter amber stripe at
 *    every sample that actually hit it.
 *  - **Reference lines**: the baseline, a few fixed deviations, the M
 *    threshold (dashed, +/-; exact now that the trigger is an amplitude)
 *    and the D threshold (dashed yellow).
 *  - **Segment fill**: translucent blue between the waveform and the
 *    baseline while a segment is open — the stretch being recorded.
 *  - **Waveform** (light blue) and the **D reading** (yellow): the moving
 *    average of deviation over the sliding window, drawn so the window
 *    width can be judged by eye against real roads.
 */
@Composable
internal fun MdGraph(modifier: Modifier = Modifier, tunables: Tunables) {
    val waveform = AitkenUiState.waveform
    val recentSegments = AitkenUiState.recentSegments
    val sensorInfo = AitkenUiState.accelInfo.value
    val scale = remember(sensorInfo) { GraphScale(sensorInfo) }

    Column(modifier = modifier) {
        Canvas(modifier = Modifier.weight(0.72f).fillMaxWidth()) {
            val width = size.width
            val height = size.height
            val baseline = 9.81f // resting gravity magnitude -- see Verticalizer
            val halfH = height / 2f
            val centerY = halfH
            fun yOf(deviation: Float) = centerY - scale.fraction(deviation) * halfH

            val amber = Color(0xFFFFA726)
            val xStep = width / (AitkenUiState.MAX_WAVEFORM_SAMPLES - 1).toFloat()

            // Snapshot once, up front. `waveform` is written from the sensor
            // HandlerThread (AitkenUiState.pushSample) while this draw block
            // runs on the render thread; reading .indices/.size/[i] as three
            // separate live calls against the mutable list let a concurrent
            // add()+removeAt(0) shrink it between reads, throwing
            // IndexOutOfBoundsException at the cap boundary. Copying once
            // here means every access below sees one consistent list.
            val samples = waveform.toList()
            fun xOf(i: Int) = width - (samples.size - 1 - i) * xStep

            // Clipped spectrum: everything beyond the sensor's ceiling.
            scale.ceilingFractionUp?.let { f ->
                val yCeil = centerY - f * halfH
                drawRect(amber.copy(alpha = 0.22f), topLeft = Offset(0f, 0f), size = Size(width, yCeil))
                drawLine(amber.copy(alpha = 0.8f), Offset(0f, yCeil), Offset(width, yCeil), strokeWidth = 1.5f)
            }
            scale.ceilingFractionDown?.let { f ->
                val yCeil = centerY + f * halfH
                drawRect(amber.copy(alpha = 0.22f), topLeft = Offset(0f, yCeil), size = Size(width, height - yCeil))
                drawLine(amber.copy(alpha = 0.8f), Offset(0f, yCeil), Offset(width, yCeil), strokeWidth = 1.5f)
            }
            // A sample that actually saturated the sensor.
            for (i in samples.indices) {
                if (samples[i].clipped) {
                    val x = xOf(i)
                    drawRect(
                        amber.copy(alpha = 0.55f),
                        topLeft = Offset(x - xStep / 2f, 0f),
                        size = Size(xStep.coerceAtLeast(2f), height)
                    )
                }
            }

            // Baseline and a few fixed deviations for scale.
            drawLine(Color(0xFF37474F), Offset(0f, centerY), Offset(width, centerY), strokeWidth = 1.5f)
            for (dev in floatArrayOf(5f, 10f, 25f)) {
                drawLine(Color(0xFF263238), Offset(0f, yOf(dev)), Offset(width, yOf(dev)), strokeWidth = 1f)
                drawLine(Color(0xFF263238), Offset(0f, yOf(-dev)), Offset(width, yOf(-dev)), strokeWidth = 1f)
            }

            // Exact thresholds: M is an amplitude trigger, D is a windowed mean.
            val calibration = AitkenUiState.calibration.value
            if (calibration != null) {
                val dash = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f)
                val mColor = Color(0xFF78909C)
                drawLine(mColor, Offset(0f, yOf(calibration.mThreshold)), Offset(width, yOf(calibration.mThreshold)), strokeWidth = 2f, pathEffect = dash)
                drawLine(mColor, Offset(0f, yOf(-calibration.mThreshold)), Offset(width, yOf(-calibration.mThreshold)), strokeWidth = 2f, pathEffect = dash)
                drawLine(Color(0xFFFFEB3B), Offset(0f, yOf(calibration.dThreshold)), Offset(width, yOf(calibration.dThreshold)), strokeWidth = 2f, pathEffect = dash)
            }

            if (samples.size > 1) {
                // Segment being recorded: translucent blue between waveform and baseline.
                var i = 0
                while (i < samples.size) {
                    if (!samples[i].segmentOpen) { i++; continue }
                    var end = i
                    while (end + 1 < samples.size && samples[end + 1].segmentOpen) end++
                    val fill = Path()
                    fill.moveTo(xOf(i), centerY)
                    for (k in i..end) fill.lineTo(xOf(k), yOf(samples[k].vertical - baseline))
                    fill.lineTo(xOf(end), centerY)
                    fill.close()
                    drawPath(fill, Color(0xFF4FC3F7).copy(alpha = 0.30f), style = Fill)
                    i = end + 1
                }

                val wave = Path()
                val rough = Path()
                for (k in samples.indices) {
                    val x = xOf(k)
                    val yW = yOf(samples[k].vertical - baseline)
                    val yR = yOf(samples[k].roughness)
                    if (k == 0) { wave.moveTo(x, yW); rough.moveTo(x, yR) } else { wave.lineTo(x, yW); rough.lineTo(x, yR) }
                }
                drawPath(
                    path = wave,
                    color = Color(0xFF4FC3F7),
                    style = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = rough,
                    color = Color(0xFFFFEB3B),
                    style = Stroke(width = 3f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }

        Row(
            modifier = Modifier.weight(0.28f).fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            if (recentSegments.isEmpty()) {
                Text(
                    "No segments detected yet this session",
                    color = Color(0xFF546E7A),
                    fontSize = 12.sp,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                val shown = recentSegments.takeLast(24)
                val maxDurationMs = shown.maxOf { it.durationNs / 1_000_000L }.coerceAtLeast(1L)
                for (segment in shown) {
                    val durationMs = segment.durationNs / 1_000_000L
                    val fraction = (durationMs.toFloat() / maxDurationMs).coerceIn(0.1f, 1f)
                    val color = when (severityOf(segment.peakM, tunables)) {
                        Severity.MILD -> Color(0xFF66BB6A)
                        Severity.MODERATE -> Color(0xFFFFA726)
                        Severity.SEVERE -> Color(0xFFEF5350)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(fraction)
                            .background(color, RoundedCornerShape(2.dp))
                    )
                }
            }
        }
    }
}
