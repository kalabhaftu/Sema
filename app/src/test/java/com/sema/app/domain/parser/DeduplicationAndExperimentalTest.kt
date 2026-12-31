package com.sema.app.domain.parser

import com.sema.app.domain.model.AppLanguage
import com.sema.app.domain.model.BankId
import com.sema.app.domain.model.TransactionType
import com.sema.app.domain.model.VerbosityLevel
import com.sema.app.domain.speech.AnnouncementGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeduplicationAndExperimentalTest {

    private val registry = BankParserRegistry()

    @Test
    fun `identical CBE transactions produce identical dedupKey while distinct transactions differ`() {
        val sms1 = "Dear Mr your Account 1*********5404 has been Credited with ETB 600.00 from Haftu G/mariam, on 13/04/2026 at 08:37:28 with Ref No FT26103Y9ZW7 Your Current Balance is ETB 902.67."
        val sms2 = "Dear Mr your Account 1*********5404 has been Credited with ETB 600.00 from Haftu G/mariam, on 13/04/2026 at 08:37:28 with Ref No FT26103Y9ZW7 Your Current Balance is ETB 902.67."
        val smsOtherRef = "Dear Mr your Account 1*********5404 has been Credited with ETB 600.00 from Haftu G/mariam, on 13/04/2026 at 08:37:28 with Ref No FT26103Y9ZW8 Your Current Balance is ETB 902.67."

        val tx1 = registry.parse("CBE", sms1, 1700000000000L, setOf(BankId.CBE))!!
        val tx2 = registry.parse("CBE", sms2, 1700000090000L, setOf(BankId.CBE))!!
        val tx3 = registry.parse("CBE", smsOtherRef, 1700000000000L, setOf(BankId.CBE))!!

        assertEquals(tx1.dedupKey, tx2.dedupKey)
        assertNotEquals(tx1.dedupKey, tx3.dedupKey)
    }

    @Test
    fun `experimental unverified banks parse deposits conservatively and reject OTPs`() {
        val awashCredit = "Your account has been credited with ETB 1,250.00 from Abebe Bikila on 12/12/2026."
        val awashOtp = "Your AwashBank OTP is 458211."

        val tx = registry.parse("AwashBank", awashCredit, 1700000000000L, setOf(BankId.AWASH))
        assertNotNull(tx)
        assertFalse(tx!!.isVerifiedBank)
        assertEquals(TransactionType.DEPOSIT, tx.transactionType)
        assertEquals(1250_00L, tx.amountMinor)
        assertEquals("Abebe Bikila", tx.payerOrRecipient)

        assertNull(registry.parse("AwashBank", awashOtp, 1700000000000L, setOf(BankId.AWASH)))
    }

    @Test
    fun `custom global sender works via generic parser`() {
        val msg = "Account credited with Birr 750.00 from Selamawit Tesfaye."
        val tx = registry.parse(
            senderAddress = "MyShopBank",
            rawBody = msg,
            timestampMillis = 1700000000000L,
            enabledBankIds = setOf(BankId.CBE),
            globalCustomSenders = setOf("MyShopBank")
        )
        assertNotNull(tx)
        assertEquals(BankId.CUSTOM, tx!!.bankId)
        assertEquals(750_00L, tx.amountMinor)
    }

    @Test
    fun `all three verbosity modes generate natural announcements without missing fields`() {
        val sms = "Dear Mr Kalab your Account 1********5404 has been credited with ETB 5550.00. Your Current Balance is ETB 5552.56. Thank you for Banking with CBE! for Reciept https://apps.cbe.com.et:100/BranchReceipt/FT263608W000&16295404"
        val tx = registry.parse("CBE", sms, 1700000000000L, setOf(BankId.CBE))!!

        val shortEn = AnnouncementGenerator.generate(tx, AppLanguage.ENGLISH, VerbosityLevel.SHORT)
        val stdEn = AnnouncementGenerator.generate(tx, AppLanguage.ENGLISH, VerbosityLevel.STANDARD)
        val detEn = AnnouncementGenerator.generate(tx, AppLanguage.ENGLISH, VerbosityLevel.DETAILED)

        assertTrue(shortEn.displayText.contains("five thousand five hundred fifty birr"))
        assertFalse(stdEn.displayText.contains("from null"))
        assertTrue(detEn.displayText.contains("current balance is five thousand five hundred fifty-two birr and fifty-six santim"))

        val detAm = AnnouncementGenerator.generate(tx, AppLanguage.AMHARIC, VerbosityLevel.DETAILED)
        assertTrue(detAm.displayText.contains("አምስት ሺህ አምስት መቶ ሃምሳ ብር"))
        assertTrue(detAm.displayText.contains("ሃምሳ ስድስት ሳንቲም"))
    }
}
