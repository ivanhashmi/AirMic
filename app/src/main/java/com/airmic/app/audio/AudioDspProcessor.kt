package com.airmic.app.audio

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Allocation-free DSP processor for live voice:
 * 1. Simple RMS noise gate with smooth attack/release envelope
 * 2. Gain boost stage
 * 3. Soft-knee tanh limiter to prevent harsh clipping and tame feedback squeal
 * 4. Peak / RMS / clipping metering
 */
class AudioDspProcessor(sampleRateHz: Int) {

    @Volatile
    var gainLinear: Float = 1.0f

    /**
     * Normalized RMS threshold in [0f, 0.25f]. 0f disables the gate completely.
     */
    @Volatile
    var noiseGateThreshold: Float = 0f

    private var gateEnvelope: Float = 1.0f
    private val gateAttackCoeff: Float = smoothingCoeff(sampleRateHz, attackMs = 4.0f)
    private val gateReleaseCoeff: Float = smoothingCoeff(sampleRateHz, attackMs = 90.0f)

    // Output metrics populated on every process() call
    var lastRms: Float = 0f
        private set
    var lastPeak: Float = 0f
        private set
    var lastClipping: Boolean = false
        private set
    var lastGateOpen: Boolean = true
        private set

    fun reset() {
        gateEnvelope = 1.0f
        lastRms = 0f
        lastPeak = 0f
        lastClipping = false
        lastGateOpen = true
    }

    /**
     * Reads raw 16-bit PCM from [input], updates metering, applies gate/gain/limiter,
     * and writes processed samples into [output] (only when [isLive] is true; otherwise zeros).
     */
    fun process(
        input: ShortArray,
        output: ShortArray,
        sampleCount: Int,
        isLive: Boolean
    ) {
        if (sampleCount <= 0) return

        // 1. Compute input RMS for noise gate & always-on input meter
        var sumSq = 0.0
        var rawPeak = 0f
        for (i in 0 until sampleCount) {
            val s = input[i] / 32768f
            sumSq += s * s
            val absS = abs(s)
            if (absS > rawPeak) rawPeak = absS
        }
        val rawRms = sqrt(sumSq / sampleCount).toFloat()

        val threshold = noiseGateThreshold
        val shouldOpen = threshold <= 0.001f || rawRms >= threshold
        lastGateOpen = shouldOpen

        val gain = gainLinear
        val targetGate = if (shouldOpen) 1f else 0f
        val coeff = if (shouldOpen) gateAttackCoeff else gateReleaseCoeff

        var outSumSq = 0.0
        var outPeak = 0f
        var clipped = false

        for (i in 0 until sampleCount) {
            // Smooth gate envelope per sample to avoid clicks/zipper noise
            gateEnvelope += (targetGate - gateEnvelope) * coeff

            val dry = input[i] / 32768f
            val gated = dry * gateEnvelope
            val boosted = gated * gain

            if (abs(boosted) > CLIP_DETECT_THRESHOLD && isLive && shouldOpen) {
                clipped = true
            }

            // Soft limiter (prevents digital clipping and reduces harsh feedback peaks)
            val limited = softLimit(boosted)

            if (isLive) {
                val sampleInt = (limited * 32767f).toInt().coerceIn(-32768, 32767)
                output[i] = sampleInt.toShort()
                val meterVal = abs(limited)
                outSumSq += limited * limited
                if (meterVal > outPeak) outPeak = meterVal
            } else {
                output[i] = 0
            }
        }

        // Show raw input level when muted so the user can test their mic immediately;
        // show gated/boosted output level when live.
        if (isLive) {
            lastRms = min(1f, sqrt(outSumSq / sampleCount).toFloat())
            lastPeak = min(1f, outPeak)
            lastClipping = clipped
        } else {
            lastRms = min(1f, rawRms * 1.4f)
            lastPeak = min(1f, rawPeak)
            lastClipping = false
        }
    }

    /**
     * Soft-knee limiter: linear below [LIMITER_KNEE], smoothly compressed via tanh above.
     */
    private fun softLimit(x: Float): Float {
        val absX = abs(x)
        if (absX <= LIMITER_KNEE) return x
        val sign = if (x >= 0f) 1f else -1f
        val excess = (absX - LIMITER_KNEE) / LIMITER_HEADROOM
        val compressed = LIMITER_KNEE + LIMITER_HEADROOM * tanh(excess.toDouble()).toFloat()
        return sign * min(compressed, LIMITER_CEILING)
    }

    private fun smoothingCoeff(sampleRateHz: Int, attackMs: Float): Float {
        val timeConstSamples = (sampleRateHz * attackMs) / 1000f
        if (timeConstSamples <= 1f) return 1f
        return (1.0 - exp(-1.0 / timeConstSamples)).toFloat()
    }

    companion object {
        private const val LIMITER_KNEE = 0.65f
        private const val LIMITER_CEILING = 0.96f
        private const val LIMITER_HEADROOM = LIMITER_CEILING - LIMITER_KNEE
        private const val CLIP_DETECT_THRESHOLD = 0.92f
    }
}
