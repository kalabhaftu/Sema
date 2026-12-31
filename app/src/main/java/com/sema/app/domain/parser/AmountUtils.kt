package com.sema.app.domain.parser

import com.sema.app.domain.model.BankId
import com.sema.app.domain.model.TransactionType
import java.math.BigDecimal
import java.math.RoundingMode
import java.security.MessageDigest

object AmountUtils {
    /**
     * Parses monetary strings such as "4,600.00", "4000.00", "5.0.", "4280.5", "50"
     * into minor units (santim). Returns null if invalid or non-positive.
     */
    fun parseAmountToMinor(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.trim()
            .replace(",", "")
            .trimEnd('.')
        if (cleaned.isEmpty()) return null
        return try {
            val bd = BigDecimal(cleaned)
            if (bd <= BigDecimal.ZERO) return null
            bd.multiply(BigDecimal(100))
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Parses a balance string that is allowed to be 0.00 (including ".00").
     */
    fun parseBalanceToMinor(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        var cleaned = raw.trim().replace(",", "").trimEnd('.')
        if (cleaned.startsWith(".")) cleaned = "0$cleaned"
        if (cleaned.isEmpty()) return null
        return try {
            BigDecimal(cleaned)
                .multiply(BigDecimal(100))
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    fun cleanWhitespace(text: String): String =
        text.replace(Regex("\\s+"), " ").trim()

    fun computeDedupKey(
        bankId: BankId,
        type: TransactionType,
        reference: String?,
        amountMinor: Long,
        timestampMillis: Long,
        rawBody: String
    ): String {
        val canonical = if (!reference.isNullOrBlank()) {
            "${bankId.id}|${type.name}|${reference.trim().uppercase()}|$amountMinor"
        } else {
            val minuteBucket = timestampMillis / 60_000L
            val bodyNorm = cleanWhitespace(rawBody).lowercase()
            "${bankId.id}|${type.name}|$amountMinor|$minuteBucket|$bodyNorm"
        }
        val digest = MessageDigest.getInstance("SHA-256").digest(canonical.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
