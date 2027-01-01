package com.sema.app.domain.model

data class BankDefinition(
    val id: BankId,
    val englishName: String,
    val englishSpokenName: String,
    val amharicName: String,
    val amharicSpokenName: String,
    val defaultSenders: List<String>,
    val isVerified: Boolean,
    val enabledByDefault: Boolean
)

object SupportedBanks {
    val all: List<BankDefinition> = listOf(
        BankDefinition(
            id = BankId.CBE,
            englishName = "Commercial Bank of Ethiopia (CBE)",
            englishSpokenName = "CBE",
            amharicName = "የኢትዮጵያ ንግድ ባንክ (CBE)",
            amharicSpokenName = "የኢትዮጵያ ንግድ ባንክ",
            defaultSenders = listOf("CBE"),
            isVerified = true,
            enabledByDefault = true
        ),
        BankDefinition(
            id = BankId.BOA,
            englishName = "Bank of Abyssinia (BOA)",
            englishSpokenName = "Bank of Abyssinia",
            amharicName = "አቢሲንያ ባንክ (BOA)",
            amharicSpokenName = "አቢሲንያ ባንክ",
            defaultSenders = listOf("BOA"),
            isVerified = true,
            enabledByDefault = false
        ),
        BankDefinition(
            id = BankId.TELEBIRR,
            englishName = "telebirr",
            englishSpokenName = "telebirr",
            amharicName = "ቴሌብር (telebirr)",
            amharicSpokenName = "ቴሌብር",
            defaultSenders = listOf("127"),
            isVerified = true,
            enabledByDefault = false
        ),
        BankDefinition(
            id = BankId.CBE_BIRR,
            englishName = "CBE Birr",
            englishSpokenName = "CBE Birr",
            amharicName = "ሲቢኢ ብር (CBEBirr)",
            amharicSpokenName = "ሲቢኢ ብር",
            defaultSenders = listOf("CBEBirr"),
            isVerified = true,
            enabledByDefault = false
        ),
        BankDefinition(
            id = BankId.DASHEN,
            englishName = "Dashen Bank",
            englishSpokenName = "Dashen Bank",
            amharicName = "ዳሸን ባንክ",
            amharicSpokenName = "ዳሸን ባንክ",
            defaultSenders = listOf("DashenBank", "Dashen Bank", "DB SuperApp"),
            isVerified = true,
            enabledByDefault = false
        ),
        BankDefinition(
            id = BankId.WEGAGEN,
            englishName = "Wegagen Bank",
            englishSpokenName = "Wegagen Bank",
            amharicName = "ወጋገን ባንክ",
            amharicSpokenName = "ወጋገን ባንክ",
            defaultSenders = listOf("WegagenBank"),
            isVerified = true,
            enabledByDefault = false
        ),
        BankDefinition(
            id = BankId.ANBESA,
            englishName = "Anbesa Bank (Lion International)",
            englishSpokenName = "Anbesa Bank",
            amharicName = "አንበሳ ባንክ (AnbesaBank)",
            amharicSpokenName = "አንበሳ ባንክ",
            defaultSenders = listOf("AnbesaBank", "LionBank", "LIB"),
            isVerified = true,
            enabledByDefault = true
        ),
        BankDefinition(
            id = BankId.MPESA,
            englishName = "M-PESA Ethiopia",
            englishSpokenName = "M-PESA",
            amharicName = "ኤም-ፔሳ (M-PESA)",
            amharicSpokenName = "ኤም ፔሳ",
            defaultSenders = listOf("MPESA"),
            isVerified = true,
            enabledByDefault = false
        ),
        BankDefinition(
            id = BankId.DECSI,
            englishName = "DECSI (Dedebit Microfinance)",
            englishSpokenName = "DECSI",
            amharicName = "ደደቢት (DECSI)",
            amharicSpokenName = "ደደቢት",
            defaultSenders = listOf("DECSI"),
            isVerified = true,
            enabledByDefault = false
        ),
        // Experimental / Assumed (unverified — no real SMS samples on device)
        BankDefinition(
            id = BankId.AWASH,
            englishName = "Awash Bank",
            englishSpokenName = "Awash Bank",
            amharicName = "አዋሽ ባንክ",
            amharicSpokenName = "አዋሽ ባንክ",
            defaultSenders = listOf("AwashBank", "Awash"),
            isVerified = false,
            enabledByDefault = false
        ),
        BankDefinition(
            id = BankId.NIB,
            englishName = "Nib International Bank",
            englishSpokenName = "Nib Bank",
            amharicName = "ንብ ባንክ",
            amharicSpokenName = "ንብ ባንክ",
            defaultSenders = listOf("NibBank", "NIB"),
            isVerified = false,
            enabledByDefault = false
        ),
        BankDefinition(
            id = BankId.COOP,
            englishName = "Cooperative Bank of Oromia",
            englishSpokenName = "Coop Bank",
            amharicName = "ኦሮሚያ ህብረት ስራ ባንክ",
            amharicSpokenName = "ኩፕ ባንክ",
            defaultSenders = listOf("CoopBank", "COOP", "CBE-COOP"),
            isVerified = false,
            enabledByDefault = false
        ),
        BankDefinition(
            id = BankId.ZEMEN,
            englishName = "Zemen Bank",
            englishSpokenName = "Zemen Bank",
            amharicName = "ዘመን ባንክ",
            amharicSpokenName = "ዘመን ባንክ",
            defaultSenders = listOf("ZemenBank", "Zemen"),
            isVerified = false,
            enabledByDefault = false
        ),
        BankDefinition(
            id = BankId.HIBRET,
            englishName = "Hibret Bank",
            englishSpokenName = "Hibret Bank",
            amharicName = "ህብረት ባንክ",
            amharicSpokenName = "ህብረት ባንክ",
            defaultSenders = listOf("HibretBank", "Hibret"),
            isVerified = false,
            enabledByDefault = false
        )
    )

    fun byId(id: BankId): BankDefinition =
        all.firstOrNull { it.id == id } ?: BankDefinition(
            id = id,
            englishName = "Custom Bank",
            englishSpokenName = "Bank",
            amharicName = "ባንክ",
            amharicSpokenName = "ባንክ",
            defaultSenders = emptyList(),
            isVerified = false,
            enabledByDefault = false
        )
}
