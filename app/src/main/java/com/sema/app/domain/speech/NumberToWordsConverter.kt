package com.sema.app.domain.speech

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

object NumberToWordsConverter {

    private val enOnes = arrayOf(
        "", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine",
        "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen",
        "seventeen", "eighteen", "nineteen"
    )
    private val enTens = arrayOf(
        "", "", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety"
    )

    private val amOnes = arrayOf(
        "", "አንድ", "ሁለት", "ሶስት", "አራት", "አምስት", "ስድስት", "ሰባት", "ስምንት", "ዘጠኝ"
    )
    private val amTens = arrayOf(
        "", "አስር", "ሃያ", "ሰላሳ", "አርባ", "ሃምሳ", "ስልሳ", "ሰባ", "ሰማንያ", "ዘጠና"
    )
    private val amTeens = arrayOf(
        "አስር", "አስራ አንድ", "አስራ ሁለት", "አስራ ሶስት", "አስራ አራት",
        "አስራ አምስት", "አስራ ስድስት", "አስራ ሰባት", "አስራ ስምንት", "አስራ ዘጠኝ"
    )

    fun formatMoneyEnglish(amountMinor: Long, currency: String = "ETB"): String {
        val absMinor = abs(amountMinor)
        val birr = absMinor / 100L
        val santim = (absMinor % 100L).toInt()
        val unit = if (currency.equals("ETB", ignoreCase = true) || currency.equals("Birr", ignoreCase = true)) {
            "birr"
        } else {
            currency.lowercase()
        }
        val birrWords = intToEnglishWords(birr)
        return if (santim == 0) {
            "$birrWords $unit"
        } else {
            val santimWords = intToEnglishWords(santim.toLong())
            val santimUnit = if (santim == 1) "santim" else "santim"
            "$birrWords $unit and $santimWords $santimUnit"
        }
    }

    fun formatMoneyAmharic(amountMinor: Long, currency: String = "ETB"): String {
        val absMinor = abs(amountMinor)
        val birr = absMinor / 100L
        val santim = (absMinor % 100L).toInt()
        val unit = if (currency.equals("ETB", ignoreCase = true) || currency.equals("Birr", ignoreCase = true)) {
            "ብር"
        } else {
            currency
        }
        val birrWords = intToAmharicWords(birr)
        return if (santim == 0) {
            "$birrWords $unit"
        } else {
            val santimWords = intToAmharicWords(santim.toLong())
            "$birrWords $unit ከ$santimWords ሳንቲም"
        }
    }

    fun intToEnglishWords(n: Long): String {
        if (n == 0L) return "zero"
        require(n >= 0L)
        val parts = mutableListOf<String>()
        var rem = n
        val billions = rem / 1_000_000_000L
        rem %= 1_000_000_000L
        val millions = rem / 1_000_000L
        rem %= 1_000_000L
        val thousands = rem / 1_000L
        val rest = (rem % 1_000L).toInt()

        if (billions > 0) parts += "${underThousandEn(billions.toInt())} billion"
        if (millions > 0) parts += "${underThousandEn(millions.toInt())} million"
        if (thousands > 0) parts += "${underThousandEn(thousands.toInt())} thousand"
        if (rest > 0) parts += underThousandEn(rest)
        return parts.joinToString(" ")
    }

    private fun underThousandEn(n: Int): String {
        if (n == 0) return ""
        val sb = mutableListOf<String>()
        val h = n / 100
        val rem = n % 100
        if (h > 0) sb += "${enOnes[h]} hundred"
        if (rem in 1..19) {
            sb += enOnes[rem]
        } else if (rem >= 20) {
            val t = rem / 10
            val o = rem % 10
            if (o > 0) {
                sb += "${enTens[t]}-${enOnes[o]}"
            } else {
                sb += enTens[t]
            }
        }
        return sb.joinToString(" ")
    }

    fun intToAmharicWords(n: Long): String {
        if (n == 0L) return "ዜሮ"
        require(n >= 0L)
        val parts = mutableListOf<String>()
        var rem = n
        val billions = rem / 1_000_000_000L
        rem %= 1_000_000_000L
        val millions = rem / 1_000_000L
        rem %= 1_000_000L
        val thousands = rem / 1_000L
        val rest = (rem % 1_000L).toInt()

        if (billions > 0) parts += "${underThousandAm(billions.toInt())} ቢሊዮን"
        if (millions > 0) parts += "${underThousandAm(millions.toInt())} ሚሊዮን"
        if (thousands > 0) parts += "${underThousandAm(thousands.toInt())} ሺህ"
        if (rest > 0) parts += underThousandAm(rest)
        return parts.joinToString(" ")
    }

    private fun underThousandAm(n: Int): String {
        if (n == 0) return ""
        val parts = mutableListOf<String>()
        val h = n / 100
        val rem = n % 100
        if (h > 0) {
            parts += "${amOnes[h]} መቶ"
        }
        if (rem in 1..9) {
            parts += amOnes[rem]
        } else if (rem in 10..19) {
            parts += amTeens[rem - 10]
        } else if (rem >= 20) {
            val t = rem / 10
            val o = rem % 10
            parts += if (o > 0) "${amTens[t]} ${amOnes[o]}" else amTens[t]
        }
        return parts.joinToString(" ")
    }

    fun decimalStringToMinor(value: String): Long {
        val bd = BigDecimal(value.replace(",", "").trim())
        return bd.multiply(BigDecimal(100)).setScale(0, RoundingMode.HALF_UP).longValueExact()
    }
}
