package com.sema.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.sema.app.domain.model.AppLanguage
import com.sema.app.domain.model.AppThemeMode
import com.sema.app.domain.model.AppThemeStyle
import com.sema.app.domain.model.BankId
import com.sema.app.domain.model.SupportedBanks
import com.sema.app.domain.model.TransactionType
import com.sema.app.domain.model.VerbosityLevel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.semaDataStore: DataStore<Preferences> by preferencesDataStore(name = "sema_settings")

data class UserSettings(
    val onboardingCompleted: Boolean = false,
    val monitoringEnabled: Boolean = true,
    val language: AppLanguage = AppLanguage.AMHARIC,
    val uiLanguage: AppLanguage = AppLanguage.AMHARIC,
    val themeStyle: AppThemeStyle = AppThemeStyle.EMERALD,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val lastTab: String = "HOME",
    val enabledBankIds: Set<BankId> = SupportedBanks.all.map { it.id }.toSet(),
    val customSendersByBank: Map<BankId, Set<String>> = emptyMap(),
    val globalCustomSenders: Set<String> = emptySet(),
    val enabledTransactionTypes: Set<TransactionType> = setOf(TransactionType.DEPOSIT),
    val speechSpeed: Float = 1.0f,
    val speechVolume: Float = 1.0f,
    val overrideSilentMode: Boolean = true,
    val autoBoostVolume: Boolean = true,
    val speakPayerName: Boolean = true,
    val usePhoneTtsForUnknownNames: Boolean = false,
    val repeatCount: Int = 2,
    val verbosity: VerbosityLevel = VerbosityLevel.STANDARD,
    val customPronunciations: Map<String, String> = emptyMap()
)

class UserPreferencesRepository(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val MONITORING_ENABLED = booleanPreferencesKey("monitoring_enabled")
        val LANGUAGE = stringPreferencesKey("language")
        val UI_LANGUAGE = stringPreferencesKey("ui_language")
        val THEME_STYLE = stringPreferencesKey("theme_style")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LAST_TAB = stringPreferencesKey("last_tab")
        val ENABLED_BANKS = stringSetPreferencesKey("enabled_banks")
        val CUSTOM_SENDERS_BY_BANK = stringPreferencesKey("custom_senders_by_bank")
        val GLOBAL_CUSTOM_SENDERS = stringSetPreferencesKey("global_custom_senders")
        val ENABLED_TX_TYPES = stringSetPreferencesKey("enabled_tx_types")
        val SPEECH_SPEED = floatPreferencesKey("speech_speed")
        val SPEECH_VOLUME = floatPreferencesKey("speech_volume")
        val OVERRIDE_SILENT = booleanPreferencesKey("override_silent_mode")
        val AUTO_BOOST_VOLUME = booleanPreferencesKey("auto_boost_volume")
        val SPEAK_PAYER_NAME = booleanPreferencesKey("speak_payer_name")
        val USE_PHONE_TTS_UNKNOWN_NAMES = booleanPreferencesKey("use_phone_tts_unknown_names")
        val REPEAT_COUNT = androidx.datastore.preferences.core.intPreferencesKey("repeat_count")
        val VERBOSITY = stringPreferencesKey("verbosity")
        val CUSTOM_PRONUNCIATIONS = stringPreferencesKey("custom_pronunciations")
    }

    val settingsFlow: Flow<UserSettings> = context.semaDataStore.data.map { prefs ->
        val lang = prefs[Keys.LANGUAGE]?.let { code ->
            AppLanguage.entries.firstOrNull { it.code == code }
        } ?: AppLanguage.AMHARIC

        val uiLang = prefs[Keys.UI_LANGUAGE]?.let { code ->
            AppLanguage.entries.firstOrNull { it.code == code }
        } ?: lang

        val themeStyle = prefs[Keys.THEME_STYLE]?.let { name ->
            AppThemeStyle.entries.firstOrNull { it.name == name }
        } ?: AppThemeStyle.EMERALD

        val themeMode = prefs[Keys.THEME_MODE]?.let { name ->
            AppThemeMode.entries.firstOrNull { it.name == name }
        } ?: AppThemeMode.SYSTEM

        val lastTab = prefs[Keys.LAST_TAB] ?: "HOME"

        val banks = prefs[Keys.ENABLED_BANKS]?.mapNotNull { BankId.fromId(it) }?.toSet()
            ?: SupportedBanks.all.map { it.id }.toSet()

        val txTypes = prefs[Keys.ENABLED_TX_TYPES]?.mapNotNull { name ->
            TransactionType.entries.firstOrNull { it.name == name }
        }?.toSet() ?: setOf(TransactionType.DEPOSIT)

        val verbosity = prefs[Keys.VERBOSITY]?.let { v ->
            VerbosityLevel.entries.firstOrNull { it.name == v }
        } ?: VerbosityLevel.STANDARD

        val customByBank: Map<BankId, Set<String>> = prefs[Keys.CUSTOM_SENDERS_BY_BANK]?.let { raw ->
            runCatching {
                json.decodeFromString<Map<String, List<String>>>(raw)
                    .mapNotNull { (k, v) -> BankId.fromId(k)?.let { it to v.toSet() } }
                    .toMap()
            }.getOrNull()
        } ?: emptyMap()

        val pronunciations: Map<String, String> = prefs[Keys.CUSTOM_PRONUNCIATIONS]?.let { raw ->
            runCatching { json.decodeFromString<Map<String, String>>(raw) }.getOrNull()
        } ?: emptyMap()

        UserSettings(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            monitoringEnabled = prefs[Keys.MONITORING_ENABLED] ?: true,
            language = lang,
            uiLanguage = uiLang,
            themeStyle = themeStyle,
            themeMode = themeMode,
            lastTab = lastTab,
            enabledBankIds = banks,
            customSendersByBank = customByBank,
            globalCustomSenders = prefs[Keys.GLOBAL_CUSTOM_SENDERS] ?: emptySet(),
            enabledTransactionTypes = txTypes,
            speechSpeed = (prefs[Keys.SPEECH_SPEED] ?: 1.0f).coerceIn(0.6f, 1.5f),
            speechVolume = (prefs[Keys.SPEECH_VOLUME] ?: 1.0f).coerceIn(0.1f, 1.0f),
            overrideSilentMode = prefs[Keys.OVERRIDE_SILENT] ?: true,
            autoBoostVolume = prefs[Keys.AUTO_BOOST_VOLUME] ?: true,
            speakPayerName = prefs[Keys.SPEAK_PAYER_NAME] ?: true,
            usePhoneTtsForUnknownNames = prefs[Keys.USE_PHONE_TTS_UNKNOWN_NAMES] ?: false,
            repeatCount = (prefs[Keys.REPEAT_COUNT] ?: 2).coerceIn(1, 3),
            verbosity = verbosity,
            customPronunciations = pronunciations
        )
    }

    suspend fun snapshot(): UserSettings = settingsFlow.first()

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.semaDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setMonitoringEnabled(enabled: Boolean) {
        context.semaDataStore.edit { it[Keys.MONITORING_ENABLED] = enabled }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.semaDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setUiLanguage(language: AppLanguage) {
        context.semaDataStore.edit { it[Keys.UI_LANGUAGE] = language.code }
    }

    suspend fun setThemeStyle(style: AppThemeStyle) {
        context.semaDataStore.edit { it[Keys.THEME_STYLE] = style.name }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.semaDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setLastTab(tab: String) {
        context.semaDataStore.edit { it[Keys.LAST_TAB] = tab }
    }

    suspend fun setBankEnabled(bankId: BankId, enabled: Boolean) {
        context.semaDataStore.edit { prefs ->
            val current = prefs[Keys.ENABLED_BANKS]?.toMutableSet()
                ?: SupportedBanks.all.map { it.id.id }.toMutableSet()
            if (enabled) current.add(bankId.id) else current.remove(bankId.id)
            prefs[Keys.ENABLED_BANKS] = current
        }
    }

    suspend fun setEnabledBanks(bankIds: Set<BankId>) {
        context.semaDataStore.edit { prefs ->
            prefs[Keys.ENABLED_BANKS] = bankIds.map { it.id }.toSet()
        }
    }

    suspend fun addCustomSenderForBank(bankId: BankId, sender: String) {
        val clean = sender.trim()
        if (clean.isEmpty()) return
        context.semaDataStore.edit { prefs ->
            val current = prefs[Keys.CUSTOM_SENDERS_BY_BANK]?.let {
                runCatching { json.decodeFromString<Map<String, List<String>>>(it) }.getOrNull()
            }?.toMutableMap() ?: mutableMapOf()
            val list = current[bankId.id].orEmpty().toMutableSet()
            list.add(clean)
            current[bankId.id] = list.toList()
            prefs[Keys.CUSTOM_SENDERS_BY_BANK] = json.encodeToString(current)
        }
    }

    suspend fun removeCustomSenderForBank(bankId: BankId, sender: String) {
        context.semaDataStore.edit { prefs ->
            val current = prefs[Keys.CUSTOM_SENDERS_BY_BANK]?.let {
                runCatching { json.decodeFromString<Map<String, List<String>>>(it) }.getOrNull()
            }?.toMutableMap() ?: return@edit
            val list = current[bankId.id].orEmpty().toMutableSet()
            list.remove(sender)
            current[bankId.id] = list.toList()
            prefs[Keys.CUSTOM_SENDERS_BY_BANK] = json.encodeToString(current)
        }
    }

    suspend fun addGlobalCustomSender(sender: String) {
        val clean = sender.trim()
        if (clean.isEmpty()) return
        context.semaDataStore.edit { prefs ->
            val current = prefs[Keys.GLOBAL_CUSTOM_SENDERS]?.toMutableSet() ?: mutableSetOf()
            current.add(clean)
            prefs[Keys.GLOBAL_CUSTOM_SENDERS] = current
        }
    }

    suspend fun removeGlobalCustomSender(sender: String) {
        context.semaDataStore.edit { prefs ->
            val current = prefs[Keys.GLOBAL_CUSTOM_SENDERS]?.toMutableSet() ?: return@edit
            current.remove(sender)
            prefs[Keys.GLOBAL_CUSTOM_SENDERS] = current
        }
    }

    suspend fun setTransactionTypeEnabled(type: TransactionType, enabled: Boolean) {
        context.semaDataStore.edit { prefs ->
            val current = prefs[Keys.ENABLED_TX_TYPES]?.toMutableSet() ?: mutableSetOf(TransactionType.DEPOSIT.name)
            if (enabled) current.add(type.name) else current.remove(type.name)
            prefs[Keys.ENABLED_TX_TYPES] = current
        }
    }

    suspend fun setSpeechSpeed(speed: Float) {
        context.semaDataStore.edit { it[Keys.SPEECH_SPEED] = speed.coerceIn(0.6f, 1.5f) }
    }

    suspend fun setSpeechVolume(volume: Float) {
        context.semaDataStore.edit { it[Keys.SPEECH_VOLUME] = volume.coerceIn(0.1f, 1.0f) }
    }

    suspend fun setOverrideSilentMode(override: Boolean) {
        context.semaDataStore.edit { it[Keys.OVERRIDE_SILENT] = override }
    }

    suspend fun setAutoBoostVolume(enabled: Boolean) {
        context.semaDataStore.edit { it[Keys.AUTO_BOOST_VOLUME] = enabled }
    }

    suspend fun setSpeakPayerName(enabled: Boolean) {
        context.semaDataStore.edit { it[Keys.SPEAK_PAYER_NAME] = enabled }
    }

    suspend fun setUsePhoneTtsForUnknownNames(enabled: Boolean) {
        context.semaDataStore.edit { it[Keys.USE_PHONE_TTS_UNKNOWN_NAMES] = enabled }
    }

    suspend fun setRepeatCount(count: Int) {
        context.semaDataStore.edit { it[Keys.REPEAT_COUNT] = count.coerceIn(1, 3) }
    }

    suspend fun setVerbosity(verbosity: VerbosityLevel) {
        context.semaDataStore.edit { it[Keys.VERBOSITY] = verbosity.name }
    }

    suspend fun setCustomPronunciation(raw: String, replacement: String) {
        val key = raw.trim()
        if (key.isEmpty()) return
        context.semaDataStore.edit { prefs ->
            val current = prefs[Keys.CUSTOM_PRONUNCIATIONS]?.let {
                runCatching { json.decodeFromString<Map<String, String>>(it) }.getOrNull()
            }?.toMutableMap() ?: mutableMapOf()
            if (replacement.isBlank()) {
                current.remove(key)
            } else {
                current[key] = replacement.trim()
            }
            prefs[Keys.CUSTOM_PRONUNCIATIONS] = json.encodeToString(current)
        }
    }
}
