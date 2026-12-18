package com.paisen.koe.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat as AndroidAudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import com.paisen.koe.domain.model.AudioFormat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Output produced when a dictation recording finishes. */
sealed interface AudioCaptureResult {
    data class Recorded(
        val bytes: ByteArray,
        val fileName: String,
        val mimeType: String,
        val durationMs: Long,
    ) : AudioCaptureResult

    data object TooShort : AudioCaptureResult
    data class Failed(val message: String) : AudioCaptureResult
}

/** Captures 16 kHz mono 16-bit PCM voice audio and computes live RMS amplitude. */
class AudioCaptureManager(private val context: Context) {
    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    private val _elapsedMs = MutableStateFlow(0L)
    val elapsedMs: StateFlow<Long> = _elapsedMs.asStateFlow()

    private var recordJob: Job? = null
    private var audioRecord: AudioRecord? = null
    private var pcmBuffer = ByteArrayOutputStream()
    private var startedAtMs: Long = 0L

    /** Starts capturing microphone PCM audio into an in-memory buffer. */
    fun start(scope: CoroutineScope): Result<Unit> {
        if (recordJob?.isActive == true) {
            return Result.success(Unit)
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            return Result.failure(SecurityException("Microphone permission required"))
        }

        val recorder = buildAudioRecord()
            ?: return Result.failure(IllegalStateException("Microphone initialization failed"))

        pcmBuffer = ByteArrayOutputStream(32_000)
        startedAtMs = System.currentTimeMillis()
        _amplitude.value = 0f
        _elapsedMs.value = 0L
        audioRecord = recorder
        recorder.startRecording()

        recordJob = scope.launch(Dispatchers.IO) { readLoop(recorder) }
        return Result.success(Unit)
    }

    /** Stops recording, enforces the 350 ms tap guard, and encodes to WAV or M4A. */
    suspend fun stopAndEncode(format: AudioFormat): AudioCaptureResult {
        val elapsed = System.currentTimeMillis() - startedAtMs
        stopInternal()
        if (elapsed < MIN_CAPTURE_MS) {
            return AudioCaptureResult.TooShort
        }

        val rawPcm = synchronized(pcmBuffer) { pcmBuffer.toByteArray() }
        if (rawPcm.isEmpty()) {
            return AudioCaptureResult.Failed("No audio captured")
        }

        return withContext(Dispatchers.IO) { encodeBytes(rawPcm, format, elapsed) }
    }

    /** Discards the active recording immediately without encoding. */
    fun cancel() {
        stopInternal()
        synchronized(pcmBuffer) { pcmBuffer.reset() }
    }

    private fun buildAudioRecord(): AudioRecord? {
        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return null
        }
        val minBufferSize = AudioRecord.getMinBufferSize(
            WavEncoder.SAMPLE_RATE_HZ,
            AndroidAudioFormat.CHANNEL_IN_MONO,
            AndroidAudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBufferSize <= 0) return null
        val recorder = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            WavEncoder.SAMPLE_RATE_HZ,
            AndroidAudioFormat.CHANNEL_IN_MONO,
            AndroidAudioFormat.ENCODING_PCM_16BIT,
            maxOf(minBufferSize * 2, 4096),
        )
        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return null
        }
        return recorder
    }

    private fun readLoop(recorder: AudioRecord) {
        val shortChunk = ShortArray(1024)
        val byteChunk = ByteArray(shortChunk.size * 2)
        while (recordJob?.isActive == true) {
            val readCount = recorder.read(shortChunk, 0, shortChunk.size)
            if (readCount > 0) {
                _amplitude.value = RmsCalculator.computeNormalized(shortChunk, readCount)
                _elapsedMs.value = System.currentTimeMillis() - startedAtMs
                ByteBuffer.wrap(byteChunk)
                    .order(ByteOrder.LITTLE_ENDIAN)
                    .asShortBuffer()
                    .put(shortChunk, 0, readCount)
                synchronized(pcmBuffer) {
                    pcmBuffer.write(byteChunk, 0, readCount * 2)
                }
            }
        }
    }

    private fun encodeBytes(rawPcm: ByteArray, format: AudioFormat, elapsed: Long): AudioCaptureResult {
        if (format == AudioFormat.M4A) {
            val m4a = M4aEncoder.encode(rawPcm, context.cacheDir)
            if (m4a != null) {
                return AudioCaptureResult.Recorded(
                    bytes = m4a,
                    fileName = "dictation.m4a",
                    mimeType = AudioFormat.M4A.mimeType,
                    durationMs = elapsed,
                )
            }
        }
        val wav = WavEncoder.encode(rawPcm)
        return AudioCaptureResult.Recorded(
            bytes = wav,
            fileName = "dictation.wav",
            mimeType = AudioFormat.WAV.mimeType,
            durationMs = elapsed,
        )
    }

    private fun stopInternal() {
        recordJob?.cancel()
        recordJob = null
        val recorder = audioRecord
        audioRecord = null
        if (recorder != null) {
            runCatching { recorder.stop() }
            runCatching { recorder.release() }
        }
        _amplitude.value = 0f
        _elapsedMs.value = 0L
    }

    companion object {
        const val MIN_CAPTURE_MS = 350L
    }
}
