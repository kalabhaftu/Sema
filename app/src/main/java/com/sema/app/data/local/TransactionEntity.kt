package com.sema.app.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.sema.app.domain.model.BankId
import com.sema.app.domain.model.ParsedTransaction
import com.sema.app.domain.model.TransactionType

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["dedupKey"], unique = true),
        Index(value = ["timestampMillis"])
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val bankId: String,
    val bankName: String,
    val transactionType: String,
    val amountMinor: Long,
    val currency: String,
    val payerOrRecipient: String?,
    val accountMasked: String?,
    val balanceMinor: Long?,
    val reference: String?,
    val transactionDateTimeText: String?,
    val timestampMillis: Long,
    val senderAddress: String,
    val rawMessage: String,
    val dedupKey: String,
    val isVerifiedBank: Boolean
) {
    fun toDomain(): ParsedTransaction = ParsedTransaction(
        bankId = BankId.fromId(bankId) ?: BankId.CUSTOM,
        bankName = bankName,
        transactionType = TransactionType.entries.firstOrNull { it.name == transactionType }
            ?: TransactionType.NON_TRANSACTION,
        amountMinor = amountMinor,
        currency = currency,
        payerOrRecipient = payerOrRecipient,
        accountMasked = accountMasked,
        balanceMinor = balanceMinor,
        reference = reference,
        transactionDateTimeText = transactionDateTimeText,
        timestampMillis = timestampMillis,
        senderAddress = senderAddress,
        rawMessage = rawMessage,
        dedupKey = dedupKey,
        isVerifiedBank = isVerifiedBank
    )

    companion object {
        fun fromDomain(tx: ParsedTransaction): TransactionEntity = TransactionEntity(
            bankId = tx.bankId.id,
            bankName = tx.bankName,
            transactionType = tx.transactionType.name,
            amountMinor = tx.amountMinor,
            currency = tx.currency,
            payerOrRecipient = tx.payerOrRecipient,
            accountMasked = tx.accountMasked,
            balanceMinor = tx.balanceMinor,
            reference = tx.reference,
            transactionDateTimeText = tx.transactionDateTimeText,
            timestampMillis = tx.timestampMillis,
            senderAddress = tx.senderAddress,
            rawMessage = tx.rawMessage,
            dedupKey = tx.dedupKey,
            isVerifiedBank = tx.isVerifiedBank
        )
    }
}
