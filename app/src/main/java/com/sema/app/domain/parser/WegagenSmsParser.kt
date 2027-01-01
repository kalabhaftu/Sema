package com.sema.app.domain.parser

import com.sema.app.domain.model.BankId
import com.sema.app.domain.model.ParsedTransaction
import com.sema.app.domain.model.SupportedBanks
import com.sema.app.domain.model.TransactionType

class WegagenSmsParser : BankSmsParser {
    override val bankId = BankId.WEGAGEN
    override val isVerified = true
    private val bankDef = SupportedBanks.byId(BankId.WEGAGEN)

    // "Dear KALAB, A Deposit of ETB 50 has been made to your account number 1*****71830101 on 26 Dec, 2026 at 04:06 PM. Your current balance is ETB 50."
    private val depositRegex = Regex(
        """(?:A\s+)?Deposit\s+of\s+(?:ETB|Birr|Br\.?)\s*([\d,]+(?:\.\d*)?)\s+has\s+been\s+made\s+to\s+your\s+(?:account|acct|acc)(?:\s+number)?\s+(\S+)\s+on\s+([^.]+?)\.\s+Your\s+(?:current|available)\s+balance""",
        RegexOption.IGNORE_CASE
    )
    private val balanceRegex = Regex("""(?:current|available)\s+balance\s*(?:is|:)\s*(?:ETB|Birr|Br\.?)\s*([\d,]+(?:\.\d*)?)""", RegexOption.IGNORE_CASE)
    private val idRegex = Regex("""\?id=([A-Z0-9]+)""", RegexOption.IGNORE_CASE)

    override fun parse(senderAddress: String, rawBody: String, timestampMillis: Long): ParsedTransaction? {
        val body = AmountUtils.cleanWhitespace(rawBody)
        val lower = body.lowercase()
        if (lower.contains("pin is") || lower.contains("activation")) return null

        val balanceMinor = balanceRegex.find(body)?.groupValues?.get(1)?.let { AmountUtils.parseBalanceToMinor(it) }
        val ref = idRegex.find(body)?.groupValues?.get(1)

        depositRegex.find(body)?.let { m ->
            val amount = AmountUtils.parseAmountToMinor(m.groupValues[1]) ?: return null
            val acct = m.groupValues[2].trim()
            val dt = m.groupValues[3].trim()
            return ParsedTransaction(
                bankId = bankId,
                bankName = bankDef.englishName,
                transactionType = TransactionType.DEPOSIT,
                amountMinor = amount,
                currency = "ETB",
                accountMasked = acct,
                balanceMinor = balanceMinor,
                reference = ref,
                transactionDateTimeText = dt,
                timestampMillis = timestampMillis,
                senderAddress = senderAddress,
                rawMessage = rawBody,
                dedupKey = AmountUtils.computeDedupKey(bankId, TransactionType.DEPOSIT, ref, amount, timestampMillis, rawBody),
                isVerifiedBank = true
            )
        }
        return null
    }
}
