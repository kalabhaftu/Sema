package com.sema.app.domain.parser

import com.sema.app.domain.model.BankId
import com.sema.app.domain.model.ParsedTransaction
import com.sema.app.domain.model.SupportedBanks
import com.sema.app.domain.model.TransactionType

class DecsiSmsParser : BankSmsParser {
    override val bankId = BankId.DECSI
    override val isVerified = true
    private val bankDef = SupportedBanks.byId(BankId.DECSI)

    // Real deposit:
    // "Dear MR HAFTU GEBREMARIAM GEZAHAGN your Account 1019*****9402 has been credited with ETB 9000.00 via P2P payment. Your Current Balance is ETB 9000.00. Thank you for Banking with Adopay! https://mobileapp1.adopays.com/api/v1/ethbridge/transactions/reference-number/181318101178"
    private val creditedByFirstRegex = Regex(
        """(?:account|acct|acc|a/c)\s+(\S+)\s+(?:has\s+been|is|was)\s+credited\s+by\s+(.+?)\s+with\s+(?:ETB|Birr|Br\.?)\s*([\d,]+(?:\.\d*)?)""",
        RegexOption.IGNORE_CASE
    )
    private val creditedWithRegex = Regex(
        """(?:account|acct|acc|a/c)\s+(\S+)\s+(?:has\s+been|is|was)\s+credited\s+with\s+(?:ETB|Birr|Br\.?)\s*([\d,]+(?:\.\d*)?)(?:\s+(?:from|by)\s+(.+?))?(?:\s+via\s+|\s*\.|\s+Your\b)""",
        RegexOption.IGNORE_CASE
    )
    private val debitedRegex = Regex(
        """(?:account|acct|acc|a/c)\s+(\S+)\s+(?:has\s+been|is|was)\s+debited\s+(?:with|by)\s+(?:ETB|Birr|Br\.?)\s*([\d,]+(?:\.\d*)?)""",
        RegexOption.IGNORE_CASE
    )
    private val balanceRegex = Regex(
        """(?:current|available)\s+balance\s*(?:is|:)\s*(?:ETB|Birr|Br\.?)\s*([\d,]+(?:\.\d*)?)""",
        RegexOption.IGNORE_CASE
    )
    private val refRegex = Regex("""reference-number/([A-Za-z0-9_-]+)""", RegexOption.IGNORE_CASE)

    override fun parse(senderAddress: String, rawBody: String, timestampMillis: Long): ParsedTransaction? {
        val body = AmountUtils.cleanWhitespace(rawBody)
        val lower = body.lowercase()
        if (lower.contains("otp") || lower.contains("pin")) return null

        val balanceMinor = balanceRegex.find(body)?.groupValues?.get(1)?.let { AmountUtils.parseBalanceToMinor(it) }
        val ref = refRegex.find(body)?.groupValues?.get(1)

        creditedByFirstRegex.find(body)?.let { m ->
            val acct = m.groupValues[1].trim()
            val payer = m.groupValues[2].trim().trimEnd(',', '.')
            val amount = AmountUtils.parseAmountToMinor(m.groupValues[3]) ?: return null
            return buildTx(TransactionType.DEPOSIT, amount, payer, acct, balanceMinor, ref, timestampMillis, senderAddress, rawBody)
        }

        creditedWithRegex.find(body)?.let { m ->
            val acct = m.groupValues[1].trim()
            val amount = AmountUtils.parseAmountToMinor(m.groupValues[2]) ?: return null
            val payer = m.groupValues[3].trim().trimEnd(',', '.').ifBlank { null }
            return buildTx(TransactionType.DEPOSIT, amount, payer, acct, balanceMinor, ref, timestampMillis, senderAddress, rawBody)
        }

        debitedRegex.find(body)?.let { m ->
            val acct = m.groupValues[1].trim()
            val amount = AmountUtils.parseAmountToMinor(m.groupValues[2]) ?: return null
            return buildTx(TransactionType.WITHDRAWAL, amount, null, acct, balanceMinor, ref, timestampMillis, senderAddress, rawBody)
        }

        return null
    }

    private fun buildTx(
        type: TransactionType,
        amountMinor: Long,
        payer: String?,
        acct: String?,
        balanceMinor: Long?,
        ref: String?,
        timestampMillis: Long,
        senderAddress: String,
        rawBody: String
    ) = ParsedTransaction(
        bankId = bankId,
        bankName = bankDef.englishName,
        transactionType = type,
        amountMinor = amountMinor,
        currency = "ETB",
        payerOrRecipient = payer,
        accountMasked = acct,
        balanceMinor = balanceMinor,
        reference = ref,
        timestampMillis = timestampMillis,
        senderAddress = senderAddress,
        rawMessage = rawBody,
        dedupKey = AmountUtils.computeDedupKey(bankId, type, ref, amountMinor, timestampMillis, rawBody),
        isVerifiedBank = true
    )
}
