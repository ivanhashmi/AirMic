package com.airmic.app.audio

import kotlinx.coroutines.flow.StateFlow

/**
 * Snapshot of active audio engine metrics for latency and health display.
 */
data class AudioEngineStats(
    val isRunning: Boolean = false,
    val isLive: Boolean = false,
    val sampleRateHz: Int = 48_000,
    val framesPerBurst: Int = 256,
    val captureBufferFrames: Int = 0,
    val playbackBufferFrames: Int = 0,
    val estimatedLatencyMs: Float = 0f,
    val usingBuiltInMic: Boolean = false,
    val usingA2dpOutput: Boolean = false,
    val micDeviceName: String = "Default Mic",
    val outputDeviceName: String = "Default Output",
    val rmsLevel: Float = 0f,
    val peakLevel: Float = 0f,
    val isClipping: Boolean = false,
    val gateOpen: Boolean = true,
    val waveform: FloatArray = FloatArray(WAVEFORM_POINTS),
    val errorMessage: String? = null
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AudioEngineStats) return false
        return isRunning == other.isRunning &&
            isLive == other.isLive &&
            sampleRateHz == other.sampleRateHz &&
            framesPerBurst == other.framesPerBurst &&
            captureBufferFrames == other.captureBufferFrames &&
            playbackBufferFrames == other.playbackBufferFrames &&
            estimatedLatencyMs == other.estimatedLatencyMs &&
            usingBuiltInMic == other.usingBuiltInMic &&
            usingA2dpOutput == other.usingA2dpOutput &&
            micDeviceName == other.micDeviceName &&
            outputDeviceName == other.outputDeviceName &&
            rmsLevel == other.rmsLevel &&
            peakLevel == other.peakLevel &&
            isClipping == other.isClipping &&
            gateOpen == other.gateOpen &&
            waveform.contentEquals(other.waveform) &&
            errorMessage == other.errorMessage
    }

    override fun hashCode(): Int {
        var result = isRunning.hashCode()
        result = 31 * result + isLive.hashCode()
        result = 31 * result + sampleRateHz
        result = 31 * result + framesPerBurst
        result = 31 * result + captureBufferFrames
        result = 31 * result + playbackBufferFrames
        result = 31 * result + estimatedLatencyMs.hashCode()
        result = 31 * result + usingBuiltInMic.hashCode()
        result = 31 * result + usingA2dpOutput.hashCode()
        result = 31 * result + micDeviceName.hashCode()
        result = 31 * result + outputDeviceName.hashCode()
        result = 31 * result + rmsLevel.hashCode()
        result = 31 * result + peakLevel.hashCode()
        result = 31 * result + isClipping.hashCode()
        result = 31 * result + gateOpen.hashCode()
        result = 31 * result + waveform.contentHashCode()
        result = 31 * result + (errorMessage?.hashCode() ?: 0)
        return result
    }

    companion object {
        const val WAVEFORM_POINTS = 48
    }
}

/**
 * Abstraction for the live microphone audio engine so an Oboe/AAudio C++ engine
 * can be swapped in later without touching the ViewModel or UI.
 */
interface AudioEngine {
    val stats: StateFlow<AudioEngineStats>

    fun start(): Boolean
    fun stop()

    fun setLive(live: Boolean)
    fun setGain(gainLinear: Float)
    fun setNoiseGateThreshold(threshold: Float)
    fun playChime()
    fun refreshRouting()
}
