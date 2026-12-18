package com.paisen.koe.audio

import kotlin.math.sqrt

/** Computes normalized RMS amplitude in [0f, 1f] from 16-bit PCM samples. */
object RmsCalculator {
    private const val MAX_PCM_AMPLITUDE = 32768f

    /** Returns normalized perceived loudness in [0f, 1f] for waveform rendering. */
    fun computeNormalized(samples: ShortArray, count: Int): Float {
        if (count <= 0 || samples.isEmpty()) return 0f
        val limit = minOf(count, samples.size)
        var sumSquares = 0.0
        for (index in 0 until limit) {
            val normalized = samples[index] / MAX_PCM_AMPLITUDE
            sumSquares += normalized * normalized
        }
        val rms = sqrt(sumSquares / limit).toFloat()
        return (rms * 3.2f).coerceIn(0f, 1f)
    }
}
