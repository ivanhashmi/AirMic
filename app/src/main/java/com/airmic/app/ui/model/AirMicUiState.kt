package com.airmic.app.ui.model

import com.airmic.app.audio.AudioEngineStats
import com.airmic.app.audio.OutputDeviceState

enum class MicMode(val label: String) {
    PUSH_TO_TALK("Hold to Talk"),
    TOGGLE("Tap On / Off")
}

data class AirMicUiState(
    val hasMicPermission: Boolean = false,
    val hasBluetoothPermission: Boolean = false,
    val micMode: MicMode = MicMode.PUSH_TO_TALK,
    val isLive: Boolean = false,
    val isEngineRunning: Boolean = false,
    val gainDb: Float = 0f,           // -6 dB .. +12 dB
    val noiseGatePercent: Float = 0f, // 0 .. 100% (maps to 0 .. 0.12 RMS threshold)
    val keepAliveInBackground: Boolean = true,
    val outputDevice: OutputDeviceState = OutputDeviceState(),
    val stats: AudioEngineStats = AudioEngineStats(),
    val statusNote: String? = null
)
