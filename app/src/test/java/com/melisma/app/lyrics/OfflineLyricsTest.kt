package com.melisma.app.lyrics

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.melisma.app.lyrics.model.LineRole
import com.melisma.app.lyrics.model.LyricLine
import com.melisma.app.lyrics.model.LyricsDocument
import com.melisma.app.lyrics.model.LyricsKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Lyrics kept so a song still has words with no connection.
 *
 * Three things have to hold for that to mean anything: they live where Android will not reclaim
 * them, the cache bounds itself by dropping what is played least rather than what is oldest, and a
 * backup can carry them — except the ones a source only lends, which may not travel at all.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OfflineLyricsTest {

    private lateinit var context: Context
    private var clock = 1_000_000_000_000L

    private fun document(provider: String = "lrclib", expiresAtMs: Long? = null) = LyricsDocument(
        kind = LyricsKind.LINE,
        lines = listOf(
            LyricLine(role = LineRole.LEAD, text = "a placeholder line", startMs = 0, endMs = 1_000),
        ),
        providerId = provider,
        providerName = provider,
        expiresAtMs = expiresAtMs,
    )

    private fun cache(limitBytes: Long = 0L) =
        LyricsCache(context, now = { clock }, limitBytes = { limitBytes })

    private val files: File get() = File(context.filesDir, "lyrics-cache")

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        files.deleteRecursively()
        File(context.cacheDir, "lyrics-cache").deleteRecursively()
    }

    @Test
    fun `words are kept where Android cannot reclaim them`() = runBlocking {
        cache().put("track", document())

        assertTrue("nothing in filesDir", files.listFiles().orEmpty().isNotEmpty())
        assertFalse("cacheDir used", File(context.cacheDir, "lyrics-cache").exists())
    }

    @Test
    fun `what the old location held is moved rather than lost`() = runBlocking {
        // An entry written by the version that cached into cacheDir.
        val old = File(context.cacheDir, "lyrics-cache").apply { mkdirs() }
        cache().put("track", document())
        val entry = files.listFiles()!!.single()
        entry.copyTo(File(old, entry.name))
        files.deleteRecursively()

        assertNotNull(cache().get("track"))
        assertFalse("old copy left behind", File(old, entry.name).exists())
    }

    @Test
    fun `the least recently played goes first, not the oldest found`() = runBlocking {
        // Real time here, deliberately: a file's modified time is what records "last played", and
        // the writes below are made by the filesystem rather than by the injected clock, so a fake
        // one would be comparing two different notions of now.
        val base = System.currentTimeMillis()
        val unlimited = LyricsCache(context, now = { base }, limitBytes = { 0L })
        unlimited.put("old-favourite", document())
        val favourite = files.listFiles()!!.single()
        unlimited.put("new-and-unloved", document())
        val unloved = files.listFiles()!!.single { it.name != favourite.name }

        // Both last touched a fortnight ago, the favourite the older find of the two.
        favourite.setLastModified(base - 20L * 86_400_000)
        unloved.setLastModified(base - 14L * 86_400_000)

        // Played again, which is the whole point: this is what should save it.
        assertNotNull(LyricsCache(context, now = { base }, limitBytes = { 0L }).get("old-favourite"))
        assertTrue("the read did not touch the file", favourite.lastModified() > unloved.lastModified())

        // Room for two of the three, so exactly one goes and which one is the whole question.
        // (Room for one would make the favourite tie with the entry written next, and a tie says
        // nothing about ordering.)
        val each = favourite.length()
        LyricsCache(context, now = { base }, limitBytes = { each * 2 }).put("newest", document())

        assertTrue("the favourite was dropped", favourite.exists())
        assertFalse("the unplayed entry survived", unloved.exists())
    }

    @Test
    fun `no limit keeps everything`() = runBlocking {
        val cache = cache(limitBytes = 0L)
        repeat(12) { index ->
            clock += 1_000
            cache.put("track-$index", document())
        }
        assertEquals(12, files.listFiles().orEmpty().size)
    }

    @Test
    fun `a backup carries the words, and Spicy Lyrics' are left out of it`() = runBlocking {
        val cache = cache()
        cache.put("ordinary", document())
        cache.put("lent", document(provider = "spicylyrics"))
        cache.put("with-a-deadline", document(expiresAtMs = clock + 86_400_000))

        val carried = cache.exportable()

        assertEquals(1, carried.size)
        assertTrue(carried.values.single().contains("lrclib"))
    }

    @Test
    fun `restoring puts the words back on a phone that has none`() = runBlocking {
        val source = cache()
        source.put("ordinary", document())
        val carried = source.exportable()

        files.deleteRecursively()
        val fresh = cache()
        assertNull(fresh.get("ordinary"))

        assertEquals(1, fresh.restore(carried))
        assertNotNull(fresh.get("ordinary"))
    }

    @Test
    fun `a restore never overwrites what this install already found`() = runBlocking {
        val source = cache()
        source.put("track", document(provider = "lrclib"))
        val carried = source.exportable()

        files.deleteRecursively()
        val fresh = cache()
        fresh.put("track", document(provider = "applemusic"))

        assertEquals(0, fresh.restore(carried))
        assertEquals("applemusic", (fresh.get("track") as LyricsCache.Result.Hit).document.providerId)
    }

    @Test
    fun `a prefetched song is not counted as played`() = runBlocking {
        val base = System.currentTimeMillis()
        val cache = LyricsCache(context, now = { base }, limitBytes = { 0L })
        cache.put("queued", document())
        val file = files.listFiles()!!.single()
        file.setLastModified(base - 14L * 86_400_000)

        assertNotNull(cache.get("queued", played = false))
        assertTrue("the prefetch promoted it", file.lastModified() < base - 86_400_000)

        assertNotNull(cache.get("queued"))
        assertTrue("a real play did not promote it", file.lastModified() >= base - 86_400_000)
    }

    @Test
    fun `lowering the limit frees the space without waiting for a lookup`() = runBlocking {
        val cache = cache(limitBytes = 0L)
        repeat(4) { index ->
            clock += 1_000
            cache.put("track-$index", document())
        }
        val each = files.listFiles()!!.maxOf { it.length() }
        assertEquals(4, files.listFiles()!!.size)

        LyricsCache(context, now = { clock }, limitBytes = { each * 2 }).enforceLimit()

        assertTrue("still over the limit", files.listFiles()!!.sumOf { it.length() } <= each * 2)
    }

    @Test
    fun `a backup carries the most recently played first, within its budget`() = runBlocking {
        val base = System.currentTimeMillis()
        val cache = LyricsCache(context, now = { base }, limitBytes = { 0L })
        cache.put("older", document())
        val older = files.listFiles()!!.single()
        cache.put("newer", document())
        val newer = files.listFiles()!!.single { it.name != older.name }
        older.setLastModified(base - 20L * 86_400_000)
        newer.setLastModified(base)

        // Room for one entry only — measured on what a backup actually costs, which is more than
        // the file on disk: the carried copy has the last-played time added to it.
        val everything = cache.exportable(budgetBytes = Long.MAX_VALUE)
        assertEquals(2, everything.size)
        val carried = cache.exportable(budgetBytes = LyricsCache.encodedSize(everything.getValue(newer.name)))

        assertEquals(setOf(newer.name), carried.keys)
    }

    @Test
    fun `restored words do not outrank the songs this phone has been playing`() = runBlocking {
        val base = System.currentTimeMillis()
        val source = LyricsCache(context, now = { base }, limitBytes = { 0L })
        // Found a fortnight ago and not played since.
        source.put("from-the-backup", document(), savedAtMs = base - 14L * 86_400_000)
        val carried = source.exportable()
        files.deleteRecursively()

        val fresh = LyricsCache(context, now = { base }, limitBytes = { 0L })
        fresh.put("played-here", document())
        val played = files.listFiles()!!.single()

        assertEquals(1, fresh.restore(carried))
        val imported = files.listFiles()!!.single { it.name != played.name }
        assertTrue(
            "an import looked more recently played than a local song",
            imported.lastModified() < played.lastModified(),
        )
    }

    @Test
    fun `a prefetched song that is never played goes before one that was`() = runBlocking {
        val base = System.currentTimeMillis()
        val cache = LyricsCache(context, now = { base }, limitBytes = { 0L })
        cache.put("played", document())
        val played = files.listFiles()!!.single()

        // Written by the next-track prefetch, for a song that is then skipped.
        cache.put("guessed", document(), played = false)
        val guessed = files.listFiles()!!.single { it.name != played.name }

        assertTrue(
            "a guess outranked a play",
            guessed.lastModified() < played.lastModified(),
        )

        // Room for one, so the guess is what goes.
        LyricsCache(context, now = { base }, limitBytes = { played.length() }).enforceLimit()
        assertTrue("the played song was dropped", played.exists())
        assertFalse("the skipped guess survived", guessed.exists())
    }

    @Test
    fun `a prefetch that refreshes a song keeps when it was last played`() = runBlocking {
        val base = System.currentTimeMillis()
        val cache = LyricsCache(context, now = { base }, limitBytes = { 0L })
        cache.put("favourite", document())
        val file = files.listFiles()!!.single()
        val yesterday = base - 86_400_000
        assertTrue(file.setLastModified(yesterday))

        // The next-track prefetch finds the words stale and writes fresher ones.
        cache.put("favourite", document(provider = "applemusic"), played = false)

        assertEquals("the play was erased by a refresh", yesterday / 1000, file.lastModified() / 1000)
    }

    @Test
    fun `an oversized cache moved from the old location is trimmed by the sweep`() = runBlocking {
        // What an upgrade leaves behind: the old bound was five hundred entries, not bytes.
        val unlimited = cache(limitBytes = 0L)
        repeat(4) { index ->
            clock += 1_000
            unlimited.put("track-$index", document())
        }
        val each = files.listFiles()!!.maxOf { it.length() }

        // The sweep runs at every app start and now ends inside the limit.
        LyricsCache(context, now = { clock }, limitBytes = { each * 2 }).sweep()

        assertTrue(files.listFiles()!!.sumOf { it.length() } <= each * 2)
    }

    @Test
    fun `a lookup during the migration waits for it rather than reporting a miss`() = runBlocking {
        // The entry exists, in the old location only, as it would on the first start after an
        // upgrade. A reader that took a fast path past the migration would answer "no lyrics".
        val old = File(context.cacheDir, "lyrics-cache").apply { mkdirs() }
        cache().put("track", document())
        val entry = files.listFiles()!!.single()
        entry.copyTo(File(old, entry.name))
        files.deleteRecursively()

        val cache = cache()
        // Two lookups at once: whichever loses the race must still see the words.
        val answers = listOf(
            async(Dispatchers.IO) { cache.get("track") },
            async(Dispatchers.IO) { cache.get("track") },
        ).awaitAll()

        assertTrue("a concurrent lookup missed a migrated entry", answers.all { it != null })
    }

    @Test
    fun `a half-written entry does not block the song on a second restore`() = runBlocking {
        val source = cache()
        source.put("track", document())
        val carried = source.exportable()
        val name = files.listFiles()!!.single().name
        files.deleteRecursively()

        // What an interrupted restore leaves behind: the final name, holding nothing usable.
        files.mkdirs()
        File(files, name).writeText("{\"savedAtMs\":1,\"doc")

        val cache = cache()
        assertEquals("the unreadable entry was treated as already there", 1, cache.restore(carried))
        assertNotNull(cache.get("track"))
    }

    @Test
    fun `a prefetch into a full cache keeps the words it just fetched`() = runBlocking {
        val base = System.currentTimeMillis()
        val cache = LyricsCache(context, now = { base }, limitBytes = { 0L })
        cache.put("played", document())
        val played = files.listFiles()!!.single()

        // Full to the brim with songs that have been listened to.
        val tight = LyricsCache(context, now = { base }, limitBytes = { played.length() })
        tight.put("next-up", document(), played = false)

        // Both survive: the guess is not pruned away by its own write, and nothing played is
        // evicted to make room for it. The next play, or the daily sweep, settles the limit.
        assertNotNull("the prefetched words were thrown away at once", tight.get("next-up"))
        assertTrue("a played song was evicted for a guess", played.exists())
    }

    @Test
    fun `the backup budget counts bytes, not characters`() = runBlocking {
        // Three bytes a character, so a budget read as characters would let three times as much
        // through as it promised.
        assertEquals(3L, LyricsCache.encodedSize("あ"))
        // A quote and a backslash each cost one more once the outer JSON escapes them.
        assertEquals(4L, LyricsCache.encodedSize("\"\\"))
        assertEquals(6L, LyricsCache.encodedSize("\n"))
    }

    @Test
    fun `a restore keeps when each song was last played`() = runBlocking {
        val base = System.currentTimeMillis()
        val source = LyricsCache(context, now = { base }, limitBytes = { 0L })
        // Found long ago, played yesterday: a favourite. The play is the file's modified time,
        // which is what export carries; savedAtMs alone would leave both times the filesystem's.
        source.put("favourite", document(), savedAtMs = base - 300L * 86_400_000)
        val yesterday = base - 86_400_000
        assertTrue(files.listFiles()!!.single().setLastModified(yesterday))
        val carried = source.exportable()
        files.deleteRecursively()

        val fresh = LyricsCache(context, now = { base }, limitBytes = { 0L })
        assertEquals(1, fresh.restore(carried))

        val restored = files.listFiles()!!.single()
        // Yesterday to the second, not three hundred days ago: the play survived the trip, and
        // this is the time the backup carried rather than anything the restore invented.
        assertEquals(yesterday / 1000, restored.lastModified() / 1000)
    }

    @Test
    fun `a settings-only restore still applies the limit it carried`() = runBlocking {
        val cache = cache(limitBytes = 0L)
        repeat(4) { index ->
            clock += 1_000
            cache.put("track-$index", document())
        }
        val each = files.listFiles()!!.maxOf { it.length() }

        // What the container does for a backup with no lyrics in it: the file may still have
        // lowered the limit, and nothing else would notice until the next lookup.
        LyricsCache(context, now = { clock }, limitBytes = { each * 2 }).enforceLimit()

        assertTrue(files.listFiles()!!.sumOf { it.length() } <= each * 2)
    }

    @Test
    fun `a backup edited by hand cannot write where it likes`() = runBlocking {
        val cache = cache()
        val entry = cache().let {
            it.put("track", document())
            files.listFiles()!!.single().readText()
        }
        files.deleteRecursively()

        val written = cache.restore(
            mapOf(
                "../escaped.json" to entry,
                "not-a-digest.json" to entry,
                "0123456789abcdef0123456789abcdef01234567.txt" to entry,
            ),
        )

        assertEquals(0, written)
        assertFalse(File(context.filesDir, "escaped.json").exists())
    }
}
