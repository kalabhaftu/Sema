package com.sema.app.domain.parser

import com.sema.app.domain.model.BankId
import com.sema.app.domain.model.ParsedTransaction
import com.sema.app.domain.model.SupportedBanks
import com.sema.app.domain.model.TransactionType

class TelebirrSmsParser : BankSmsParser {
    override val bankId = BankId.TELEBIRR
    override val isVerified = true
    private val bankDef = SupportedBanks.byId(BankId.TELEBIRR)

    // Airtime top-up must NEVER be mistaken for cash deposit
    private val airtimeReceivedRegex = Regex(
        """you\s+have\s+received\s+ETB\s*([\d,]+(?:\.\d*)?)\s+airtime\s+from\s+([^\s]+)\s+on\s+(\d{2}/\d{2}/\d{4}\s+\d{2}:\d{2}:\d{2})\.\s+Your\s+transaction\s+number\s+is\s+([A-Z0-9]+)""",
        RegexOption.IGNORE_CASE
    )

    // P2P received: "You have received ETB 6.00 from Fanuel Haftu(2519****0340) on 08/10/2026 11:08:46. Your transaction number is DJ88JWBZCE."
    private val p2pReceivedRegex = Regex(
        """you\s+have\s+received\s+ETB\s*([\d,]+(?:\.\d*)?)\s+from\s+(.+?)\(([^)]+)\)(?:\s+\d+)?\s+on\s+(\d{2}/\d{2}/\d{4}\s+\d{2}:\d{2}:\d{2})\.\s+Your\s+transaction\s+number\s+is\s+([A-Z0-9]+)""",
        RegexOption.IGNORE_CASE
    )

    // Bank-to-telebirr: "You have received ETB 470.00 by transaction number DKM9IXODAV on 2026-11-22 18:35:17 from Bank of Abyssinia to your telebirr Account 251914160541 - Kalab..."
    private val bankToTelebirrRegex = Regex(
        """you\s+have\s+received\s+ETB\s*([\d,]+(?:\.\d*)?)\s+by\s+transaction\s+number\s+([A-Z0-9]+)\s+on\s+(\d{4}-\d{2}-\d{2}\s+\d{2}:\d{2}:\d{2})\s+from\s+(.+?)\s+to\s+your\s+telebirr\s+Account""",
        RegexOption.IGNORE_CASE
    )

    // Agent deposit: "Your telebirr account 251947390345 has been credited with ETB 200.00 on 29/03/2024 14:04:52 via telebirr agent 382438. Your transaction number is BCT9IUB64Z."
    private val agentCreditRegex = Regex(
        """telebirr\s+account\s+(\S+)\s+has\s+been\s+credited\s+with\s+ETB\s*([\d,]+(?:\.\d*)?)\s+on\s+(\d{2}/\d{2}/\d{4}\s+\d{2}:\d{2}:\d{2})\s+via\s+(.+?)\.\s+Your\s+transaction\s+number\s+is\s+([A-Z0-9]+)""",
        RegexOption.IGNORE_CASE
    )

    // Outgoing P2P or Bank transfer
    private val transferOutRegex = Regex(
        """you\s+have\s+transferred\s+ETB\s*([\d,]+(?:\.\d*)?)\s+(?:successfully\s+from\s+your\s+telebirr\s+account\s+\S+\s+to\s+(.+?)\s+account\s+number\s+\S+|to\s+(.+?)\s*\([^)]+\))\s+on\s+(\d{2}/\d{2}/\d{4}\s+\d{2}:\d{2}:\d{2})\.""",
        RegexOption.IGNORE_CASE
    )

    // Agent debit / ATM withdrawal
    private val debitedRegex = Regex(
        """(?:telebirr\s+account\s+(\S+)\s+has\s+been\s+debited\s+with|request\s+to\s+withdraw)\s+ETB\s*([\d,]+(?:\.\d*)?)""",
        RegexOption.IGNORE_CASE
    )

    private val txNumRegex = Regex("""transaction\s+number\s+(?:is\s+)?([A-Z0-9]+)""", RegexOption.IGNORE_CASE)
    private val balanceRegex = Regex("""(?:current(?:\s+E-Money)?(?:\s+Account)?\s+balance\s+is)\s+ETB\s*([\d,]+(?:\.\d*)?)""", RegexOption.IGNORE_CASE)

    override fun parse(senderAddress: String, rawBody: String, timestampMillis: Long): ParsedTransaction? {
        val body = AmountUtils.cleanWhitespace(rawBody)
        val lower = body.lowercase()
        if (lower.contains("verification code") ||
            lower.contains("insufficient balance") ||
            lower.contains("pin or password is incorrect") ||
            lower.contains("atm withdrawal secret code") ||
            lower.contains("card ok")
        ) {
            return null
        }

        val balanceMinor = balanceRegex.find(body)?.groupValues?.get(1)?.let { AmountUtils.parseBalanceToMinor(it) }
        val genericRef = txNumRegex.find(body)?.groupValues?.get(1)

        // Airtime received -> AIRTIME (not cash deposit)
        airtimeReceivedRegex.find(body)?.let { m ->
            val amount = AmountUtils.parseAmountToMinor(m.groupValues[1]) ?: return null
            return buildTx(TransactionType.AIRTIME, amount, m.groupValues[2], null, balanceMinor, m.groupValues[4], m.groupValues[3], timestampMillis, senderAddress, rawBody)
        }

        // P2P received
        p2pReceivedRegex.find(body)?.let { m ->
            val amount = AmountUtils.parseAmountToMinor(m.groupValues[1]) ?: return null
            val payer = m.groupValues[2].trim()
            return buildTx(TransactionType.DEPOSIT, amount, payer, null, balanceMinor, m.groupValues[5], m.groupValues[4], timestampMillis, senderAddress, rawBody)
        }

        // Bank -> telebirr
        bankToTelebirrRegex.find(body)?.let { m ->
            val amount = AmountUtils.parseAmountToMinor(m.groupValues[1]) ?: return null
            val ref = m.groupValues[2].trim()
            val dt = m.groupValues[3].trim()
            val sourceBank = m.groupValues[4].trim()
            return buildTx(TransactionType.DEPOSIT, amount, sourceBank, null, balanceMinor, ref, dt, timestampMillis, senderAddress, rawBody)
        }

        // Agent credit
        agentCreditRegex.find(body)?.let { m ->
            val amount = AmountUtils.parseAmountToMinor(m.groupValues[2]) ?: return null
            return buildTx(TransactionType.DEPOSIT, amount, m.groupValues[4].trim(), m.groupValues[1], balanceMinor, m.groupValues[5], m.groupValues[3], timestampMillis, senderAddress, rawBody)
        }

        // Outgoing transfer
        transferOutRegex.find(body)?.let { m ->
            val amount = AmountUtils.parseAmountToMinor(m.groupValues[1]) ?: return null
            val recipient = (m.groupValues[2].ifBlank { m.groupValues[3] }).trim()
            return buildTx(TransactionType.TRANSFER_OUT, amount, recipient, null, balanceMinor, genericRef, m.groupValues[4], timestampMillis, senderAddress, rawBody)
        }

        // Debited / Cash out
        debitedRegex.find(body)?.let { m ->
            val amount = AmountUtils.parseAmountToMinor(m.groupValues[2]) ?: return null
            return buildTx(TransactionType.WITHDRAWAL, amount, null, m.groupValues[1].ifBlank { null }, balanceMinor, genericRef, null, timestampMillis, senderAddress, rawBody)
        }

        return null
    }

    private fun buildTx(
        type: TransactionType,
        amountMinor: Long,
        payerOrRecipient: String?,
        acct: String?,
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
