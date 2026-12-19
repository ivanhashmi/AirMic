package com.airmic.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.airmic.app.ui.model.MicMode
import com.airmic.app.ui.theme.BackgroundDark
import com.airmic.app.ui.theme.ChimeCyan
import com.airmic.app.ui.theme.ChimeCyanSoft
import com.airmic.app.ui.theme.SafeGreen
import com.airmic.app.ui.theme.SurfaceBorderDark
import com.airmic.app.ui.theme.SurfaceDark
import com.airmic.app.ui.theme.SurfaceElevatedDark
import com.airmic.app.ui.theme.TextMuted
import com.airmic.app.ui.theme.TextPrimary
import com.airmic.app.ui.theme.TextSecondary
import java.util.Locale

@Composable
fun HostingControlsCard(
    micMode: MicMode,
    gainDb: Float,
    noiseGatePercent: Float,
    keepAliveInBackground: Boolean,
    enabled: Boolean,
    onModeChange: (MicMode) -> Unit,
    onGainChange: (Float) -> Unit,
    onNoiseGateChange: (Float) -> Unit,
    onPlayChime: () -> Unit,
    onKeepAliveChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(SurfaceDark)
            .border(1.dp, SurfaceBorderDark, RoundedCornerShape(22.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Mode switcher + Announcement Chime row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(BackgroundDark)
                    .padding(3.dp)
            ) {
                MicMode.entries.forEach { mode ->
                    val selected = mode == micMode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) SurfaceElevatedDark else BackgroundDark)
                            .clickable { onModeChange(mode) }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (mode == MicMode.PUSH_TO_TALK) "PTT" else "Toggle",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) TextPrimary else TextMuted
                        )
                    }
                }
            }

            Button(
                onClick = onPlayChime,
                enabled = enabled,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ChimeCyanSoft,
                    contentColor = ChimeCyan,
                    disabledContainerColor = SurfaceElevatedDark,
                    disabledContentColor = TextMuted
                ),
                modifier = Modifier.padding(vertical = 1.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = "Announcement Chime",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Chime",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        // Gain boost slider with soft limiter indicator
        Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Gain Boost  ·  Soft Limiter ON",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Text(
                    text = String.format(Locale.US, "%+.1f dB", gainDb),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (gainDb > 6f) ChimeCyan else TextPrimary
                )
            }
            Slider(
                value = gainDb,
                onValueChange = onGainChange,
                valueRange = -6f..12f,
                colors = SliderDefaults.colors(
                    thumbColor = TextPrimary,
                    activeTrackColor = ChimeCyan,
                    inactiveTrackColor = SurfaceElevatedDark
                )
            )
        }

        // Noise gate slider
        Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Noise Gate (Room Hum Cut)",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Text(
                    text = if (noiseGatePercent < 1f) "Off" else "${noiseGatePercent.toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (noiseGatePercent >= 1f) SafeGreen else TextMuted
                )
            }
            Slider(
                value = noiseGatePercent,
                onValueChange = onNoiseGateChange,
                valueRange = 0f..100f,
                colors = SliderDefaults.colors(
                    thumbColor = TextPrimary,
                    activeTrackColor = SafeGreen,
                    inactiveTrackColor = SurfaceElevatedDark
                )
            )
        }

        // Keep-alive toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Keep alive in background",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )
                Text(
                    text = "Runs a foreground service so audio stays ready",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
            Switch(
                checked = keepAliveInBackground,
                onCheckedChange = onKeepAliveChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = TextPrimary,
                    checkedTrackColor = SafeGreen,
                    uncheckedThumbColor = TextSecondary,
                    uncheckedTrackColor = SurfaceElevatedDark
                )
            )
        }
    }
}
