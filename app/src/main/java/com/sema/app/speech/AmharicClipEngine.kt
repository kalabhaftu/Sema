package com.sema.app.speech

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.PlaybackParams
import android.os.Build
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

/**
 * Offline Amharic speech engine that concatenates pre-recorded mono 22.05 kHz 16-bit PCM WAV
 * clips from `assets/audio/am/` directly into a single gapless [AudioTrack] buffer.
 */
class AmharicClipEngine(private val context: Context) : SpeechEngine {

    private val clipCache = mutableMapOf<String, ShortArray>()
    private var sampleRate: Int = DEFAULT_SAMPLE_RATE

    @Volatile
    private var activeAudioTrack: AudioTrack? = null

    @Volatile
    private var ready: Boolean = false

    override suspend fun warmup(): Boolean = withContext(Dispatchers.IO) {
        if (ready) return@withContext true
        try {
            val files = context.assets.list(ASSET_DIR).orEmpty()
            for (name in files) {
                if (!name.endsWith(".wav", ignoreCase = true)) continue
                val id = name.removeSuffix(".wav")
                loadClip(id)
            }
            ready = clipCache.isNotEmpty()
            Log.i(TAG, "Loaded ${clipCache.size} Amharic audio clips @ $sampleRate Hz")
            ready
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to load Amharic audio clips", t)
            false
        }
    }

    override fun isReady(): Boolean = ready

    suspend fun speakClips(
        clipIds: List<String>,
        speed: Float,
        volume: Float,
        overrideSilentMode: Boolean
    ): SpeechResult = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()
        if (clipIds.isEmpty()) {
            return@withContext SpeechResult(
                success = false,
                errorMessage = "No audio clips to play"
            )
        }

        val arrays = mutableListOf<ShortArray>()
        var totalSamples = 0
        for (id in clipIds) {
            val pcm = loadClip(id)
            if (pcm == null) {
                Log.w(TAG, "Missing Amharic audio clip: $id.wav")
                continue
            }
            arrays += pcm
            totalSamples += pcm.size
        }

        if (arrays.isEmpty() || totalSamples == 0) {
            return@withContext SpeechResult(
                success = false,
                errorMessage = "Could not load any matching Amharic audio clips"
            )
        }

        val gain = volume.coerceIn(0.05f, 1.5f)
        val merged = ShortArray(totalSamples)
        var offset = 0
        for (pcm in arrays) {
            if (gain == 1.0f) {
                pcm.copyInto(merged, destinationOffset = offset)
            } else {
                for (i in pcm.indices) {
                    merged[offset + i] = (pcm[i] * gain).roundToInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        .toShort()
                }
            }
            offset += pcm.size
        }

        val latencyMs = System.currentTimeMillis() - startMs
        Log.i(TAG, "Prepared ${arrays.size} clips ($totalSamples samples) in ${latencyMs} ms")
        playPcmBlocking(
            pcm = merged,
            sampleRate = sampleRate,
            speed = speed.coerceIn(0.6f, 1.8f),
            overrideSilentMode = overrideSilentMode
        )
        SpeechResult(success = true, latencyMs = latencyMs)
    }

    override suspend fun speak(
        text: String,
        speed: Float,
        volume: Float,
        overrideSilentMode: Boolean
    ): SpeechResult {
        // Fallback generic alert when invoked with raw text rather than structured clip IDs.
        return speakClips(
            clipIds = listOf("tx_generic"),
            speed = speed,
            volume = volume,
            overrideSilentMode = overrideSilentMode
        )
    }

    private fun loadClip(clipId: String): ShortArray? {
        synchronized(clipCache) {
            clipCache[clipId]?.let { return it }
        }
        return runCatching {
            val bytes = context.assets.open("$ASSET_DIR/$clipId.wav").use { it.readBytes() }
            val parsed = parseWavPcm16(bytes) ?: return null
            sampleRate = parsed.sampleRate
            synchronized(clipCache) {
                clipCache[clipId] = parsed.samples
            }
            parsed.samples
        }.onFailure {
            Log.e(TAG, "Error loading clip $clipId", it)
        }.getOrNull()
    }

    private data class WavPcm(val sampleRate: Int, val samples: ShortArray)

    private fun parseWavPcm16(bytes: ByteArray): WavPcm? {
        if (bytes.size < 44) return null
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        if (buf.getInt(0) != 0x46464952) return null // "RIFF"
        if (buf.getInt(8) != 0x45564157) return null // "WAVE"

        var pos = 12
        var sr = DEFAULT_SAMPLE_RATE
        while (pos + 8 <= bytes.size) {
            val chunkId = buf.getInt(pos)
            val chunkSize = buf.getInt(pos + 4)
            val dataStart = pos + 8
            if (chunkSize < 0 || dataStart + chunkSize > bytes.size) break

            when (chunkId) {
                0x20746d66 -> { // "fmt "
                    if (chunkSize >= 16) {
                        sr = buf.getInt(dataStart + 4)
                    }
                }
                0x61746164 -> { // "data"
                    val sampleCount = chunkSize / 2
                    val samples = ShortArray(sampleCount)
                    var i = 0
                    var p = dataStart
                    while (i < sampleCount) {
                        samples[i] = buf.getShort(p)
                        i++
                        p += 2
                    }
                    return WavPcm(sampleRate = sr, samples = samples)
                }
            }
            pos = dataStart + chunkSize + (chunkSize and 1)
        }
        return null
    }

    private fun playPcmBlocking(
        pcm: ShortArray,
        sampleRate: Int,
        speed: Float,
        overrideSilentMode: Boolean
    ) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val usage = if (overrideSilentMode) {
            AudioAttributes.USAGE_ALARM
        } else {
            AudioAttributes.USAGE_MEDIA
        }
        val attrs = AudioAttributes.Builder()
            .setUsage(usage)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

        val focusReq = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attrs)
                .build()
                .also { audioManager.requestAudioFocus(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                null,
                if (overrideSilentMode) AudioManager.STREAM_ALARM else AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
            )
            null
        }

        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(pcm.size * 2)

        val track = AudioTrack.Builder()
            .setAudioAttributes(attrs)
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        activeAudioTrack = track
        try {
            track.write(pcm, 0, pcm.size)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && speed != 1.0f) {
                runCatching {
                    track.playbackParams = PlaybackParams().setSpeed(speed)
                }
            }
            track.play()
            val expectedDurationMs = ((pcm.size * 1000L) / (sampleRate * speed)).toLong() + 180L
            val deadline = System.currentTimeMillis() + expectedDurationMs
            while (System.currentTimeMillis() < deadline) {
                if (track.playState != AudioTrack.PLAYSTATE_PLAYING) break
                if (track.playbackHeadPosition >= pcm.size) break
                Thread.sleep(25L)
            }
        } catch (_: InterruptedException) {
            // Stopped cleanly
        } finally {
            activeAudioTrack = null
            runCatching {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop()
                track.release()
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && focusReq != null) {
                audioManager.abandonAudioFocusRequest(focusReq)
            } else {
                @Suppress("DEPRECATION")
                audioManager.abandonAudioFocus(null)
            }
        }
    }

    override fun stop() {
        runCatching {
            activeAudioTrack?.let {
                if (it.playState == AudioTrack.PLAYSTATE_PLAYING) it.stop()
                it.release()
            }
        }
        activeAudioTrack = null
    }

    companion object {
        private const val TAG = "AmharicClipEngine"
        private const val ASSET_DIR = "audio/am"
        private const val DEFAULT_SAMPLE_RATE = 22050
    }
}
