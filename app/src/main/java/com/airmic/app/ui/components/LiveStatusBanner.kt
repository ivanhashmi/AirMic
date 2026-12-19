package com.airmic.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.airmic.app.audio.AudioEngineStats
import com.airmic.app.ui.theme.LiveRed
import com.airmic.app.ui.theme.LiveRedDark
import com.airmic.app.ui.theme.MutedAccent
import com.airmic.app.ui.theme.MutedSlate
import com.airmic.app.ui.theme.SurfaceBorderDark
import com.airmic.app.ui.theme.SurfaceDark
import com.airmic.app.ui.theme.TextPrimary
import com.airmic.app.ui.theme.TextSecondary
import java.util.Locale

@Composable
fun LiveStatusBanner(
    isLive: Boolean,
    stats: AudioEngineStats,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (isLive) LiveRedDark else SurfaceDark,
        animationSpec = tween(180),
        label = "statusBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isLive) LiveRed else SurfaceBorderDark,
        animationSpec = tween(180),
        label = "statusBorder"
    )

    val pulseTransition = rememberInfiniteTransition(label = "livePulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(650),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(bgColor)
            .border(1.5.dp, borderColor, RoundedCornerShape(20.dp))
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .alpha(if (isLive) pulseAlpha else 1f)
                        .clip(CircleShape)
                        .background(if (isLive) LiveRed else MutedAccent)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (isLive) "LIVE ON AIR" else "MUTED",
                    style = MaterialTheme.typography.titleLarge,
                    color = if (isLive) Color.White else TextPrimary
                )
            }

            // Compact app buffer latency pill
            val latencyText = if (stats.isRunning && stats.estimatedLatencyMs > 0f) {
                String.format(Locale.US, "~%.1f ms buf", stats.estimatedLatencyMs)
            } else {
                "Idle"
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (isLive) Color(0x40000000) else MutedSlate)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = latencyText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isLive) Color.White else TextSecondary
                )
            }
        }

        // Sub-line with sample rate + buffer frames + A2DP transport note
        val sampleRateKhz = String.format(Locale.US, "%.1f kHz", stats.sampleRateHz / 1000f)
        val details = if (stats.isRunning) {
            "$sampleRateKhz · ${stats.captureBufferFrames}+${stats.playbackBufferFrames} fr · " +
                if (stats.usingA2dpOutput) "A2DP adds wireless delay" else "Direct output"
        } else {
            "Mic engine standing by"
        }
        Text(
            text = details,
            style = MaterialTheme.typography.labelSmall,
            color = if (isLive) Color(0xE6FFFFFF) else TextSecondary
        )
    }
}
