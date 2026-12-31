package com.sema.app.domain.speech

import com.sema.app.domain.model.BankId
import com.sema.app.domain.model.ParsedTransaction
import com.sema.app.domain.model.TransactionType
import com.sema.app.domain.model.VerbosityLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AmharicClipSequenceBuilderTest {

    private fun sampleTx(
        bankId: BankId = BankId.CBE,
        type: TransactionType = TransactionType.DEPOSIT,
        amountMinor: Long = 250_000L,
        balanceMinor: Long? = 1_245_025L
    ) = ParsedTransaction(
        bankId = bankId,
        bankName = bankId.name,
        transactionType = type,
        amountMinor = amountMinor,
        currency = "ETB",
        payerOrRecipient = "Test User",
        balanceMinor = balanceMinor,
        reference = "REF123",
        timestampMillis = 0L,
        senderAddress = "CBE",
        rawMessage = "",
        dedupKey = "k",
        isVerifiedBank = true
    )

    @Test
    fun buildsShortDepositSequence() {
        val clips = AmharicClipSequenceBuilder.build(
            transaction = sampleTx(amountMinor = 250_000L),
            verbosity = VerbosityLevel.SHORT
        )
        assertEquals(
            listOf("bank_be_cbe", "num_2", "scale_1000", "num_5", "scale_100", "cur_birr", "tx_dep_short"),
            clips
        )
    }

    @Test
    fun buildsDetailedDepositWithBalanceAndSantim() {
        val clips = AmharicClipSequenceBuilder.build(
            transaction = sampleTx(amountMinor = 250_000L, balanceMinor = 1_245_025L),
            verbosity = VerbosityLevel.DETAILED
        )
        assertEquals(
            listOf(
                "bank_be_cbe", "num_2", "scale_1000", "num_5", "scale_100", "cur_birr", "tx_dep_std_nopayer",
                "bal_dep_prefix", "num_12", "scale_1000", "num_4", "scale_100", "num_50", "cur_birr",
                "cur_ke", "num_20", "num_5", "cur_santim", "bal_suffix"
            ),
            clips
        )
    }

    @Test
    fun allGeneratedClipIdsExistInAssets() {
        val assetsDir = File("src/main/assets/audio/am")
        assertTrue("Expected assets/audio/am directory to exist", assetsDir.isDirectory)

        val allIds = mutableSetOf<String>()
        for (bank in BankId.entries) {
            for (type in TransactionType.entries) {
                for (verbosity in VerbosityLevel.entries) {
                    allIds += AmharicClipSequenceBuilder.build(
                        transaction = sampleTx(bankId = bank, type = type, amountMinor = 1_234_567_89L, balanceMinor = 99_950L),
                        verbosity = verbosity
                    )
                }
            }
        }
        // Cover zero, teens, tens, billions
        allIds += AmharicClipSequenceBuilder.buildMoneyClips(0L)
        allIds += AmharicClipSequenceBuilder.buildMoneyClips(1_000_000_000_00L)
        for (i in 0L..99L) {
            allIds += AmharicClipSequenceBuilder.buildIntClips(i)
        }

        val missing = allIds.filter { !File(assetsDir, "$it.wav").exists() }
        assertTrue("Missing audio clip files: $missing", missing.isEmpty())
    }
}
