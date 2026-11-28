package com.minimal.tvremote.voice

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.util.Log
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.NoiseSuppressor
import com.minimal.tvremote.net.RemoteClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.sqrt

sealed interface VoiceResult {
    data object Sent : VoiceResult
    /** The TV didn't open a voice session; it has opened its search screen instead. */
    data object Unsupported : VoiceResult
    data object MicUnavailable : VoiceResult
}

/**
 * Records from the phone mic and streams it to the TV. Recording starts at
 * once so the first words aren't lost while the TV opens its voice session.
 */
class VoiceSession(
    private val remote: RemoteClient,
    /** Debug builds save the last clip here so it can be checked. */
    private val dumpTo: java.io.File? = null,
    private val onLevel: (Float) -> Unit,
) {
    private val recorded = ByteArrayOutputStream()

    private val stopRequested = AtomicBoolean(false)

    fun stop() = stopRequested.set(true)

    @SuppressLint("MissingPermission") // The UI asks for RECORD_AUDIO before starting.
    suspend fun run(): VoiceResult = withContext(Dispatchers.IO) {
        val minBuffer = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (minBuffer <= 0) return@withContext VoiceResult.MicUnavailable
        val recorder = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minBuffer, READ_BYTES * 4),
            )
        }.getOrNull()
        if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder?.release()
            return@withContext VoiceResult.MicUnavailable
        }

        // Clean up the raw recognition mic: suppress background noise where the phone supports it.
        val suppressor = if (NoiseSuppressor.isAvailable()) {
            runCatching { NoiseSuppressor.create(recorder.audioSessionId)?.apply { enabled = true } }.getOrNull()
        } else null

        val session = async { remote.startVoice() }
        val pending = ByteArrayOutputStream()
        var sessionId: Int? = null
        val started = System.currentTimeMillis()
        val read = ByteArray(READ_BYTES)
        try {
            recorder.startRecording()
            while (isActive && !stopRequested.get() && System.currentTimeMillis() - started < MAX_MS) {
                val n = recorder.read(read, 0, read.size)
                if (n <= 0) continue
                applyGain(read, n)
                pending.write(read, 0, n)
                if (dumpTo != null) recorded.write(read, 0, n)
                onLevel(levelOf(read, n))

                if (sessionId == null && session.isCompleted) {
                    sessionId = session.await() ?: return@withContext VoiceResult.Unsupported
                }
                if (sessionId != null) flush(sessionId, pending, final = false)
            }
            onLevel(0f)
            val id = sessionId ?: session.await() ?: return@withContext VoiceResult.Unsupported
            flush(id, pending, final = true)
            Log.i("TvRemote", "Voice sent ${sentBytes} bytes (~${sentBytes / 16} ms)")
            remote.endVoice(id)
            VoiceResult.Sent
        } finally {
            session.cancel()
            runCatching { recorder.stop() }
            suppressor?.release()
            recorder.release()
            onLevel(0f)
            dumpTo?.let { runCatching { writeWav(it, recorded.toByteArray()) } }
        }
    }

    /** Sends buffered audio in TV-friendly chunk sizes; pads the last one with silence. */
    private var sentBytes = 0

    private fun flush(sessionId: Int, pending: ByteArrayOutputStream, final: Boolean) {
        var data = pending.toByteArray()
        while (data.size >= MIN_CHUNK) {
            val size = minOf(data.size, MAX_CHUNK)
            remote.sendVoice(sessionId, data.copyOfRange(0, size))
            sentBytes += size
            data = data.copyOfRange(size, data.size)
        }
        pending.reset()
        if (final && data.isNotEmpty()) {
            remote.sendVoice(sessionId, data.copyOf(MIN_CHUNK))
            sentBytes += MIN_CHUNK
        } else {
            pending.write(data)
        }
    }

    private fun writeWav(file: java.io.File, pcm: ByteArray) {
        val header = java.nio.ByteBuffer.allocate(44).order(java.nio.ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray()); putInt(36 + pcm.size); put("WAVE".toByteArray())
            put("fmt ".toByteArray()); putInt(16); putShort(1); putShort(1)
            putInt(SAMPLE_RATE); putInt(SAMPLE_RATE * 2); putShort(2); putShort(16)
            put("data".toByteArray()); putInt(pcm.size)
        }.array()
        file.writeBytes(header + pcm)
    }

    private var gain = 1f

    /**
     * Automatic gain: phone mics held at arm's length record speech far quieter
     * than a remote's mic, so the TV's speech detector may ignore it. Boost the
     * signal towards a healthy level, adapting quickly down and slowly up.
     */
    private fun applyGain(buffer: ByteArray, length: Int) {
        var peak = 1
        var i = 0
        while (i + 1 < length) {
            val s = ((buffer[i].toInt() and 0xFF) or (buffer[i + 1].toInt() shl 8)).toShort().toInt()
            if (kotlin.math.abs(s) > peak) peak = kotlin.math.abs(s)
            i += 2
        }
        val wanted = (TARGET_PEAK / peak).coerceIn(1f, MAX_GAIN)
        gain = if (wanted < gain) wanted else gain + (wanted - gain) * 0.15f
        i = 0
        while (i + 1 < length) {
            val s = ((buffer[i].toInt() and 0xFF) or (buffer[i + 1].toInt() shl 8)).toShort().toInt()
            val v = (s * gain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            buffer[i] = (v and 0xFF).toByte()
            buffer[i + 1] = ((v shr 8) and 0xFF).toByte()
            i += 2
        }
    }

    /** Rough loudness 0..1 for the waveform animation. */
    private fun levelOf(buffer: ByteArray, length: Int): Float {
        var sum = 0.0
        var count = 0
        var i = 0
        while (i + 1 < length) {
            val sample = (buffer[i].toInt() and 0xFF) or (buffer[i + 1].toInt() shl 8)
            sum += sample.toDouble() * sample
            count++
            i += 2
        }
        if (count == 0) return 0f
        val rms = sqrt(sum / count)
        return (rms / 6000.0).toFloat().coerceIn(0f, 1f)
    }

    private companion object {
        const val SAMPLE_RATE = 8_000
        const val READ_BYTES = 1_600 // 100 ms of audio
        const val MIN_CHUNK = 8 * 1024
        const val MAX_CHUNK = 20 * 1024
        const val MAX_MS = 12_000L
        const val TARGET_PEAK = 22_000f
        const val MAX_GAIN = 6f
    }
}
