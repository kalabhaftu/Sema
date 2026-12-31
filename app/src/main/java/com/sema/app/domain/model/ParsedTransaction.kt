package com.sema.app.domain.model

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

data class ParsedTransaction(
    val bankId: BankId,
    val bankName: String,
    val transactionType: TransactionType,
    val amountMinor: Long,
    val currency: String = "ETB",
    val payerOrRecipient: String? = null,
    val accountMasked: String? = null,
    val balanceMinor: Long? = null,
    val reference: String? = null,
    val transactionDateTimeText: String? = null,
    val timestampMillis: Long,
    val senderAddress: String,
    val rawMessage: String,
    val dedupKey: String,
    val isVerifiedBank: Boolean
) {
    fun formattedAmount(): String {
        val birr = amountMinor / 100L
        val santim = kotlin.math.abs(amountMinor % 100L)
        val df = DecimalFormat("#,##0", DecimalFormatSymbols(Locale.US))
        return if (santim == 0L) {
            "${df.format(birr)}.00 $currency"
        } else {
            "${df.format(birr)}.${santim.toString().padStart(2, '0')} $currency"
        }
    }
}
