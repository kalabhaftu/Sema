package com.sema.app.domain.speech

import com.sema.app.domain.model.BankId
import com.sema.app.domain.model.ParsedTransaction
import com.sema.app.domain.model.TransactionType
import com.sema.app.domain.model.VerbosityLevel
import kotlin.math.abs

/**
 * Deterministically maps a [ParsedTransaction] and [VerbosityLevel] to an ordered list
 * of pre-recorded Amharic clip IDs located in `assets/audio/am/<id>.wav`.
 *
 * This replaces neural TTS inference with near-instant (< 50 ms) offline clip concatenation.
 */
data class AmharicHybridClipPlan(
    val prefixClips: List<String>,
    val suffixClips: List<String>
)

object AmharicClipSequenceBuilder {

    /**
     * Splits an announcement into prefix clips (ending with `ከ` / `ለ` / `ወደ`) and suffix clips
     * so an external offline TTS engine can speak the dynamic payer/recipient name in between.
     * Returns `null` when the transaction type does not include a payer/recipient slot.
     */
    fun buildHybridPlan(
        transaction: ParsedTransaction,
        verbosity: VerbosityLevel
    ): AmharicHybridClipPlan? {
        val amountClips = buildMoneyClips(transaction.amountMinor)
        val bankBe = bankClipId(transaction.bankId, isKe = false)
        return when (transaction.transactionType) {
            TransactionType.DEPOSIT -> {
                val prefix = buildList {
                    add(bankBe)
                    addAll(amountClips)
                    add("cur_ke")
                }
                val suffix = buildList {
                    when (verbosity) {
                        VerbosityLevel.SHORT -> add("tx_dep_short")
                        VerbosityLevel.STANDARD -> add("tx_dep_std_payer")
                        VerbosityLevel.DETAILED -> {
                            add("tx_dep_std_payer")
                            transaction.balanceMinor?.let { bal ->
                                add("bal_dep_prefix")
                                addAll(buildMoneyClips(bal))
                                add("bal_suffix")
                            }
                        }
                    }
                }
                AmharicHybridClipPlan(prefixClips = prefix, suffixClips = suffix)
            }
            TransactionType.TRANSFER_OUT -> {
                val connector = if (verbosity == VerbosityLevel.SHORT) "conn_to_le" else "conn_to_wede"
                val prefix = buildList {
                    add(bankBe)
                    addAll(amountClips)
                    add(connector)
                }
                val suffix = buildList {
                    when (verbosity) {
                        VerbosityLevel.SHORT -> add("tx_tr_short")
                        VerbosityLevel.STANDARD -> add("tx_tr_std")
                        VerbosityLevel.DETAILED -> {
                            add("tx_tr_std")
                            transaction.balanceMinor?.let { bal ->
                                add("bal_prefix")
                                addAll(buildMoneyClips(bal))
                                add("bal_suffix")
                            }
                        }
                    }
                }
                AmharicHybridClipPlan(prefixClips = prefix, suffixClips = suffix)
            }
            else -> null
        }
    }

    fun build(transaction: ParsedTransaction, verbosity: VerbosityLevel): List<String> {
        val clips = mutableListOf<String>()
        val amountClips = buildMoneyClips(transaction.amountMinor)
        val bankBe = bankClipId(transaction.bankId, isKe = false)
        val bankKe = bankClipId(transaction.bankId, isKe = true)

        when (transaction.transactionType) {
            TransactionType.DEPOSIT -> when (verbosity) {
                VerbosityLevel.SHORT -> {
                    clips += bankBe
                    clips += amountClips
                    clips += "tx_dep_short"
                }
                VerbosityLevel.STANDARD -> {
                    clips += bankBe
                    clips += amountClips
                    clips += "tx_dep_std_nopayer"
                }
                VerbosityLevel.DETAILED -> {
                    clips += bankBe
                    clips += amountClips
                    clips += "tx_dep_std_nopayer"
                    transaction.balanceMinor?.let { bal ->
                        clips += "bal_dep_prefix"
                        clips += buildMoneyClips(bal)
                        clips += "bal_suffix"
                    }
                }
            }

            TransactionType.WITHDRAWAL -> when (verbosity) {
                VerbosityLevel.SHORT -> {
                    clips += bankKe
                    clips += amountClips
                    clips += "tx_wd_short"
                }
                VerbosityLevel.STANDARD -> {
                    clips += bankKe
                    clips += "tx_wd_account"
                    clips += amountClips
                    clips += "tx_wd_std"
                }
                VerbosityLevel.DETAILED -> {
                    clips += bankKe
                    clips += "tx_wd_account"
                    clips += amountClips
                    clips += "tx_wd_std"
                    transaction.balanceMinor?.let { bal ->
                        clips += "bal_prefix"
                        clips += buildMoneyClips(bal)
                        clips += "bal_suffix"
                    }
                }
            }

            TransactionType.TRANSFER_OUT -> when (verbosity) {
                VerbosityLevel.SHORT -> {
                    clips += bankBe
                    clips += amountClips
                    clips += "tx_tr_short"
                }
                VerbosityLevel.STANDARD -> {
                    clips += bankBe
                    clips += amountClips
                    clips += "tx_tr_std"
                }
                VerbosityLevel.DETAILED -> {
                    clips += bankBe
                    clips += amountClips
                    clips += "tx_tr_std"
                    transaction.balanceMinor?.let { bal ->
                        clips += "bal_prefix"
                        clips += buildMoneyClips(bal)
                        clips += "bal_suffix"
                    }
                }
            }

            else -> {
                clips += bankBe
                clips += amountClips
                clips += "tx_generic"
            }
        }

        return clips
    }

    fun buildMoneyClips(amountMinor: Long): List<String> {
        val absMinor = abs(amountMinor)
        val birr = absMinor / 100L
        val santim = (absMinor % 100L).toInt()
        val clips = mutableListOf<String>()

        clips += buildIntClips(birr)
        clips += "cur_birr"

        if (santim > 0) {
            clips += "cur_ke"
            clips += buildIntClips(santim.toLong())
            clips += "cur_santim"
        }

        return clips
    }

    fun buildIntClips(n: Long): List<String> {
        if (n == 0L) return listOf("num_0")
        require(n >= 0L)
        val clips = mutableListOf<String>()
        var rem = n

        val billions = rem / 1_000_000_000L
        rem %= 1_000_000_000L
        val millions = rem / 1_000_000L
        rem %= 1_000_000L
        val thousands = rem / 1_000L
        val rest = (rem % 1_000L).toInt()

        if (billions > 0) {
            clips += buildUnderThousandClips(billions.toInt())
            clips += "scale_1b"
        }
        if (millions > 0) {
            clips += buildUnderThousandClips(millions.toInt())
            clips += "scale_1m"
        }
        if (thousands > 0) {
            clips += buildUnderThousandClips(thousands.toInt())
            clips += "scale_1000"
        }
        if (rest > 0) {
            clips += buildUnderThousandClips(rest)
        }

        return clips
    }

    private fun buildUnderThousandClips(n: Int): List<String> {
        if (n == 0) return emptyList()
        val clips = mutableListOf<String>()
        val h = n / 100
        val rem = n % 100

        if (h > 0) {
            clips += "num_$h"
            clips += "scale_100"
        }
        if (rem in 1..19) {
            clips += "num_$rem"
        } else if (rem >= 20) {
            val t = (rem / 10) * 10
            val o = rem % 10
            clips += "num_$t"
            if (o > 0) {
                clips += "num_$o"
            }
        }
        return clips
    }

    fun bankClipId(bankId: BankId, isKe: Boolean): String {
        val prefix = if (isKe) "bank_ke_" else "bank_be_"
        val suffix = when (bankId) {
            BankId.CBE -> "cbe"
            BankId.BOA -> "boa"
            BankId.TELEBIRR -> "telebirr"
            BankId.CBE_BIRR -> "cbebirr"
            BankId.DASHEN -> "dashen"
            BankId.WEGAGEN -> "wegagen"
            BankId.ANBESA -> "anbesa"
            BankId.MPESA -> "mpesa"
            BankId.AWASH -> "awash"
            BankId.NIB -> "nib"
            BankId.COOP -> "coop"
            BankId.ZEMEN -> "zemen"
            BankId.HIBRET -> "hibret"
            else -> "custom"
        }
        return prefix + suffix
    }
}
