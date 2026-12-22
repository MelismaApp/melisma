package com.melisma.app.lyrics

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.test.core.app.ApplicationProvider
import com.melisma.app.lyrics.model.LineRole
import com.melisma.app.lyrics.model.LyricLine
import com.melisma.app.lyrics.model.LyricsDocument
import com.melisma.app.lyrics.model.LyricsKind
import com.melisma.app.lyrics.provider.LocalLyricsStore
import com.melisma.app.lyrics.provider.LyricsProvider
import com.melisma.app.lyrics.provider.LyricsRequest
import com.melisma.app.lyrics.romanize.Romanizer
import com.melisma.app.lyrics.translate.LyricsTranslator
import com.melisma.app.media.IsrcStore
import com.melisma.app.media.TrackInfo
import com.melisma.app.settings.SettingsStore
import com.melisma.app.settings.TranslationSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetworkCapabilities

/** A slow translation is added to the words on screen; it does not keep them off it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WordsFirstTest {

    private object Source : LyricsProvider {
        override val id = "lrclib"
        override val displayName = "LRCLIB"
        override suspend fun fetch(request: LyricsRequest) = LyricsDocument(
            kind = LyricsKind.LINE,
            lines = List(12) {
                LyricLine(
                    role = LineRole.LEAD, startMs = it * 10_000, endMs = it * 10_000 + 9_000,
                    text = "line $it", translated = "the source's $it",
                )
            },
            providerName = displayName,
            providerId = id,
            language = "en",
            hasTranslation = true,
        )
    }

    private class Slow : LyricsTranslator() {
        val finish = CompletableDeferred<Unit>()
        var started = 0
        override suspend fun translate(
            document: LyricsDocument, targetTag: String, requireWifi: Boolean, replaceProvided: Boolean,
            sourceTagOverride: String?, onState: (State) -> Unit, onProgress: suspend (LyricsDocument) -> Unit,
        ): LyricsDocument {
            started++
            finish.await()
            return document.copy(lines = document.lines.map { it.copy(translated = "ours") }, hasTranslation = true)
        }
    }

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val translator = Slow()
    private lateinit var settings: SettingsStore

    @Before
    fun setUp() {
        context.getSharedPreferences("melisma", Context.MODE_PRIVATE).edit().clear().commit()
        runBlocking { LyricsCache(context).clear() }
        settings = SettingsStore(context)
        settings.setIdentifyTracks(false)
        settings.setTranslationSource(TranslationSource.DEVICE)
        val manager = context.getSystemService(ConnectivityManager::class.java)
        val capabilities = ShadowNetworkCapabilities.newInstance()
        shadowOf(capabilities).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        shadowOf(manager).setNetworkCapabilities(manager.activeNetwork, capabilities)
    }

    @After
    fun stop() = scope.cancel()

    private fun repository() = LyricsRepository(
        context = context,
        settingsStore = settings,
        cache = LyricsCache(context),
        romanizer = Romanizer(),
        translator = translator,
        localStore = LocalLyricsStore(context),
        isrcStore = IsrcStore(context),
        spokenLanguages = SpokenLanguageStore(context),
        providers = listOf(Source),
        scope = scope,
    )

    private suspend fun LyricsRepository.loaded(translating: Boolean) = withTimeout(10_000) {
        state.first { it is LyricsState.Loaded && it.translating == translating } as LyricsState.Loaded
    }

    @Test
    fun `the words are up while the translation is made, and it is made once`() = runBlocking {
        val repository = repository()
        repository.setTrack(TrackInfo("Song", "Singer", "", 130_000))

        val before = repository.loaded(translating = true)
        assertEquals("line 3", before.document.lines[3].text)
        // Not the source's, which is about to be replaced and may be in any language.
        assertFalse(before.document.hasTranslation)
        assertTrue(before.document.lines.all { it.translated == null })
        assertTrue(before.translationPossible)

        delay(300)
        translator.finish.complete(Unit)

        val after = repository.loaded(translating = false)
        assertEquals("ours", after.document.lines[3].translated)
        assertEquals(1, translator.started)
    }

    @Test
    fun `a quick translation is not shown being made`() = runBlocking {
        translator.finish.complete(Unit)
        val repository = repository()
        val seen = java.util.Collections.synchronizedList(ArrayList<LyricsState.Loaded>())
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            repository.state.collect { if (it is LyricsState.Loaded) seen += it }
        }
        repository.setTrack(TrackInfo("Song", "Singer", "", 130_000))

        repository.loaded(translating = false)
        assertTrue(seen.none { it.translating })
    }
}
