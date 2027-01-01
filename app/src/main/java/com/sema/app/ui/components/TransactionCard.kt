package com.sema.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sema.app.domain.model.AppLanguage
import com.sema.app.domain.model.ParsedTransaction
import com.sema.app.domain.model.SupportedBanks
import com.sema.app.domain.model.TransactionType
import com.sema.app.ui.theme.DebitAmber
import com.sema.app.ui.theme.DebitContainer
import com.sema.app.ui.theme.DepositContainer
import com.sema.app.ui.theme.DepositGreen
import com.sema.app.ui.theme.TransferBlue
import com.sema.app.ui.theme.TransferContainer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TransactionCard(
    transaction: ParsedTransaction,
    language: AppLanguage,
    onReplay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bankDef = SupportedBanks.byId(transaction.bankId)
    val bankTitle = if (language == AppLanguage.AMHARIC) bankDef.amharicName else bankDef.englishName

    val (badgeBg, badgeFg, typeIcon) = when (transaction.transactionType) {
        TransactionType.DEPOSIT -> Triple(DepositContainer, DepositGreen, Icons.Rounded.ArrowDownward)
        TransactionType.WITHDRAWAL -> Triple(DebitContainer, DebitAmber, Icons.Rounded.ArrowUpward)
        TransactionType.TRANSFER_OUT -> Triple(TransferContainer, TransferBlue, Icons.Rounded.SwapHoriz)
        else -> Triple(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, Icons.Rounded.SwapHoriz)
    }

    val typeLabel = if (language == AppLanguage.AMHARIC) {
        transaction.transactionType.labelAm
    } else {
        transaction.transactionType.labelEn
    }

    val dateDisplay = transaction.transactionDateTimeText ?: rememberFormattedDate(transaction.timestampMillis)
    var showRawSms by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = bankTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = badgeBg
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = typeIcon,
                            contentDescription = null,
                            tint = badgeFg,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = typeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = badgeFg,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = transaction.formattedAmount(),
                style = MaterialTheme.typography.headlineMedium,
                color = if (transaction.transactionType == TransactionType.DEPOSIT) DepositGreen else MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )

            transaction.payerOrRecipient?.let { payer ->
                Spacer(Modifier.height(6.dp))
                val prefix = when (transaction.transactionType) {
                    TransactionType.DEPOSIT -> if (language == AppLanguage.AMHARIC) "ከ፦ " else "From: "
                    else -> if (language == AppLanguage.AMHARIC) "ለ፦ " else "To: "
                }
                Text(
                    text = "$prefix$payer",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(Modifier.height(6.dp))
            Text(
                text = dateDisplay,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            transaction.reference?.let { ref ->
                Spacer(Modifier.height(2.dp))
                val refPrefix = if (language == AppLanguage.AMHARIC) "መለያ፦ " else "Ref: "
                Text(
                    text = "$refPrefix$ref",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(14.dp))

            FilledTonalButton(
                onClick = onReplay,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (language == AppLanguage.AMHARIC) "ደግመህ አንብብ" else "Read Aloud",
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center
                )
            }

            if (transaction.rawMessage.isNotBlank()) {
                TextButton(
                    onClick = { showRawSms = !showRawSms },
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text(
                        text = if (showRawSms) {
                            if (language == AppLanguage.AMHARIC) "መልእክቱን ደብቅ" else "Hide SMS"
                        } else {
                            if (language == AppLanguage.AMHARIC) "ዋናውን SMS እይ" else "View Original SMS"
                        },
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                if (showRawSms) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = transaction.rawMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun rememberFormattedDate(timestampMillis: Long): String {
    return androidx.compose.runtime.remember(timestampMillis) {
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(timestampMillis))
    }
}
