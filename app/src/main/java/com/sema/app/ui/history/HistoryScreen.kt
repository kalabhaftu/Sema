package com.sema.app.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sema.app.domain.model.AppLanguage
import com.sema.app.domain.model.ParsedTransaction
import com.sema.app.domain.model.TransactionType
import com.sema.app.ui.SemaUiState
import com.sema.app.ui.components.TransactionCard

private enum class HistoryFilter { ALL, DEPOSITS, OUTGOING }

@Composable
fun HistoryScreen(
    uiState: SemaUiState,
    onReplayTransaction: (ParsedTransaction) -> Unit,
    modifier: Modifier = Modifier
) {
    val lang = uiState.settings.uiLanguage
    val isAm = lang == AppLanguage.AMHARIC
    var filter by remember { mutableStateOf(HistoryFilter.ALL) }

    val filtered = remember(uiState.transactions, filter) {
        when (filter) {
            HistoryFilter.ALL -> uiState.transactions
            HistoryFilter.DEPOSITS -> uiState.transactions.filter { it.transactionType == TransactionType.DEPOSIT }
            HistoryFilter.OUTGOING -> uiState.transactions.filter {
                it.transactionType == TransactionType.WITHDRAWAL || it.transactionType == TransactionType.TRANSFER_OUT
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 18.dp, end = 18.dp, top = 16.dp)
    ) {
        Text(
            text = if (isAm) "የግብይት ታሪክ" else "Transaction History",
            style = MaterialTheme.typography.headlineMedium
        )
        Spacer(Modifier.height(12.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            FilterChip(
                selected = filter == HistoryFilter.ALL,
                onClick = { filter = HistoryFilter.ALL },
                label = { Text(if (isAm) "ሁሉም" else "All", style = MaterialTheme.typography.labelLarge) }
            )
            FilterChip(
                selected = filter == HistoryFilter.DEPOSITS,
                onClick = { filter = HistoryFilter.DEPOSITS },
                label = { Text(if (isAm) "ገቢዎች" else "Deposits", style = MaterialTheme.typography.labelLarge) }
            )
            FilterChip(
                selected = filter == HistoryFilter.OUTGOING,
                onClick = { filter = HistoryFilter.OUTGOING },
                label = { Text(if (isAm) "ወጪ/ዝውውር" else "Debits", style = MaterialTheme.typography.labelLarge) }
            )
        }
        Spacer(Modifier.height(12.dp))

        if (filtered.isEmpty()) {
            Text(
                text = if (isAm) "በዚህ ምድብ የተመዘገበ ግብይት የለም።" else "No transactions found in this category.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 24.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(filtered, key = { it.dedupKey }) { tx ->
                    TransactionCard(
                        transaction = tx,
                        language = lang,
                        onReplay = { onReplayTransaction(tx) }
                    )
                }
            }
        }
    }
}
