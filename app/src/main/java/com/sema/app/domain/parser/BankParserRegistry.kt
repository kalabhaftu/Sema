package com.sema.app.domain.parser

import com.sema.app.domain.model.BankId
import com.sema.app.domain.model.ParsedTransaction
import com.sema.app.domain.model.SupportedBanks

class BankParserRegistry {
    private val parsers: Map<BankId, BankSmsParser> = mapOf(
        BankId.CBE to CbeSmsParser(),
        BankId.BOA to BoaSmsParser(),
        BankId.TELEBIRR to TelebirrSmsParser(),
        BankId.CBE_BIRR to CbeBirrSmsParser(),
        BankId.DASHEN to DashenSmsParser(),
        BankId.WEGAGEN to WegagenSmsParser(),
        BankId.ANBESA to AnbesaSmsParser(),
        BankId.DECSI to DecsiSmsParser(),
        BankId.MPESA to MpesaSmsParser(),
        BankId.AWASH to ExperimentalGenericBankParser(BankId.AWASH),
        BankId.NIB to ExperimentalGenericBankParser(BankId.NIB),
        BankId.COOP to ExperimentalGenericBankParser(BankId.COOP),
        BankId.ZEMEN to ExperimentalGenericBankParser(BankId.ZEMEN),
        BankId.HIBRET to ExperimentalGenericBankParser(BankId.HIBRET),
        BankId.CUSTOM to ExperimentalGenericBankParser(BankId.CUSTOM)
    )

    fun resolveBankForSender(
        senderAddress: String,
        enabledBankIds: Set<BankId>,
        customSendersByBank: Map<BankId, Set<String>> = emptyMap(),
        globalCustomSenders: Set<String> = emptySet()
    ): BankId? {
        val normSender = senderAddress.trim().lowercase()
        if (normSender.isEmpty()) return null

        for (bankId in enabledBankIds) {
            if (bankId == BankId.CUSTOM) continue
            val defaults = SupportedBanks.byId(bankId).defaultSenders.map { it.lowercase() }
            val overrides = customSendersByBank[bankId].orEmpty().map { it.trim().lowercase() }
            val allSenders = defaults + overrides
            if (allSenders.any { it == normSender }) {
                return bankId
            }
        }

        if (globalCustomSenders.any { it.trim().equals(senderAddress.trim(), ignoreCase = true) }) {
            return BankId.CUSTOM
        }

        return null
    }

    fun parse(
        senderAddress: String,
        rawBody: String,
        timestampMillis: Long,
        enabledBankIds: Set<BankId>,
        customSendersByBank: Map<BankId, Set<String>> = emptyMap(),
        globalCustomSenders: Set<String> = emptySet()
    ): ParsedTransaction? {
        val matchedBankId = resolveBankForSender(
            senderAddress = senderAddress,
            enabledBankIds = enabledBankIds,
            customSendersByBank = customSendersByBank,
            globalCustomSenders = globalCustomSenders
        ) ?: return null

        return parsers[matchedBankId]?.parse(senderAddress, rawBody, timestampMillis)
    }
}
