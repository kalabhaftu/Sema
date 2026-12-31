package com.sema.app.domain.speech

import com.sema.app.domain.model.AppLanguage
import com.sema.app.domain.model.ParsedTransaction
import com.sema.app.domain.model.SupportedBanks
import com.sema.app.domain.model.TransactionType
import com.sema.app.domain.model.VerbosityLevel

data class GeneratedAnnouncement(
    val displayText: String,
    val speechText: String,
    val language: AppLanguage
)

object AnnouncementGenerator {

    fun generate(
        transaction: ParsedTransaction,
        language: AppLanguage,
        verbosity: VerbosityLevel,
        customPronunciations: Map<String, String> = emptyMap()
    ): GeneratedAnnouncement {
        val bankDef = SupportedBanks.byId(transaction.bankId)
        val spokenPayer = NameNormalizer.normalizeForSpeech(
            rawName = transaction.payerOrRecipient,
            customPronunciations = customPronunciations
        )

        val text = when (language) {
            AppLanguage.ENGLISH -> buildEnglish(
                bankName = bankDef.englishSpokenName,
                tx = transaction,
                spokenPayer = spokenPayer,
                verbosity = verbosity
            )
            AppLanguage.AMHARIC -> buildAmharic(
                bankNameAm = bankDef.amharicSpokenName,
                tx = transaction,
                spokenPayer = spokenPayer,
                verbosity = verbosity
            )
        }

        val speechText = if (language == AppLanguage.AMHARIC) {
            AmharicRomanizer.romanizeForMmsTts(text)
        } else {
            text
        }

        return GeneratedAnnouncement(
            displayText = text,
            speechText = speechText,
            language = language
        )
    }

    private fun buildEnglish(
        bankName: String,
        tx: ParsedTransaction,
        spokenPayer: String?,
        verbosity: VerbosityLevel
    ): String {
        val amountWords = NumberToWordsConverter.formatMoneyEnglish(tx.amountMinor, tx.currency)
        val base = when (tx.transactionType) {
            TransactionType.DEPOSIT -> when (verbosity) {
                VerbosityLevel.SHORT -> if (spokenPayer != null) {
                    "$bankName deposit, $amountWords from $spokenPayer."
                } else {
                    "$bankName deposit, $amountWords."
                }
                VerbosityLevel.STANDARD -> if (spokenPayer != null) {
                    "$bankName deposit received. You have received $amountWords from $spokenPayer."
                } else {
                    "$bankName deposit received. $amountWords has been deposited into your account."
                }
                VerbosityLevel.DETAILED -> buildString {
                    append("$bankName deposit received. ")
                    if (spokenPayer != null) {
                        append("You have received $amountWords from $spokenPayer. ")
                    } else {
                        append("$amountWords has been deposited into your account. ")
                    }
                    tx.balanceMinor?.let {
                        append("Your current balance is ${NumberToWordsConverter.formatMoneyEnglish(it, tx.currency)}.")
                    }
                }.trim()
            }
            TransactionType.WITHDRAWAL -> when (verbosity) {
                VerbosityLevel.SHORT -> "$bankName debit, $amountWords."
                VerbosityLevel.STANDARD -> "$bankName withdrawal or debit of $amountWords occurred on your account."
                VerbosityLevel.DETAILED -> buildString {
                    append("$bankName withdrawal or debit of $amountWords occurred on your account. ")
                    tx.balanceMinor?.let {
                        append("Your current balance is ${NumberToWordsConverter.formatMoneyEnglish(it, tx.currency)}.")
                    }
                }.trim()
            }
            TransactionType.TRANSFER_OUT -> when (verbosity) {
                VerbosityLevel.SHORT -> if (spokenPayer != null) {
                    "$bankName transfer sent, $amountWords to $spokenPayer."
                } else {
                    "$bankName transfer sent, $amountWords."
                }
                VerbosityLevel.STANDARD -> if (spokenPayer != null) {
                    "$bankName transfer completed. You sent $amountWords to $spokenPayer."
                } else {
                    "$bankName transfer completed. You sent $amountWords."
                }
                VerbosityLevel.DETAILED -> buildString {
                    if (spokenPayer != null) {
                        append("$bankName transfer completed. You sent $amountWords to $spokenPayer. ")
                    } else {
                        append("$bankName transfer completed. You sent $amountWords. ")
                    }
                    tx.balanceMinor?.let {
                        append("Your current balance is ${NumberToWordsConverter.formatMoneyEnglish(it, tx.currency)}.")
                    }
                }.trim()
            }
            else -> "$bankName notification, $amountWords."
        }
        return base
    }

    private fun buildAmharic(
        bankNameAm: String,
        tx: ParsedTransaction,
        spokenPayer: String?,
        verbosity: VerbosityLevel
    ): String {
        val amountWords = NumberToWordsConverter.formatMoneyAmharic(tx.amountMinor, tx.currency)
        return when (tx.transactionType) {
            TransactionType.DEPOSIT -> when (verbosity) {
                VerbosityLevel.SHORT -> if (spokenPayer != null) {
                    "በ$bankNameAm $amountWords ከ $spokenPayer ገብቷል።"
                } else {
                    "በ$bankNameAm $amountWords ገብቷል።"
                }
                VerbosityLevel.STANDARD -> if (spokenPayer != null) {
                    "በ$bankNameAm $amountWords ከ $spokenPayer ተቀብለዋል።"
                } else {
                    "በ$bankNameAm $amountWords ወደ ሂሳብዎ ገቢ ሆኗል።"
                }
                VerbosityLevel.DETAILED -> buildString {
                    if (spokenPayer != null) {
                        append("በ$bankNameAm $amountWords ከ $spokenPayer ተቀብለዋል። ")
                    } else {
                        append("በ$bankNameAm $amountWords ወደ ሂሳብዎ ገቢ ሆኗል። ")
                    }
                    tx.balanceMinor?.let {
                        append("አሁን ያለዎት ቀሪ ሂሳብ ${NumberToWordsConverter.formatMoneyAmharic(it, tx.currency)} ነው።")
                    }
                }.trim()
            }
            TransactionType.WITHDRAWAL -> when (verbosity) {
                VerbosityLevel.SHORT -> "ከ$bankNameAm $amountWords ወጪ ሆኗል።"
                VerbosityLevel.STANDARD -> "ከ$bankNameAm ሂሳብዎ $amountWords ወጪ ተደርጓል።"
                VerbosityLevel.DETAILED -> buildString {
                    append("ከ$bankNameAm ሂሳብዎ $amountWords ወጪ ተደርጓል። ")
                    tx.balanceMinor?.let {
                        append("ቀሪ ሂሳብዎ ${NumberToWordsConverter.formatMoneyAmharic(it, tx.currency)} ነው።")
                    }
                }.trim()
            }
            TransactionType.TRANSFER_OUT -> when (verbosity) {
                VerbosityLevel.SHORT -> if (spokenPayer != null) {
                    "በ$bankNameAm $amountWords ለ $spokenPayer ተልኳል።"
                } else {
                    "በ$bankNameAm $amountWords ተልኳል።"
                }
                VerbosityLevel.STANDARD -> if (spokenPayer != null) {
                    "በ$bankNameAm $amountWords ወደ $spokenPayer አስተላልፈዋል።"
                } else {
                    "በ$bankNameAm $amountWords አስተላልፈዋል።"
                }
                VerbosityLevel.DETAILED -> buildString {
                    if (spokenPayer != null) {
                        append("በ$bankNameAm $amountWords ወደ $spokenPayer አስተላልፈዋል። ")
                    } else {
                        append("በ$bankNameAm $amountWords አስተላልፈዋል። ")
                    }
                    tx.balanceMinor?.let {
                        append("ቀሪ ሂሳብዎ ${NumberToWordsConverter.formatMoneyAmharic(it, tx.currency)} ነው።")
                    }
                }.trim()
            }
            else -> "በ$bankNameAm $amountWords መልእክት ደርሷል።"
        }
    }
}
