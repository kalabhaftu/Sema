package com.sema.app.domain.model

enum class AppLanguage(val code: String, val displayEnglish: String, val displayAmharic: String) {
    AMHARIC("am", "Amharic", "አማርኛ"),
    ENGLISH("en", "English", "English")
}

enum class TransactionType(val labelEn: String, val labelAm: String, val announceableByUser: Boolean) {
    DEPOSIT("Deposit", "ገቢ", true),
    WITHDRAWAL("Withdrawal / Debit", "ወጪ", true),
    TRANSFER_OUT("Outgoing Transfer", "የተላከ ገንዘብ", true),
    AIRTIME("Airtime Top-up", "የአየር ሰዓት", false),
    CASHBACK("Promotional Cashback", "ተመላሽ ጉርሻ", false),
    NON_TRANSACTION("Non-Transaction", "መረጃ / OTP", false)
}

enum class BankId(val id: String) {
    CBE("cbe"),
    BOA("boa"),
    TELEBIRR("telebirr"),
    CBE_BIRR("cbe_birr"),
    DASHEN("dashen"),
    WEGAGEN("wegagen"),
    ANBESA("anbesa"),
    DECSI("decsi"),
    MPESA("mpesa"),
    AWASH("awash"),
    NIB("nib"),
    COOP("coop"),
    ZEMEN("zemen"),
    HIBRET("hibret"),
    CUSTOM("custom");

    companion object {
        fun fromId(id: String): BankId? = entries.firstOrNull { it.id == id }
    }
}

enum class VerbosityLevel(val labelEn: String, val labelAm: String) {
    SHORT("Short", "አጭር"),
    STANDARD("Standard", "መደበኛ"),
    DETAILED("Detailed", "ዝርዝር")
}

enum class AppThemeStyle(val labelEn: String, val labelAm: String) {
    EMERALD("Emerald", "አረንጓዴ"),
    OCEAN("Ocean", "ሰማያዊ"),
    AMBER("Amber", "ወርቃማ"),
    DYNAMIC("Wallpaper", "የስልክ ቀለም")
}

enum class AppThemeMode(val labelEn: String, val labelAm: String) {
    SYSTEM("System", "የስልክ"),
    LIGHT("Light", "ብሩህ"),
    DARK("Dark", "ጨለማ")
}
