package com.sema.app.speech

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.util.Log
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

class SherpaOnnxAmharicEngine(private val context: Context) : SpeechEngine {

    private val initMutex = Mutex()
    @Volatile
    private var offlineTts: OfflineTts? = null
    @Volatile
    private var activeAudioTrack: AudioTrack? = null
    @Volatile
    private var initError: String? = null

    override suspend fun warmup(): Boolean = withContext(Dispatchers.IO) {
        initMutex.withLock {
            if (offlineTts != null) return@withLock true
            try {
                val t0 = System.currentTimeMillis()
                val vits = OfflineTtsVitsModelConfig(
                    model = "tts/amh/model.onnx",
                    tokens = "tts/amh/tokens.txt",
                    noiseScale = 0.667f,
                    noiseScaleW = 0.8f,
                    lengthScale = 1.0f
                )
                val modelConfig = OfflineTtsModelConfig(
                    vits = vits,
                    numThreads = 2,
                    debug = false,
                    provider = "cpu"
                )
                val ttsConfig = OfflineTtsConfig(
                    model = modelConfig,
                    maxNumSentences = 1
                )
                offlineTts = OfflineTts(assetManager = context.assets, config = ttsConfig)
                initError = null
                Log.i(TAG, "SherpaOnnx Amharic TTS initialized in ${System.currentTimeMillis() - t0} ms")
                true
            } catch (t: Throwable) {
                initError = t.message ?: t.javaClass.simpleName
                Log.e(TAG, "Failed to init SherpaOnnx Amharic TTS", t)
                false
            }
        }
    }

    override fun isReady(): Boolean = offlineTts != null

    fun lastInitError(): String? = initError

    override suspend fun speak(
        text: String,
        speed: Float,
        volume: Float,
        overrideSilentMode: Boolean
    ): SpeechResult = withContext(Dispatchers.IO) {
        if (!warmup()) {
            return@withContext SpeechResult(
                success = false,
                errorMessage = initError ?: "Amharic offline voice model unavailable"
            )
        }
        val tts = offlineTts ?: return@withContext SpeechResult(false, errorMessage = "TTS not initialized")
        if (text.isBlank()) return@withContext SpeechResult(false, errorMessage = "Empty speech text")

        val tStart = System.currentTimeMillis()
        val audio = try {
            tts.generate(text = text, sid = 0, speed = speed.coerceIn(0.6f, 1.5f))
        } catch (t: Throwable) {
            Log.e(TAG, "SherpaOnnx synthesis failed", t)
            return@withContext SpeechResult(false, errorMessage = t.message ?: "Synthesis error")
        }
        val synthLatencyMs = System.currentTimeMillis() - tStart
        Log.i(TAG, "Synthesized ${audio.samples.size} samples @ ${audio.sampleRate}Hz in $synthLatencyMs ms")

        if (audio.samples.isEmpty()) {
            return@withContext SpeechResult(false, latencyMs = synthLatencyMs, errorMessage = "Generated 0 samples")
        }

        val pcm = FloatArrayToPcm16(audio.samples, volume.coerceIn(0.1f, 1.0f))
        playPcmBlocking(pcm, audio.sampleRate, overrideSilentMode)
        SpeechResult(success = true, latencyMs = synthLatencyMs)
    }

    private fun FloatArrayToPcm16(samples: FloatArray, gain: Float): ShortArray {
        val out = ShortArray(samples.size)
        for (i in samples.indices) {
            val scaled = (samples[i] * gain).coerceIn(-1.0f, 1.0f)
            out[i] = (scaled * 32767.0f).roundToInt().coerceIn(-32768, 32767).toShort()
        }
        return out
    }

    private fun playPcmBlocking(pcm: ShortArray, sampleRate: Int, overrideSilentMode: Boolean) {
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
            track.play()
            val expectedDurationMs = (pcm.size * 1000L) / sampleRate + 120L
            val deadline = System.currentTimeMillis() + expectedDurationMs
            while (System.currentTimeMillis() < deadline) {
                if (track.playState != AudioTrack.PLAYSTATE_PLAYING) break
                if (track.playbackHeadPosition >= pcm.size) break
                Thread.sleep(40L)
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
        private const val TAG = "SherpaAmharicEngine"
    }
}
