package com.sema.app.speech

interface SpeechEngine {
    suspend fun warmup(): Boolean
    fun isReady(): Boolean
    suspend fun speak(
        text: String,
        speed: Float,
        volume: Float,
        overrideSilentMode: Boolean
    ): SpeechResult
    fun stop()
}

data class SpeechResult(
    val success: Boolean,
    val latencyMs: Long = 0L,
    val errorMessage: String? = null
)
