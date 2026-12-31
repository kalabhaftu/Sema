package com.sema.app.speech

import com.sema.app.data.preferences.UserSettings
import com.sema.app.domain.model.AppLanguage
import com.sema.app.domain.model.ParsedTransaction
import com.sema.app.domain.speech.AmharicClipSequenceBuilder
import com.sema.app.domain.speech.AnnouncementGenerator
import com.sema.app.domain.speech.NameNormalizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class SpeechCoordinator(
    private val amharicEngine: AmharicClipEngine,
    private val englishEngine: AndroidOfflineTtsEngine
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
        settings: UserSettings
    ): SpeechResult {
        if (settings.language == AppLanguage.AMHARIC) {
            val spokenPayer = if (settings.speakPayerName) {
                NameNormalizer.normalizeForSpeech(
                    rawName = transaction.payerOrRecipient,
                    customPronunciations = settings.customPronunciations
                )
            } else {
                null
            }
            val hybridPlan = if (spokenPayer != null) {
                AmharicClipSequenceBuilder.buildHybridPlan(transaction, settings.verbosity)
            } else {
                null
            }

            return speakMutex.withLock {
                _isSpeaking.value = true
                _lastError.value = null
                try {
                    val result = if (hybridPlan != null && spokenPayer != null) {
                        val preRes = amharicEngine.speakClips(
                            clipIds = hybridPlan.prefixClips,
                            speed = settings.speechSpeed,
                            volume = settings.speechVolume,
                            overrideSilentMode = settings.overrideSilentMode
                        )
                        val nameRes = englishEngine.speak(
                            text = spokenPayer,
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
                        val totalLatency = preRes.latencyMs + nameRes.latencyMs + sufRes.latencyMs
                        SpeechResult(
                            success = preRes.success && sufRes.success,
                            latencyMs = totalLatency,
                            errorMessage = nameRes.errorMessage ?: preRes.errorMessage ?: sufRes.errorMessage
                        )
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
}
