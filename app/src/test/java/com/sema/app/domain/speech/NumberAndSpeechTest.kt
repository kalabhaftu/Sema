package com.sema.app.domain.speech

import com.sema.app.domain.model.AppLanguage
import com.sema.app.domain.model.BankId
import com.sema.app.domain.model.ParsedTransaction
import com.sema.app.domain.model.TransactionType
import com.sema.app.domain.model.VerbosityLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NumberAndSpeechTest {

    private val mmsAllowedChars = setOf(
        ' ', '\'', '_', 'a', 'b', 'c', 'd', 'e', 'f', 'g', 'h', 'i', 'j', 'k',
        'l', 'm', 'n', 'o', 'p', 'q', 'r', 's', 't', 'u', 'w', 'x', 'y', 'z'
    )

    @Test
    fun `english money conversion handles required benchmark amounts and decimals`() {
        assertEquals("two hundred fifty birr", NumberToWordsConverter.formatMoneyEnglish(250_00L))
        assertEquals("one thousand birr", NumberToWordsConverter.formatMoneyEnglish(1_000_00L))
        assertEquals("two thousand five hundred birr", NumberToWordsConverter.formatMoneyEnglish(2_500_00L))
        assertEquals("twenty-five thousand birr", NumberToWordsConverter.formatMoneyEnglish(25_000_00L))
        assertEquals("one hundred twenty-five thousand five hundred birr", NumberToWordsConverter.formatMoneyEnglish(125_500_00L))
        assertEquals("three birr and one santim", NumberToWordsConverter.formatMoneyEnglish(3_01L))
        assertEquals("two hundred fifty birr and fifty santim", NumberToWordsConverter.formatMoneyEnglish(250_50L))
        assertEquals("one million birr", NumberToWordsConverter.formatMoneyEnglish(1_000_000_00L))
    }

    @Test
    fun `amharic money conversion handles required benchmark amounts and decimals`() {
        assertEquals("ሁለት መቶ ሃምሳ ብር", NumberToWordsConverter.formatMoneyAmharic(250_00L))
        assertEquals("አንድ ሺህ ብር", NumberToWordsConverter.formatMoneyAmharic(1_000_00L))
        assertEquals("ሁለት ሺህ አምስት መቶ ብር", NumberToWordsConverter.formatMoneyAmharic(2_500_00L))
        assertEquals("ሃያ አምስት ሺህ ብር", NumberToWordsConverter.formatMoneyAmharic(25_000_00L))
        assertEquals("አንድ መቶ ሃያ አምስት ሺህ አምስት መቶ ብር", NumberToWordsConverter.formatMoneyAmharic(125_500_00L))
        assertEquals("ሶስት ብር ከአንድ ሳንቲም", NumberToWordsConverter.formatMoneyAmharic(3_01L))
        assertEquals("ሁለት መቶ ሃምሳ ብር ከሃምሳ ሳንቲም", NumberToWordsConverter.formatMoneyAmharic(250_50L))
        assertEquals("አንድ ሚሊዮን ብር", NumberToWordsConverter.formatMoneyAmharic(1_000_000_00L))
    }

    @Test
    fun `name normalizer expands ethiopian slash abbreviations and custom overrides`() {
        assertEquals("Haftu Gebremariam", NameNormalizer.normalizeForSpeech("Haftu G/mariam"))
        assertEquals("Abebe Woldemichael", NameNormalizer.normalizeForSpeech("Abebe W/michael"))
        assertEquals(
            "Dawit Haile",
            NameNormalizer.normalizeForSpeech("Dawit H/mariam", mapOf("Dawit H/mariam" to "Dawit Haile"))
        )
    }

    @Test
    fun `amharic romanizer outputs strictly valid mms-tts-amh tokens`() {
        val sampleTx = ParsedTransaction(
            bankId = BankId.CBE,
            bankName = "Commercial Bank of Ethiopia (CBE)",
            transactionType = TransactionType.DEPOSIT,
            amountMinor = 125_500_50L,
            payerOrRecipient = "Haftu G/mariam",
            balanceMinor = 215_004_57L,
            reference = "FT26103Y9ZW7",
            timestampMillis = 1700000000000L,
            senderAddress = "CBE",
            rawMessage = "raw",
            dedupKey = "abc",
            isVerifiedBank = true
        )

        val amh = AnnouncementGenerator.generate(sampleTx, AppLanguage.AMHARIC, VerbosityLevel.DETAILED)
        assertTrue(amh.displayText.contains("አንድ መቶ ሃያ አምስት ሺህ አምስት መቶ ብር ከሃምሳ ሳንቲም"))
        assertTrue(amh.displayText.contains("Haftu Gebremariam"))
        assertFalse(amh.speechText.isBlank())
        assertTrue(
            "All chars in romanized text must belong to mms-tts-amh vocab: '${amh.speechText}'",
            amh.speechText.all { it in mmsAllowedChars }
        )

        val eng = AnnouncementGenerator.generate(sampleTx, AppLanguage.ENGLISH, VerbosityLevel.STANDARD)
        assertEquals(
            "CBE deposit received. You have received one hundred twenty-five thousand five hundred birr and fifty santim from Haftu Gebremariam.",
            eng.displayText
        )
    }
}
