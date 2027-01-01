package com.sema.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sema.app.domain.model.AppLanguage
import com.sema.app.ui.SemaViewModel
import com.sema.app.ui.dashboard.DashboardScreen
import com.sema.app.ui.history.HistoryScreen
import com.sema.app.ui.onboarding.SetupWizardScreen
import com.sema.app.ui.settings.SettingsScreen
import com.sema.app.ui.theme.SemaTheme

private enum class SemaTab { HOME, HISTORY, SETTINGS }

class MainActivity : ComponentActivity() {

    private val viewModel: SemaViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val updateState by viewModel.updateState.collectAsStateWithLifecycle()
            SemaTheme(
                themeStyle = uiState.settings.themeStyle,
                themeMode = uiState.settings.themeMode
            ) {
                var hasSmsPermission by remember { mutableStateOf(checkSmsPermission()) }
                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            hasSmsPermission = checkSmsPermission()
                            viewModel.onResumeCheckPendingInstall()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }
                val selectedTab = remember(uiState.settings.lastTab) {
                    SemaTab.entries.firstOrNull { it.name == uiState.settings.lastTab } ?: SemaTab.HOME
                }

                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) {
                    hasSmsPermission = checkSmsPermission()
                }

                val requestPermissions = {
                    val perms = mutableListOf(
                        Manifest.permission.RECEIVE_SMS,
                        Manifest.permission.READ_SMS
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        perms.add(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    permissionLauncher.launch(perms.toTypedArray())
                }

                LaunchedEffect(uiState.isLoaded) {
                    if (uiState.isLoaded) {
                        viewModel.warmupSelectedVoice()
                        viewModel.checkForUpdates()
                    }
                }

                if (!uiState.isLoaded) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else if (!uiState.settings.onboardingCompleted) {
                    Scaffold { innerPadding ->
                        SetupWizardScreen(
                            uiState = uiState,
                            hasSmsPermission = hasSmsPermission,
                            onRequestPermissions = requestPermissions,
                            onSelectLanguage = viewModel::setLanguage,
                            onToggleBank = viewModel::setBankEnabled,
                            onAddGlobalSender = viewModel::addGlobalCustomSender,
                            onToggleTransactionType = viewModel::setTransactionTypeEnabled,
                            onPlayVoiceTest = viewModel::playVoiceTest,
                            onImportInboxSms = viewModel::importRecentInboxSms,
                            onFinishSetup = viewModel::completeOnboarding,
                            modifier = Modifier.padding(innerPadding)
                        )
                    }
                } else {
                    val isAm = uiState.settings.uiLanguage == AppLanguage.AMHARIC
                    Scaffold(
                        bottomBar = {
                            NavigationBar(
                                containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerLow,
                                contentColor = androidx.compose.material3.MaterialTheme.colorScheme.onSurface
                            ) {
                                NavigationBarItem(
                                    selected = selectedTab == SemaTab.HOME,
                                    onClick = { viewModel.setLastTab(SemaTab.HOME.name) },
                                    icon = { Icon(Icons.Rounded.Home, contentDescription = null) },
                                    label = { Text(if (isAm) "መነሻ" else "Home") }
                                )
                                NavigationBarItem(
                                    selected = selectedTab == SemaTab.HISTORY,
                                    onClick = { viewModel.setLastTab(SemaTab.HISTORY.name) },
                                    icon = { Icon(Icons.Rounded.History, contentDescription = null) },
                                    label = { Text(if (isAm) "ታሪክ" else "History") }
                                )
                                NavigationBarItem(
                                    selected = selectedTab == SemaTab.SETTINGS,
                                    onClick = { viewModel.setLastTab(SemaTab.SETTINGS.name) },
                                    icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                                    label = { Text(if (isAm) "ቅንብር" else "Settings") }
                                )
                            }
                        }
                    ) { innerPadding ->
                        when (selectedTab) {
                            SemaTab.HOME -> DashboardScreen(
                                uiState = uiState,
                                hasSmsPermission = hasSmsPermission,
                                onRequestSmsPermission = requestPermissions,
                                onToggleMonitoring = viewModel::setMonitoringEnabled,
                                onReplayLatest = viewModel::replayLatest,
                                onStopSpeaking = viewModel::stopSpeaking,
                                onReplayTransaction = viewModel::replayTransaction,
                                onViewAllHistory = { viewModel.setLastTab(SemaTab.HISTORY.name) },
                                modifier = Modifier.padding(innerPadding)
                            )
                            SemaTab.HISTORY -> HistoryScreen(
                                uiState = uiState,
                                onReplayTransaction = viewModel::replayTransaction,
                                modifier = Modifier.padding(innerPadding)
                            )
                            SemaTab.SETTINGS -> SettingsScreen(
                                uiState = uiState,
                                updateState = updateState,
                                hasSmsPermission = hasSmsPermission,
                                onRequestPermissions = requestPermissions,
                                onSetLanguage = viewModel::setLanguage,
                                onSetUiLanguage = viewModel::setUiLanguage,
                                onSetThemeStyle = viewModel::setThemeStyle,
                                onSetThemeMode = viewModel::setThemeMode,
                                onToggleBank = viewModel::setBankEnabled,
                                onAddGlobalSender = viewModel::addGlobalCustomSender,
                                onRemoveGlobalSender = viewModel::removeGlobalCustomSender,
                                onToggleTransactionType = viewModel::setTransactionTypeEnabled,
                                onSetSpeechSpeed = viewModel::setSpeechSpeed,
                                onSetSpeechVolume = viewModel::setSpeechVolume,
                                onSetOverrideSilentMode = viewModel::setOverrideSilentMode,
                                onSetAutoBoostVolume = viewModel::setAutoBoostVolume,
                                onSetSpeakPayerName = viewModel::setSpeakPayerName,
                                onSetUsePhoneTtsForUnknownNames = viewModel::setUsePhoneTtsForUnknownNames,
                                onSetRepeatCount = viewModel::setRepeatCount,
                                onSetVerbosity = viewModel::setVerbosity,
                                onPlayVoiceTest = viewModel::playVoiceTest,
                                onSetCustomPronunciation = viewModel::setCustomPronunciation,
                                onImportInboxSms = viewModel::importRecentInboxSms,
                                onCheckForUpdates = viewModel::checkForUpdates,
                                onDownloadAndInstallUpdate = viewModel::downloadAndInstallUpdate,
                                onInstallDownloadedUpdate = viewModel::installDownloadedUpdate,
                                onOpenUpdateInBrowser = viewModel::openUpdateInBrowser,
                                modifier = Modifier.padding(innerPadding)
                            )
                        }
                    }
                }
            }
        }
    }

    private fun checkSmsPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECEIVE_SMS) ==
            PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_SMS) ==
            PackageManager.PERMISSION_GRANTED
}
