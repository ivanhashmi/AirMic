package com.airmic.app.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.os.Process
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.max

/**
 * Pure Kotlin low-latency AudioRecord -> DSP -> AudioTrack engine.
 *
 * Explicitly stays out of HFP/call mode by:
 * - Keeping [AudioManager.MODE_NORMAL]
 * - Using [AudioAttributes.USAGE_MEDIA] + [AudioAttributes.CONTENT_TYPE_SPEECH]
 * - Using [MediaRecorder.AudioSource.MIC]
 * - Explicitly pinning input to [AudioDeviceInfo.TYPE_BUILTIN_MIC]
 * - Explicitly pinning output to Bluetooth A2DP (when connected)
 */
class LowLatencyAudioEngine(
    context: Context
) : AudioEngine {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val _stats = MutableStateFlow(AudioEngineStats())
    override val stats: StateFlow<AudioEngineStats> = _stats.asStateFlow()

    private val running = AtomicBoolean(false)
    private val live = AtomicBoolean(false)
    private val routingDirty = AtomicBoolean(false)

    private var workerThread: Thread? = null
    private var dsp: AudioDspProcessor? = null

    @Volatile
    private var audioRecordRef: AudioRecord? = null

    @Volatile
    private var audioTrackRef: AudioTrack? = null

    // Chime playback state (lock-free index reset from UI thread)
    @Volatile
    private var chimeBuffer: ShortArray = ShortArray(0)
    private val chimeCursor = AtomicInteger(-1)

    @Volatile
    private var pendingGain: Float = 1.0f

    @Volatile
    private var pendingGateThreshold: Float = 0f

    override fun start(): Boolean {
        if (running.get()) return true

        val sampleRate = readOptimalSampleRate()
        val framesPerBurst = readFramesPerBurst()
        val chunkFrames = framesPerBurst.coerceIn(128, 512)
        val bytesPerFrame = 2 // 16-bit mono PCM

        val minRecordBytes = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val minTrackBytes = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )

        if (minRecordBytes <= 0 || minTrackBytes <= 0) {
            _stats.value = _stats.value.copy(
                isRunning = false,
                errorMessage = "Audio hardware rejected ${sampleRate}Hz mono PCM configuration."
            )
            return false
        }

        // Keep buffers minimal for low app-side latency
        val recordBufferBytes = max(minRecordBytes, chunkFrames * bytesPerFrame * 2)
        val trackBufferBytes = max(minTrackBytes, chunkFrames * bytesPerFrame * 2)

        // Ensure normal media mode so Bluetooth stays on A2DP and never drops to HFP/SCO
        runCatching { audioManager.mode = AudioManager.MODE_NORMAL }

        val record = createAudioRecord(sampleRate, recordBufferBytes) ?: run {
            _stats.value = _stats.value.copy(
                isRunning = false,
                errorMessage = "Could not initialize microphone (check permission or another app)."
            )
            return false
        }

        val track = createAudioTrack(sampleRate, trackBufferBytes) ?: run {
            record.release()
            _stats.value = _stats.value.copy(
                isRunning = false,
                errorMessage = "Could not initialize audio output track."
            )
            return false
        }

        audioRecordRef = record
        audioTrackRef = track
        chimeBuffer = ChimeGenerator.generateDingDong(sampleRate)
        chimeCursor.set(-1)

        val processor = AudioDspProcessor(sampleRate).apply {
            gainLinear = pendingGain
            noiseGateThreshold = pendingGateThreshold
        }
        dsp = processor

        val captureFrames = recordBufferBytes / bytesPerFrame
        val playbackFrames = trackBufferBytes / bytesPerFrame
        val estimatedLatencyMs = ((captureFrames + playbackFrames) * 1000f) / sampleRate

        val routingInfo = applyPreferredDevices(record, track)

        running.set(true)
        _stats.value = AudioEngineStats(
            isRunning = true,
            isLive = live.get(),
            sampleRateHz = sampleRate,
            framesPerBurst = framesPerBurst,
            captureBufferFrames = captureFrames,
            playbackBufferFrames = playbackFrames,
            estimatedLatencyMs = estimatedLatencyMs,
            usingBuiltInMic = routingInfo.usingBuiltInMic,
            usingA2dpOutput = routingInfo.usingA2dpOutput,
            micDeviceName = routingInfo.micName,
            outputDeviceName = routingInfo.outputName,
            errorMessage = null
        )

        workerThread = Thread(
            {
                runAudioLoop(
                    record = record,
                    track = track,
                    processor = processor,
                    sampleRate = sampleRate,
                    framesPerBurst = framesPerBurst,
                    chunkFrames = chunkFrames,
                    captureFrames = captureFrames,
                    playbackFrames = playbackFrames,
                    estimatedLatencyMs = estimatedLatencyMs
                )
            },
            "AirMic-AudioThread"
        ).apply {
            priority = Thread.MAX_PRIORITY
            start()
        }

        return true
    }

    override fun stop() {
        if (!running.getAndSet(false)) return
        live.set(false)
        chimeCursor.set(-1)

        workerThread?.let { thread ->
            try {
                thread.join(600)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            }
        }
        workerThread = null

        audioRecordRef?.let { rec ->
            runCatching {
                if (rec.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    rec.stop()
                }
            }
            runCatching { rec.release() }
        }
        audioRecordRef = null

        audioTrackRef?.let { trk ->
            runCatching {
                if (trk.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    trk.stop()
                }
            }
            runCatching { trk.release() }
        }
        audioTrackRef = null
        dsp?.reset()
        dsp = null

        _stats.value = _stats.value.copy(
            isRunning = false,
            isLive = false,
            rmsLevel = 0f,
            peakLevel = 0f,
            isClipping = false,
            waveform = FloatArray(AudioEngineStats.WAVEFORM_POINTS)
        )
    }

    override fun setLive(live: Boolean) {
        this.live.set(live)
        _stats.value = _stats.value.copy(isLive = live)
    }

    override fun setGain(gainLinear: Float) {
        val clamped = gainLinear.coerceIn(0.25f, 4.0f)
        pendingGain = clamped
        dsp?.gainLinear = clamped
    }

    override fun setNoiseGateThreshold(threshold: Float) {
        val clamped = threshold.coerceIn(0f, 0.25f)
        pendingGateThreshold = clamped
        dsp?.noiseGateThreshold = clamped
    }

    override fun playChime() {
        if (chimeBuffer.isNotEmpty()) {
            chimeCursor.set(0)
        }
    }

    override fun refreshRouting() {
        routingDirty.set(true)
    }

    private fun runAudioLoop(
        record: AudioRecord,
        track: AudioTrack,
        processor: AudioDspProcessor,
        sampleRate: Int,
        framesPerBurst: Int,
        chunkFrames: Int,
        captureFrames: Int,
        playbackFrames: Int,
        estimatedLatencyMs: Float
    ) {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)

        val inputBuffer = ShortArray(chunkFrames)
        val outputBuffer = ShortArray(chunkFrames)
        val waveformRing = FloatArray(AudioEngineStats.WAVEFORM_POINTS)
        var waveformIndex = 0
        var lastUiEmitNs = 0L

        var currentRouting = readRoutingSummary(record, track)

        try {
            record.startRecording()
            track.play()

            while (running.get()) {
                if (routingDirty.getAndSet(false)) {
                    runCatching { audioManager.mode = AudioManager.MODE_NORMAL }
                    currentRouting = applyPreferredDevices(record, track)
                }

                val readCount = record.read(inputBuffer, 0, chunkFrames, AudioRecord.READ_BLOCKING)
                if (readCount <= 0) {
                    if (readCount == AudioRecord.ERROR_INVALID_OPERATION ||
                        readCount == AudioRecord.ERROR_DEAD_OBJECT
                    ) {
                        Log.w(TAG, "AudioRecord error: $readCount")
                        _stats.value = _stats.value.copy(
                            errorMessage = "Microphone stream interrupted (code $readCount)."
                        )
                        break
                    }
                    continue
                }

                val isCurrentlyLive = live.get()
                processor.process(inputBuffer, outputBuffer, readCount, isCurrentlyLive)

                // Mix announcement chime seamlessly whether live or muted
                val chimeActive = mixChimeIfActive(outputBuffer, readCount)

                // Write to AudioTrack (blocking keeps pacing aligned with hardware)
                if (isCurrentlyLive || chimeActive) {
                    track.write(outputBuffer, 0, readCount, AudioTrack.WRITE_BLOCKING)
                } else {
                    // Feed silence cleanly to avoid stale buffers when going live again
                    track.write(outputBuffer, 0, readCount, AudioTrack.WRITE_NON_BLOCKING)
                }

                // Update waveform history ring buffer
                waveformRing[waveformIndex] = processor.lastPeak
                waveformIndex = (waveformIndex + 1) % waveformRing.size

                // Emit stats to UI at ~35 fps to keep audio thread uncontended
                val nowNs = System.nanoTime()
                if (nowNs - lastUiEmitNs >= UI_EMIT_INTERVAL_NS) {
                    lastUiEmitNs = nowNs
                    val orderedWave = FloatArray(waveformRing.size)
                    for (i in waveformRing.indices) {
                        orderedWave[i] = waveformRing[(waveformIndex + i) % waveformRing.size]
                    }

                    _stats.value = AudioEngineStats(
                        isRunning = true,
                        isLive = isCurrentlyLive,
                        sampleRateHz = sampleRate,
                        framesPerBurst = framesPerBurst,
                        captureBufferFrames = captureFrames,
                        playbackBufferFrames = playbackFrames,
                        estimatedLatencyMs = estimatedLatencyMs,
                        usingBuiltInMic = currentRouting.usingBuiltInMic,
                        usingA2dpOutput = currentRouting.usingA2dpOutput,
                        micDeviceName = currentRouting.micName,
                        outputDeviceName = currentRouting.outputName,
                        rmsLevel = processor.lastRms,
                        peakLevel = processor.lastPeak,
                        isClipping = processor.lastClipping,
                        gateOpen = processor.lastGateOpen,
                        waveform = orderedWave,
                        errorMessage = null
                    )
                }
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Audio loop failure", t)
            _stats.value = _stats.value.copy(
                errorMessage = "Audio engine error: ${t.message ?: "unknown"}"
            )
        }
    }

    private fun mixChimeIfActive(outputBuffer: ShortArray, sampleCount: Int): Boolean {
        val cursor = chimeCursor.get()
        if (cursor < 0) return false
        val chime = chimeBuffer
        if (cursor >= chime.size) {
            chimeCursor.set(-1)
            return false
        }

        val end = (cursor + sampleCount).coerceAtMost(chime.size)
        val count = end - cursor
        for (i in 0 until count) {
            val mixed = outputBuffer[i].toInt() + chime[cursor + i].toInt()
            outputBuffer[i] = mixed.coerceIn(-32768, 32767).toShort()
        }

        if (end >= chime.size) {
            chimeCursor.set(-1)
        } else {
            chimeCursor.set(end)
        }
        return true
    }

    @SuppressLint("MissingPermission")
    private fun createAudioRecord(sampleRate: Int, bufferBytes: Int): AudioRecord? {
        return try {
            val format = AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(sampleRate)
                .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                .build()

            val record = AudioRecord.Builder()
                .setAudioSource(MediaRecorder.AudioSource.MIC)
                .setAudioFormat(format)
                .setBufferSizeInBytes(bufferBytes)
                .build()

            if (record.state == AudioRecord.STATE_INITIALIZED) {
                record
            } else {
                record.release()
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to create AudioRecord", e)
            null
        }
    }

    private fun createAudioTrack(sampleRate: Int, bufferBytes: Int): AudioTrack? {
        return try {
            val attributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()

            val format = AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(sampleRate)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()

            val track = AudioTrack.Builder()
                .setAudioAttributes(attributes)
                .setAudioFormat(format)
                .setBufferSizeInBytes(bufferBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                .build()

            if (track.state == AudioTrack.STATE_INITIALIZED) {
                track
            } else {
                track.release()
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to create AudioTrack", e)
            null
        }
    }

    private fun applyPreferredDevices(record: AudioRecord, track: AudioTrack): RoutingInfo {
        val builtInMic = OutputDeviceMonitor.findBuiltInMic(audioManager)
        if (builtInMic != null) {
            record.setPreferredDevice(builtInMic)
        } else {
            record.setPreferredDevice(null)
        }

        val preferredOutput = OutputDeviceMonitor.findPreferredA2dpOutput(audioManager)
        if (preferredOutput != null) {
            track.setPreferredDevice(preferredOutput)
        } else {
            track.setPreferredDevice(null)
        }

        return RoutingInfo(
            usingBuiltInMic = builtInMic != null,
            usingA2dpOutput = preferredOutput?.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            micName = builtInMic?.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Built-in Mic",
            outputName = preferredOutput?.productName?.toString()?.takeIf { it.isNotBlank() }
                ?: "Phone Speaker"
        )
    }

    private fun readRoutingSummary(record: AudioRecord, track: AudioTrack): RoutingInfo {
        val mic = record.preferredDevice ?: record.routedDevice
        val out = track.preferredDevice ?: track.routedDevice
        return RoutingInfo(
            usingBuiltInMic = mic?.type == AudioDeviceInfo.TYPE_BUILTIN_MIC,
            usingA2dpOutput = out?.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            micName = mic?.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Built-in Mic",
            outputName = out?.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Phone Speaker"
        )
    }

    private fun readOptimalSampleRate(): Int {
        val raw = audioManager.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull()
        return if (raw != null && raw in 16_000..96_000) raw else DEFAULT_SAMPLE_RATE
    }

    private fun readFramesPerBurst(): Int {
        val raw = audioManager.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER)?.toIntOrNull()
        return if (raw != null && raw in 64..2048) raw else DEFAULT_FRAMES_PER_BURST
    }

    private data class RoutingInfo(
        val usingBuiltInMic: Boolean,
        val usingA2dpOutput: Boolean,
        val micName: String,
        val outputName: String
    )

    companion object {
        private const val TAG = "LowLatencyAudioEngine"
        private const val DEFAULT_SAMPLE_RATE = 48_000
        private const val DEFAULT_FRAMES_PER_BURST = 256
        private const val UI_EMIT_INTERVAL_NS = 28_000_000L // ~35 fps
    }
}
