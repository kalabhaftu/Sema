package com.sema.app

import android.app.Application
import com.sema.app.data.inbox.InboxScanner
import com.sema.app.data.local.SemaDatabase
import com.sema.app.data.preferences.UserPreferencesRepository
import com.sema.app.domain.parser.BankParserRegistry
import com.sema.app.domain.speech.AmharicNameMatcher
import com.sema.app.speech.AmharicClipEngine
import com.sema.app.speech.AndroidOfflineTtsEngine
import com.sema.app.speech.SpeechCoordinator

class SemaApplication : Application() {
    val database: SemaDatabase by lazy { SemaDatabase.getInstance(this) }
    val preferencesRepository: UserPreferencesRepository by lazy { UserPreferencesRepository(this) }
    val parserRegistry: BankParserRegistry by lazy { BankParserRegistry() }
    val inboxScanner: InboxScanner by lazy {
        InboxScanner(
            context = this,
            parserRegistry = parserRegistry,
            transactionDao = database.transactionDao()
        )
    }
    val amharicEngine: AmharicClipEngine by lazy { AmharicClipEngine(this) }
    val englishEngine: AndroidOfflineTtsEngine by lazy { AndroidOfflineTtsEngine(this) }
    val nameMatcher: AmharicNameMatcher by lazy {
        AmharicNameMatcher().also { matcher ->
            runCatching {
                assets.open("audio/am_names/manifest.tsv").use { matcher.loadFromStream(it) }
            }
        }
    }
    val speechCoordinator: SpeechCoordinator by lazy {
        SpeechCoordinator(
            amharicEngine = amharicEngine,
            englishEngine = englishEngine,
            nameMatcher = nameMatcher,
            context = this
        )
    }
}
