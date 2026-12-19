package com.airmic.app.audio

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Generates a pleasant synthesized two-tone "ding-dong" announcement chime (E5 -> C5)
 * with soft harmonic overtones and smooth attack/decay envelopes.
 */
object ChimeGenerator {

    fun generateDingDong(sampleRateHz: Int): ShortArray {
        val firstStart = 0
        val secondStart = (sampleRateHz * 0.28).toInt()
        val totalSamples = (sampleRateHz * 1.15).toInt()
        val buffer = ShortArray(totalSamples)

        addTone(
            buffer = buffer,
            startIndex = firstStart,
            durationSamples = (sampleRateHz * 0.55).toInt(),
            frequencyHz = 659.25, // E5
            sampleRateHz = sampleRateHz,
            amplitude = 0.42
        )

        addTone(
            buffer = buffer,
            startIndex = secondStart,
            durationSamples = (sampleRateHz * 0.85).toInt(),
            frequencyHz = 523.25, // C5
            sampleRateHz = sampleRateHz,
            amplitude = 0.46
        )

        return buffer
    }

    private fun addTone(
        buffer: ShortArray,
        startIndex: Int,
        durationSamples: Int,
        frequencyHz: Double,
        sampleRateHz: Int,
        amplitude: Double
    ) {
        val attackSamples = (sampleRateHz * 0.008).toInt().coerceAtLeast(1)
        val endIndex = (startIndex + durationSamples).coerceAtMost(buffer.size)
        val twoPi = 2.0 * PI

        for (i in startIndex until endIndex) {
            val local = i - startIndex
            val t = local.toDouble() / sampleRateHz

            val attackEnv = if (local < attackSamples) {
                local.toDouble() / attackSamples
            } else {
                1.0
            }
            val decayEnv = exp(-4.2 * local.toDouble() / durationSamples)
            val env = attackEnv * decayEnv

            // Fundamental + subtle 2nd & 3rd harmonics for a warm bell-like character
            val wave = sin(twoPi * frequencyHz * t) * 0.78 +
                sin(twoPi * frequencyHz * 2.0 * t) * 0.16 * exp(-6.0 * t) +
                sin(twoPi * frequencyHz * 3.0 * t) * 0.06 * exp(-9.0 * t)

            val mixed = buffer[i].toDouble() + wave * amplitude * env * 32767.0
            buffer[i] = mixed.toInt().coerceIn(-32768, 32767).toShort()
        }
    }
}
