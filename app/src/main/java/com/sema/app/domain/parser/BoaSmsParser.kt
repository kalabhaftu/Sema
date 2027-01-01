package com.sema.app.domain.parser

import com.sema.app.domain.model.BankId
import com.sema.app.domain.model.ParsedTransaction
import com.sema.app.domain.model.SupportedBanks
import com.sema.app.domain.model.TransactionType

class BoaSmsParser : BankSmsParser {
    override val bankId = BankId.BOA
    override val isVerified = true
    private val bankDef = SupportedBanks.byId(BankId.BOA)

    // "your account 2*****78 was credited with ETB 1,500.00 by Fanuel Haftu Gebremariam. Available Balance: ETB 2,341.64."
    // "your account 2*****78 was credited with ETB 300.00 from Telebirr by Reference DIN02T4AWS. Available Balance: ETB 1,219.27."
    private val creditedTelebirrRegex = Regex(
        """(?:account|acct|acc|a/c)\s+(\S+)\s+(?:has\s+been|is|was)\s+credited\s+with\s+(?:ETB|Birr|Br\.?)\s*([\d,]+(?:\.\d*)?)\s+from\s+Telebirr\s+by\s+Reference\s+([A-Z0-9]+)\.""",
        RegexOption.IGNORE_CASE
    )
    private val creditedByRegex = Regex(
        """(?:account|acct|acc|a/c)\s+(\S+)\s+(?:has\s+been|is|was)\s+credited\s+(?:with\s+(?:ETB|Birr|Br\.?)\s*([\d,]+(?:\.\d*)?)\s+(?:by|from)\s+(.+?)|(?:by|from)\s+(.+?)\s+with\s+(?:ETB|Birr|Br\.?)\s*([\d,]+(?:\.\d*)?))\s*\.\s*(?:Available|Current)\s+Balance""",
        RegexOption.IGNORE_CASE
    )
    private val debitedRegex = Regex(
        """(?:account|acct|acc|a/c)\s+(\S+)\s+(?:has\s+been|is|was)\s+debited\s+(?:with|by)\s+(?:ETB|Birr|Br\.?)\s*([\d,]+(?:\.\d*)?)\b""",
        RegexOption.IGNORE_CASE
    )
    private val balanceRegex = Regex("""(?:Available|Current)\s+Balance\s*(?::|is)\s*(?:ETB|Birr|Br\.?)\s*([\d,]+(?:\.\d*)?)""", RegexOption.IGNORE_CASE)
    private val trxRegex = Regex("""\?trx=([A-Z0-9]+)""", RegexOption.IGNORE_CASE)

    override fun parse(senderAddress: String, rawBody: String, timestampMillis: Long): ParsedTransaction? {
        val body = AmountUtils.cleanWhitespace(rawBody)
        val lower = body.lowercase()
        if (lower.contains("your otp") || lower.contains("secret code") || lower.contains("atm card is ready")) {
            return null
        }

        val balanceMinor = balanceRegex.find(body)?.groupValues?.get(1)?.let { AmountUtils.parseBalanceToMinor(it) }
        val slipTrx = trxRegex.find(body)?.groupValues?.get(1)

        creditedTelebirrRegex.find(body)?.let { m ->
            val acct = m.groupValues[1]
            val amount = AmountUtils.parseAmountToMinor(m.groupValues[2]) ?: return null
            val ref = m.groupValues[3].trim()
            return buildTx(TransactionType.DEPOSIT, amount, "Telebirr", acct, balanceMinor, ref, timestampMillis, senderAddress, rawBody)
        }

        creditedByRegex.find(body)?.let { m ->
            val acct = m.groupValues[1]
            val rawAmount = m.groupValues[2].ifBlank { m.groupValues[5] }
            val amount = AmountUtils.parseAmountToMinor(rawAmount) ?: return null
            val rawPayer = m.groupValues[3].ifBlank { m.groupValues[4] }.trim()
            val payer = if (rawPayer.startsWith("Atm Recycler", ignoreCase = true)) null else rawPayer
            return buildTx(TransactionType.DEPOSIT, amount, payer, acct, balanceMinor, slipTrx, timestampMillis, senderAddress, rawBody)
        }

        debitedRegex.find(body)?.let { m ->
            val acct = m.groupValues[1]
            val amount = AmountUtils.parseAmountToMinor(m.groupValues[2]) ?: return null
            return buildTx(TransactionType.WITHDRAWAL, amount, null, acct, balanceMinor, slipTrx, timestampMillis, senderAddress, rawBody)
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
        timestampMillis = timestampMillis,
        senderAddress = senderAddress,
        rawMessage = rawBody,
        dedupKey = AmountUtils.computeDedupKey(bankId, type, ref, amountMinor, timestampMillis, rawBody),
        isVerifiedBank = true
    )
}
