package com.sema.app.speech

import android.content.Context
import android.media.AudioAttributes
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume

class AndroidOfflineTtsEngine(private val context: Context) : SpeechEngine {

    private val mutex = Mutex()
    @Volatile
    private var tts: TextToSpeech? = null
    @Volatile
    private var ready: Boolean = false
    @Volatile
    private var offlineAvailable: Boolean = false
    @Volatile
    private var statusMessage: String? = null

    override suspend fun warmup(): Boolean = withContext(Dispatchers.Main) {
        mutex.withLock {
            if (tts != null && ready) return@withLock offlineAvailable
            val deferred = CompletableDeferred<Boolean>()
            var engineRef: TextToSpeech? = null
            engineRef = TextToSpeech(context.applicationContext) { status ->
                val instance = engineRef
                if (status != TextToSpeech.SUCCESS || instance == null) {
                    ready = false
                    offlineAvailable = false
                    statusMessage = "Android TTS engine failed to initialize"
                    deferred.complete(false)
                    return@TextToSpeech
                }

                val offlineVoice = runCatching {
                    instance.voices?.firstOrNull { voice ->
                        voice.locale.language.equals("en", ignoreCase = true) &&
                            !voice.isNetworkConnectionRequired
                    }
                }.getOrNull()

                if (offlineVoice != null) {
                    instance.voice = offlineVoice
                    offlineAvailable = true
                    ready = true
                    statusMessage = "Offline English voice: ${offlineVoice.name}"
                    Log.i(TAG, statusMessage!!)
                    deferred.complete(true)
                } else {
                    val langRes = instance.setLanguage(Locale.US)
                    val available = langRes != TextToSpeech.LANG_MISSING_DATA &&
                        langRes != TextToSpeech.LANG_NOT_SUPPORTED
                    ready = available
                    offlineAvailable = available
                    statusMessage = if (available) {
                        "English offline TTS ready"
                    } else {
                        "Offline English voice data is not installed on this phone"
                    }
                    deferred.complete(available)
                }
            }
            tts = engineRef
            deferred.await()
        }
    }

    override fun isReady(): Boolean = ready && offlineAvailable

    fun statusDetail(): String? = statusMessage

    override suspend fun speak(
        text: String,
        speed: Float,
        volume: Float,
        overrideSilentMode: Boolean
    ): SpeechResult {
        if (!warmup()) {
            return SpeechResult(
                success = false,
                errorMessage = statusMessage ?: "Offline English TTS unavailable"
            )
        }
        val engine = tts ?: return SpeechResult(false, errorMessage = "TTS not initialized")
        val tStart = System.currentTimeMillis()

        return withTimeoutOrNull(SPEAK_TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                val utteranceId = UUID.randomUUID().toString()
                engine.setSpeechRate(speed.coerceIn(0.6f, 1.5f))
                engine.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(if (overrideSilentMode) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) {}
                    override fun onDone(id: String?) {
                        if (id == utteranceId && cont.isActive) {
                            cont.resume(SpeechResult(true, latencyMs = System.currentTimeMillis() - tStart))
                        }
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(id: String?) {
                        if (id == utteranceId && cont.isActive) {
                            cont.resume(SpeechResult(false, errorMessage = "Android TTS synthesis error"))
                        }
                    }
                })

                val params = Bundle().apply {
                    putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume.coerceIn(0.1f, 1.0f))
                    putString(TextToSpeech.Engine.KEY_FEATURE_NETWORK_SYNTHESIS, "false")
                }

                val queued = engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
                if (queued != TextToSpeech.SUCCESS && cont.isActive) {
                    cont.resume(SpeechResult(false, errorMessage = "Failed to queue offline English speech"))
                }

                cont.invokeOnCancellation {
                    runCatching { engine.stop() }
                }
            }
        } ?: SpeechResult(false, errorMessage = "Android TTS timed out")
    }

    override fun stop() {
        runCatching { tts?.stop() }
    }

    companion object {
        private const val TAG = "AndroidOfflineTts"
        private const val SPEAK_TIMEOUT_MS = 12_000L
    }
}
