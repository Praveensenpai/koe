package com.paisen.koe.audio

import java.io.ByteArrayOutputStream

/** Encodes raw 16-bit mono PCM audio into an in-memory RIFF/WAVE payload. */
object WavEncoder {
    const val SAMPLE_RATE_HZ = 16_000
    const val CHANNELS = 1
    const val BITS_PER_SAMPLE = 16

    /** Wraps raw little-endian PCM bytes with a standard 44-byte WAV header. */
    fun encode(pcmBytes: ByteArray, sampleRate: Int = SAMPLE_RATE_HZ): ByteArray {
        val byteRate = sampleRate * CHANNELS * (BITS_PER_SAMPLE / 8)
        val totalDataLen = pcmBytes.size + 36
        val blockAlign = (CHANNELS * BITS_PER_SAMPLE) / 8

        val out = ByteArrayOutputStream(44 + pcmBytes.size)
        out.write("RIFF".toByteArray(Charsets.US_ASCII))
        out.write(intToLittleEndian(totalDataLen))
        out.write("WAVE".toByteArray(Charsets.US_ASCII))
        out.write("fmt ".toByteArray(Charsets.US_ASCII))
        out.write(intToLittleEndian(16))
        out.write(shortToLittleEndian(1))
        out.write(shortToLittleEndian(CHANNELS))
        out.write(intToLittleEndian(sampleRate))
        out.write(intToLittleEndian(byteRate))
        out.write(shortToLittleEndian(blockAlign))
        out.write(shortToLittleEndian(BITS_PER_SAMPLE))
        out.write("data".toByteArray(Charsets.US_ASCII))
        out.write(intToLittleEndian(pcmBytes.size))
        out.write(pcmBytes)
        return out.toByteArray()
    }

    private fun intToLittleEndian(value: Int): ByteArray = byteArrayOf(
        (value and 0xFF).toByte(),
        ((value shr 8) and 0xFF).toByte(),
        ((value shr 16) and 0xFF).toByte(),
        ((value shr 24) and 0xFF).toByte(),
    )

    private fun shortToLittleEndian(value: Int): ByteArray = byteArrayOf(
        (value and 0xFF).toByte(),
        ((value shr 8) and 0xFF).toByte(),
    )
}
