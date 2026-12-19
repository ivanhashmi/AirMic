package com.airmic.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.airmic.app.ui.components.AudioLevelMeter
import com.airmic.app.ui.components.HostingControlsCard
import com.airmic.app.ui.components.LiveStatusBanner
import com.airmic.app.ui.components.MicControlButton
import com.airmic.app.ui.components.OutputDeviceBanner
import com.airmic.app.ui.model.AirMicUiState
import com.airmic.app.ui.model.MicMode
import com.airmic.app.ui.theme.BackgroundDark
import com.airmic.app.ui.theme.LiveRed
import com.airmic.app.ui.theme.LiveRedDark
import com.airmic.app.ui.theme.TextPrimary
import com.airmic.app.ui.theme.TextSecondary

@Composable
fun AirMicScreen(
    state: AirMicUiState,
    onRequestPermissions: () -> Unit,
    onSetLive: (Boolean) -> Unit,
    onToggleLive: () -> Unit,
    onModeChange: (MicMode) -> Unit,
    onGainChange: (Float) -> Unit,
    onNoiseGateChange: (Float) -> Unit,
    onPlayChime: () -> Unit,
    onKeepAliveChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Unmistakable LIVE / MUTED banner + latency info
        LiveStatusBanner(
            isLive = state.isLive,
            stats = state.stats
        )

        // 2. Output device detection + warning if phone speaker
        OutputDeviceBanner(
            device = state.outputDevice,
            usingBuiltInMic = state.stats.usingBuiltInMic,
            hasBluetoothPermission = state.hasBluetoothPermission
        )

        // Permission or error callout if needed
        if (!state.hasMicPermission) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(LiveRedDark)
                    .border(1.dp, LiveRed, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Microphone & Bluetooth access needed",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Text(
                    text = "AirMic needs microphone access to capture your voice and Bluetooth access to identify your connected speaker.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Button(
                    onClick = onRequestPermissions,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LiveRed,
                        contentColor = TextPrimary
                    )
                ) {
                    Text(text = "Grant Permissions", style = MaterialTheme.typography.labelLarge)
                }
            }
        } else if (!state.statusNote.isNullOrBlank()) {
            Text(
                text = state.statusNote,
                style = MaterialTheme.typography.labelSmall,
                color = LiveRed,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // 3. Real-time waveform & VU meter
        AudioLevelMeter(
            waveform = state.stats.waveform,
            rmsLevel = state.stats.rmsLevel,
            peakLevel = state.stats.peakLevel,
            isLive = state.isLive,
            isClipping = state.stats.isClipping,
            gateOpen = state.stats.gateOpen,
            noiseGateActive = state.noiseGatePercent >= 1f
        )

        // 4. Big central Push-to-Talk / Toggle mic button
        Spacer(modifier = Modifier.height(2.dp))
        MicControlButton(
            isLive = state.isLive,
            micMode = state.micMode,
            rmsLevel = state.stats.rmsLevel,
            enabled = state.hasMicPermission,
            onSetLive = onSetLive,
            onToggleLive = onToggleLive
        )
        Spacer(modifier = Modifier.height(2.dp))

        // 5. One-handed hosting controls (Mode, Chime, Gain, Noise Gate, Background Keep-Alive)
        HostingControlsCard(
            micMode = state.micMode,
            gainDb = state.gainDb,
            noiseGatePercent = state.noiseGatePercent,
            keepAliveInBackground = state.keepAliveInBackground,
            enabled = state.hasMicPermission,
            onModeChange = onModeChange,
            onGainChange = onGainChange,
            onNoiseGateChange = onNoiseGateChange,
            onPlayChime = onPlayChime,
            onKeepAliveChange = onKeepAliveChange
        )
    }
}
