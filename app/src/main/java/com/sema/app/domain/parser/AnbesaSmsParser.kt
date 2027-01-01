package com.sema.app.domain.parser

import com.sema.app.domain.model.BankId
import com.sema.app.domain.model.ParsedTransaction
import com.sema.app.domain.model.SupportedBanks
import com.sema.app.domain.model.TransactionType

class AnbesaSmsParser : BankSmsParser {
    override val bankId = BankId.ANBESA
    override val isVerified = true
    private val bankDef = SupportedBanks.byId(BankId.ANBESA)

    // Verified BF6 deposit format:
    // "Dear customer, your account ******44638 has been credited with ETB 2,500 from GENFEL by KIDSTI MARIAM MITHGIGAZ MENDER EDIR on 2026-11-16 12:12. Your Current balance is ETB 4,041.27. For any query..."
    private val creditByFirstRegex = Regex(
        """(?:account|acct|acc|a/c)\s+(\S+)\s+(?:has\s+been|is|was)\s+credited\s+by\s+(.+?)\s+with\s+(?:ETB|Birr|Br\.?)\s*([\d,]+(?:\.\d*)?)""",
        RegexOption.IGNORE_CASE
    )
    private val creditWithSenderRegex = Regex(
        """(?:account|acct|acc|a/c)\s+(\S+)\s+(?:has\s+been|is|was)\s+credited\s+with\s+(?:ETB|Birr|Br\.?)\s*([\d,]+(?:\.\d*)?)\s+(?:from|by)\s+(.+?)\s+on\s+([^.]+?)\.(?:\s+Your\s+(?:Current|Available)\s+balance|$)""",
        RegexOption.IGNORE_CASE
    )
    private val creditSimpleRegex = Regex(
        """(?:account|acct|acc|a/c)\s+(\S+)\s+(?:has\s+been|is|was)\s+credited\s+with\s+(?:ETB|Birr|Br\.?)\s*([\d,]+(?:\.\d*)?)(?:\s+on\s+([^.]+?))?\.""",
        RegexOption.IGNORE_CASE
    )
    private val balanceRegex = Regex(
        """(?:current|available)\s+balance\s*(?:is|:)\s*(?:ETB|Birr|Br\.?)\s*([\d,]+(?:\.\d*)?)""",
        RegexOption.IGNORE_CASE
    )
    private val txIdRegex = Regex(
        """Transaction\s+ID\s*:\s*([A-Za-z0-9]+)""",
        RegexOption.IGNORE_CASE
    )

    override fun parse(senderAddress: String, rawBody: String, timestampMillis: Long): ParsedTransaction? {
        val body = AmountUtils.cleanWhitespace(rawBody)
        val lower = body.lowercase()

        // Ignore bill payment reminders, promos, fraud warnings, USSD notices, and bill receipts
        if (
            lower.contains("please pay") ||
            lower.contains("for bill ") ||
            lower.contains("anbesaplus") ||
            lower.contains("ussd") ||
            lower.contains("google play") ||
            body.contains("አጭበርባሪዎች") ||
            body.contains("አንበሳ ፕላስ")
        ) {
            return null
        }

        val balanceMinor = balanceRegex.find(body)?.groupValues?.get(1)?.let { AmountUtils.parseBalanceToMinor(it) }
        val ref = txIdRegex.find(body)?.groupValues?.get(1)

        creditByFirstRegex.find(body)?.let { m ->
            val acct = m.groupValues[1].trim()
            val payer = m.groupValues[2].trim().trimEnd(',', '.').ifBlank { null }
            val amount = AmountUtils.parseAmountToMinor(m.groupValues[3]) ?: return null
            return ParsedTransaction(
                bankId = bankId,
                bankName = bankDef.englishName,
                transactionType = TransactionType.DEPOSIT,
                amountMinor = amount,
                currency = "ETB",
                payerOrRecipient = payer,
                accountMasked = acct,
                balanceMinor = balanceMinor,
                reference = ref,
                timestampMillis = timestampMillis,
                senderAddress = senderAddress,
                rawMessage = rawBody,
                dedupKey = AmountUtils.computeDedupKey(bankId, TransactionType.DEPOSIT, ref, amount, timestampMillis, rawBody),
                isVerifiedBank = true
            )
        }

        creditWithSenderRegex.find(body)?.let { m ->
            val acct = m.groupValues[1].trim()
            val amount = AmountUtils.parseAmountToMinor(m.groupValues[2]) ?: return null
            val payerRaw = m.groupValues[3].trim()
            // If formatted as "<location> by <payer>", keep the payer portion cleanly
            val payer = if (payerRaw.contains(" by ", ignoreCase = true)) {
                payerRaw.substringAfterLast(" by ").trim()
            } else {
                payerRaw
            }.ifBlank { null }
            val dt = m.groupValues[4].trim().ifBlank { null }
            return ParsedTransaction(
                bankId = bankId,
                bankName = bankDef.englishName,
                transactionType = TransactionType.DEPOSIT,
                amountMinor = amount,
                currency = "ETB",
                payerOrRecipient = payer,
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

        creditSimpleRegex.find(body)?.let { m ->
            val acct = m.groupValues[1].trim()
            val amount = AmountUtils.parseAmountToMinor(m.groupValues[2]) ?: return null
            val dt = m.groupValues.getOrNull(3)?.trim()?.ifBlank { null }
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
