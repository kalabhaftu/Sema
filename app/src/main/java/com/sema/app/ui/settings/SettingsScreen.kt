package com.sema.app.ui.settings

import android.content.Intent
import android.os.PowerManager
import android.provider.Settings
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sema.app.domain.model.AppLanguage
import com.sema.app.domain.model.AppThemeMode
import com.sema.app.domain.model.AppThemeStyle
import com.sema.app.domain.model.BankId
import com.sema.app.domain.model.SupportedBanks
import com.sema.app.domain.model.TransactionType
import com.sema.app.domain.model.VerbosityLevel
import com.sema.app.ui.SemaUiState
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    uiState: SemaUiState,
    hasSmsPermission: Boolean,
    onRequestPermissions: () -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetUiLanguage: (AppLanguage) -> Unit,
    onSetThemeStyle: (AppThemeStyle) -> Unit,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onToggleBank: (BankId, Boolean) -> Unit,
    onAddGlobalSender: (String) -> Unit,
    onRemoveGlobalSender: (String) -> Unit,
    onToggleTransactionType: (TransactionType, Boolean) -> Unit,
    onSetSpeechSpeed: (Float) -> Unit,
    onSetSpeechVolume: (Float) -> Unit,
    onSetOverrideSilentMode: (Boolean) -> Unit,
    onSetSpeakPayerName: (Boolean) -> Unit,
    onSetUsePhoneTtsForUnknownNames: (Boolean) -> Unit,
    onSetRepeatCount: (Int) -> Unit,
    onSetVerbosity: (VerbosityLevel) -> Unit,
    onPlayVoiceTest: () -> Unit,
    onSetCustomPronunciation: (String, String) -> Unit,
    onImportInboxSms: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val settings = uiState.settings
    val isAm = settings.uiLanguage == AppLanguage.AMHARIC
    var newSender by remember { mutableStateOf("") }
    var rawNameInput by remember { mutableStateOf("") }
    var spokenNameInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = if (isAm) "ቅንብሮች" else "Settings",
                style = MaterialTheme.typography.headlineMedium
            )
        }

        // 1. Language (App UI vs Read-Out-Loud Voice)
        item {
            SettingsSectionCard(title = if (isAm) "ቋንቋ (የመተግበሪያ እና የድምጽ)" else "Language (App & Voice)") {
                Text(
                    text = if (isAm) "የመተግበሪያ ቋንቋ (ጽሑፍ / ቁልፎች)" else "App Language (Menus & Labels)",
                    style = MaterialTheme.typography.titleMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    AppLanguage.entries.forEach { lang ->
                        val selected = settings.uiLanguage == lang
                        FilterChip(
                            selected = selected,
                            onClick = { onSetUiLanguage(lang) },
                            label = {
                                Text(
                                    text = if (lang == AppLanguage.AMHARIC) "አማርኛ" else "English",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (isAm) "የድምጽ ቋንቋ (የሚነበብበት)" else "Voice / Read-Out-Loud Language",
                    style = MaterialTheme.typography.titleMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    AppLanguage.entries.forEach { lang ->
                        val selected = settings.language == lang
                        FilterChip(
                            selected = selected,
                            onClick = { onSetLanguage(lang) },
                            label = {
                                Text(
                                    text = if (lang == AppLanguage.AMHARIC) "አማርኛ" else "English",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (settings.language == AppLanguage.ENGLISH) {
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA))
                            }
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Check / Install Offline English Voice Data")
                    }
                }
            }
        }

        // 1b. Theme & Appearance (Material 3)
        item {
            SettingsSectionCard(title = if (isAm) "ገጽታ እና ቀለም (Material 3)" else "Theme & Appearance") {
                Text(
                    text = if (isAm) "የቀለም ገጽታ" else "Color Theme",
                    style = MaterialTheme.typography.titleMedium
                )
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AppThemeStyle.entries.forEach { style ->
                        FilterChip(
                            selected = settings.themeStyle == style,
                            onClick = { onSetThemeStyle(style) },
                            label = {
                                Text(
                                    text = if (isAm) style.labelAm else style.labelEn,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (isAm) "ብሩህ / ጨለማ ሁኔታ" else "Appearance Mode",
                    style = MaterialTheme.typography.titleMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    AppThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onSetThemeMode(mode) },
                            label = {
                                Text(
                                    text = if (isAm) mode.labelAm else mode.labelEn,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (isAm) {
                        "ስማ • ከኢንተርኔት ውጭ የሚሰራ የባንክ ድምጽ ረዳት"
                    } else {
                        "Sema • Offline Bank SMS Voice Assistant"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 2. Voice Test & Audio Controls
        item {
            SettingsSectionCard(title = if (isAm) "የድምጽ ፍጥነት፣ መጠን እና ሙከራ" else "Voice Speed, Volume & Test") {
                Text(
                    text = "${if (isAm) "የንግግር ፍጥነት፦ " else "Speech Speed: "}${(settings.speechSpeed * 100).roundToInt()}%",
                    style = MaterialTheme.typography.bodyLarge
                )
                Slider(
                    value = settings.speechSpeed,
                    onValueChange = onSetSpeechSpeed,
                    valueRange = 0.7f..1.4f
                )

                Text(
                    text = "${if (isAm) "የድምጽ መጠን፦ " else "Speech Volume: "}${(settings.speechVolume * 100).roundToInt()}%",
                    style = MaterialTheme.typography.bodyLarge
                )
                Slider(
                    value = settings.speechVolume,
                    onValueChange = onSetSpeechVolume,
                    valueRange = 0.2f..1.0f
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isAm) "ስልኩ ጸጥ ቢልም (Silent) አንብብ" else "Speak even when phone is on Silent",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = settings.overrideSilentMode,
                        onCheckedChange = onSetOverrideSilentMode
                    )
                }

                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isAm) "የላኪውን ስም አንብብ" else "Read Payer Name Out Loud",
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            text = if (isAm) "1,949 የተቀረጹ የአማርኛ ስም ድምጾችን ይጠቀማል" else "Uses the 1,949 pre-recorded Amharic name clips",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = settings.speakPayerName,
                        onCheckedChange = onSetSpeakPayerName
                    )
                }

                if (settings.speakPayerName && settings.language == AppLanguage.AMHARIC) {
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isAm) "ያልተገኙ ስሞችን በስልኩ ድምጽ አንብብ" else "Use Phone TTS for Unknown Names",
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                text = if (isAm) "በ1,949 ቅጂዎች ውስጥ ከሌለ ብቻ የስልኩን ድምጽ ይጠቀማል" else "Only speaks unmatched names with Android's built-in voice",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = settings.usePhoneTtsForUnknownNames,
                            onCheckedChange = onSetUsePhoneTtsForUnknownNames
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (isAm) "አዲስ SMS ሲገባ ስንት ጊዜ ይነበብ" else "Repeat Incoming Announcement",
                    style = MaterialTheme.typography.titleMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(1, 2, 3).forEach { count ->
                        FilterChip(
                            selected = settings.repeatCount == count,
                            onClick = { onSetRepeatCount(count) },
                            label = {
                                Text(
                                    text = if (isAm) "${count}× ጊዜ" else "${count}×",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (isAm) "የንግግር ዝርዝር ሁኔታ" else "Announcement Verbosity",
                    style = MaterialTheme.typography.titleMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    VerbosityLevel.entries.forEach { level ->
                        FilterChip(
                            selected = settings.verbosity == level,
                            onClick = { onSetVerbosity(level) },
                            label = {
                                Text(
                                    text = if (isAm) level.labelAm else level.labelEn,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = onPlayVoiceTest,
                    enabled = !uiState.isSpeaking,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isAm) "የድምጽ ሙከራ አጫውት" else "Test Selected Voice",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                uiState.lastLatencyMs?.let { ms ->
                    Text(
                        text = if (isAm) "የድምጽ ዝግጅት ጊዜ፦ $ms ሚሊሰከንድ" else "Last synthesis latency: $ms ms",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                uiState.lastSpeechError?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        // 3. Transaction Types
        item {
            SettingsSectionCard(title = if (isAm) "የሚነበቡ የግብይት አይነቶች" else "Transaction Types to Announce") {
                TransactionType.entries.filter { it.announceableByUser }.forEach { type ->
                    val enabled = type in settings.enabledTransactionTypes
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (isAm) type.labelAm else type.labelEn,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Switch(
                            checked = enabled,
                            onCheckedChange = { onToggleTransactionType(type, it) }
                        )
                    }
                }
            }
        }

        // 4. Supported Bank Senders
        item {
            SettingsSectionCard(title = if (isAm) "የተመረጡ ባንኮች እና ላኪዎች" else "Supported Bank Senders") {
                SupportedBanks.all.forEach { bank ->
                    val checked = bank.id in settings.enabledBankIds
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { onToggleBank(bank.id, it) }
                        )
                        Spacer(Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isAm) bank.amharicName else bank.englishName,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (bank.isVerified) {
                                    bank.defaultSenders.joinToString(", ")
                                } else {
                                    "${bank.defaultSenders.joinToString(", ")} • ${if (isAm) "ግምታዊ" else "Unverified"}"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = newSender,
                    onValueChange = { newSender = it },
                    label = { Text(if (isAm) "ተጨማሪ ላኪ ስም" else "Custom Sender ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FilledTonalButton(
                    onClick = {
                        if (newSender.isNotBlank()) {
                            onAddGlobalSender(newSender)
                            newSender = ""
                        }
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(if (isAm) "ላኪ ጨምር" else "Add Custom Sender")
                }

                settings.globalCustomSenders.forEach { sender ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(sender, style = MaterialTheme.typography.bodyMedium)
                        OutlinedButton(onClick = { onRemoveGlobalSender(sender) }) {
                            Text(if (isAm) "አጥፋ" else "Remove")
                        }
                    }
                }
            }
        }

        // 5. Custom Name Pronunciations & Inbox Import
        item {
            SettingsSectionCard(title = if (isAm) "የስም አነባበብ ማስተካከያ እና SMS ማስገቢያ" else "Pronunciation Fixes & Inbox Import") {
                OutlinedTextField(
                    value = rawNameInput,
                    onValueChange = { rawNameInput = it },
                    label = { Text(if (isAm) "በSMS ያለ ቃል (ምሳሌ G/kidan)" else "SMS Name / Abbreviation (e.g. G/kidan)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = spokenNameInput,
                    onValueChange = { spokenNameInput = it },
                    label = { Text(if (isAm) "የሚነበብ ቃል (ምሳሌ Gebrekidan)" else "Spoken Pronunciation") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FilledTonalButton(
                    onClick = {
                        if (rawNameInput.isNotBlank()) {
                            onSetCustomPronunciation(rawNameInput, spokenNameInput)
                            rawNameInput = ""
                            spokenNameInput = ""
                        }
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(if (isAm) "ማስተካከያ አስቀምጥ" else "Save Pronunciation Fix")
                }

                Spacer(Modifier.height(8.dp))
                if (!hasSmsPermission) {
                    FilledTonalButton(
                        onClick = onRequestPermissions,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(if (isAm) "የSMS ፍቃድ ስጥ" else "Grant SMS Permission")
                    }
                } else {
                    FilledTonalButton(
                        onClick = onImportInboxSms,
                        enabled = !uiState.isScanningInbox,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(if (isAm) "የቅርብ ጊዜ የባንክ መልእክቶችን አስገባ" else "Import Recent Bank SMS from Inbox")
                    }
                    uiState.lastInboxScanResult?.let { res ->
                        Text(
                            text = if (isAm) "${res.importedCount} አዳዲስ ግብይቶች ገብተዋል።" else "Imported ${res.importedCount} new transactions (${res.scannedCount} scanned).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }

                val pm = context.getSystemService(PowerManager::class.java)
                val ignoringBattery = pm?.isIgnoringBatteryOptimizations(context.packageName) == true
                if (!ignoringBattery) {
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = if (isAm) "የባትሪ ገደብ አንሳ (ከበስተጀርባ እንዲሰራ)" else "Allow Unrestricted Background Battery",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            content()
        }
    }
}
