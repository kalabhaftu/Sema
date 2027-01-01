package com.sema.app.domain.parser

import com.sema.app.domain.model.BankId
import com.sema.app.domain.model.ParsedTransaction
import com.sema.app.domain.model.SupportedBanks
import com.sema.app.domain.model.TransactionType

class CbeSmsParser : BankSmsParser {
    override val bankId = BankId.CBE
    override val isVerified = true

    private val bankDef = SupportedBanks.byId(BankId.CBE)

    // 1. Mobile / P2P credit: "Your Account 1***5404 has been Credited with ETB 600.00 from Haftu G/mariam, on 13/04/2026 at 08:37:28 with Ref No FT26103Y9ZW7 Your Current Balance is ETB 902.67"
    private val creditedWithSenderRegex = Regex(
        """account\s+(\S+)\s+has\s+been\s+credited\s+with\s+ETB\s*([\d,]+(?:\.\d*)?)\s+from\s+(.+?),\s+on\s+(\d{2}/\d{2}/\d{4})\s+at\s+(\d{2}:\d{2}:\d{2})\s+with\s+Ref\s+No\s+([A-Z0-9]+)""",
        RegexOption.IGNORE_CASE
    )

    // 2. Newer mobile banking credit: "You have received ETB 4,600.00 from account 1********2988 (Gebrekidan Redaei Abrha) to your account 1********5404. Your current balance is ETB 10,072.56"
    private val receivedFromAccountRegex = Regex(
        """you\s+have\s+received\s+ETB\s*([\d,]+(?:\.\d*)?)\s+from\s+account\s+\S+\s*\(([^)]+)\)\s+to\s+your\s+account\s+(\S+?)\.""",
        RegexOption.IGNORE_CASE
    )

    // 2b. Branch / inter-branch credit with payer before amount:
    // "Dear Haftu your Account 1********1291 has been credited by Measho Yikun Weldearegay with ETB 18000.00. Your Current Balance is ETB 31533.33."
    private val creditedByWithAmountRegex = Regex(
        """account\s+(\S+)\s+has\s+been\s+credited\s+by\s+(.+?)\s+with\s+ETB\s*([\d,]+(?:\.\d*)?)\b""",
        RegexOption.IGNORE_CASE
    )

    // 3. Branch / generic credit without payer: "your Account 1********5404 has been credited with ETB 5550.00. Your Current Balance is ETB 5552.56 ... BranchReceipt/FT263608W000&"
    private val branchCreditedRegex = Regex(
        """account\s+(\S+)\s+has\s+been\s+credited\s+with\s+ETB\s*([\d,]+(?:\.\d*)?)\b""",
        RegexOption.IGNORE_CASE
    )

    // 4a. Outgoing transfer (apps.cbe): "You have transfered ETB 3,500.00 to Miss Tmnit on 05/05/2026 at 11:41:56 from your account 1*********5404"
    private val transferedToRegex = Regex(
        """you\s+have\s+transfer+ed\s+ETB\s*([\d,]+(?:\.\d*)?)\s+to\s+(.+?)\s+on\s+(\d{2}/\d{2}/\d{4})\s+at\s+(\d{2}:\d{2}:\d{2})\s+from\s+your\s+account\s+(\S+?)\.""",
        RegexOption.IGNORE_CASE
    )

    // 4b. Outgoing transfer (mbreciept): "You have successfully transferred ETB 9,700.00 from account 1********5404 to account 1********9227 (Medrek Gebremeden Kelkil)"
    private val transferredAccountRegex = Regex(
        """you\s+have\s+successfully\s+transfer+ed\s+ETB\s*([\d,]+(?:\.\d*)?)\s+from\s+account\s+(\S+)\s+to\s+account\s+\S+\s*\(([^)]+)\)""",
        RegexOption.IGNORE_CASE
    )

    // 5a. Debit: "Account 1*********5404 has been debited with ETB 15.00"
    private val debitedRegex = Regex(
        """account\s+(\S+)\s+has\s+been\s+debited\s+with\s+ETB\s*([\d,]+(?:\.\d*)?)""",
        RegexOption.IGNORE_CASE
    )

    // 5b. Debit transaction: "A debit transaction of ETB 7.00 has occurred on your account 1********5404"
    // Also handles trailing period like "ETB 5.0. has occurred"
    private val debitTransactionRegex = Regex(
        """a\s+debit\s+transaction\s+of\s+ETB\s*([\d,]+(?:\.\d*)?)\.?\s+has\s+occurred\s+on\s+your\s+account\s+(\S+?)\.""",
        RegexOption.IGNORE_CASE
    )

    private val balanceRegex = Regex(
        """current\s+balance\s+is\s+ETB\s*([\d,]+(?:\.\d*)?)""",
        RegexOption.IGNORE_CASE
    )

    private val receiptRefRegex = Regex(
        """(?:BranchReceipt/|id=|Mbreciept\.cbe\.com\.et/|mbreciept\.cbe\.com\.et/(?:v2-)?)([A-Za-z0-9_-]{8,})""",
        RegexOption.IGNORE_CASE
    )

    override fun parse(senderAddress: String, rawBody: String, timestampMillis: Long): ParsedTransaction? {
        val body = AmountUtils.cleanWhitespace(rawBody)
        val lower = body.lowercase()

        // Guard against OTPs, login alerts, PIN resets, passphrases
        if (lower.contains("your otp is") ||
            lower.contains("new login") ||
            lower.contains("pin has been reset") ||
            lower.contains("use this passphrase") ||
            lower.contains("phone number has been")
        ) {
            return null
        }

        val balanceMinor = balanceRegex.find(body)?.groupValues?.get(1)?.let { AmountUtils.parseBalanceToMinor(it) }
        val urlRef = receiptRefRegex.find(body)?.groupValues?.get(1)

        // 1. Credited with sender + date + Ref No
        creditedWithSenderRegex.find(body)?.let { m ->
            val acct = m.groupValues[1]
            val amount = AmountUtils.parseAmountToMinor(m.groupValues[2]) ?: return null
            val payer = m.groupValues[3].trim()
            val dateTime = "${m.groupValues[4]} ${m.groupValues[5]}"
            val ref = m.groupValues[6].trim()
            return buildTx(TransactionType.DEPOSIT, amount, payer, acct, balanceMinor, ref, dateTime, timestampMillis, senderAddress, rawBody)
        }

        // 2. Received from account (Name)
        receivedFromAccountRegex.find(body)?.let { m ->
            val amount = AmountUtils.parseAmountToMinor(m.groupValues[1]) ?: return null
            val payer = m.groupValues[2].trim()
            val acct = m.groupValues[3].trim()
            return buildTx(TransactionType.DEPOSIT, amount, payer, acct, balanceMinor, urlRef, null, timestampMillis, senderAddress, rawBody)
        }

        // 2b. Branch / inter-branch credit with payer before amount ("credited by <Name> with ETB <Amount>")
        creditedByWithAmountRegex.find(body)?.let { m ->
            val acct = m.groupValues[1].trim()
            val payer = m.groupValues[2].trim().trimEnd(',', '.')
            val amount = AmountUtils.parseAmountToMinor(m.groupValues[3]) ?: return null
            val ref = urlRef?.takeWhile { it != '&' }
            return buildTx(TransactionType.DEPOSIT, amount, payer, acct, balanceMinor, ref, null, timestampMillis, senderAddress, rawBody)
        }

        // 3. Branch credit (no payer)
        branchCreditedRegex.find(body)?.let { m ->
            val acct = m.groupValues[1]
            val amount = AmountUtils.parseAmountToMinor(m.groupValues[2]) ?: return null
            val ref = urlRef?.takeWhile { it != '&' }
            return buildTx(TransactionType.DEPOSIT, amount, null, acct, balanceMinor, ref, null, timestampMillis, senderAddress, rawBody)
        }

        // 4a. Outgoing transfer (apps.cbe)
        transferedToRegex.find(body)?.let { m ->
            val amount = AmountUtils.parseAmountToMinor(m.groupValues[1]) ?: return null
            val recipient = m.groupValues[2].trim()
            val dateTime = "${m.groupValues[3]} ${m.groupValues[4]}"
            val acct = m.groupValues[5].trim()
            val ref = urlRef?.take(12)
            return buildTx(TransactionType.TRANSFER_OUT, amount, recipient, acct, balanceMinor, ref, dateTime, timestampMillis, senderAddress, rawBody)
        }

        // 4b. Outgoing transfer (mbreciept)
        transferredAccountRegex.find(body)?.let { m ->
            val amount = AmountUtils.parseAmountToMinor(m.groupValues[1]) ?: return null
            val acct = m.groupValues[2].trim()
            val recipient = m.groupValues[3].trim()
            return buildTx(TransactionType.TRANSFER_OUT, amount, recipient, acct, balanceMinor, urlRef, null, timestampMillis, senderAddress, rawBody)
        }

        // 5a. Debited
        debitedRegex.find(body)?.let { m ->
            val acct = m.groupValues[1]
            val amount = AmountUtils.parseAmountToMinor(m.groupValues[2]) ?: return null
            val ref = urlRef?.take(12)
            return buildTx(TransactionType.WITHDRAWAL, amount, null, acct, balanceMinor, ref, null, timestampMillis, senderAddress, rawBody)
        }

        // 5b. A debit transaction
        debitTransactionRegex.find(body)?.let { m ->
            val amount = AmountUtils.parseAmountToMinor(m.groupValues[1]) ?: return null
            val acct = m.groupValues[2]
            return buildTx(TransactionType.WITHDRAWAL, amount, null, acct, balanceMinor, urlRef, null, timestampMillis, senderAddress, rawBody)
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
        dateTimeText: String?,
        timestampMillis: Long,
        senderAddress: String,
        rawBody: String
    ): ParsedTransaction = ParsedTransaction(
        bankId = bankId,
        bankName = bankDef.englishName,
        transactionType = type,
        amountMinor = amountMinor,
        currency = "ETB",
        payerOrRecipient = payerOrRecipient?.ifBlank { null },
        accountMasked = acct,
        balanceMinor = balanceMinor,
        reference = ref?.ifBlank { null },
        transactionDateTimeText = dateTimeText,
        timestampMillis = timestampMillis,
        senderAddress = senderAddress,
        rawMessage = rawBody,
        dedupKey = AmountUtils.computeDedupKey(bankId, type, ref, amountMinor, timestampMillis, rawBody),
        isVerifiedBank = true
    )
}
