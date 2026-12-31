package com.sema.app.domain.parser

import com.sema.app.domain.model.BankId
import com.sema.app.domain.model.ParsedTransaction
import com.sema.app.domain.model.SupportedBanks
import com.sema.app.domain.model.TransactionType

class MpesaSmsParser : BankSmsParser {
    override val bankId = BankId.MPESA
    override val isVerified = true
    private val bankDef = SupportedBanks.byId(BankId.MPESA)

    // Cashback: "እንኳን ደስ አለዎት፣ በM-PESA በኩል ስለከፈሉ 0.10 ብር ተመላሽ ገንዘብ ተቀብለዋል።"
    private val cashbackRegex = Regex("""([\d,]+(?:\.\d*)?)\s*ብር\s+ተመላሽ\s+ገንዘብ\s+ተቀብለዋል""")

    // English P2P: "you have received 32.00 Birr from Kalab Haftu Gebremareyam-251704***541 on 3/12/25 at 2:52 PM. Transaction number TL339F7KHP."
    private val englishReceivedRegex = Regex(
        """you\s+have\s+received\s+([\d,]+(?:\.\d*)?)\s*Birr\s+from\s+(.+?)\s+on\s+(\d{1,2}/\d{1,2}/\d{2,4}\s+at\s+\d{1,2}:\d{2}\s*[AP]M)\.\s+Transaction\s+number\s+([A-Z0-9]+)""",
        RegexOption.IGNORE_CASE
    )

    // Amharic received (B2C bank or P2P): "ውድ Kalab፣ 50.00 ብር ከ Commercial Bank Of Ethiopia-B2C ፟- ከ Kalab Haftu Gebremariam በ 29/5/26 በ 6:01 PM ላይ ተቀብለዋል። የገንዘብ ዝውውር መለያ ቁጥር UET52FZP6R"
    private val amharicReceivedRegex = Regex(
        """([\d,]+(?:\.\d*)?)\s*ብር\s+ከ\s+(.+?)\s+በ\s+(\d{1,2}/\d{1,2}/\d{2,4}\s+በ\s+\d{1,2}:\d{2}\s*[AP]M)\s+ላይ\s+ተቀብለዋል""",
        RegexOption.IGNORE_CASE
    )

    // English sent
    private val englishSentRegex = Regex(
        """you\s+have\s+sent\s+([\d,]+(?:\.\d*)?)\s*Birr\s+to\s+(.+?)\s+on\s+(\d{1,2}/\d{1,2}/\d{2,4}\s+at\s+\d{1,2}:\d{2}\s*[AP]M)\.\s+Transaction\s+number\s+([A-Z0-9]+)""",
        RegexOption.IGNORE_CASE
    )

    // Amharic transfer out
    private val amharicTransferRegex = Regex(
        """([\d,]+(?:\.\d*)?)\s*ብር\s+ወደ\s+(.+?)\s+በ\s+(\d{1,2}/\d{1,2}/\d{2,4}\s+በ\s+\d{1,2}:\d{2}\s*[AP]M)\s+ላይ\s+አስተላልፈዋል"""
    )

    // Amharic purchase (bundle / airtime)
    private val amharicPurchaseRegex = Regex("""የ([\d,]+(?:\.\d*)?)\s*ብር\s+.*?ገዝተዋል""")

    private val amharicRefRegex = Regex("""መለያ\s+ቁጥር\s+([A-Z0-9]+)""")
    private val amharicBalRegex = Regex("""ቀሪ\s+ሒሳብ\s+([\d,]+(?:\.\d*)?)\s*ብር""")
    private val englishBalRegex = Regex("""balance\s+is\s+([\d,]+(?:\.\d*)?)\s*Birr""", RegexOption.IGNORE_CASE)

    override fun parse(senderAddress: String, rawBody: String, timestampMillis: Long): ParsedTransaction? {
        val body = AmountUtils.cleanWhitespace(rawBody)
        val amRef = amharicRefRegex.find(body)?.groupValues?.get(1)
        val balMinor = (amharicBalRegex.find(body)?.groupValues?.get(1)
            ?: englishBalRegex.find(body)?.groupValues?.get(1))
            ?.let { AmountUtils.parseBalanceToMinor(it) }

        cashbackRegex.find(body)?.let { m ->
            val amount = AmountUtils.parseAmountToMinor(m.groupValues[1]) ?: return null
            return buildTx(TransactionType.CASHBACK, amount, "M-PESA Cashback", balMinor, amRef, null, timestampMillis, senderAddress, rawBody)
        }

        englishReceivedRegex.find(body)?.let { m ->
            val amount = AmountUtils.parseAmountToMinor(m.groupValues[1]) ?: return null
            val payer = m.groupValues[2].substringBeforeLast("-").trim()
            return buildTx(TransactionType.DEPOSIT, amount, payer, balMinor, m.groupValues[4], m.groupValues[3], timestampMillis, senderAddress, rawBody)
        }

        amharicReceivedRegex.find(body)?.let { m ->
            val amount = AmountUtils.parseAmountToMinor(m.groupValues[1]) ?: return null
            val rawSource = m.groupValues[2].trim()
            // Extract payer name after "- ከ " if present, else clean bank name
            val payer = if (rawSource.contains("ከ ")) {
                rawSource.substringAfterLast("ከ ").trim()
            } else {
                rawSource.replace(Regex("""^\d+\s*-\s*"""), "").trim()
            }
            val dt = m.groupValues[3].replace(" በ ", " ").trim()
            return buildTx(TransactionType.DEPOSIT, amount, payer, balMinor, amRef, dt, timestampMillis, senderAddress, rawBody)
        }

        englishSentRegex.find(body)?.let { m ->
            val amount = AmountUtils.parseAmountToMinor(m.groupValues[1]) ?: return null
            return buildTx(TransactionType.TRANSFER_OUT, amount, m.groupValues[2].trim(), balMinor, m.groupValues[4], m.groupValues[3], timestampMillis, senderAddress, rawBody)
        }

        amharicTransferRegex.find(body)?.let { m ->
            val amount = AmountUtils.parseAmountToMinor(m.groupValues[1]) ?: return null
            val dt = m.groupValues[3].replace(" በ ", " ").trim()
            return buildTx(TransactionType.TRANSFER_OUT, amount, m.groupValues[2].trim(), balMinor, amRef, dt, timestampMillis, senderAddress, rawBody)
        }

        amharicPurchaseRegex.find(body)?.let { m ->
            val amount = AmountUtils.parseAmountToMinor(m.groupValues[1]) ?: return null
            return buildTx(TransactionType.WITHDRAWAL, amount, null, balMinor, amRef, null, timestampMillis, senderAddress, rawBody)
        }

        return null
    }

    private fun buildTx(
        type: TransactionType,
        amountMinor: Long,
        payer: String?,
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
