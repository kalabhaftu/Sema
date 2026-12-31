package com.sema.app.domain.speech

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AmharicNameMatcherTest {

    private fun loadMatcher(): AmharicNameMatcher {
        val manifest = File("src/main/assets/audio/am_names/manifest.tsv")
        assertTrue("Expected manifest.tsv to exist", manifest.isFile)
        val matcher = AmharicNameMatcher()
        manifest.inputStream().use { matcher.loadFromStream(it) }
        return matcher
    }

    @Test
    fun matchesExactAndFuzzyEthiopianNames() {
        val m = loadMatcher()
        assertNotNull(m.matchToken("Abebe"))
        assertNotNull(m.matchToken("Kebede"))
        assertNotNull(m.matchToken("Tesfaye"))
        // Doubled-letter & vowel typos
        assertEquals(m.matchToken("Tadesse"), m.matchToken("Taddese"))
        assertEquals(m.matchToken("Mohammed"), m.matchToken("Mohamed"))
        assertEquals(m.matchToken("Assefa"), m.matchToken("Aseffa"))
        assertEquals(m.matchToken("Rebecca"), m.matchToken("Rebka"))
    }

    @Test
    fun matchesMultiPartSmsNamesWithAbbreviations() {
        val m = loadMatcher()
        val matches = m.matchFullName("MR. Haftu G/mariam")
        assertEquals(2, matches.size)
        assertNotNull("Expected Haftu match", matches[0].clipId)
        assertNotNull("Expected Gebremariam compound match", matches[1].clipId)
    }

    @Test
    fun allManifestClipIdsExistAsOggFiles() {
        val dir = File("src/main/assets/audio/am_names")
        val manifest = File(dir, "manifest.tsv")
        assertTrue("Expected assets/audio/am_names/manifest.tsv", manifest.isFile)

        val missing = mutableListOf<String>()
        manifest.readLines().drop(1).forEach { line ->
            if (line.isBlank()) return@forEach
            val cid = line.split('\t')[0].trim()
            if (!File(dir, "$cid.ogg").isFile) {
                missing += cid
            }
        }
        assertTrue("Missing .ogg files: $missing", missing.isEmpty())
    }
}
