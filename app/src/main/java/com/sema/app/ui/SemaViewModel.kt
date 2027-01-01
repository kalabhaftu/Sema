package com.sema.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sema.app.SemaApplication
import com.sema.app.data.inbox.InboxScanResult
import com.sema.app.data.preferences.UserSettings
import com.sema.app.domain.model.AppLanguage
import com.sema.app.domain.model.AppThemeMode
import com.sema.app.domain.model.AppThemeStyle
import com.sema.app.domain.model.BankId
import com.sema.app.domain.model.ParsedTransaction
import com.sema.app.domain.model.TransactionType
import com.sema.app.BuildConfig
import com.sema.app.domain.model.VerbosityLevel
import com.sema.app.domain.speech.AnnouncementGenerator
import com.sema.app.update.AppUpdater
import com.sema.app.update.InstallOutcome
import com.sema.app.update.UpdateInfo
import com.sema.app.update.UpdateState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

data class SemaUiState(
    val isLoaded: Boolean = false,
    val settings: UserSettings = UserSettings(),
    val latestTransaction: ParsedTransaction? = null,
    val transactions: List<ParsedTransaction> = emptyList(),
    val isSpeaking: Boolean = false,
    val lastLatencyMs: Long? = null,
    val lastSpeechError: String? = null,
    val isScanningInbox: Boolean = false,
    val lastInboxScanResult: InboxScanResult? = null
)

class SemaViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as SemaApplication
    private val prefs = app.preferencesRepository
    private val dao = app.database.transactionDao()
    private val speech = app.speechCoordinator

    private val isScanningInbox = MutableStateFlow(false)
    private val lastScanResult = MutableStateFlow<InboxScanResult?>(null)
    private val _updateState = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val updateState: StateFlow<UpdateState> = _updateState.asStateFlow()
    private var pendingInstallInfo: UpdateInfo? = null
    private var pendingInstallApk: File? = null
    private var playbackJob: Job? = null
    private var activePlaybackKey: String? = null

    private data class SpeechUiStatus(
        val isSpeaking: Boolean,
        val lastLatencyMs: Long?,
        val lastError: String?
    )

    private val speechStatusFlow = combine(
        speech.isSpeaking,
        speech.lastLatencyMs,
        speech.lastError
    ) { speaking, latency, err ->
        SpeechUiStatus(speaking, latency, err)
    }

    private val inboxStatusFlow = combine(isScanningInbox, lastScanResult) { scanning, result ->
        scanning to result
    }

    val uiState: StateFlow<SemaUiState> = combine(
        prefs.settingsFlow,
        dao.observeLatest(),
        dao.observeRecent(100),
        speechStatusFlow,
        inboxStatusFlow
    ) { settings, latestEntity, recentEntities, sp, (scanning, scanRes) ->
        SemaUiState(
            isLoaded = true,
            settings = settings,
            latestTransaction = latestEntity?.toDomain(),
            transactions = recentEntities.map { it.toDomain() },
            isSpeaking = sp.isSpeaking,
            lastLatencyMs = sp.lastLatencyMs,
            lastSpeechError = sp.lastError,
            isScanningInbox = scanning,
            lastInboxScanResult = scanRes
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SemaUiState()
    )

    fun warmupSelectedVoice() {
        viewModelScope.launch {
            speech.warmupLanguage(uiState.value.settings.language)
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            prefs.setLanguage(language)
            speech.warmupLanguage(language)
        }
    }

    fun setUiLanguage(language: AppLanguage) {
        viewModelScope.launch {
            prefs.setUiLanguage(language)
        }
    }

    fun setThemeStyle(style: AppThemeStyle) {
        viewModelScope.launch { prefs.setThemeStyle(style) }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { prefs.setThemeMode(mode) }
    }

    fun setLastTab(tab: String) {
        viewModelScope.launch { prefs.setLastTab(tab) }
    }

    fun setMonitoringEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setMonitoringEnabled(enabled) }
    }

    fun setBankEnabled(bankId: BankId, enabled: Boolean) {
        viewModelScope.launch { prefs.setBankEnabled(bankId, enabled) }
    }

    fun addCustomSenderForBank(bankId: BankId, sender: String) {
        viewModelScope.launch { prefs.addCustomSenderForBank(bankId, sender) }
    }

    fun removeCustomSenderForBank(bankId: BankId, sender: String) {
        viewModelScope.launch { prefs.removeCustomSenderForBank(bankId, sender) }
    }

    fun addGlobalCustomSender(sender: String) {
        viewModelScope.launch { prefs.addGlobalCustomSender(sender) }
    }

    fun removeGlobalCustomSender(sender: String) {
        viewModelScope.launch { prefs.removeGlobalCustomSender(sender) }
    }

    fun setTransactionTypeEnabled(type: TransactionType, enabled: Boolean) {
        viewModelScope.launch { prefs.setTransactionTypeEnabled(type, enabled) }
    }

    fun setSpeechSpeed(speed: Float) {
        viewModelScope.launch { prefs.setSpeechSpeed(speed) }
    }

    fun setSpeechVolume(volume: Float) {
        viewModelScope.launch { prefs.setSpeechVolume(volume) }
    }

    fun setOverrideSilentMode(override: Boolean) {
        viewModelScope.launch { prefs.setOverrideSilentMode(override) }
    }

    fun setAutoBoostVolume(enabled: Boolean) {
        viewModelScope.launch { prefs.setAutoBoostVolume(enabled) }
    }

    fun setSpeakPayerName(enabled: Boolean) {
        viewModelScope.launch { prefs.setSpeakPayerName(enabled) }
    }

    fun setUsePhoneTtsForUnknownNames(enabled: Boolean) {
        viewModelScope.launch { prefs.setUsePhoneTtsForUnknownNames(enabled) }
    }

    fun setRepeatCount(count: Int) {
        viewModelScope.launch { prefs.setRepeatCount(count) }
    }

    fun setVerbosity(verbosity: VerbosityLevel) {
        viewModelScope.launch { prefs.setVerbosity(verbosity) }
    }

    fun setCustomPronunciation(raw: String, replacement: String) {
        viewModelScope.launch { prefs.setCustomPronunciation(raw, replacement) }
    }

    fun completeOnboarding() {
        viewModelScope.launch { prefs.setOnboardingCompleted(true) }
    }

    fun replayLatest() {
        val latest = uiState.value.latestTransaction ?: return
        replayTransaction(latest)
    }

    fun replayTransaction(tx: ParsedTransaction) {
        val key = tx.dedupKey
        if (activePlaybackKey == key && playbackJob?.isActive == true) {
            stopSpeaking()
            return
        }
        startInterruptingPlayback(key, tx)
    }

    fun playVoiceTest() {
        val settings = uiState.value.settings
        val key = "voice_test"
        if (activePlaybackKey == key && playbackJob?.isActive == true) {
            stopSpeaking()
            return
        }
        val sampleTx = ParsedTransaction(
            bankId = settings.enabledBankIds.firstOrNull() ?: BankId.CBE,
            bankName = "Commercial Bank of Ethiopia (CBE)",
            transactionType = TransactionType.DEPOSIT,
            amountMinor = 2_500_00L,
            currency = "ETB",
            payerOrRecipient = "Haftu G/mariam",
            balanceMinor = 12_500_50L,
            reference = "TEST2500",
            timestampMillis = System.currentTimeMillis(),
            senderAddress = "CBE",
            rawMessage = "",
            dedupKey = key,
            isVerifiedBank = true
        )
        startInterruptingPlayback(key, sampleTx)
    }

    private fun startInterruptingPlayback(key: String, tx: ParsedTransaction) {
        val settings = uiState.value.settings
        playbackJob?.cancel()
        speech.stopAll()
        activePlaybackKey = key
        playbackJob = viewModelScope.launch {
            try {
                speech.speakTransaction(tx, settings)
            } finally {
                if (activePlaybackKey == key) {
                    activePlaybackKey = null
                }
            }
        }
    }

    fun stopSpeaking() {
        playbackJob?.cancel()
        playbackJob = null
        activePlaybackKey = null
        speech.stopAll()
    }

    fun importRecentInboxSms() {
        if (isScanningInbox.value) return
        viewModelScope.launch {
            isScanningInbox.value = true
            try {
                val res = app.inboxScanner.importRecentBankSms(prefs.snapshot())
                lastScanResult.value = res
            } finally {
                isScanningInbox.value = false
            }
        }
    }

    fun checkForUpdates() {
        if (_updateState.value is UpdateState.Checking || _updateState.value is UpdateState.Downloading) return
        viewModelScope.launch {
            _updateState.value = UpdateState.Checking
            _updateState.value = AppUpdater.checkForUpdate(BuildConfig.VERSION_NAME)
        }
    }

    fun downloadAndInstallUpdate(info: UpdateInfo) {
        if (_updateState.value is UpdateState.Downloading) return
        val fallbackUrl = info.apkDownloadUrl ?: info.releasePageUrl
        viewModelScope.launch {
            _updateState.value = UpdateState.Downloading(info, 0)
            val result = AppUpdater.downloadApk(app, info) { progress ->
                _updateState.value = UpdateState.Downloading(info, progress)
            }
            val apkFile = result.getOrNull()
            if (apkFile == null) {
                val errMsg = result.exceptionOrNull()?.localizedMessage ?: "Download failed"
                AppUpdater.openInBrowser(app, fallbackUrl)
                _updateState.value = UpdateState.Error(
                    message = "$errMsg — opened in browser",
                    fallbackUrl = fallbackUrl
                )
                return@launch
            }
            launchApkInstall(info, apkFile)
        }
    }

    fun installDownloadedUpdate(info: UpdateInfo, apkFile: File) {
        launchApkInstall(info, apkFile)
    }

    fun onResumeCheckPendingInstall() {
        val info = pendingInstallInfo ?: return
        val apkFile = pendingInstallApk ?: return
        if (AppUpdater.canRequestPackageInstalls(app)) {
            launchApkInstall(info, apkFile)
        }
    }

    fun openUpdateInBrowser(url: String) {
        AppUpdater.openInBrowser(app, url)
    }

    private fun launchApkInstall(info: UpdateInfo, apkFile: File) {
        when (AppUpdater.installApkOrOpenBrowser(app, apkFile, info.releasePageUrl)) {
            InstallOutcome.NEEDS_PERMISSION -> {
                pendingInstallInfo = info
                pendingInstallApk = apkFile
                _updateState.value = UpdateState.NeedsInstallPermission(info, apkFile)
            }
            InstallOutcome.LAUNCHED -> {
                pendingInstallInfo = null
                pendingInstallApk = null
                _updateState.value = UpdateState.ReadyToInstall(info, apkFile)
            }
            InstallOutcome.FAILED_OPENED_BROWSER -> {
                pendingInstallInfo = null
                pendingInstallApk = null
                _updateState.value = UpdateState.Error(
                    message = "Install failed — opened release page in browser",
                    fallbackUrl = info.releasePageUrl
                )
            }
        }
    }
}
