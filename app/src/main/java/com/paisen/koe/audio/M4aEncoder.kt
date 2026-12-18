package com.paisen.koe.audio

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File

/** Encodes raw 16 kHz mono 16-bit PCM bytes into an M4A (AAC-LC) container. */
object M4aEncoder {
    private const val BIT_RATE = 48_000
    private const val TIMEOUT_US = 10_000L

    /** Attempts AAC/M4A encoding into a temporary cache file and returns encoded bytes. */
    fun encode(pcmBytes: ByteArray, cacheDir: File): ByteArray? {
        if (pcmBytes.isEmpty()) return null
        val tempFile = File.createTempFile("koe_rec_", ".m4a", cacheDir)
        var codec: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false

        return try {
            val format = MediaFormat.createAudioFormat(
                MediaFormat.MIMETYPE_AUDIO_AAC,
                WavEncoder.SAMPLE_RATE_HZ,
                WavEncoder.CHANNELS,
            ).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, BIT_RATE)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
            }

            codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
                configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                start()
            }
            muxer = MediaMuxer(tempFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxerStarted = pumpPcmThroughCodec(codec, muxer, pcmBytes)
            if (muxerStarted) {
                muxer.stop()
                tempFile.readBytes().takeIf { it.isNotEmpty() }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            if (muxerStarted) runCatching { muxer?.release() }
            tempFile.delete()
        }
    }

    private fun pumpPcmThroughCodec(
        codec: MediaCodec,
        muxer: MediaMuxer,
        pcmBytes: ByteArray,
    ): Boolean {
        val state = CodecPumpState()
        val bufferInfo = MediaCodec.BufferInfo()
        while (!state.outputDone) {
            if (!state.inputDone) feedNextInput(codec, pcmBytes, state)
            drainNextOutput(codec, muxer, bufferInfo, state)
        }
        return state.muxerStarted
    }

    private fun feedNextInput(codec: MediaCodec, pcmBytes: ByteArray, state: CodecPumpState) {
        val inputIndex = codec.dequeueInputBuffer(TIMEOUT_US)
        if (inputIndex < 0) return
        val inputBuffer = codec.getInputBuffer(inputIndex)
        if (inputBuffer != null && state.inputOffset < pcmBytes.size) {
            inputBuffer.clear()
            val chunkSize = minOf(inputBuffer.remaining(), pcmBytes.size - state.inputOffset)
            inputBuffer.put(pcmBytes, state.inputOffset, chunkSize)
            codec.queueInputBuffer(inputIndex, 0, chunkSize, state.ptsUs, 0)
            state.ptsUs += ((chunkSize / 2) * 1_000_000L) / WavEncoder.SAMPLE_RATE_HZ
            state.inputOffset += chunkSize
        } else {
            codec.queueInputBuffer(inputIndex, 0, 0, state.ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            state.inputDone = true
        }
    }

    private fun drainNextOutput(
        codec: MediaCodec,
        muxer: MediaMuxer,
        bufferInfo: MediaCodec.BufferInfo,
        state: CodecPumpState,
    ) {
        val outputIndex = codec.dequeueOutputBuffer(bufferInfo, TIMEOUT_US)
        if (outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
            state.trackIndex = muxer.addTrack(codec.outputFormat)
            muxer.start()
            state.muxerStarted = true
            return
        }
        if (outputIndex < 0) return
        val encoded = codec.getOutputBuffer(outputIndex)
        val isConfig = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
        if (encoded != null && bufferInfo.size > 0 && !isConfig && state.muxerStarted) {
            encoded.position(bufferInfo.offset)
            encoded.limit(bufferInfo.offset + bufferInfo.size)
            muxer.writeSampleData(state.trackIndex, encoded, bufferInfo)
        }
        codec.releaseOutputBuffer(outputIndex, false)
        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
            state.outputDone = true
        }
    }

    private class CodecPumpState {
        var inputOffset = 0
        var inputDone = false
        var outputDone = false
        var muxerStarted = false
        var trackIndex = -1
        var ptsUs = 0L
    }
}
