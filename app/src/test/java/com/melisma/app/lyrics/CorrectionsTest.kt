package com.melisma.app.lyrics

import com.melisma.app.settings.ChineseReading
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Two copies of the record come together the same way whichever is added to which, and however often. */
class CorrectionsTest {

    private val spotify = SongIdentity(title = "一首歌", artist = "某人", album = "專輯", durationMs = 200_000, spotifyId = "abc", isrc = "TWA000000001")
    private val elsewhere = SongIdentity(title = "一首歌", artist = "某人", durationMs = 201_500)

    private fun fix(reading: String?, at: Long, text: String = "了", from: String? = "le", line: String? = null) =
        ReadingFix(SpokenLanguage.MANDARIN, text, from, reading, at, line, if (line == null) null else 3)

    private fun said(song: SongIdentity, language: ChineseReading?, at: Long, vararg fixes: ReadingFix) =
        Corrections().withSong(song) {
            it.copy(language = Chosen(language, at), lines = mapOf("aa" to Chosen(language, at)), readings = fixes.toList())
        }

    @Test
    fun `it reads back as it was written`() {
        val all = said(spotify, ChineseReading.HOKKIEN, 5, fix("liǎo", 6), fix(null, 7, line = "ff"))
            .mergedWith(said(SongIdentity(title = "別首"), null, 8))
            .copy(everywhere = listOf(fix("zháo", 9, text = "著", from = "zhe")))
        assertEquals(all, Corrections.fromJson(all.toJson(exportedAt = 10)))
    }

    @Test
    fun `the newer of each item stands, whichever way round`() {
        val a = said(spotify, ChineseReading.HOKKIEN, 5, fix("liǎo", 9))
        val b = said(elsewhere, ChineseReading.CANTONESE, 6, fix("lē", 8), fix("liǎo", 1, line = "ff"))
        for (merged in listOf(a.mergedWith(b), b.mergedWith(a), a.mergedWith(b).mergedWith(a).mergedWith(b))) {
            val song = merged.songs.single()
            assertEquals(ChineseReading.CANTONESE, song.language?.value)
            assertEquals(ChineseReading.CANTONESE, song.lines["aa"]?.value)
            assertEquals(setOf("liǎo" to 9L, "liǎo" to 1L), song.readings.map { it.reading to it.at }.toSet())
            assertEquals("each fills in what the other knew", "abc", song.song.spotifyId)
        }
    }

    @Test
    fun `two ids for one song are both kept, and read as one song`() {
        val album = spotify.copy(spotifyId = "xyz", isrc = "TWA000000002")
        val both = said(spotify, ChineseReading.HOKKIEN, 5).mergedWith(said(album, ChineseReading.CANTONESE, 6))
        assertEquals(2, both.songs.size)
        assertEquals("again adds nothing", both, both.mergedWith(both))
        // Known only by its id, and with a name this phone's player spells another way.
        for (id in listOf("abc", "xyz")) assertTrue(id, both.forSong(SongIdentity(title = "A Song", spotifyId = id)) != null)
        assertEquals("the newer of the two", ChineseReading.CANTONESE, both.forSong(elsewhere)?.language?.value)
        val changed = both.withSong(album) { it.copy(language = Chosen(null, 7)) }
        assertEquals(2, changed.songs.size)
        assertNull(changed.forSong(spotify)?.language?.value)
    }

    @Test
    fun `taking one back outlasts a copy that still has it`() {
        val before = said(spotify, ChineseReading.HOKKIEN, 5, fix("liǎo", 5))
        val after = said(spotify, null, 6, fix(null, 6))
        val merged = after.mergedWith(before)
        assertNull(merged.songs.single().language?.value)
        assertTrue(SongRules.of(merged, Corrections(), spotify).fixes.isEmpty())
    }

    @Test
    fun `songs are told apart by what is certain, then by name and length`() {
        assertTrue(spotify.isSameSongAs(elsewhere))
        assertFalse("another version", spotify.isSameSongAs(elsewhere.copy(durationMs = 260_000)))
        assertTrue("the single and the album", spotify.isSameSongAs(spotify.copy(spotifyId = "xyz", isrc = null, album = "另一張")))
        assertFalse("another song's ids", spotify.isSameSongAs(SongIdentity(title = "別首", artist = "某人", spotifyId = "xyz", isrc = "TWA000000009")))
        assertFalse("an id alone", spotify.isSameSongAs(SongIdentity(spotifyId = "xyz")))
        assertTrue("put out again under a new ISRC", elsewhere.copy(isrc = "TWA000000002").isSameSongAs(spotify))
        assertTrue("one recording under two names", spotify.isSameSongAs(SongIdentity(title = "A Song", artist = "Someone", isrc = "TWA000000001")))
        assertFalse(SongIdentity(spotifyId = "a").isSameSongAs(SongIdentity(isrc = "b")))
        assertEquals(SongIdentity(title = "a|b", artist = "c", durationMs = 208_000), SongIdentity.ofKey("a|b|c|104"))
        assertEquals(SongIdentity(spotifyId = "abc"), SongIdentity.ofKey("sp:abc"))
        assertEquals("TWA000000001", SongIdentity.plainIsrc("tw-a00-00-00001"))
    }

    @Test
    fun `this phone stands over the server, and a place over the song over every song`() {
        val phone = said(spotify, null, 1, fix("lā", 1)).copy(everywhere = listOf(fix("é", 1, text = "的", from = "de")))
        val server = said(spotify, ChineseReading.HOKKIEN, 9, fix("liǎo", 9), fix("liào", 9, line = "ff"), fix("hǎo liǎo", 9, text = "好了", from = null))
        val rules = SongRules.of(phone, server, spotify)
        assertEquals(listOf("liào", "hǎo liǎo", "lā", "é"), rules.fixes.map { it.reading })
        assertTrue("taken off here", rules.lines.isEmpty())
    }

    @Test
    fun `a file that is something else, or partly nonsense, does no harm`() {
        assertNull(Corrections.fromJson("not json"))
        assertNull(Corrections.fromJson("""{"format":"melisma-settings","version":1}"""))
        assertNull(Corrections.fromJson("""{"format":"melisma-corrections","version":2}"""))
        val read = Corrections.fromJson(
            """{"format":"melisma-corrections","version":1,"songs":[7,{"artist":"nobody"},
               {"title":"一首歌","language":{"language":"xx","at":1},"lines":[{"line":"aa"},{"line":"bb","language":"nan","at":2}],
                "readings":[{"language":"zh","text":"了","reading":"too many","at":1},{"language":"zh","text":"了","line":"aa","reading":"liǎo","at":1},"x"]}],
               "everywhere":{}}""",
        )!!
        val song = read.songs.single()
        assertNull(song.language)
        assertEquals(setOf("bb"), song.lines.keys)
        assertTrue(song.readings.isEmpty())
    }

    @Test
    fun `a Japanese reading is kana for the whole word, and its kanji are its own`() {
        fun read(text: String, reading: String) = Corrections.fromJson(
            """{"format":"melisma-corrections","version":1,"everywhere":[{"language":"ja","text":"$text","reading":"$reading","at":1}]}""",
        )!!.everywhere.singleOrNull()
        assertEquals("そら", read("宇宙", "そら")?.reading)
        assertEquals("一つ", read("一つ", "ひとつ")?.text)
        for (reading in listOf("sora", "ソラ", "そ ら", "空")) assertNull(reading, read("宇宙", reading))

        fun id(language: SpokenLanguage, text: String) = ReadingFix(language, text, null, null, 0).id
        assertFalse("後 and 后 are two words", id(SpokenLanguage.JAPANESE, "後") == id(SpokenLanguage.JAPANESE, "后"))
        assertTrue(id(SpokenLanguage.MANDARIN, "後") == id(SpokenLanguage.MANDARIN, "后"))
    }

    @Test
    fun `a reading that could not be drawn is left out, and is not taken for one taken back`() {
        fun read(text: String, reading: String) = Corrections.fromJson(
            """{"format":"melisma-corrections","version":1,"everywhere":[{"language":"zh","text":"$text","reading":$reading,"at":1}]}""",
        )!!.everywhere
        assertEquals(1, read("走了", "\"zǒu liǎo\"").size)
        assertEquals("taken back", 1, read("走了", "null").size)
        for ((text, reading) in listOf("走了嗎" to "\"zǒu  ma\"", "走了" to "\" liǎo\"", "了" to "\"\"", "了" to "\" \"", "了" to "\"<b>\"", "了" to "7", "了" to "{}")) {
            assertTrue("$text as $reading", read(text, reading).isEmpty())
        }
    }
}
