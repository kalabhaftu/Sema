package com.sema.app.domain.parser

import com.sema.app.domain.model.BankId
import com.sema.app.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BankSmsParserTest {

    private val registry = BankParserRegistry()
    private val allVerifiedBanks = setOf(
        BankId.CBE,
        BankId.BOA,
        BankId.TELEBIRR,
        BankId.CBE_BIRR,
        BankId.DASHEN,
        BankId.WEGAGEN,
        BankId.ANBESA,
        BankId.DECSI,
        BankId.MPESA
    )

    // --- CBE POSITIVE TESTS (Actual device formats) ---

    @Test
    fun `cbe mobile credit with payer and ref parses accurately`() {
        val sms = "Dear Mr your Account 1*********5404 has been Credited with ETB 600.00 from Haftu G/mariam, on 13/04/2026 at 08:37:28 with Ref No FT26103Y9ZW7 Your Current Balance is ETB 902.67. Thank you for Banking with CBE! https://apps.cbe.com.et:100/?id=FT26103Y9ZW716295404"
        val tx = registry.parse("CBE", sms, 1700000000000L, allVerifiedBanks)
        assertNotNull(tx)
        assertEquals(BankId.CBE, tx!!.bankId)
        assertEquals(TransactionType.DEPOSIT, tx.transactionType)
        assertEquals(600_00L, tx.amountMinor)
        assertEquals("Haftu G/mariam", tx.payerOrRecipient)
        assertEquals("FT26103Y9ZW7", tx.reference)
        assertEquals(902_67L, tx.balanceMinor)
        assertEquals("13/04/2026 08:37:28", tx.transactionDateTimeText)
    }

    @Test
    fun `cbe mbreciept received format with commas and paren name parses accurately`() {
        val sms = "Dear Kalab Haftu Gebremariam You have received ETB 4,600.00 from account 1********2988 (Gebrekidan Redaei Abrha) to your account 1********5404. Your current balance is ETB 10,072.56. Thanks for Banking with CBE. https://mbreciept.cbe.com.et/v2-hfHCxOZM71I6tNuTpupk for feedback: https://forms.gle/kGNGQpG3mQCCk3iD6"
        val tx = registry.parse("CBE", sms, 1700000000000L, allVerifiedBanks)
        assertNotNull(tx)
        assertEquals(TransactionType.DEPOSIT, tx!!.transactionType)
        assertEquals(4600_00L, tx.amountMinor)
        assertEquals("Gebrekidan Redaei Abrha", tx.payerOrRecipient)
        assertEquals(10072_56L, tx.balanceMinor)
    }

    @Test
    fun `cbe branch credit by payer with amount parses accurately`() {
        val sms1 = "Dear  Haftu your Account 1********1291 has been credited by  Measho Yikun Weldearegay with ETB 18000.00. Your Current Balance is ETB 31533.33. Thank you for Banking with CBE! for Reciept https://apps.cbe.com.et:100/BranchReceipt/FT27001ZSH3S&54601291"
        val tx1 = registry.parse("CBE", sms1, 1798776626461L, allVerifiedBanks)
        assertNotNull(tx1)
        assertEquals(BankId.CBE, tx1!!.bankId)
        assertEquals(TransactionType.DEPOSIT, tx1.transactionType)
        assertEquals(18000_00L, tx1.amountMinor)
        assertEquals("Measho Yikun Weldearegay", tx1.payerOrRecipient)
        assertEquals("FT27001ZSH3S", tx1.reference)
        assertEquals(31533_33L, tx1.balanceMinor)

        val sms2 = "Dear  Haftu your Account 1********1291 has been credited by KIFLOM BIRHANE AREGAWI with ETB 115. Your Current Balance is ETB 94311.19. Thank you for Banking with CBE! for Reciept https://apps.cbe.com.et:100/BranchReceipt/FT26360JDCGK&54601291"
        val tx2 = registry.parse("CBE", sms2, 1798279119599L, allVerifiedBanks)
        assertNotNull(tx2)
        assertEquals(TransactionType.DEPOSIT, tx2!!.transactionType)
        assertEquals(115_00L, tx2.amountMinor)
        assertEquals("KIFLOM BIRHANE AREGAWI", tx2.payerOrRecipient)
        assertEquals("FT26360JDCGK", tx2.reference)
        assertEquals(94311_19L, tx2.balanceMinor)
    }

    @Test
    fun `cbe branch credit without payer and integer amount parses accurately`() {
        val sms = "Dear Mr Kalab your Account 1********5404 has been credited with ETB 10. Your Current Balance is ETB 14.33. Thank you for Banking with CBE! for Reciept https://apps.cbe.com.et:100/BranchReceipt/FT262038BB8P&16295404"
        val tx = registry.parse("CBE", sms, 1700000000000L, allVerifiedBanks)
        assertNotNull(tx)
        assertEquals(TransactionType.DEPOSIT, tx!!.transactionType)
        assertEquals(10_00L, tx.amountMinor)
        assertNull(tx.payerOrRecipient)
        assertEquals("FT262038BB8P", tx.reference)
        assertEquals(14_33L, tx.balanceMinor)
    }

    @Test
    fun `cbe mbreciept no-space ETB4501_42 parses accurately`() {
        val sms = "Dear Kalab Haftu Gebremariam You have received ETB 4,500.00 from account 1********6222 (Amanuel Haftu G/mariam) to your account 1********5404. Your current balance is ETB4,501.42. Thanks for Banking with CBE. https://Mbreciept.cbe.com.et/FT26110B9N7Z-16295404"
        val tx = registry.parse("CBE", sms, 1700000000000L, allVerifiedBanks)
        assertNotNull(tx)
        assertEquals(4500_00L, tx!!.amountMinor)
        assertEquals(4501_42L, tx.balanceMinor)
        assertEquals("Amanuel Haftu G/mariam", tx.payerOrRecipient)
    }

    // --- CBE NEGATIVE / NON-DEPOSIT TESTS ---

    @Test
    fun `cbe outgoing transfer is classified as TRANSFER_OUT not DEPOSIT`() {
        val sms = "Dear Mr, You have transfered ETB 3,500.00 to Miss Tmnit on 05/05/2026 at 11:41:56 from your account 1*********5404. Your account has been debited with a S.charge of ETB 1.00 and VAT(15%) of ETB0.15 and Disaster Fund (5%) of ETB0.05, with a total of ETB 3501.20. Your Current Balance is ETB 4,413.60. Thank you for Banking with CBE! https://apps.cbe.com.et:100/?id=FT26125R41P716295404"
        val tx = registry.parse("CBE", sms, 1700000000000L, allVerifiedBanks)
        assertNotNull(tx)
        assertEquals(TransactionType.TRANSFER_OUT, tx!!.transactionType)
        assertEquals(3500_00L, tx.amountMinor)
        assertEquals("Miss Tmnit", tx.payerOrRecipient)
    }

    @Test
    fun `cbe debit with trailing dot ETB 5_0_ classifies as WITHDRAWAL`() {
        val sms = "Dear Kalab Haftu Gebremariam A debit transaction of ETB 5.0. has occurred on your account 1********5404. Service charge of ETB 0.00 and VAT(15%) of ETB 0.0 and Disaster Recovery(5%) of 0.00 with total of ETB5.00 .Your current balance is ETB18,505.23. Thanks for Banking with CBE. https://mbreciept.cbe.com.et/v2-hfHCxHNYr6ah9mU7d3Yb"
        val tx = registry.parse("CBE", sms, 1700000000000L, allVerifiedBanks)
        assertNotNull(tx)
        assertEquals(TransactionType.WITHDRAWAL, tx!!.transactionType)
        assertEquals(5_00L, tx.amountMinor)
    }

    @Test
    fun `cbe OTP, login alert, and Amharic promo return null`() {
        val otp = "Your OTP is 747146. Do not share with anyone. It is valid for 5 minutes."
        val login = "Dear Kalab Haftu Gebremariam, a new login to your mobile banking account from a new device was detected at Dec 14, 2026, 02:41 AM. If this wasn't you, please contact support immediately at 951."
        val promo = "ውድ ደንበኛችን፡ ሽልማት እና ተጨማሪ ጉርሻ ያግኙ! የኢትዮጵያ ንግድ ባንክ!"
        assertNull(registry.parse("CBE", otp, 1700000000000L, allVerifiedBanks))
        assertNull(registry.parse("CBE", login, 1700000000000L, allVerifiedBanks))
        assertNull(registry.parse("CBE", promo, 1700000000000L, allVerifiedBanks))
    }

    // --- OTHER VERIFIED BANKS ---

    @Test
    fun `boa credit and debit parse accurately`() {
        val credit = "Dear Kalab, your account 2*****78 was credited with ETB 1,500.00 by Fanuel Haftu Gebremariam. Available Balance: ETB 2,341.64. Receipt: https://cs.bankofabyssinia.com/slip/?trx=FT2632483WWT81398"
        val debit = "Dear Kalab, your account 2*****78 was debited with ETB 3.01. Available Balance: ETB 30.29. Receipt: https://cs.bankofabyssinia.com/slip/?trx=FT26338YPQF196178"
        val txCredit = registry.parse("BOA", credit, 1700000000000L, allVerifiedBanks)!!
        val txDebit = registry.parse("BOA", debit, 1700000000000L, allVerifiedBanks)!!
        assertEquals(TransactionType.DEPOSIT, txCredit.transactionType)
        assertEquals(1500_00L, txCredit.amountMinor)
        assertEquals("Fanuel Haftu Gebremariam", txCredit.payerOrRecipient)
        assertEquals(TransactionType.WITHDRAWAL, txDebit.transactionType)
        assertEquals(3_01L, txDebit.amountMinor)
    }

    @Test
    fun `telebirr p2p deposit parses and airtime receipt is NOT deposit`() {
        val p2p = "Dear Kalab You have received ETB 4,150.00 from Naod Gebrehiwet(2519****3353) on 25/12/2026 14:08:11. Your transaction number is DLP15006AZ. Your current E-Money Account balance is ETB 4,151.36. Thank you for using telebirr"
        val bankToTb = "Dear Kalab, You have received ETB 470.00 by transaction number DKM9IXODAV on 2026-11-22 18:35:17 from Bank of Abyssinia to your telebirr Account 251914160541 - Kalab Haftu Gebremariam. Your current balance is ETB 1,965.36."
        val airtime = "Dear Customer You have received ETB 35.00 airtime from 251914160541 on 25/12/2026 23:01:04. Your transaction number is DLP95VRJDJ. Thank you for using telebirr"

        val tx1 = registry.parse("127", p2p, 1700000000000L, allVerifiedBanks)!!
        assertEquals(TransactionType.DEPOSIT, tx1.transactionType)
        assertEquals(4150_00L, tx1.amountMinor)
        assertEquals("Naod Gebrehiwet", tx1.payerOrRecipient)

        val tx2 = registry.parse("127", bankToTb, 1700000000000L, allVerifiedBanks)!!
        assertEquals(TransactionType.DEPOSIT, tx2.transactionType)
        assertEquals(470_00L, tx2.amountMinor)
        assertEquals("Bank of Abyssinia", tx2.payerOrRecipient)

        val txAir = registry.parse("127", airtime, 1700000000000L, allVerifiedBanks)!!
        assertEquals(TransactionType.AIRTIME, txAir.transactionType)
        assertNotEquals(TransactionType.DEPOSIT, txAir.transactionType)
    }

    @Test
    fun `cbe birr credit parses and airtime receipt is excluded from deposit`() {
        val credit = "Dear KALAB, your CBE Birr account has been credited with 600.00Br. on 09/02/26 17:59,Txn ID DB9715LPYLZ. Your balance is 609.55Br. Thank you!"
        val airtime = "Dear Customer,you received 6.00Br. airtime from 251969664827 - KALAB HAFTU GEBREMARIAM on 09/02/26 18:04.Thank you for choosing CBE Birr!"
        val tx1 = registry.parse("CBEBirr", credit, 1700000000000L, allVerifiedBanks)!!
        assertEquals(TransactionType.DEPOSIT, tx1.transactionType)
        assertEquals(600_00L, tx1.amountMinor)
        val tx2 = registry.parse("CBEBirr", airtime, 1700000000000L, allVerifiedBanks)!!
        assertEquals(TransactionType.AIRTIME, tx2.transactionType)
    }

    @Test
    fun `dashen and wegagen credits parse accurately`() {
        val dashen = "Dear Customer, your account '5420******011' is credited with ETB 500.00 from telebirr Sender Name: KALAB HAFTU GEBREMARIAM, Phone Number: 251914160541 on 15/07/2026 at 02:38:17 PM. Your current balance is ETB 613.17. Dashen Bank - Always one step ahead!"
        val wegagen = "Dear KALAB, A Deposit of ETB 50 has been made to your account number 1*****71830101 on 26 Dec, 2026 at 04:06 PM. Your current balance is ETB 50. Thank you for choosing Wegagen Bank. https://transinfo.wegagenbanksc.com.et:8183/?id=077CHDP2636043421170CCHD"

        val txD = registry.parse("DashenBank", dashen, 1700000000000L, allVerifiedBanks)!!
        assertEquals(TransactionType.DEPOSIT, txD.transactionType)
        assertEquals(500_00L, txD.amountMinor)
        assertEquals("KALAB HAFTU GEBREMARIAM", txD.payerOrRecipient)

        val txW = registry.parse("WegagenBank", wegagen, 1700000000000L, allVerifiedBanks)!!
        assertEquals(TransactionType.DEPOSIT, txW.transactionType)
        assertEquals(50_00L, txW.amountMinor)
        assertEquals("077CHDP2636043421170CCHD", txW.reference)
    }

    @Test
    fun `mpesa english, amharic b2c deposit, and cashback classification`() {
        val eng = "Dear Kalab, you have received 32.00 Birr from Kalab Haftu Gebremareyam-251704***541 on 3/12/25 at 2:52 PM. Transaction number TL339F7KHP. Your current M-PESA balance is 32.00 Birr."
        val amh = "ውድ Kalab፣ 50.00 ብር ከ Commercial Bank Of Ethiopia-B2C ፟- ከ Kalab Haftu Gebremariam በ 29/5/26 በ 6:01 PM ላይ ተቀብለዋል። የገንዘብ ዝውውር መለያ ቁጥር UET52FZP6R ነው።"
        val cashback = "እንኳን ደስ አለዎት፣ በM-PESA በኩል ስለከፈሉ 0.10 ብር ተመላሽ ገንዘብ ተቀብለዋል።"

        val tx1 = registry.parse("MPESA", eng, 1700000000000L, allVerifiedBanks)!!
        assertEquals(TransactionType.DEPOSIT, tx1.transactionType)
        assertEquals(32_00L, tx1.amountMinor)
        assertEquals("Kalab Haftu Gebremareyam", tx1.payerOrRecipient)

        val tx2 = registry.parse("MPESA", amh, 1700000000000L, allVerifiedBanks)!!
        assertEquals(TransactionType.DEPOSIT, tx2.transactionType)
        assertEquals(50_00L, tx2.amountMinor)
        assertEquals("Kalab Haftu Gebremariam", tx2.payerOrRecipient)

        val tx3 = registry.parse("MPESA", cashback, 1700000000000L, allVerifiedBanks)!!
        assertEquals(TransactionType.CASHBACK, tx3.transactionType)
    }

    @Test
    fun `negative cases for dashen, wegagen, and mpesa are never classified as deposits`() {
        val dashenDebit = "Dear Customer, your account '9140******011' is debited with ETB 113.17 on 10/07/2026 at 04:19:14 PM. Your current balance is ETB .00."
        val dashenOtp = "Your One Time Verification Passcode is 542297"
        val wegagenPin = "Dear Customer, Your ATM card PIN is 8346."
        val mpesaSentAmh = "ውድ Kalab ፣ 2,130.00 ብር ወደ Commercial Bank of Ethiopia ለባንክ ሒሳብ ቁጥር 1000633684476 - KIBRIAB HAILE MEBRAHTU በ 14/4/25 በ 7:05 PM ላይ አስተላልፈዋል።"
        val mpesaBundle = "ውድ Kalab፣ የ1,700.00 ብር የሳፋሪኮም ጥቅል ለ251704160541 በ14/4/25 በ12:34 PM ላይ ገዝተዋል።"

        val txDD = registry.parse("DashenBank", dashenDebit, 1700000000000L, allVerifiedBanks)!!
        assertEquals(TransactionType.WITHDRAWAL, txDD.transactionType)
        assertNull(registry.parse("DB SuperApp", dashenOtp, 1700000000000L, allVerifiedBanks))
        assertNull(registry.parse("WegagenBank", wegagenPin, 1700000000000L, allVerifiedBanks))

        val txMS = registry.parse("MPESA", mpesaSentAmh, 1700000000000L, allVerifiedBanks)!!
        assertEquals(TransactionType.TRANSFER_OUT, txMS.transactionType)
        val txMB = registry.parse("MPESA", mpesaBundle, 1700000000000L, allVerifiedBanks)!!
        assertEquals(TransactionType.WITHDRAWAL, txMB.transactionType)
    }

    @Test
    fun `anbesa bank deposit parses and bill reminders or promos return null`() {
        val deposit = "Dear customer, your account ******44638 has been credited with ETB 2,500 from GENFEL by KIDSTI MARIAM MITHGIGAZ MENDER EDIR on 2026-11-16 12:12. Your Current balance is ETB 4,041.27. For any query and information, please call 8803. AnbesaBank-LET'S GO FOR IT! https://receipt.anbesabank.et/download/v1/no.pdf"
        val billPaid = "Dear Customer, Payment of ETB 330 for bill EQG2M3B2 has been received via LIB BANK Payment. Transaction ID: 6b2139a3ac67bd1585761ea4. Thank you."
        val billReminder = "Dear Customer, Please pay ኣይተ ሃፍቱ ገ/ማርያም ገዛሃኝ's bill of 330 Birr for term ሕዳር 2019, issued by Wukro for water fee."
        val promo = "ውድ ደንበኛችን፣ ባንካችን በቅርቡ ይፋ ያደረገውን አንበሳ ፕላስ (AnbesaPlus)..."

        val tx = registry.parse("AnbesaBank", deposit, 1700000000000L, allVerifiedBanks)
        assertNotNull(tx)
        assertEquals(BankId.ANBESA, tx!!.bankId)
        assertEquals(TransactionType.DEPOSIT, tx.transactionType)
        assertEquals(2500_00L, tx.amountMinor)
        assertEquals(4041_27L, tx.balanceMinor)
        assertEquals("KIDSTI MARIAM MITHGIGAZ MENDER EDIR", tx.payerOrRecipient)
        assertEquals("2026-11-16 12:12", tx.transactionDateTimeText)

        assertNull(registry.parse("AnbesaBank", billPaid, 1700000000000L, allVerifiedBanks))
        assertNull(registry.parse("AnbesaBank", billReminder, 1700000000000L, allVerifiedBanks))
        assertNull(registry.parse("AnbesaBank", promo, 1700000000000L, allVerifiedBanks))
    }

    @Test
    fun `decsi real deposit parses accurately and otp stays ignored`() {
        val decsiDeposit = "Dear MR HAFTU GEBREMARIAM GEZAHAGN your Account 1019*****9402 has been credited with ETB 9000.00 via P2P payment. Your Current Balance is ETB 9000.00. Thank you for Banking with Adopay! https://mobileapp1.adopays.com/api/v1/ethbridge/transactions/reference-number/181318101178"
        val txDecsi = registry.parse("DECSI", decsiDeposit, 1794820320000L, allVerifiedBanks)
        assertNotNull(txDecsi)
        assertEquals(BankId.DECSI, txDecsi!!.bankId)
        assertEquals(TransactionType.DEPOSIT, txDecsi.transactionType)
        assertEquals(9000_00L, txDecsi.amountMinor)
        assertEquals(9000_00L, txDecsi.balanceMinor)
        assertEquals("181318101178", txDecsi.reference)

        assertNull(registry.parse("DECSI", "Your OTP is 123456 for DECSI mobile banking.", 1794820320000L, allVerifiedBanks))
    }

    @Test
    fun `hardened bank wording variations parse safely without loosening negative guards`() {
        val cbeVar = "Your acct 1****1291 was credited by Abebe Kebede with Birr 1,250.50. Available balance: Br. 5,000.00."
        val txCbe = registry.parse("CBE", cbeVar, 1798776626461L, allVerifiedBanks)
        assertNotNull(txCbe)
        assertEquals(TransactionType.DEPOSIT, txCbe!!.transactionType)
        assertEquals(1250_50L, txCbe.amountMinor)
        assertEquals("Abebe Kebede", txCbe.payerOrRecipient)
        assertEquals(5000_00L, txCbe.balanceMinor)

        val dashenSpaceSender = "Dear Customer, your acct '5420******011' has been credited with ETB 750.00 on 15/07/2026 at 02:38:17 PM. Your current balance is ETB 900.00."
        val txDashen = registry.parse("Dashen Bank", dashenSpaceSender, 1798776626461L, allVerifiedBanks)
        assertNotNull(txDashen)
        assertEquals(BankId.DASHEN, txDashen!!.bankId)
        assertEquals(750_00L, txDashen.amountMinor)

        val anbesaVar = "Dear Customer, your acct ******44638 was credited by Dawit Tesfaye with Br. 300.00. Available balance: ETB 1,000.00."
        val txAnbesa = registry.parse("AnbesaBank", anbesaVar, 1798776626461L, allVerifiedBanks)
        assertNotNull(txAnbesa)
        assertEquals(BankId.ANBESA, txAnbesa!!.bankId)
        assertEquals(300_00L, txAnbesa.amountMinor)
        assertEquals("Dawit Tesfaye", txAnbesa.payerOrRecipient)

        // Loose keyword mentions must never parse as deposits
        assertNull(registry.parse("CBE", "Congratulations! Your account has been selected for a credited loan offer of ETB 50,000.", 1798776626461L, allVerifiedBanks))
        assertNull(registry.parse("telebirr", "You received 10% cashback bonus on your next purchase!", 1798776626461L, allVerifiedBanks))
    }

    @Test
    fun `unconfigured sender is ignored`() {
        val sms = "Dear Mr your Account 1*********5404 has been Credited with ETB 600.00 from Haftu G/mariam, on 13/04/2026 at 08:37:28 with Ref No FT26103Y9ZW7 Your Current Balance is ETB 902.67."
        assertNull(registry.parse("RandomFriend", sms, 1700000000000L, allVerifiedBanks))
        assertNull(registry.parse("BOA", sms, 1700000000000L, setOf(BankId.CBE)))
    }
}
