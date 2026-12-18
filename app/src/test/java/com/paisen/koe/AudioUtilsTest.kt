package com.paisen.koe

import com.paisen.koe.audio.RmsCalculator
import com.paisen.koe.audio.WavEncoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioUtilsTest {

    @Test
    fun rmsCalculatorReturnsZeroForSilenceAndClampsLoudInput() {
        assertEquals(0f, RmsCalculator.computeNormalized(ShortArray(64), 64), 0.0001f)
        val maxSamples = ShortArray(64) { Short.MAX_VALUE }
        assertEquals(1f, RmsCalculator.computeNormalized(maxSamples, 64), 0.0001f)
    }

    @Test
    fun wavEncoderProducesValidRiffHeader() {
        val pcm = ByteArray(100) { 0x11 }
        val wav = WavEncoder.encode(pcm)
        assertEquals(144, wav.size)
        assertEquals("RIFF", String(wav.sliceArray(0..3), Charsets.US_ASCII))
        assertEquals("WAVE", String(wav.sliceArray(8..11), Charsets.US_ASCII))
        assertEquals("fmt ", String(wav.sliceArray(12..15), Charsets.US_ASCII))
        assertEquals("data", String(wav.sliceArray(36..39), Charsets.US_ASCII))
        assertTrue(wav[44] == 0x11.toByte())
    }
}
