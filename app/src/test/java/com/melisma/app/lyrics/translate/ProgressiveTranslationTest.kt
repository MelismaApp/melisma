package com.melisma.app.lyrics.translate

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.melisma.app.lyrics.model.LineRole
import com.melisma.app.lyrics.model.LyricLine
import com.melisma.app.lyrics.model.LyricsDocument
import com.melisma.app.lyrics.model.LyricsKind
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Collections

/** How a song is translated: each line once, handed over as it is made, and remembered. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProgressiveTranslationTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var store: TranslationStore

    @Before
    fun setUp() {
        store = TranslationStore(context)
        runBlocking { store.clear() }
    }

    /** Placeholder words only. A line "x" is translated to "X". */
    private fun song(vararg texts: String, providerId: String = "lrclib", expiresAtMs: Long? = null) = LyricsDocument(
        kind = LyricsKind.LINE,
        lines = texts.mapIndexed { i, text ->
            LyricLine(LineRole.LEAD, i * 1000, i * 1000 + 900, text, translated = "theirs $text")
        },
        providerName = providerId,
        providerId = providerId,
        language = "es",
        hasTranslation = true,
        expiresAtMs = expiresAtMs,
    )

    private class Fake(val gates: Map<String, CompletableDeferred<Unit>> = emptyMap()) : LyricsTranslator.Engine {
        val asked = Collections.synchronizedList(ArrayList<String>())
        var closed = false
        override suspend fun prepare(requireWifi: Boolean) = Unit
        override suspend fun translate(text: String): String? {
            asked += text
            gates[text]?.await()
            return text.uppercase()
        }
        override fun close() { closed = true }
    }

    private inner class Translator(
        val engine: Fake = Fake(),
        publishEveryMs: Long = 0,
        window: Int = 1,
    ) : LyricsTranslator(store, window, publishEveryMs) {
        var opened = 0
        internal override fun engineFor(source: String, target: String): Engine {
            opened++
            return engine
        }
    }

    private suspend fun LyricsTranslator.run(
        document: LyricsDocument,
        progress: suspend (LyricsDocument) -> Unit = {},
    ) = translate(document, "en", requireWifi = false, replaceProvided = true, sourceTagOverride = "es", onProgress = progress)

    @Test
    fun `a line that repeats is translated once`() = runBlocking {
        val translator = Translator()
        val result = translator.run(song("a", "b", "a", "c", "b", "a"))

        assertEquals(listOf("a", "b", "c"), translator.engine.asked)
        assertEquals(listOf("A", "B", "A", "C", "B", "A"), result.lines.map { it.translated })
    }

    @Test
    fun `translations are handed over in song order while the rest is still being made`() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val translator = Translator(Fake(mapOf("c" to gate)))
        val seen = Collections.synchronizedList(ArrayList<List<String?>>())
        val hadTranslation = Collections.synchronizedList(ArrayList<Boolean>())
        val running = async {
            translator.run(song("a", "b", "c", "d")) { partial ->
                seen += partial.lines.map { it.translated }
                hadTranslation += partial.hasTranslation
            }
        }
        // "c" is held, so what has been handed over so far can only be the first two lines. The
        // provider's own are gone from the rest: they are in a language nobody asked for.
        withTimeout(5_000) { while (seen.size < 2) delay(10) }
        assertFalse(running.isCompleted)
        assertEquals(listOf("A", "B", null, null), seen.last())
        assertTrue(hadTranslation.all { it })

        gate.complete(Unit)
        val finished = running.await()
        assertEquals(listOf("A", "B", "C", "D"), finished.lines.map { it.translated })
    }

    @Test
    fun `partial results are no more often than asked for`() = runBlocking {
        val translator = Translator(publishEveryMs = 60_000)
        var published = 0
        translator.run(song("a", "b", "c", "d", "e")) { published++ }
        assertEquals(0, published)
    }

    @Test
    fun `a song translated before is not translated again`() = runBlocking {
        Translator().run(song("a", "b", "a"))

        val again = Translator()
        val result = again.run(song("a", "b", "a"))

        assertEquals(0, again.opened)
        assertEquals(listOf("A", "B", "A"), result.lines.map { it.translated })
    }

    @Test
    fun `another target language is another translation`() = runBlocking {
        Translator().run(song("a", "b"))

        val other = Translator()
        other.translate(song("a", "b"), "fr", requireWifi = false, replaceProvided = true, sourceTagOverride = "es")

        assertEquals(1, other.opened)
    }

    @Test
    fun `a song skipped part way keeps what it finished`() = runBlocking {
        val hold = CompletableDeferred<Unit>()
        val skipped = Translator(Fake(mapOf("c" to hold)))
        val running = async(start = CoroutineStart.UNDISPATCHED) { skipped.run(song("a", "b", "c", "d")) }
        withTimeout(5_000) { while (skipped.engine.asked.size < 3) delay(10) }
        running.cancelAndJoin()

        val again = Translator()
        again.run(song("a", "b", "c", "d"))
        assertEquals(listOf("c", "d"), again.engine.asked)
    }

    @Test
    fun `words with a deadline are never kept`() = runBlocking {
        for (document in listOf(
            song("a", "b", providerId = "spicylyrics"),
            song("a", "b", expiresAtMs = System.currentTimeMillis() + 86_400_000),
        )) {
            Translator().run(document)

            val again = Translator()
            again.run(document)
            assertEquals(1, again.opened)
        }
    }

    @Test
    fun `clearing the stored translations makes the next play translate again`() = runBlocking {
        Translator().run(song("a", "b"))
        Translator().clearStored()

        val again = Translator()
        again.run(song("a", "b"))
        assertEquals(1, again.opened)
    }

    @Test
    fun `clearing while a song is being translated is not undone by the rest of it`() = runBlocking {
        val hold = CompletableDeferred<Unit>()
        val translator = Translator(Fake(mapOf("b" to hold)))
        val running = async(start = CoroutineStart.UNDISPATCHED) { translator.run(song("a", "b", "c")) }
        withTimeout(5_000) { while (translator.engine.asked.size < 2) delay(10) }

        translator.clearStored()
        hold.complete(Unit)
        // Still finished for the screen, only not kept.
        assertEquals(listOf("A", "B", "C"), running.await().lines.map { it.translated })

        val again = Translator()
        again.run(song("a", "b", "c"))
        assertEquals(1, again.opened)
    }

    @Test
    fun `the model is let go when the song is done, or skipped`() = runBlocking {
        val finished = Translator()
        finished.run(song("a", "b"))
        assertTrue(finished.engine.closed)

        val hold = CompletableDeferred<Unit>()
        val skipped = Translator(Fake(mapOf("b" to hold)))
        val running = async(start = CoroutineStart.UNDISPATCHED) { skipped.run(song("a", "b", "c")) }
        withTimeout(5_000) { while (skipped.engine.asked.size < 2) delay(10) }
        assertFalse(skipped.engine.closed)
        running.cancelAndJoin()
        assertTrue(skipped.engine.closed)
    }

    @Test
    fun `the store stays inside its limit, dropping the least recently used`() = runBlocking {
        val lines = List(20) { "translation number $it of a song" }
        val keys = (0 until 7).map { TranslationStore.keyOf("es", "en", listOf("song $it")) }
        val directory = java.io.File(context.cacheDir, "translations")
        val roomy = TranslationStore(context)
        keys.dropLast(1).forEachIndexed { index, key ->
            roomy.put(key, lines)
            // Set rather than waited for: a coarse file clock would call them all the same age.
            java.io.File(directory, "$key.json").setLastModified(1_000_000L + index * 10_000L)
        }

        val small = TranslationStore(context, limitBytes = 2_000)
        small.put(keys.last(), lines)

        assertNull(small.get(keys.first(), lines.size))
        assertTrue(small.get(keys.last(), lines.size) != null)
        val total = directory.listFiles().orEmpty().sumOf { it.length() }
        assertTrue("$total bytes", total <= 2_000)
    }
}
