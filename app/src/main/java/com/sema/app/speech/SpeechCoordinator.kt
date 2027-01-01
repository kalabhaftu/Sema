package com.sema.app.speech

import android.content.Context
import android.media.AudioManager
import com.sema.app.data.preferences.UserSettings
import com.sema.app.domain.model.AppLanguage
import com.sema.app.domain.model.ParsedTransaction
import com.sema.app.domain.speech.AmharicClipSequenceBuilder
import com.sema.app.domain.speech.AmharicNameMatcher
import com.sema.app.domain.speech.AnnouncementGenerator
import com.sema.app.domain.speech.NameNormalizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class SpeechCoordinator(
    private val amharicEngine: AmharicClipEngine,
    private val englishEngine: AndroidOfflineTtsEngine,
    private val nameMatcher: AmharicNameMatcher,
    private val context: Context? = null
) {
    private val speakMutex = Mutex()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _lastLatencyMs = MutableStateFlow<Long?>(null)
    val lastLatencyMs: StateFlow<Long?> = _lastLatencyMs.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    suspend fun warmupLanguage(language: AppLanguage): Boolean {
        return when (language) {
            AppLanguage.AMHARIC -> amharicEngine.warmup()
            AppLanguage.ENGLISH -> englishEngine.warmup()
        }
    }

    suspend fun speakTransaction(
        transaction: ParsedTransaction,
        settings: UserSettings,
        repeatCount: Int = 1,
        repeatGapMs: Long = DEFAULT_REPEAT_GAP_MS
    ): SpeechResult = withTemporaryVolumeBoost(
        enabled = settings.autoBoostVolume,
        overrideSilentMode = settings.overrideSilentMode
    ) {
        val times = repeatCount.coerceIn(1, 3)
        var lastResult = SpeechResult(success = false, errorMessage = "Nothing to speak")
        for (attempt in 1..times) {
            lastResult = speakTransactionOnce(transaction, settings)
            if (!lastResult.success) break
            if (attempt < times) {
                kotlinx.coroutines.delay(repeatGapMs)
            }
        }
        lastResult
    }

    private suspend fun <T> withTemporaryVolumeBoost(
        enabled: Boolean,
        overrideSilentMode: Boolean,
        block: suspend () -> T
    ): T {
        val appContext = context
        if (!enabled || appContext == null) return block()

        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return block()
        val streamType = if (overrideSilentMode) AudioManager.STREAM_ALARM else AudioManager.STREAM_MUSIC
        var originalVolume: Int? = null
        try {
            val maxVol = audioManager.getStreamMaxVolume(streamType)
            if (maxVol > 0) {
                val currentVol = audioManager.getStreamVolume(streamType)
                val targetVol = min(maxVol, max(1, (maxVol * BOOST_TARGET_FRACTION).roundToInt()))
                if (currentVol < targetVol) {
                    val boosted = runCatching {
                        audioManager.setStreamVolume(streamType, targetVol, 0)
                    }.isSuccess
                    if (boosted) {
                        originalVolume = currentVol
                    }
                }
            }
            return block()
        } finally {
            if (originalVolume != null) {
                runCatching {
                    audioManager.setStreamVolume(streamType, originalVolume, 0)
                }
            }
        }
    }

    private suspend fun speakTransactionOnce(
        transaction: ParsedTransaction,
        settings: UserSettings
    ): SpeechResult {
        if (settings.language == AppLanguage.AMHARIC) {
            val normalizedPayer = if (settings.speakPayerName) {
                NameNormalizer.normalizeForSpeech(
                    rawName = transaction.payerOrRecipient,
                    customPronunciations = settings.customPronunciations
                )
            } else {
                null
            }
            val hybridPlan = if (normalizedPayer != null) {
                AmharicClipSequenceBuilder.buildHybridPlan(transaction, settings.verbosity)
            } else {
                null
            }
            val allowPhoneFallback = settings.speakPayerName && settings.usePhoneTtsForUnknownNames

            return speakMutex.withLock {
                _isSpeaking.value = true
                _lastError.value = null
                try {
                    val result = if (hybridPlan != null && normalizedPayer != null) {
                        val tokenMatches = nameMatcher.matchFullName(normalizedPayer)
                        val matchedCount = tokenMatches.count { it.clipId != null }
                        val allMatchedInPack = tokenMatches.isNotEmpty() && matchedCount == tokenMatches.size

                        android.util.Log.i(
                            "SpeechCoordinator",
                            "Name='$normalizedPayer' matches=${tokenMatches.map { "${it.rawToken}->${it.clipId}" }} fallback=$allowPhoneFallback"
                        )

                        if (allMatchedInPack || (matchedCount > 0 && !allowPhoneFallback)) {
                            // Seamless single AudioTrack stream — 100% Roger ElevenLabs voice!
                            val segments = buildList {
                                hybridPlan.prefixClips.forEach { add(AmharicClipEngine.AudioSegment.Wav(it)) }
                                tokenMatches.forEach { m ->
                                    m.clipId?.let { add(AmharicClipEngine.AudioSegment.NameOgg(it)) }
                                }
                                hybridPlan.suffixClips.forEach { add(AmharicClipEngine.AudioSegment.Wav(it)) }
                            }
                            amharicEngine.speakSegments(
                                segments = segments,
                                speed = settings.speechSpeed,
                                volume = settings.speechVolume,
                                overrideSilentMode = settings.overrideSilentMode
                            )
                        } else if (matchedCount > 0 && allowPhoneFallback) {
                            // Partial match + Android TTS fallback enabled for unmatched tokens only
                            var totalLatency = 0L
                            var lastErr: String? = null
                            val preRes = amharicEngine.speakClips(
                                clipIds = hybridPlan.prefixClips,
                                speed = settings.speechSpeed,
                                volume = settings.speechVolume,
                                overrideSilentMode = settings.overrideSilentMode
                            )
                            totalLatency += preRes.latencyMs
                            lastErr = preRes.errorMessage

                            for (tm in tokenMatches) {
                                val r = if (tm.clipId != null) {
                                    amharicEngine.speakSegments(
                                        segments = listOf(AmharicClipEngine.AudioSegment.NameOgg(tm.clipId)),
                                        speed = settings.speechSpeed,
                                        volume = settings.speechVolume,
                                        overrideSilentMode = settings.overrideSilentMode
                                    )
                                } else {
                                    englishEngine.speak(
                                        text = tm.rawToken,
                                        speed = settings.speechSpeed,
                                        volume = settings.speechVolume,
                                        overrideSilentMode = settings.overrideSilentMode
                                    )
                                }
                                totalLatency += r.latencyMs
                                if (r.errorMessage != null) lastErr = r.errorMessage
                            }

                            val sufRes = amharicEngine.speakClips(
                                clipIds = hybridPlan.suffixClips,
                                speed = settings.speechSpeed,
                                volume = settings.speechVolume,
                                overrideSilentMode = settings.overrideSilentMode
                            )
                            totalLatency += sufRes.latencyMs
                            if (sufRes.errorMessage != null) lastErr = sufRes.errorMessage
                            SpeechResult(
                                success = preRes.success && sufRes.success,
                                latencyMs = totalLatency,
                                errorMessage = lastErr
                            )
                        } else if (allowPhoneFallback) {
                            // No pack match & fallback ON: Android TTS for the full name
                            val preRes = amharicEngine.speakClips(
                                clipIds = hybridPlan.prefixClips,
                                speed = settings.speechSpeed,
                                volume = settings.speechVolume,
                                overrideSilentMode = settings.overrideSilentMode
                            )
                            val nameRes = englishEngine.speak(
                                text = normalizedPayer,
                                speed = settings.speechSpeed,
                                volume = settings.speechVolume,
                                overrideSilentMode = settings.overrideSilentMode
                            )
                            val sufRes = amharicEngine.speakClips(
                                clipIds = hybridPlan.suffixClips,
                                speed = settings.speechSpeed,
                                volume = settings.speechVolume,
                                overrideSilentMode = settings.overrideSilentMode
                            )
                            SpeechResult(
                                success = preRes.success && sufRes.success,
                                latencyMs = preRes.latencyMs + nameRes.latencyMs + sufRes.latencyMs,
                                errorMessage = nameRes.errorMessage ?: preRes.errorMessage ?: sufRes.errorMessage
                            )
                        } else {
                            // No pack match & fallback OFF: pure fast clips without name
                            val clipIds = AmharicClipSequenceBuilder.build(
                                transaction = transaction,
                                verbosity = settings.verbosity
                            )
                            amharicEngine.speakClips(
                                clipIds = clipIds,
                                speed = settings.speechSpeed,
                                volume = settings.speechVolume,
                                overrideSilentMode = settings.overrideSilentMode
                            )
                        }
                    } else {
                        val clipIds = AmharicClipSequenceBuilder.build(
                            transaction = transaction,
                            verbosity = settings.verbosity
                        )
                        amharicEngine.speakClips(
                            clipIds = clipIds,
                            speed = settings.speechSpeed,
                            volume = settings.speechVolume,
                            overrideSilentMode = settings.overrideSilentMode
                        )
                    }
                    if (result.success) {
                        _lastLatencyMs.value = result.latencyMs
                    } else {
                        _lastError.value = result.errorMessage
                    }
                    result
                } finally {
                    _isSpeaking.value = false
                }
            }
        }

        val generated = AnnouncementGenerator.generate(
            transaction = transaction,
            language = settings.language,
            verbosity = settings.verbosity,
            customPronunciations = settings.customPronunciations
        )
        return speakRaw(
            language = generated.language,
            speechText = generated.speechText,
            speed = settings.speechSpeed,
            volume = settings.speechVolume,
            overrideSilent = settings.overrideSilentMode
        )
    }

    suspend fun speakRaw(
        language: AppLanguage,
        speechText: String,
        speed: Float,
        volume: Float,
        overrideSilent: Boolean
    ): SpeechResult = speakMutex.withLock {
        _isSpeaking.value = true
        _lastError.value = null
        try {
            val engine = when (language) {
                AppLanguage.AMHARIC -> amharicEngine
                AppLanguage.ENGLISH -> englishEngine
            }
            val result = engine.speak(
                text = speechText,
                speed = speed,
                volume = volume,
                overrideSilentMode = overrideSilent
            )
            if (result.success) {
                _lastLatencyMs.value = result.latencyMs
            } else {
                _lastError.value = result.errorMessage
            }
            result
        } finally {
            _isSpeaking.value = false
        }
    }

    fun stopAll() {
        amharicEngine.stop()
        englishEngine.stop()
        _isSpeaking.value = false
    }

    companion object {
        const val DEFAULT_REPEAT_GAP_MS = 700L
        const val BOOST_TARGET_FRACTION = 0.85f
    }
}
