package com.sema.app.domain.parser

import com.sema.app.domain.model.BankId
import com.sema.app.domain.model.ParsedTransaction
import com.sema.app.domain.model.SupportedBanks
import com.sema.app.domain.model.TransactionType

class CbeBirrSmsParser : BankSmsParser {
    override val bankId = BankId.CBE_BIRR
    override val isVerified = true
    private val bankDef = SupportedBanks.byId(BankId.CBE_BIRR)

    private val airtimeReceivedRegex = Regex("""received\s+([\d,]+(?:\.\d*)?)\s*Br\.?\s+airtime\s+from\s+([^on]+)""", RegexOption.IGNORE_CASE)
    private val creditedRegex = Regex(
        """CBE\s+Birr\s+account\s+has\s+been\s+credited\s+with\s+([\d,]+(?:\.\d*)?)\s*Br\.?\s+on\s+(\d{2}/\d{2}/\d{2,4}\s+\d{2}:\d{2}),\s*Txn\s+ID\s+([A-Z0-9]+)""",
        RegexOption.IGNORE_CASE
    )
    private val transferRegex = Regex(
        """(?:have\s+made\s+([\d,]+(?:\.\d*)?)\s*Br\.?\s+transfer\s+to\s+.+?\s+by\s+Account\s+Number\s+\S+\s*-\s*(.+?)|have\s+successfully\s+transferred\s+([\d,]+(?:\.\d*)?)\s*Br\.?\s+to\s+[^-]+-(.+?)|have\s+sent\s+([\d,]+(?:\.\d*)?)\s*Br\.?\s+to\s+(.+?))\s+on\s+(\d{2}[-/]\d{2}[-/]\d{2,4}\s+\d{2}:\d{2}(?::\d{2})?)""",
        RegexOption.IGNORE_CASE
    )
    private val balanceRegex = Regex("""balance\s+is\s+([\d,]+(?:\.\d*)?)\s*Br\.?""", RegexOption.IGNORE_CASE)
    private val txnIdRegex = Regex("""Txn\s+ID\s+([A-Z0-9]+)""", RegexOption.IGNORE_CASE)

    override fun parse(senderAddress: String, rawBody: String, timestampMillis: Long): ParsedTransaction? {
        val body = AmountUtils.cleanWhitespace(rawBody)
        val lower = body.lowercase()
        if (lower.contains("otp") || lower.contains("security credential")) return null

        val balanceMinor = balanceRegex.find(body)?.groupValues?.get(1)?.let { AmountUtils.parseBalanceToMinor(it) }
        val txnId = txnIdRegex.find(body)?.groupValues?.get(1)

        airtimeReceivedRegex.find(body)?.let { m ->
            val amount = AmountUtils.parseAmountToMinor(m.groupValues[1]) ?: return null
            return buildTx(TransactionType.AIRTIME, amount, m.groupValues[2].trim(), balanceMinor, txnId, null, timestampMillis, senderAddress, rawBody)
        }

        creditedRegex.find(body)?.let { m ->
            val amount = AmountUtils.parseAmountToMinor(m.groupValues[1]) ?: return null
            return buildTx(TransactionType.DEPOSIT, amount, null, balanceMinor, m.groupValues[3].trim(), m.groupValues[2].trim(), timestampMillis, senderAddress, rawBody)
        }

        transferRegex.find(body)?.let { m ->
            val rawAmt = m.groupValues[1].ifBlank { m.groupValues[3].ifBlank { m.groupValues[5] } }
            val recipient = m.groupValues[2].ifBlank { m.groupValues[4].ifBlank { m.groupValues[6] } }.trim()
            val dt = m.groupValues[7].trim()
            val amount = AmountUtils.parseAmountToMinor(rawAmt) ?: return null
            return buildTx(TransactionType.TRANSFER_OUT, amount, recipient, balanceMinor, txnId, dt, timestampMillis, senderAddress, rawBody)
        }

        return null
    }

    private fun buildTx(
        type: TransactionType,
        amountMinor: Long,
        payerOrRecipient: String?,
        balanceMinor: Long?,
        ref: String?,
        dtText: String?,
        timestampMillis: Long,
        senderAddress: String,
        rawBody: String
    ) = ParsedTransaction(
        bankId = bankId,
        bankName = bankDef.englishName,
        transactionType = type,
        amountMinor = amountMinor,
        currency = "ETB",
        payerOrRecipient = payerOrRecipient?.ifBlank { null },
        balanceMinor = balanceMinor,
        reference = ref,
        transactionDateTimeText = dtText,
        timestampMillis = timestampMillis,
        senderAddress = senderAddress,
        rawMessage = rawBody,
        dedupKey = AmountUtils.computeDedupKey(bankId, type, ref, amountMinor, timestampMillis, rawBody),
        isVerifiedBank = true
    )
}
