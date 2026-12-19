package com.airmic.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.airmic.app.AirMicApplication
import com.airmic.app.service.LiveMicService
import com.airmic.app.ui.model.AirMicUiState
import com.airmic.app.ui.model.MicMode
import com.airmic.app.util.PermissionHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.pow

class AirMicViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as AirMicApplication
    private val audioEngine = app.audioEngine
    private val outputDeviceMonitor = app.outputDeviceMonitor

    private val _uiState = MutableStateFlow(AirMicUiState())
    val uiState: StateFlow<AirMicUiState> = _uiState.asStateFlow()

    init {
        outputDeviceMonitor.start {
            audioEngine.refreshRouting()
        }

        viewModelScope.launch {
            outputDeviceMonitor.state.collect { device ->
                _uiState.update { it.copy(outputDevice = device) }
            }
        }

        viewModelScope.launch {
            audioEngine.stats.collect { engineStats ->
                _uiState.update { current ->
                    current.copy(
                        isEngineRunning = engineStats.isRunning,
                        isLive = engineStats.isLive,
                        stats = engineStats,
                        statusNote = engineStats.errorMessage ?: current.statusNote
                    )
                }
            }
        }

        refreshPermissions()
    }

    fun refreshPermissions() {
        val hasMic = PermissionHelper.hasRecordAudio(app)
        val hasBt = PermissionHelper.hasBluetoothConnect(app)
        _uiState.update {
            it.copy(
                hasMicPermission = hasMic,
                hasBluetoothPermission = hasBt
            )
        }
        outputDeviceMonitor.refresh()
        if (hasMic) {
            ensureEngineStarted()
        }
    }

    fun ensureEngineStarted() {
        if (!PermissionHelper.hasRecordAudio(app)) return
        val started = audioEngine.start()
        if (started && _uiState.value.keepAliveInBackground) {
            runCatching { LiveMicService.start(app, _uiState.value.isLive) }
        }
    }

    fun setMicMode(mode: MicMode) {
        if (_uiState.value.micMode == mode) return
        // Safety first: always mute when switching modes so we never accidentally stay live
        setLive(false)
        _uiState.update { it.copy(micMode = mode, statusNote = null) }
    }

    fun toggleLive() {
        setLive(!_uiState.value.isLive)
    }

    fun setLive(live: Boolean) {
        if (live && !PermissionHelper.hasRecordAudio(app)) return
        if (live && !_uiState.value.isEngineRunning) {
            ensureEngineStarted()
        }
        audioEngine.setLive(live)
        _uiState.update { it.copy(isLive = live, statusNote = null) }
        if (_uiState.value.keepAliveInBackground && _uiState.value.isEngineRunning) {
            runCatching { LiveMicService.updateLiveState(app, live) }
        }
    }

    fun setGainDb(gainDb: Float) {
        val clampedDb = gainDb.coerceIn(-6f, 12f)
        val linear = 10.0.pow(clampedDb / 20.0).toFloat()
        audioEngine.setGain(linear)
        _uiState.update { it.copy(gainDb = clampedDb) }
    }

    fun setNoiseGatePercent(percent: Float) {
        val clamped = percent.coerceIn(0f, 100f)
        val threshold = (clamped / 100f) * 0.12f
        audioEngine.setNoiseGateThreshold(threshold)
        _uiState.update { it.copy(noiseGatePercent = clamped) }
    }

    fun playChime() {
        if (!PermissionHelper.hasRecordAudio(app)) return
        if (!_uiState.value.isEngineRunning) {
            ensureEngineStarted()
        }
        audioEngine.playChime()
    }

    fun setKeepAliveInBackground(enabled: Boolean) {
        _uiState.update { it.copy(keepAliveInBackground = enabled) }
        if (enabled && _uiState.value.isEngineRunning) {
            runCatching { LiveMicService.start(app, _uiState.value.isLive) }
        } else if (!enabled) {
            LiveMicService.stop(app)
        }
    }

    fun stopAll() {
        audioEngine.setLive(false)
        audioEngine.stop()
        LiveMicService.stop(app)
    }

    fun onAppBackgrounded() {
        if (!_uiState.value.keepAliveInBackground) {
            audioEngine.setLive(false)
            audioEngine.stop()
            LiveMicService.stop(app)
        }
    }

    override fun onCleared() {
        super.onCleared()
        outputDeviceMonitor.stop()
    }
}
