package com.sema.app.ui.dashboard

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.provider.Settings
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sema.app.R
import com.sema.app.domain.model.AppLanguage
import com.sema.app.domain.model.SupportedBanks
import com.sema.app.domain.model.TransactionType
import com.sema.app.ui.SemaUiState
import com.sema.app.ui.components.TransactionCard
import com.sema.app.ui.components.rememberFormattedDate
import com.sema.app.ui.theme.DebitAmber
import com.sema.app.ui.theme.DebitContainer
import com.sema.app.ui.theme.DepositContainer
import com.sema.app.ui.theme.DepositGreen
import com.sema.app.ui.theme.TransferBlue
import com.sema.app.ui.theme.TransferContainer
import com.sema.app.ui.theme.WarningContainer
import com.sema.app.ui.theme.WarningRed

@Composable
fun DashboardScreen(
    uiState: SemaUiState,
    hasSmsPermission: Boolean,
    onRequestSmsPermission: () -> Unit,
    onToggleMonitoring: (Boolean) -> Unit,
    onReplayLatest: () -> Unit,
    onStopSpeaking: () -> Unit,
    onReplayTransaction: (com.sema.app.domain.model.ParsedTransaction) -> Unit,
    onViewAllHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val settings = uiState.settings
    val isAm = settings.uiLanguage == AppLanguage.AMHARIC
    val monitoringActive = settings.monitoringEnabled && hasSmsPermission
    val activeStream = if (settings.overrideSilentMode) AudioManager.STREAM_ALARM else AudioManager.STREAM_MUSIC
    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    val maxStreamVol = audioManager?.getStreamMaxVolume(activeStream) ?: 0
    val currentStreamVol = audioManager?.getStreamVolume(activeStream) ?: maxStreamVol
    val volumeIsLow = maxStreamVol > 0 && currentStreamVol.toFloat() / maxStreamVol < 0.3f && !settings.autoBoostVolume

    val enabledBankNames = settings.enabledBankIds.joinToString(", ") {
        val def = SupportedBanks.byId(it)
        if (isAm) def.amharicSpokenName else def.englishSpokenName
    }.ifBlank { if (isAm) "ምንም አልተመረጠም" else "None selected" }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White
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
                        text = if (isAm) "ስማ" else "Sema",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    val depositCount = uiState.transactions.count { it.transactionType == TransactionType.DEPOSIT }
                    Text(
                        text = if (isAm) {
                            "$depositCount ገቢዎች ተመዝግበዋል"
                        } else {
                            "$depositCount deposits saved"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Status Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = if (monitoringActive) DepositContainer else WarningContainer,
                border = BorderStroke(
                    1.dp,
                    if (monitoringActive) DepositGreen.copy(alpha = 0.4f) else WarningRed.copy(alpha = 0.4f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = if (monitoringActive) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsPaused,
                            contentDescription = null,
                            tint = if (monitoringActive) DepositGreen else WarningRed,
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    !hasSmsPermission -> if (isAm) "የSMS ፍቃድ ያስፈልጋል" else "SMS Permission Needed"
                                    settings.monitoringEnabled -> if (isAm) "መልእክት በመከታተል ላይ ነው" else "SMS Monitoring Active"
                                    else -> if (isAm) "ክትትል ቆሟል" else "Monitoring Paused"
                                },
                                style = MaterialTheme.typography.titleLarge,
                                color = if (monitoringActive) DepositGreen else WarningRed,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isAm) {
                                    "ቋንቋ፦ ${settings.language.displayAmharic} • ባንክ፦ $enabledBankNames"
                                } else {
                                    "Language: ${settings.language.displayEnglish} • Bank: $enabledBankNames"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFF1E293B)
                            )
                        }
                        if (hasSmsPermission) {
                            Switch(
                                checked = settings.monitoringEnabled,
                                onCheckedChange = onToggleMonitoring
                            )
                        }
                    }

                    if (!hasSmsPermission) {
                        Spacer(Modifier.height(12.dp))
                        FilledTonalButton(
                            onClick = onRequestSmsPermission,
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
        }

        // Low-volume warning banner when auto-boost is off and system stream is very low
        if (volumeIsLow) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = DebitContainer,
                    border = BorderStroke(1.dp, DebitAmber.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (isAm) "የስልኩ ድምጽ ዝቅተኛ ነው" else "Phone Volume Is Low",
                            style = MaterialTheme.typography.titleMedium,
                            color = DebitAmber,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isAm) {
                                "ማስታወቂያው በግልጽ እንዲሰማ ድምጹን ከፍ ያድርጉ ወይም በቅንብሮች ውስጥ 'ድምጽ ዝቅ ሲል ለጊዜው ከፍ አድርግ' ያብሩ።"
                            } else {
                                "Turn up volume or enable 'Auto-boost volume & restore' in Settings so alerts are clearly heard."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF1E293B)
                        )
                        FilledTonalButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_SOUND_SETTINGS))
                                }
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = if (isAm) "የድምጽ ቅንብር ክፈት" else "Open Sound Settings",
                                style = MaterialTheme.typography.labelLarge,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }

        // Latest Recognized Transaction Hero + Giant Replay Button
        item {
            val latest = uiState.latestTransaction
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = if (isAm) "የመጨረሻ የተነበበ ግብይት" else "Most Recent Transaction",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(Modifier.height(10.dp))

                    if (latest == null) {
                        Text(
                            text = if (isAm) "እስካሁን የተመዘገበ የባንክ መልእክት የለም።" else "No bank transactions recorded yet.",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (isAm) {
                                "አዲስ የባንክ SMS ሲደርስ እዚህ ይታያል እና በራሱ ይነበባል።"
                            } else {
                                "When a bank SMS arrives, it will appear here and be announced aloud automatically."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val bankDef = SupportedBanks.byId(latest.bankId)
                        val (badgeBg, badgeFg) = when (latest.transactionType) {
                            TransactionType.DEPOSIT -> DepositContainer to DepositGreen
                            TransactionType.WITHDRAWAL -> DebitContainer to DebitAmber
                            TransactionType.TRANSFER_OUT -> TransferContainer to TransferBlue
                            else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isAm) bankDef.amharicName else bankDef.englishName,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Surface(shape = RoundedCornerShape(50), color = badgeBg) {
                                Text(
                                    text = if (isAm) latest.transactionType.labelAm else latest.transactionType.labelEn,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = badgeFg,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = latest.formattedAmount(),
                            style = MaterialTheme.typography.displaySmall,
                            color = if (latest.transactionType == TransactionType.DEPOSIT) DepositGreen else MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        latest.payerOrRecipient?.let { payer ->
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = (if (isAm) "ከ፦ " else "From: ") + payer,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = latest.transactionDateTimeText ?: rememberFormattedDate(latest.timestampMillis),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        latest.reference?.let { ref ->
                            Text(
                                text = (if (isAm) "መለያ፦ " else "Ref: ") + ref,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(Modifier.height(18.dp))

                        if (uiState.isSpeaking) {
                            Button(
                                onClick = onStopSpeaking,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = WarningRed,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 68.dp),
                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                                shape = RoundedCornerShape(18.dp)
                            ) {
                                Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(30.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = if (isAm) "ድምጽ አቁም" else "Stop Speaking",
                                    style = MaterialTheme.typography.titleLarge,
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            Button(
                                onClick = onReplayLatest,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 68.dp),
                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                                shape = RoundedCornerShape(18.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = null,
                                    modifier = Modifier.size(30.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = if (isAm) "የመጨረሻውን ደግመህ አንብብ" else "Replay Last Announcement",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recent Deposits Section (Home shows deposits only; full in/out stays in History tab)
        val recentDeposits = uiState.transactions.filter { it.transactionType == TransactionType.DEPOSIT }
        if (recentDeposits.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isAm) "የቅርብ ጊዜ ገቢዎች" else "Recent Deposits",
                        style = MaterialTheme.typography.titleLarge
                    )
                    TextButton(onClick = onViewAllHistory) {
                        Text(
                            text = if (isAm) "ሁሉንም እይ" else "View All",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            items(recentDeposits.take(5), key = { it.dedupKey }) { tx ->
                TransactionCard(
                    transaction = tx,
                    language = settings.uiLanguage,
                    onReplay = { onReplayTransaction(tx) }
                )
            }
        }
    }
}
