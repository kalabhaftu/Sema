package com.sema.app.domain.parser

import com.sema.app.domain.model.BankId
import com.sema.app.domain.model.ParsedTransaction
import com.sema.app.domain.model.SupportedBanks
import com.sema.app.domain.model.TransactionType

/**
 * Conservative assumed parser for Ethiopian banks without real SMS fixtures on the device
 * (Awash, Nib, COOP, Zemen, Hibret) and user-added custom senders.
 * Disabled by default and marked isVerifiedBank = false.
 */
class ExperimentalGenericBankParser(
    override val bankId: BankId
) : BankSmsParser {
    override val isVerified = false
    private val bankDef = SupportedBanks.byId(bankId)

    private val creditRegex = Regex(
        """(?:credited\s+with|deposited\s+with|deposit\s+of|received)\s+(?:ETB|Birr|Br\.?)\s*([\d,]+(?:\.\d*)?)""",
        RegexOption.IGNORE_CASE
    )
    private val debitRegex = Regex(
        """(?:debited\s+with|withdrawn|withdrawal\s+of)\s+(?:ETB|Birr|Br\.?)\s*([\d,]+(?:\.\d*)?)""",
        RegexOption.IGNORE_CASE
    )
    private val transferRegex = Regex(
        """(?:transferred|sent)\s+(?:ETB|Birr|Br\.?)\s*([\d,]+(?:\.\d*)?)""",
        RegexOption.IGNORE_CASE
    )
    private val payerRegex = Regex(
        """(?:from|by)\s+([A-Za-z][A-Za-z\s./-]{2,40}?)(?:\.|,|\s+on\s|\s+to\s|\s+with\s|$)""",
        RegexOption.IGNORE_CASE
    )

    override fun parse(senderAddress: String, rawBody: String, timestampMillis: Long): ParsedTransaction? {
        val body = AmountUtils.cleanWhitespace(rawBody)
        val lower = body.lowercase()
        if (lower.contains("otp") ||
            lower.contains("verification") ||
            lower.contains("airtime") ||
            lower.contains("insufficient") ||
            lower.contains("pin")
        ) {
            return null
        }

        val (type, amountRaw) = when {
            creditRegex.containsMatchIn(body) -> {
                TransactionType.DEPOSIT to creditRegex.find(body)!!.groupValues[1]
            }
            transferRegex.containsMatchIn(body) -> {
                TransactionType.TRANSFER_OUT to transferRegex.find(body)!!.groupValues[1]
            }
            debitRegex.containsMatchIn(body) -> {
                TransactionType.WITHDRAWAL to debitRegex.find(body)!!.groupValues[1]
            }
            else -> return null
        }

        val amount = AmountUtils.parseAmountToMinor(amountRaw) ?: return null
        val payer = if (type == TransactionType.DEPOSIT) payerRegex.find(body)?.groupValues?.get(1)?.trim() else null

        return ParsedTransaction(
            bankId = bankId,
            bankName = bankDef.englishName,
            transactionType = type,
            amountMinor = amount,
            currency = "ETB",
            payerOrRecipient = payer,
            timestampMillis = timestampMillis,
            senderAddress = senderAddress,
            rawMessage = rawBody,
            dedupKey = AmountUtils.computeDedupKey(bankId, type, null, amount, timestampMillis, rawBody),
            isVerifiedBank = false
        )
    }
}
