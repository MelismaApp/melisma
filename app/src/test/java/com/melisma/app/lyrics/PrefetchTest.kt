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
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetworkCapabilities
import java.util.Collections

/** Songs looked up while they are still in the queue. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PrefetchTest {

    private var down = false
    private var slow = CompletableDeferred<Unit>()
    private val asked: MutableList<String> = Collections.synchronizedList(ArrayList())
    private val source = object : LyricsProvider {
        override val id = "lrclib"
        override val displayName = "LRCLIB"
        override suspend fun fetch(request: LyricsRequest): LyricsDocument? {
            val gate = slow
            asked += request.title
            if (request.title == "Slow") gate.await()
            if (down) throw java.io.IOException("no answer")
            return if (request.title == "Nobody has it") null else LyricsDocument(
                kind = LyricsKind.LINE,
                lines = List(12) { LyricLine(LineRole.LEAD, it * 10_000, it * 10_000 + 9_000, "words $it") },
                providerName = displayName,
                providerId = id,
            )
        }
    }

    private val other = object : LyricsProvider {
        override val id = "amll"
        override val displayName = "AMLL"
        override suspend fun fetch(request: LyricsRequest): LyricsDocument? = null
    }

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var settings: SettingsStore
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private fun song(title: String) = TrackInfo(title = title, artist = "Someone", album = "", durationMs = 130_000)

    @Before
    fun freshPhone() {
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
        romanizer = Romanizer(),
        translator = LyricsTranslator(),
        localStore = LocalLyricsStore(context),
        isrcStore = IsrcStore(context),
        spokenLanguages = SpokenLanguageStore(context),
        providers = listOf(source, other),
        scope = scope,
    )

    private suspend fun LyricsRepository.prefetched(vararg titles: String) {
        val before = scope.coroutineContext.job.children.toSet()
        prefetch(titles.map(::song))
        withTimeout(10_000) { (scope.coroutineContext.job.children.toSet() - before).forEach { it.join() } }
    }

    @Test
    fun `each song is looked up once, in order, however far the queue moves`() = runBlocking {
        val repository = repository()
        repository.prefetched("One", "Nobody has it", "Three")
        assertEquals(listOf("One", "Nobody has it", "Three"), asked)

        repository.prefetched("Nobody has it", "Three", "Four")
        assertEquals("only what is new", listOf("One", "Nobody has it", "Three", "Four"), asked)

        val held = LyricsCache(context).get(LyricsRequest("Three", "Someone", "", 130_000).cacheIdentity())
        assertEquals("words 0", (held as LyricsCache.Result.Hit).document.lines.first().text)
    }

    @Test
    fun `a song queued twice is looked up once`() = runBlocking {
        repository().prefetched("Nobody has it", "One", "Nobody has it", "One")
        assertEquals(listOf("Nobody has it", "One"), asked)
    }

    @Test
    fun `no answer is not taken for no lyrics`() = runBlocking {
        val repository = repository()
        down = true
        repository.prefetched("One")
        down = false
        repository.prefetched("One", "Two")
        assertEquals(listOf("One", "One", "Two"), asked)
    }

    @Test
    fun `a shorter queue, or none, stops what was being looked up`() = runBlocking {
        val repository = repository()
        for (left in listOf(emptyArray(), arrayOf("One"))) {
            asked.clear()
            slow = CompletableDeferred()
            repository.prefetched("One")
            repository.prefetch(listOf("One", "Slow", "After").map(::song))
            withTimeout(10_000) { while ("Slow" !in asked) delay(5) }
            repository.prefetched(*left)
            slow.complete(Unit)
            delay(300)
            assertEquals(false, "After" in asked)
        }
    }

    @Test
    fun `a song still in the queue is not started again, and what is new after it is looked up`() = runBlocking {
        val repository = repository()
        repository.prefetch(listOf("Slow", "After").map(::song))
        withTimeout(10_000) { while ("Slow" !in asked) delay(5) }
        repository.prefetch(listOf("Slow", "New").map(::song))
        slow.complete(Unit)
        withTimeout(10_000) { while ("New" !in asked) delay(5) }
        delay(100)
        assertEquals(listOf("Slow", "New"), asked)
    }

    @Test
    fun `the song playing goes before one being looked up early, which is looked up after it`() = runBlocking {
        val repository = repository()
        repository.prefetch(listOf("Slow", "After").map(::song))
        withTimeout(10_000) { while ("Slow" !in asked) delay(5) }
        slow = CompletableDeferred(Unit)
        repository.setTrack(song("Playing"))
        withTimeout(10_000) { while ("After" !in asked) delay(5) }
        assertEquals(listOf("Slow", "Playing", "Slow", "After"), asked)
    }

    @Test
    fun `another source is asked for what the ones before did not have`() = runBlocking {
        val repository = repository()
        repository.prefetched("Nobody has it")
        settings.setProviderEnabled("amll", "amll" !in settings.current.enabledProviders)
        repository.prefetched("Nobody has it")
        assertEquals(2, asked.size)
    }

    @Test
    fun `switched off, nothing is asked`() = runBlocking {
        settings.setPrefetchNextTrack(false)
        repository().prefetched("One", "Two")
        assertEquals(emptyList<String>(), asked)
    }
}
