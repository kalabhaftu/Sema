package com.sema.app.domain.speech

object NameNormalizer {

    private val slashExpansions = listOf(
        Regex("""\bG/mariam\b""", RegexOption.IGNORE_CASE) to "Gebremariam",
        Regex("""\bG/medhin\b""", RegexOption.IGNORE_CASE) to "Gebremedhin",
        Regex("""\bG/meden\b""", RegexOption.IGNORE_CASE) to "Gebremedhin",
        Regex("""\bG/egziabher\b""", RegexOption.IGNORE_CASE) to "Gebreegziabher",
        Regex("""\bG/hiwot\b""", RegexOption.IGNORE_CASE) to "Gebrehiwot",
        Regex("""\bG/michael\b""", RegexOption.IGNORE_CASE) to "Gebremichael",
        Regex("""\bG/selassie\b""", RegexOption.IGNORE_CASE) to "Gebreselassie",
        Regex("""\bG/kristos\b""", RegexOption.IGNORE_CASE) to "Gebrekristos",
        Regex("""\bG/tsadik\b""", RegexOption.IGNORE_CASE) to "Gebretsadik",
        Regex("""\bG/yesus\b""", RegexOption.IGNORE_CASE) to "Gebreyesus",
        Regex("""\bG/kidan\b""", RegexOption.IGNORE_CASE) to "Gebrekidan",
        Regex("""\bG/meskel\b""", RegexOption.IGNORE_CASE) to "Gebremeskel",
        Regex("""\bG/giorgis\b""", RegexOption.IGNORE_CASE) to "Gebregiorgis",
        Regex("""\bG/gwergis\b""", RegexOption.IGNORE_CASE) to "Gebregiorgis",
        Regex("""\bH/mariam\b""", RegexOption.IGNORE_CASE) to "Hailemariam",
        Regex("""\bH/michael\b""", RegexOption.IGNORE_CASE) to "Hailemichael",
        Regex("""\bH/selassie\b""", RegexOption.IGNORE_CASE) to "Haileselassie",
        Regex("""\bH/giorgis\b""", RegexOption.IGNORE_CASE) to "Hailegiorgis",
        Regex("""\bW/mariam\b""", RegexOption.IGNORE_CASE) to "Woldemariam",
        Regex("""\bW/michael\b""", RegexOption.IGNORE_CASE) to "Woldemichael",
        Regex("""\bW/gabriel\b""", RegexOption.IGNORE_CASE) to "Woldegabriel",
        Regex("""\bW/gwergis\b""", RegexOption.IGNORE_CASE) to "Woldegiorgis",
        Regex("""\bW/giorgis\b""", RegexOption.IGNORE_CASE) to "Woldegiorgis",
        Regex("""\bW/tinsaie\b""", RegexOption.IGNORE_CASE) to "Woldetinsaie",
        Regex("""\bT/mariam\b""", RegexOption.IGNORE_CASE) to "Teklemariam",
        Regex("""\bT/haimanot\b""", RegexOption.IGNORE_CASE) to "Teklehaimanot",
        Regex("""\bT/michael\b""", RegexOption.IGNORE_CASE) to "Teklemichael",
        Regex("""\bK/mariam\b""", RegexOption.IGNORE_CASE) to "Kidanemariam",
        Regex("""\bM/mariam\b""", RegexOption.IGNORE_CASE) to "Melkamariam"
    )

    fun normalizeForSpeech(
        rawName: String?,
        customPronunciations: Map<String, String> = emptyMap()
    ): String? {
        if (rawName.isNullOrBlank()) return null
        var result = rawName.trim().replace(Regex("\\s+"), " ")

        // Apply exact custom overrides first
        for ((key, replacement) in customPronunciations) {
            if (key.isNotBlank()) {
                result = result.replace(Regex("""\b${Regex.escape(key.trim())}\b""", RegexOption.IGNORE_CASE), replacement.trim())
            }
        }

        // Expand Ethiopian slash abbreviations
        for ((pattern, expansion) in slashExpansions) {
            result = result.replace(pattern, expansion)
        }

        // Strip stray slashes so TTS never says "slash"
        result = result.replace("/", " ").replace(Regex("\\s+"), " ").trim()
        return result.ifBlank { null }
    }
}
