package com.sema.app.domain.parser

import com.sema.app.domain.model.BankId
import com.sema.app.domain.model.ParsedTransaction
import com.sema.app.domain.model.SupportedBanks
import com.sema.app.domain.model.TransactionType

class DashenSmsParser : BankSmsParser {
    override val bankId = BankId.DASHEN
    override val isVerified = true
    private val bankDef = SupportedBanks.byId(BankId.DASHEN)

    private val creditedWithSenderRegex = Regex(
        """(?:account|acct|acc|a/c)\s+'?([^'\s]+)'?\s+(?:is|has\s+been|was)\s+credited\s+with\s+(?:ETB|Birr|Br\.?)\s*([\d,]+(?:\.\d*)?)\s+(?:from|by)\s+.+?\s+Sender\s+Name:\s*([^,]+),.*?on\s+(\d{2}/\d{2}/\d{4}\s+at\s+\d{2}:\d{2}:\d{2}\s*[AP]M)""",
        RegexOption.IGNORE_CASE
    )
    private val creditedPlainRegex = Regex(
        """(?:account|acct|acc|a/c)\s+'?([^'\s]+)'?\s+(?:is|has\s+been|was)\s+credited\s+with\s+(?:ETB|Birr|Br\.?)\s*([\d,]+(?:\.\d*)?)\s+on\s+(\d{2}/\d{2}/\d{4}\s+at\s+\d{2}:\d{2}:\d{2}\s*[AP]M)""",
        RegexOption.IGNORE_CASE
    )
    private val debitedRegex = Regex(
        """(?:account|acct|acc|a/c)\s+'?([^'\s]+)'?\s+(?:is|has\s+been|was)\s+debited\s+(?:with|by)\s+(?:ETB|Birr|Br\.?)\s*([\d,]+(?:\.\d*)?)\s+on\s+(\d{2}/\d{2}/\d{4}\s+at\s+\d{2}:\d{2}:\d{2}\s*[AP]M)""",
        RegexOption.IGNORE_CASE
    )
    private val transferRegex = Regex(
        """successfully\s+transferred\s+ETB\s*([\d,]+(?:\.\d*)?)\s+from\s+account\s+number\s+(\S+)\s+to\s+(.+?)'s\s+account.*?transaction\s+reference:\s*([A-Z0-9]+)""",
        RegexOption.IGNORE_CASE
    )
    private val balanceRegex = Regex("""current\s+balance\s+is\s+ETB\s*([\d,]*\.\d*)""", RegexOption.IGNORE_CASE)

    override fun parse(senderAddress: String, rawBody: String, timestampMillis: Long): ParsedTransaction? {
        val body = AmountUtils.cleanWhitespace(rawBody)
        val lower = body.lowercase()
        if (lower.contains("verification passcode") || lower.contains("pin has been set")) return null

        val balanceMinor = balanceRegex.find(body)?.groupValues?.get(1)?.let { AmountUtils.parseBalanceToMinor(it) }

        creditedWithSenderRegex.find(body)?.let { m ->
            val amount = AmountUtils.parseAmountToMinor(m.groupValues[2]) ?: return null
            return buildTx(TransactionType.DEPOSIT, amount, m.groupValues[3].trim(), m.groupValues[1], balanceMinor, null, m.groupValues[4].trim(), timestampMillis, senderAddress, rawBody)
        }

        creditedPlainRegex.find(body)?.let { m ->
            val amount = AmountUtils.parseAmountToMinor(m.groupValues[2]) ?: return null
            return buildTx(TransactionType.DEPOSIT, amount, null, m.groupValues[1], balanceMinor, null, m.groupValues[3].trim(), timestampMillis, senderAddress, rawBody)
        }

        transferRegex.find(body)?.let { m ->
            val amount = AmountUtils.parseAmountToMinor(m.groupValues[1]) ?: return null
            return buildTx(TransactionType.TRANSFER_OUT, amount, m.groupValues[3].trim(), m.groupValues[2], balanceMinor, m.groupValues[4].trim(), null, timestampMillis, senderAddress, rawBody)
        }

        debitedRegex.find(body)?.let { m ->
            val amount = AmountUtils.parseAmountToMinor(m.groupValues[2]) ?: return null
            return buildTx(TransactionType.WITHDRAWAL, amount, null, m.groupValues[1], balanceMinor, null, m.groupValues[3].trim(), timestampMillis, senderAddress, rawBody)
        }

        return null
    }

    private fun buildTx(
        type: TransactionType,
        amountMinor: Long,
        payer: String?,
        acct: String,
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
        payerOrRecipient = payer?.ifBlank { null },
        accountMasked = acct,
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
