package com.airmic.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import com.airmic.app.ui.theme.ChimeCyan
import com.airmic.app.ui.theme.LiveRed
import com.airmic.app.ui.theme.SafeGreen
import com.airmic.app.ui.theme.SurfaceBorderDark
import com.airmic.app.ui.theme.SurfaceDark
import com.airmic.app.ui.theme.SurfaceElevatedDark
import com.airmic.app.ui.theme.TextMuted
import com.airmic.app.ui.theme.TextSecondary
import com.airmic.app.ui.theme.WarningAmber

@Composable
fun AudioLevelMeter(
    waveform: FloatArray,
    rmsLevel: Float,
    peakLevel: Float,
    isLive: Boolean,
    isClipping: Boolean,
    gateOpen: Boolean,
    noiseGateActive: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(SurfaceDark)
            .border(1.dp, SurfaceBorderDark, RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isLive) "OUTPUT LEVEL" else "MIC INPUT (PREVIEW)",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (noiseGateActive) {
                    Text(
                        text = if (gateOpen) "GATE OPEN" else "GATE CLOSED",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (gateOpen) SafeGreen else TextMuted
                    )
                }
                if (isClipping) {
                    Text(
                        text = "LIMITING",
                        style = MaterialTheme.typography.labelSmall,
                        color = LiveRed
                    )
                }
            }
        }

        // Waveform bar visualizer
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            val count = waveform.size.coerceAtLeast(1)
            val gap = 4.dp.toPx()
            val totalGap = gap * (count - 1)
            val barWidth = ((size.width - totalGap) / count).coerceAtLeast(2f)
            val centerY = size.height / 2f

            for (i in 0 until count) {
                val amp = waveform[i].coerceIn(0f, 1f)
                val barHeight = (amp * size.height * 0.94f).coerceAtLeast(4.dp.toPx())
                val x = i * (barWidth + gap)
                val color = when {
                    amp > 0.85f -> LiveRed
                    amp > 0.62f -> WarningAmber
                    isLive -> SafeGreen
                    else -> ChimeCyan.copy(alpha = 0.72f)
                }
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x, centerY - barHeight / 2f),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            }
        }

        // Horizontal VU bar
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
        ) {
            drawRoundRect(
                color = SurfaceElevatedDark,
                size = size,
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            )
            val fillWidth = (rmsLevel.coerceIn(0f, 1f) * size.width)
            if (fillWidth > 1f) {
                val vuColor = when {
                    isClipping || rmsLevel > 0.85f -> LiveRed
                    rmsLevel > 0.62f -> WarningAmber
                    isLive -> SafeGreen
                    else -> ChimeCyan
                }
                drawRoundRect(
                    color = vuColor,
                    size = Size(fillWidth, size.height),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                )
            }
            // Peak hold tick
            val peakX = (peakLevel.coerceIn(0f, 1f) * size.width).coerceIn(0f, size.width - 3.dp.toPx())
            if (peakLevel > 0.02f) {
                drawRoundRect(
                    color = if (peakLevel > 0.88f) LiveRed else WarningAmber,
                    topLeft = Offset(peakX, 0f),
                    size = Size(3.dp.toPx(), size.height),
                    cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
                )
            }
        }
    }
}
