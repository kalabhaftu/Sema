package com.sema.app.domain.parser

import com.sema.app.domain.model.BankId
import com.sema.app.domain.model.ParsedTransaction

interface BankSmsParser {
    val bankId: BankId
    val isVerified: Boolean
    fun parse(senderAddress: String, rawBody: String, timestampMillis: Long): ParsedTransaction?
}
