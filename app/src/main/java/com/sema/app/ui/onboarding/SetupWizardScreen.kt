package com.sema.app.ui.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sema.app.R
import com.sema.app.domain.model.AppLanguage
import com.sema.app.domain.model.BankId
import com.sema.app.domain.model.SupportedBanks
import com.sema.app.domain.model.TransactionType
import com.sema.app.ui.SemaUiState

@Composable
fun SetupWizardScreen(
    uiState: SemaUiState,
    hasSmsPermission: Boolean,
    onRequestPermissions: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleBank: (BankId, Boolean) -> Unit,
    onAddGlobalSender: (String) -> Unit,
    onToggleTransactionType: (TransactionType, Boolean) -> Unit,
    onPlayVoiceTest: () -> Unit,
    onImportInboxSms: () -> Unit,
    onFinishSetup: () -> Unit,
    modifier: Modifier = Modifier
) {
    var step by remember { mutableIntStateOf(1) }
    var importOldOnFinish by remember { mutableStateOf(true) }
    val totalSteps = 6
    val lang = uiState.settings.uiLanguage
    val isAm = lang == AppLanguage.AMHARIC

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.White,
                tonalElevation = 0.dp
            ) {
                Image(
                    painter = painterResource(id = R.drawable.sema_logo_icon),
                    contentDescription = "Sema",
                    modifier = Modifier
                        .size(46.dp)
                        .padding(4.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isAm) "የስማ (Sema) መጀመሪያ ዝግጅት" else "Sema Setup",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isAm) "ደረጃ $step ከ $totalSteps" else "Step $step of $totalSteps",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        LinearProgressIndicator(
            progress = { step.toFloat() / totalSteps },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
        )
        Spacer(Modifier.height(20.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (step) {
                1 -> StepChooseLanguage(
                    selected = lang,
                    onSelect = onSelectLanguage
                )
                2 -> StepSelectBanks(
                    isAm = isAm,
                    enabledBanks = uiState.settings.enabledBankIds,
                    onToggleBank = onToggleBank
                )
                3 -> StepConfiguredSenders(
                    isAm = isAm,
                    enabledBanks = uiState.settings.enabledBankIds,
                    globalCustomSenders = uiState.settings.globalCustomSenders,
                    onAddCustomSender = onAddGlobalSender
                )
                4 -> StepTransactionTypes(
                    isAm = isAm,
                    enabledTypes = uiState.settings.enabledTransactionTypes,
                    onToggleType = onToggleTransactionType
                )
                5 -> StepVoiceTest(
                    isAm = isAm,
                    isSpeaking = uiState.isSpeaking,
                    lastLatencyMs = uiState.lastLatencyMs,
                    lastError = uiState.lastSpeechError,
                    onPlayVoiceTest = onPlayVoiceTest
                )
                6 -> StepFinishAndPermissions(
                    isAm = isAm,
                    hasSmsPermission = hasSmsPermission,
                    isScanning = uiState.isScanningInbox,
                    scanResultCount = uiState.lastInboxScanResult?.importedCount,
                    importOldOnFinish = importOldOnFinish,
                    onToggleImportOldOnFinish = { importOldOnFinish = it },
                    onRequestPermissions = onRequestPermissions,
                    onImportInboxSms = onImportInboxSms
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (step > 1) {
                OutlinedButton(
                    onClick = { step-- },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = if (isAm) "ተመለስ" else "Back",
                        style = MaterialTheme.typography.labelLarge,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Button(
                onClick = {
                    if (step < totalSteps) {
                        step++
                    } else {
                        if (!hasSmsPermission) {
                            onRequestPermissions()
                        } else if (importOldOnFinish && uiState.lastInboxScanResult == null) {
                            onImportInboxSms()
                        }
                        onFinishSetup()
                    }
                },
                modifier = Modifier
                    .weight(1.4f)
                    .heightIn(min = 56.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = if (step < totalSteps) {
                        if (isAm) "ቀጥል" else "Next"
                    } else {
                        if (isAm) "ጨርስ እና ጀምር" else "Finish Setup"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun StepChooseLanguage(
    selected: AppLanguage,
    onSelect: (AppLanguage) -> Unit
) {
    Text(
        text = "ቋንቋ ይምረጡ / Choose Language",
        style = MaterialTheme.typography.headlineMedium
    )
    Text(
        text = "Sema will speak incoming bank alerts in your chosen language offline.",
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    AppLanguage.entries.forEach { lang ->
        val isSelected = selected == lang
        Surface(
            onClick = { onSelect(lang) },
            shape = RoundedCornerShape(18.dp),
            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                width = if (isSelected) 2.5.dp else 1.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = if (lang == AppLanguage.AMHARIC) "አማርኛ (Amharic)" else "English",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (lang == AppLanguage.AMHARIC) "በአማርኛ ድምጽ ያነባል (ከኢንተርኔት ውጭ)" else "Speaks clear English offline",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StepSelectBanks(
    isAm: Boolean,
    enabledBanks: Set<BankId>,
    onToggleBank: (BankId, Boolean) -> Unit
) {
    Text(
        text = if (isAm) "ባንኮችን ይምረጡ" else "Select Your Banks",
        style = MaterialTheme.typography.headlineMedium
    )
    Text(
        text = if (isAm) {
            "የኢትዮጵያ ንግድ ባንክ (CBE) በነባሪነት ተመርጧል። ሌሎችንም መጨመር ይችላሉ።"
        } else {
            "CBE is enabled by default. Enable any other verified banks or mobile wallets you use."
        },
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    SupportedBanks.all.forEach { bank ->
        val checked = bank.id in enabledBanks
        Surface(
            onClick = { onToggleBank(bank.id, !checked) },
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = { onToggleBank(bank.id, it) }
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isAm) bank.amharicName else bank.englishName,
                        style = MaterialTheme.typography.titleMedium
                    )
                    val tag = if (bank.isVerified) {
                        if (isAm) "የተረጋገጠ (${bank.defaultSenders.joinToString(", ")})"
                        else "Verified (${bank.defaultSenders.joinToString(", ")})"
                    } else {
                        if (isAm) "ያልተረጋገጠ ግምታዊ ቅርጸት (${bank.defaultSenders.joinToString(", ")})"
                        else "Experimental / Assumed format (${bank.defaultSenders.joinToString(", ")})"
                    }
                    Text(
                        text = tag,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun StepConfiguredSenders(
    isAm: Boolean,
    enabledBanks: Set<BankId>,
    globalCustomSenders: Set<String>,
    onAddCustomSender: (String) -> Unit
) {
    var newSender by remember { mutableStateOf("") }

    Text(
        text = if (isAm) "የባንክ መልእክት ላኪ ስሞች" else "Recognized SMS Senders",
        style = MaterialTheme.typography.headlineMedium
    )
    Text(
        text = if (isAm) {
            "Sema የሚያነበው ከተመረጡት የባንክ ላኪ ስሞች የሚመጡ መልእክቶችን ብቻ ነው።"
        } else {
            "Sema ignores personal messages and only inspects SMS from these recognized sender IDs."
        },
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    enabledBanks.forEach { bankId ->
        val def = SupportedBanks.byId(bankId)
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = if (isAm) def.amharicName else def.englishName,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "${if (isAm) "ላኪዎች፦ " else "Senders: "}${def.defaultSenders.joinToString(", ")}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (globalCustomSenders.isNotEmpty()) {
        Text(
            text = "${if (isAm) "ተጨማሪ ላኪዎች፦ " else "Custom senders: "}${globalCustomSenders.joinToString(", ")}",
            style = MaterialTheme.typography.bodyMedium
        )
    }

    OutlinedTextField(
        value = newSender,
        onValueChange = { newSender = it },
        label = { Text(if (isAm) "ተጨማሪ ላኪ ስም (አማራጭ)" else "Add extra sender ID (optional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    FilledTonalButton(
        onClick = {
            if (newSender.isNotBlank()) {
                onAddCustomSender(newSender)
                newSender = ""
            }
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        shape = RoundedCornerShape(14.dp)
    ) {
        Text(
            text = if (isAm) "ላኪ ጨምር" else "Add Sender ID",
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun StepTransactionTypes(
    isAm: Boolean,
    enabledTypes: Set<TransactionType>,
    onToggleType: (TransactionType, Boolean) -> Unit
) {
    Text(
        text = if (isAm) "የትኞቹ ግብይቶች ይነበቡ?" else "Which Transactions to Announce?",
        style = MaterialTheme.typography.headlineMedium
    )
    Text(
        text = if (isAm) {
            "ገቢ (Deposit) በነባሪነት በርቷል። ወጪ እና የተላኩትን ማብራት ወይም ማጥፋት ይችላሉ።"
        } else {
            "Deposits are enabled by default. Withdrawals and outgoing transfers can also be announced."
        },
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    TransactionType.entries.filter { it.announceableByUser }.forEach { type ->
        val enabled = type in enabledTypes
        Surface(
            onClick = { onToggleType(type, !enabled) },
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isAm) type.labelAm else type.labelEn,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = enabled,
                    onCheckedChange = { onToggleType(type, it) }
                )
            }
        }
    }
}

@Composable
private fun StepVoiceTest(
    isAm: Boolean,
    isSpeaking: Boolean,
    lastLatencyMs: Long?,
    lastError: String?,
    onPlayVoiceTest: () -> Unit
) {
    Text(
        text = if (isAm) "ድምጹን ይሞክሩ" else "Test Offline Voice",
        style = MaterialTheme.typography.headlineMedium
    )
    Text(
        text = if (isAm) {
            "የናሙና 2,500 ብር ገቢ ማስታወቂያ ያለ ኢንተርኔት እንዲያነብ ከታች ያለውን ቁልፍ ይጫኑ።"
        } else {
            "Tap below to hear a sample 2,500 birr CBE deposit announcement generated completely offline."
        },
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    Button(
        onClick = onPlayVoiceTest,
        enabled = !isSpeaking,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        shape = RoundedCornerShape(18.dp)
    ) {
        if (isSpeaking) {
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 3.dp
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = if (isAm) "በማንበብ ላይ..." else "Speaking...",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
        } else {
            Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(12.dp))
            Text(
                text = if (isAm) "የድምጽ ሙከራ አጫውት" else "Play Sample Voice",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
        }
    }

    lastLatencyMs?.let { ms ->
        Text(
            text = if (isAm) "የድምጽ ዝግጅት ጊዜ፦ $ms ሚሊሰከንድ" else "Offline synthesis latency: $ms ms",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.secondary
        )
    }

    lastError?.let { err ->
        Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = err,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(14.dp)
            )
        }
    }
}

@Composable
private fun StepFinishAndPermissions(
    isAm: Boolean,
    hasSmsPermission: Boolean,
    isScanning: Boolean,
    scanResultCount: Int?,
    importOldOnFinish: Boolean,
    onToggleImportOldOnFinish: (Boolean) -> Unit,
    onRequestPermissions: () -> Unit,
    onImportInboxSms: () -> Unit
) {
    Text(
        text = if (isAm) "ዝግጁ ነዎት!" else "Ready to Start",
        style = MaterialTheme.typography.headlineMedium
    )
    Text(
        text = if (isAm) {
            "አዲስ የባንክ መልእክት ሲደርስ በራሱ እንዲያነብ የSMS ፍቃድ ይስጡ።"
        } else {
            "Allow SMS permission so Sema can announce incoming bank deposits automatically even when the screen is locked."
        },
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Sms, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = if (hasSmsPermission) {
                        if (isAm) "የSMS ፍቃድ ተሰጥቷል" else "SMS permission granted"
                    } else {
                        if (isAm) "የSMS ፍቃድ ያስፈልጋል" else "SMS permission needed"
                    },
                    style = MaterialTheme.typography.titleMedium
                )
            }
            if (!hasSmsPermission) {
                FilledTonalButton(
                    onClick = onRequestPermissions,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = if (isAm) "የSMS ፍቃድ ስጥ" else "Grant SMS Permission",
                        style = MaterialTheme.typography.labelLarge,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }

    if (hasSmsPermission) {
        Surface(
            onClick = { onToggleImportOldOnFinish(!importOldOnFinish) },
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                1.dp,
                if (importOldOnFinish) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isAm) "የቀድሞ የባንክ SMS መልእክቶች ይገቡ?" else "Import old bank SMS messages?",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = if (isAm) {
                            "ሲጨርሱ ያለፉትን የባንክ ግብይቶች ሳያነብ ወደ ታሪክ ያስገባል።"
                        } else {
                            "Automatically adds past bank transactions to History when you finish (silent, no voice)."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = importOldOnFinish,
                    onCheckedChange = onToggleImportOldOnFinish
                )
            }
        }

        FilledTonalButton(
            onClick = onImportInboxSms,
            enabled = !isScanning,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            if (isScanning) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(10.dp))
            }
            Text(
                text = if (isAm) "አሁኑኑ ከስልክ አስገባ" else "Import Now from Inbox",
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center
            )
        }
    }

    scanResultCount?.let { count ->
        Text(
            text = if (isAm) "$count የባንክ ግብይቶች ገብተዋል።" else "Imported $count real bank transactions.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.secondary
        )
    }
}
