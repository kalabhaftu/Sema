package com.sema.app.domain.speech

import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import kotlin.math.min

/**
 * Pure-Kotlin offline matcher that maps incoming English bank SMS payer/recipient names
 * (including Ethiopian transliteration typos and slash abbreviations like `G/mariam`)
 * to pre-recorded Amharic Opus `.ogg` clip IDs from `assets/audio/am_names/manifest.tsv`.
 */
class AmharicNameMatcher {

    data class TokenMatch(
        val rawToken: String,
        val clipId: String?
    )

    private val exactMap = HashMap<String, String>(4096)
    private val phoneticMap = HashMap<String, String>(4096)
    private val byFirstChar = HashMap<Char, MutableList<Pair<String, String>>>()

    @Volatile
    private var loaded = false

    fun isLoaded(): Boolean = loaded

    fun size(): Int = exactMap.size

    fun loadFromStream(input: InputStream) {
        val reader = BufferedReader(InputStreamReader(input, Charsets.UTF_8))
        reader.useLines { lines ->
            var first = true
            for (line in lines) {
                if (first) {
                    first = false
                    if (line.startsWith("clip_id")) continue
                }
                if (line.isBlank()) continue
                val parts = line.split('\t')
                if (parts.size < 3) continue
                val clipId = parts[0].trim()
                val aliasesRaw = parts[2].trim()
                if (clipId.isEmpty() || aliasesRaw.isEmpty()) continue

                for (alias in aliasesRaw.split('|')) {
                    val clean = alias.trim()
                    if (clean.isEmpty()) continue
                    val exactKey = normalizeExact(clean)
                    if (exactKey.length < 2) continue
                    exactMap.putIfAbsent(exactKey, clipId)

                    val pKey = phoneticKey(exactKey)
                    if (pKey.length >= 2) {
                        phoneticMap.putIfAbsent(pKey, clipId)
                        val bucket = byFirstChar.getOrPut(pKey[0]) { ArrayList() }
                        bucket.add(pKey to clipId)
                    }
                }
            }
        }
        loaded = exactMap.isNotEmpty()
    }

    /**
     * Tokenizes a bank SMS name (e.g. `"Haftu G/mariam"`, `"MR. ABEBE KEBEDE"`)
     * and resolves each token against the pre-recorded name pack.
     */
    fun matchFullName(rawName: String?): List<TokenMatch> {
        if (rawName.isNullOrBlank()) return emptyList()
        val expanded = expandAbbreviations(rawName)
        val rawTokens = expanded
            .split(TOKEN_SPLIT_REGEX)
            .map { it.trim().trim('.', ',', '-', '_', '\'', '"', '(', ')') }
            .filter { it.length >= 2 && it.lowercase() !in IGNORED_TITLES }
            .take(3) // First + Father + Grandfather max

        return rawTokens.map { tok ->
            TokenMatch(rawToken = tok, clipId = matchToken(tok))
        }
    }

    fun matchToken(token: String): String? {
        val exact = normalizeExact(token)
        if (exact.length < 2) return null

        // 1. Exact lowercase alpha match
        exactMap[exact]?.let { return it }

        // 2. Phonetic Ethiopian transliteration normalization match
        val pKey = phoneticKey(exact)
        if (pKey.length < 2) return null
        phoneticMap[pKey]?.let { return it }

        // 3. Strict Damerau-Levenshtein inside same first-letter bucket (prevents lazy false matches)
        val maxDist = when {
            pKey.length >= 8 -> 2
            pKey.length >= 5 -> 1
            else -> return null
        }
        val candidates = byFirstChar[pKey[0]] ?: return null
        var bestId: String? = null
        var bestDist = maxDist + 1
        for ((candKey, candId) in candidates) {
            if (kotlin.math.abs(candKey.length - pKey.length) > maxDist) continue
            val d = damerauLevenshteinBounded(pKey, candKey, maxDist)
            if (d < bestDist) {
                bestDist = d
                bestId = candId
                if (d == 1 && maxDist == 1) break
            }
        }
        return bestId
    }

    companion object {
        private val TOKEN_SPLIT_REGEX = Regex("[\\s.]+")
        private val IGNORED_TITLES = setOf(
            "mr", "mrs", "ms", "dr", "ato", "wro", "wt", "prof", "eng", "engr",
            "sheikh", "haji", "hajji", "col", "maj", "capt", "lt", "sgt", "gen",
            "plc", "ltd", "inc", "corp"
        )

        private val ABBREV_PREFIXES = listOf(
            Regex("\\b[Gg]\\s*/\\s*") to "Gebre",
            Regex("\\b[Ww]\\s*/\\s*") to "Wolde",
            Regex("\\b[Hh]\\s*/\\s*") to "Haile",
            Regex("\\b[Tt]\\s*/\\s*") to "Tekle",
            Regex("\\b[Mm]\\s*/\\s*") to "Mikael ",
            Regex("\\b[Kk]\\s*/\\s*") to "Kidane"
        )

        fun expandAbbreviations(raw: String): String {
            var s = raw
            for ((rx, rep) in ABBREV_PREFIXES) {
                s = rx.replace(s, rep)
            }
            return s
        }

        fun normalizeExact(s: String): String =
            s.lowercase().filter { it in 'a'..'z' }

        /**
         * Collapses common Ethiopian Latin transliteration variations into a canonical key:
         * e.g. `Tadesse` / `Tadese` / `Taddese` -> `tadese`
         *      `Mohammed` / `Mohamed` / `Muhammed` / `Mehemmed` -> `mohamed`
         *      `Assefa` / `Asefa` / `Aseffa` -> `asefa`
         *      `Haile` / `Hayle` -> `haile`
         */
        fun phoneticKey(input: String): String {
            val s = normalizeExact(input)
            if (s.isEmpty()) return s
            var w = s
                .replace("ph", "f")
                .replace("kh", "h")
                .replace("gh", "g")
                .replace("th", "t")
                .replace("sh", "S") // protect digraph
                .replace("ch", "C") // protect digraph
                .replace("ee", "i")
                .replace("ie", "i")
                .replace("ea", "a")
                .replace("aa", "a")
                .replace("oo", "u")
                .replace("ou", "u")
                .replace("muh", "moh")
                .replace("meh", "moh")
                .replace("ay", "ai")
                .replace("ey", "ei")
                .replace('q', 'k')
                .replace('c', 'k')
                .replace('x', 'k')
                .replace('y', 'i')

            // Collapse doubled consecutive characters (ss->s, dd->d, mm->m, etc.)
            val sb = StringBuilder(w.length)
            var prev = '\u0000'
            for (ch in w) {
                if (ch != prev) {
                    sb.append(ch)
                    prev = ch
                }
            }
            return sb.toString()
        }

        fun damerauLevenshteinBounded(a: String, b: String, maxDist: Int): Int {
            if (a == b) return 0
            val m = a.length
            val n = b.length
            if (kotlin.math.abs(m - n) > maxDist) return maxDist + 1
            val dp = Array(m + 1) { IntArray(n + 1) }
            for (i in 0..m) dp[i][0] = i
            for (j in 0..n) dp[0][j] = j
            for (i in 1..m) {
                var rowMin = Int.MAX_VALUE
                val ca = a[i - 1]
                for (j in 1..n) {
                    val cb = b[j - 1]
                    val cost = if (ca == cb) 0 else 1
                    var v = min(min(dp[i - 1][j] + 1, dp[i][j - 1] + 1), dp[i - 1][j - 1] + cost)
                    if (i > 1 && j > 1 && ca == b[j - 2] && a[i - 2] == cb) {
                        v = min(v, dp[i - 2][j - 2] + 1)
                    }
                    dp[i][j] = v
                    if (v < rowMin) rowMin = v
                }
                if (rowMin > maxDist) return maxDist + 1
            }
            return dp[m][n]
        }
    }
}
