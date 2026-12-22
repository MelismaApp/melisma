package com.melisma.app.lyrics

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.test.core.app.ApplicationProvider
import com.melisma.app.lyrics.model.LineRole
import com.melisma.app.lyrics.model.LyricLine
import com.melisma.app.lyrics.model.LyricsDocument
import com.melisma.app.lyrics.model.LyricsKind
import com.melisma.app.lyrics.model.Syllable
import com.melisma.app.lyrics.provider.LocalLyricsStore
import com.melisma.app.lyrics.provider.LyricsProvider
import com.melisma.app.lyrics.provider.LyricsRequest
import com.melisma.app.lyrics.romanize.Romanizer
import com.melisma.app.lyrics.translate.LyricsTranslator
import com.melisma.app.media.IsrcStore
import com.melisma.app.media.TrackInfo
import com.melisma.app.settings.ChineseReading
import com.melisma.app.settings.SettingsStore
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetworkCapabilities
import java.io.File

/**
 * Choosing a source for one track, over the ranking.
 *
 * Two fake sources: one word-synced, which the ranking always prefers, and one line-synced. The
 * choice has to show the line-synced one, go back to the ranking's answer without asking anyone
 * again, survive into the next play, and fall back when the chosen source has nothing.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SourceChoiceTest {

    private class Fake(
        override val id: String,
        override val displayName: String,
        var document: LyricsDocument?,
    ) : LyricsProvider {
        var fetches = 0
        override val canBeWordSynced = true
        override suspend fun fetch(request: LyricsRequest): LyricsDocument? {
            fetches++
            return document
        }
    }

    private fun document(provider: Fake, kind: LyricsKind) = LyricsDocument(
        kind = kind,
        lines = List(12) { index ->
            val start = index * 10_000
            LyricLine(
                role = LineRole.LEAD,
                startMs = start,
                endMs = start + 9_000,
                text = "line $index",
                syllables = if (kind == LyricsKind.SYLLABLE) {
                    listOf(Syllable("line", start, start + 4_000), Syllable(" $index", start + 4_000, start + 9_000))
                } else {
                    emptyList()
                },
            )
        },
        providerName = provider.displayName,
        providerId = provider.id,
    )

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var settings: SettingsStore
    private val word = Fake("amll", "AMLL", null).also { it.document = document(it, LyricsKind.SYLLABLE) }
    private val line = Fake("lrclib", "LRCLIB", null).also { it.document = document(it, LyricsKind.LINE) }
    /** Whatever a lookup threw, so a test fails with the cause rather than a timeout. */
    private var failure: Throwable? = null
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, error -> failure = error },
    )
    private val track = TrackInfo(title = "Lemon", artist = "Kenshi Yonezu", album = "", durationMs = 130_000)

    /** Every state the repository went through, for a failure message that says what happened. */
    private val seen = java.util.Collections.synchronizedList(ArrayList<String>())

    private fun repository() = LyricsRepository(
        context = context,
        settingsStore = settings,
        cache = LyricsCache(context),
        romanizer = Romanizer(),
        translator = LyricsTranslator(),
        localStore = LocalLyricsStore(context),
        isrcStore = IsrcStore(context),
        spokenLanguages = SpokenLanguageStore(context),
        providers = listOf(word, line),
        scope = scope,
    ).also { repository ->
        scope.launch {
            repository.state.collect { state ->
                seen += (state as? LyricsState.Loaded)?.document?.providerId ?: state.toString()
            }
        }
    }

    @Before
    fun freshPhone() {
        // Preferences and the lyrics cache outlive a test here, and a choice or a cached answer
        // left by one test is exactly what the next one must not start from.
        context.getSharedPreferences("melisma", Context.MODE_PRIVATE).edit().clear().commit()
        runBlocking { LyricsCache(context).clear() }
        File(context.filesDir, "isrc-index.json").delete()
        settings = SettingsStore(context)
        // Identification would ask real catalogues over the network; the sources here are fakes.
        settings.setIdentifyTracks(false)

        val manager = context.getSystemService(ConnectivityManager::class.java)
        val capabilities = ShadowNetworkCapabilities.newInstance()
        shadowOf(capabilities).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        shadowOf(manager).setNetworkCapabilities(manager.activeNetwork, capabilities)
    }

    @After
    fun stop() = scope.cancel()

    /** Waits for [condition], which a lookup on another thread brings about. */
    private suspend fun eventually(what: String, condition: () -> Boolean) {
        try {
            withTimeout(10_000) { while (!condition()) delay(20) }
        } catch (timeout: TimeoutCancellationException) {
            failure?.let { throw AssertionError("the lookup threw", it) }
            throw AssertionError("$what did not happen; word=${word.fetches} line=${line.fetches}; seen=$seen", timeout)
        }
    }

    /** The next answer from [from]. */
    private suspend fun LyricsRepository.shown(from: String): LyricsDocument = try {
        withTimeout(10_000) {
            (state.first { it is LyricsState.Loaded && it.document.providerId == from } as LyricsState.Loaded).document
        }
    } catch (timeout: TimeoutCancellationException) {
        failure?.let { throw AssertionError("the lookup threw", it) }
        throw AssertionError(
            "waiting for $from; choices=${settings.current.sourceChoices} word=${word.fetches} line=${line.fetches}; " +
                "seen=$seen",
            timeout,
        )
    }

    @Test
    fun `the ranking's answer shows until a source is chosen, and again when the choice is cleared`() = runBlocking {
        val repository = repository()
        repository.setTrack(track)
        assertEquals(LyricsKind.SYLLABLE, repository.shown("amll").kind)

        repository.chooseSource(track.cacheKey, "lrclib")
        assertEquals(LyricsKind.LINE, repository.shown("lrclib").kind)
        assertEquals("lrclib", settings.current.sourceChoices[track.cacheKey])

        // Back to the ranking's answer from the cache: nobody is asked again.
        val asked = word.fetches
        repository.chooseSource(track.cacheKey, null)
        repository.shown("amll")
        assertEquals(asked, word.fetches)
        assertNull(settings.current.sourceChoices[track.cacheKey])
    }

    @Test
    fun `the choice is remembered for the next play`() = runBlocking {
        val first = repository()
        first.setTrack(track)
        first.shown("amll")
        first.chooseSource(track.cacheKey, "lrclib")
        first.shown("lrclib")

        val asked = line.fetches
        val next = repository()
        next.setTrack(track)
        next.shown("lrclib")
        // From the cache: the chosen source was not asked again either.
        assertEquals(asked, line.fetches)
    }

    @Test
    fun `looking the track up again asks the chosen source afresh`() = runBlocking {
        val repository = repository()
        repository.setTrack(track)
        repository.shown("amll")
        repository.chooseSource(track.cacheKey, "lrclib")
        repository.shown("lrclib")

        val asked = line.fetches
        repository.retry()
        eventually("asking LRCLIB again") { line.fetches == asked + 1 }
        assertEquals("lrclib", repository.shown("lrclib").providerId)
    }

    @Test
    fun `a choice for a track that is not the one being looked up is only remembered`() = runBlocking {
        val repository = repository()
        repository.setTrack(track)
        repository.shown("amll")

        val other = TrackInfo(title = "Ditto", artist = "NewJeans", album = "", durationMs = 185_000)
        val asked = line.fetches
        repository.chooseSource(other.cacheKey, "lrclib")
        assertEquals("lrclib", settings.current.sourceChoices[other.cacheKey])
        assertNull(settings.current.sourceChoices[track.cacheKey])
        assertEquals(asked, line.fetches)
        // And it takes effect when that track plays.
        repository.setTrack(other)
        assertEquals("lrclib", repository.shown("lrclib").providerId)
    }

    @Test
    fun `a chosen source with nothing for the track leaves the best answer showing`() = runBlocking {
        line.document = null
        val repository = repository()
        repository.setTrack(track)
        repository.shown("amll")

        val lineAsked = line.fetches
        val wordAsked = word.fetches
        repository.chooseSource(track.cacheKey, "lrclib")
        // Asked once, not again by the ranking, then the ranking's answer again — and the choice is
        // kept, so the row can say why.
        eventually("asking LRCLIB") { line.fetches == lineAsked + 1 }
        assertEquals("amll", repository.shown("amll").providerId)
        assertEquals("lrclib", settings.current.sourceChoices[track.cacheKey])
        assertEquals(lineAsked + 1, line.fetches)
        assertEquals(wordAsked, word.fetches)
        assertEquals(LyricsCache.Outcome.NONE, repository.sourceOptions().first { it.id == "lrclib" }.outcome)
    }

    @Test
    fun `a chosen source that stops having the track does not come back from its cache`() = runBlocking {
        val first = repository()
        first.setTrack(track)
        first.shown("amll")
        first.chooseSource(track.cacheKey, "lrclib")
        first.shown("lrclib")

        // The source lost the track; looking it up again finds that out.
        line.document = null
        val asked = line.fetches
        first.retry()
        eventually("asking LRCLIB again") { line.fetches == asked + 1 }
        first.shown("amll")

        // The next play must not show the words it used to have.
        val next = repository()
        next.setTrack(track)
        assertEquals("amll", next.shown("amll").providerId)
    }

    @Test
    fun `the song on screen is read again when a line is marked, or its 了 is`() = runBlocking {
        settings.setShowRomanization(true)
        settings.correct { it.withSong(SongIdentity.ofKey(track.cacheKey)) { song -> song.copy(language = Chosen(ChineseReading.MANDARIN, 1)) } }
        word.document = document(word, LyricsKind.LINE).let { plain ->
            plain.copy(lines = plain.lines.mapIndexed { i, line -> line.copy(text = if (i % 2 == 0) "原來心肝" else "我走了") })
        }
        val repository = repository()
        suspend fun until(what: String, test: (List<String?>) -> Boolean) {
            var last: List<String?> = emptyList()
            try {
                withTimeout(20_000) {
                    repository.state.first { state ->
                        last = (state as? LyricsState.Loaded)?.document?.lines?.map { it.romanized }.orEmpty()
                        last.size == 12 && test(last)
                    }
                }
            } catch (e: TimeoutCancellationException) {
                throw AssertionError("$what: $last", failure ?: e)
            }
        }

        repository.setTrack(track)
        until("pinyin") { it[0]!!.startsWith("yuán") && it[1]!!.endsWith("le") }

        repository.setLineReading(track, listOf("原來心肝"), ChineseReading.HOKKIEN)
        until("the marked line, both times") { it[0] == "guân-lâi sim-kuann" && it[2] == it[0] && it[1]!!.endsWith("le") }

        repository.setSingsLiao(track, true)
        until("了 as liǎo") { it[1]!!.endsWith("liǎo") }

        repository.setLineReading(track, listOf("原來心肝"), ChineseReading.AUTO)
        until("pinyin again") { it[0]!!.startsWith("yuán") }
    }

    @Test
    fun `a correction known only by the recording applies once the recording is known`() = runBlocking {
        settings.setShowRomanization(true)
        settings.correct { known ->
            known.withSong(SongIdentity(isrc = "TWA000000001")) {
                it.copy(language = Chosen(ChineseReading.MANDARIN, 1), readings = listOf(LyricsRepository.SINGS_LIAO))
            }
        }
        // Word by word, so learning the recording does not fetch the lyrics again.
        word.document = document(word, LyricsKind.SYLLABLE).let { plain ->
            plain.copy(
                lines = plain.lines.map { line ->
                    line.copy(text = "走了", syllables = listOf("走", "了").mapIndexed { i, text -> line.syllables[i].copy(text = text) })
                },
            )
        }
        val repository = repository()
        suspend fun until(reading: String) = withTimeout(20_000) {
            repository.state.first { state ->
                (state as? LyricsState.Loaded)?.document?.lines?.first()?.syllables?.last()?.romanized == reading
            }
        }

        repository.setTrack(track)
        until("le")
        val asked = word.fetches
        repository.noteIsrc(track, "TWA000000001")
        until("liǎo")
        assertEquals(asked, word.fetches)
    }
}
