package com.airmic.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.airmic.app.audio.OutputDeviceState
import com.airmic.app.audio.OutputDeviceType
import com.airmic.app.ui.theme.SafeGreen
import com.airmic.app.ui.theme.SafeGreenSoft
import com.airmic.app.ui.theme.SurfaceBorderDark
import com.airmic.app.ui.theme.SurfaceDark
import com.airmic.app.ui.theme.TextPrimary
import com.airmic.app.ui.theme.TextSecondary
import com.airmic.app.ui.theme.WarningAmber
import com.airmic.app.ui.theme.WarningAmberSoft

@Composable
fun OutputDeviceBanner(
    device: OutputDeviceState,
    usingBuiltInMic: Boolean,
    hasBluetoothPermission: Boolean,
    modifier: Modifier = Modifier
) {
    val isExternal = device.isExternalSpeaker
    val bgColor = if (isExternal) SurfaceDark else WarningAmberSoft
    val borderColor = if (isExternal) SurfaceBorderDark else WarningAmber.copy(alpha = 0.6f)

    val icon = when (device.type) {
        OutputDeviceType.BLUETOOTH_A2DP -> Icons.Rounded.BluetoothAudio
        OutputDeviceType.WIRED_OR_USB -> Icons.Rounded.Headphones
        OutputDeviceType.PHONE_SPEAKER, OutputDeviceType.UNKNOWN -> Icons.Rounded.PhoneAndroid
    }

    val routeBadge = when (device.type) {
        OutputDeviceType.BLUETOOTH_A2DP -> "A2DP"
        OutputDeviceType.WIRED_OR_USB -> "AUX / USB"
        OutputDeviceType.PHONE_SPEAKER -> "SPEAKER"
        OutputDeviceType.UNKNOWN -> "..."
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isExternal) icon else Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = if (isExternal) SafeGreen else WarningAmber,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = device.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1
                )
                val subtext = if (isExternal) {
                    val micText = if (usingBuiltInMic) "Built-in Mic" else "Phone Mic"
                    "$micText → $routeBadge (Media mode)"
                } else {
                    "No external speaker connected — feedback risk!"
                }
                Text(
                    text = subtext,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isExternal) TextSecondary else WarningAmber
                )
            }
            if (isExternal) {
                Text(
                    text = routeBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = SafeGreen,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(SafeGreenSoft)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        if (!hasBluetoothPermission) {
            Text(
                text = "Grant Bluetooth permission to read speaker names accurately.",
                style = MaterialTheme.typography.labelSmall,
                color = WarningAmber
            )
        }
    }
}
