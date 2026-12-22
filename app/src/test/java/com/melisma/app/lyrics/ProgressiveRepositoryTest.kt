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
import com.melisma.app.settings.ChineseReading
import com.melisma.app.settings.FuriganaMode
import com.melisma.app.settings.SettingsStore
import com.melisma.app.settings.TranslationSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetworkCapabilities
import java.util.Collections

/** What the lyrics screen is shown while a translation is made, and what is got ready before the lyrics arrive. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProgressiveRepositoryTest {

    private object Source : LyricsProvider {
        override val id = "lrclib"
        override val displayName = "LRCLIB"
        override suspend fun fetch(request: LyricsRequest) = LyricsDocument(
            kind = LyricsKind.LINE,
            lines = List(6) {
                LyricLine(LineRole.LEAD, it * 10_000, it * 10_000 + 9_000, "line $it")
            },
            providerName = displayName,
            providerId = id,
            language = "en",
        )
    }

    /** Hands over the first three lines after the words have been up for a while, and the rest on release. */
    private class Gradual : LyricsTranslator() {
        val release = CompletableDeferred<Unit>()
        override suspend fun translate(
            document: LyricsDocument, targetTag: String, requireWifi: Boolean, replaceProvided: Boolean,
            sourceTagOverride: String?, onState: (State) -> Unit, onProgress: suspend (LyricsDocument) -> Unit,
        ): LyricsDocument {
            delay(700)
            onProgress(document.copy(
                lines = document.lines.mapIndexed { i, line -> line.copy(translated = if (i < 3) "ours $i" else null) },
                hasTranslation = true,
            ))
            release.await()
            return document.copy(lines = document.lines.mapIndexed { i, line -> line.copy(translated = "ours $i") }, hasTranslation = true)
        }
    }

    private class Recording : Romanizer() {
        val hints = Collections.synchronizedList(ArrayList<Pair<String, ChineseReading>>())
        override suspend fun warmUp(hint: String, chinese: ChineseReading) {
            hints += hint to chinese
        }
    }

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val translator = Gradual()
    private val romanizer = Recording()
    private lateinit var settings: SettingsStore

    @Before
    fun setUp() {
        context.getSharedPreferences("melisma", Context.MODE_PRIVATE).edit().clear().commit()
        runBlocking { LyricsCache(context).clear() }
        settings = SettingsStore(context)
        settings.setIdentifyTracks(false)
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
        romanizer = romanizer,
        translator = translator,
        localStore = LocalLyricsStore(context),
        isrcStore = IsrcStore(context),
        spokenLanguages = SpokenLanguageStore(context),
        providers = listOf(Source),
        scope = scope,
    )

    @Test
    fun `lines are shown translated as they are made, and the rest once it is done`() = runBlocking {
        settings.setTranslationSource(TranslationSource.DEVICE)
        val repository = repository()
        repository.setTrack(TrackInfo("Song", "Singer", "", 130_000))

        val partial = withTimeout(10_000) {
            repository.state.first { it is LyricsState.Loaded && it.document.lines.any { line -> line.translated != null } } as LyricsState.Loaded
        }
        assertTrue(partial.translating)
        assertEquals(listOf("ours 0", "ours 1", "ours 2", null, null, null), partial.document.lines.map { it.translated })

        translator.release.complete(Unit)
        val done = withTimeout(10_000) {
            repository.state.first { it is LyricsState.Loaded && !it.translating && it.document.lines.all { line -> line.translated != null } } as LyricsState.Loaded
        }
        assertEquals("ours 5", done.document.lines[5].translated)
    }

    @Test
    fun `what a track will need is loaded while its lyrics are looked up`() = runBlocking {
        repository().setTrack(TrackInfo("夜に駆ける", "Singer", "", 130_000))

        withTimeout(10_000) { while (romanizer.hints.isEmpty()) delay(10) }
        assertTrue(romanizer.hints.single().first.contains("夜に駆ける"))
    }

    @Test
    fun `nothing is loaded when no readings are asked for`() = runBlocking {
        settings.setShowRomanization(false)
        settings.setFurigana(FuriganaMode.OFF)
        val repository = repository()
        repository.setTrack(TrackInfo("夜に駆ける", "Singer", "", 130_000))

        withTimeout(10_000) { repository.state.first { it is LyricsState.Loaded } }
        delay(200)
        assertTrue(romanizer.hints.isEmpty())
    }
}
