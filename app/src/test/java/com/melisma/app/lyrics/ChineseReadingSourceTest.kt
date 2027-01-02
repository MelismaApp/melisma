package com.melisma.app.lyrics

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.melisma.app.lyrics.provider.LocalLyricsStore
import com.melisma.app.lyrics.model.LineRole
import com.melisma.app.lyrics.model.LyricLine
import com.melisma.app.lyrics.romanize.Romanizer
import com.melisma.app.lyrics.romanize.lineKey
import com.melisma.app.lyrics.translate.LyricsTranslator
import com.melisma.app.media.IsrcStore
import com.melisma.app.media.TrackInfo
import com.melisma.app.settings.CantoneseSpelling
import com.melisma.app.settings.ChineseReading
import com.melisma.app.settings.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** Where a song's reading comes from: this phone's choice, then the cache server's tag, then the detector. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChineseReadingSourceTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val settings = SettingsStore(context).also {
        context.getSharedPreferences("melisma", Context.MODE_PRIVATE).edit().clear().commit()
    }
    private val languages = SpokenLanguageStore(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private fun repository(settings: SettingsStore = this.settings, server: ServerCorrections? = null) = LyricsRepository(
        context = context,
        settingsStore = settings,
        cache = LyricsCache(context),
        romanizer = Romanizer(),
        translator = LyricsTranslator(),
        localStore = LocalLyricsStore(context),
        isrcStore = IsrcStore(context),
        spokenLanguages = languages,
        providers = emptyList(),
        scope = scope,
        serverCorrections = server,
    )

    private val repository = repository()

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun `the server's tag names the reading, Cantonese included`() {
        languages.put("cantonese-song", "yue")
        languages.put("hokkien-song", "nan")
        languages.put("mandarin-song", "zh")

        assertEquals(ChineseReading.CANTONESE, repository.chineseReading("cantonese-song"))
        assertEquals(ChineseReading.HOKKIEN, repository.chineseReading("hokkien-song"))
        assertEquals(ChineseReading.MANDARIN, repository.chineseReading("mandarin-song"))
        assertEquals(ChineseReading.AUTO, repository.chineseReading("untagged-song"))
    }

    private val track = TrackInfo(title = "一首歌", artist = "某人", album = "", durationMs = 200_000)

    @Test
    fun `this phone's choice is kept and wins over the tag, and Auto lets go of both`() = runBlocking {
        languages.put(track.cacheKey, "zh")
        repository.setChineseReading(track, ChineseReading.CANTONESE)
        assertEquals(ChineseReading.CANTONESE, repository.chineseReading(track.cacheKey))
        assertEquals(ChineseReading.MANDARIN, repository.chineseReading(track.cacheKey, ignoringChoice = true))

        // The same song from another player, which gives its length a second off.
        assertEquals(ChineseReading.CANTONESE, repository.chosenReading("一首歌|某人|101"))

        repository.setChineseReading(track, ChineseReading.AUTO)
        assertEquals(ChineseReading.AUTO, repository.chineseReading(track.cacheKey))
    }

    @Test
    fun `a song says what it is read as now, and one with no Chinese says nothing`() = runBlocking {
        fun song(vararg text: String) = com.melisma.app.lyrics.model.LyricsDocument(
            kind = com.melisma.app.lyrics.model.LyricsKind.LINE,
            lines = text.mapIndexed { i, it -> LyricLine(role = LineRole.LEAD, startMs = i * 1000, endMs = i * 1000 + 900, text = it) },
            providerName = "Test", providerId = "test",
        )
        val chinese = song("我們等著天亮", "雨停了")
        assertEquals(ChineseReading.MANDARIN, repository.readAs(track, chinese))
        languages.put(track.cacheKey, "yue")
        assertEquals(ChineseReading.CANTONESE, repository.readAs(track, chinese))
        repository.setChineseReading(track, ChineseReading.HOKKIEN)
        assertEquals(ChineseReading.HOKKIEN, repository.readAs(track, chinese))
        assertEquals("what Auto would come to", ChineseReading.CANTONESE, repository.autoReading(track, chinese))
        assertEquals(null, repository.readAs(track, song("夜の海で", "歌ってる")))
        assertEquals(null, repository.readAs(track, song("Paper boats")))
    }

    @Test
    fun `selected lines say what they are read as, and nothing when they differ`() = runBlocking {
        repository.setLineReading(track, listOf("原來，心肝"), ChineseReading.HOKKIEN)
        val rules = repository.rulesFor(track)

        assertEquals(ChineseReading.HOKKIEN, repository.lineReading(listOf("原来心肝"), rules))
        assertEquals(ChineseReading.AUTO, repository.lineReading(listOf("別的"), rules))
        assertEquals(null, repository.lineReading(listOf("原來心肝", "別的"), rules))
        // Lyrics have no place in the settings, which go into a backup.
        assertEquals(false, settings.current.corrections.toJson().contains("心肝"))
    }

    @Test
    fun `everything said is exported with when, and what came before the record as the oldest`() = runBlocking {
        context.getSharedPreferences("melisma", Context.MODE_PRIVATE).edit()
            .putStringSet("chinese_readings", setOf("老歌|某人|90\tHOKKIEN"))
            .putStringSet("liao_tracks", setOf(track.cacheKey))
            .commit()
        val settings = SettingsStore(context)
        val before = System.currentTimeMillis()
        val repository = repository(settings)
        assertEquals(true, repository.singsLiao(track))
        repository.setSingsLiao(track, false)
        assertEquals(false, repository.singsLiao(track))

        val sent = Corrections.fromJson(repository.correctionsToExport().toJson(exportedAt = 1))!!
        assertEquals(Chosen(ChineseReading.HOKKIEN, 0), sent.forSong(SongIdentity.ofKey("老歌|某人|90"))?.language)
        // Switching it off is said too, or the server would keep it on.
        val liao = sent.forSong(SongIdentity.ofKey(track.cacheKey))!!.readings.single()
        assertEquals(null, liao.reading)
        assertEquals(true, liao.at >= before)
    }

    @Test
    fun `了 switched on before the record is this phone's word, over the server's and every song's`() = runBlocking {
        val address = "http://127.0.0.1:1"
        val sent = Corrections().withSong(SongIdentity.ofKey(track.cacheKey)) { it.copy(readings = listOf(LyricsRepository.SINGS_LIAO.copy(reading = "lè", at = 9))) }
        File(context.filesDir, "server-corrections.json").writeText(
            kotlinx.serialization.json.buildJsonObject {
                put("server", kotlinx.serialization.json.JsonPrimitive(address))
                put("corrections", kotlinx.serialization.json.JsonPrimitive(sent.toJson()))
            }.toString(),
        )
        context.getSharedPreferences("melisma", Context.MODE_PRIVATE).edit().putStringSet("liao_tracks", setOf(track.cacheKey)).commit()
        val settings = SettingsStore(context)
        settings.setDeveloperMode(true)
        settings.updateCacheServerUrl(address)
        settings.correct { it.copy(everywhere = listOf(LyricsRepository.SINGS_LIAO.copy(reading = "lā", at = 9))) }
        val server = ServerCorrections(context, settings).also { it.refresh() }
        assertEquals(sent, server.current())

        // Read into memory by now, and no other test should find it.
        File(context.filesDir, "server-corrections.json").delete()
        assertEquals("liǎo", repository(settings, server).rulesFor(track).fixes.first().reading)
    }

    @Test
    fun `a reading changed for a line says what it was and what it is, and can be taken back`() = runBlocking {
        repository.setChineseReading(track, ChineseReading.MANDARIN)
        val line = LyricLine(role = LineRole.LEAD, startMs = 0, endMs = 1, text = "我走了，你好")
        val before = repository.readingsOf(track, line)
        assertEquals("我走了你好", before.pieces.joinToString("") { it.text })
        assertEquals(true, before.adjoins(1))
        assertEquals("the comma is between them", false, before.adjoins(2))

        val le = listOf(before.pieces[2])
        repository.setReadings(track, everySong = false, before.fix(le, "liǎo", lineKey(line.text)))
        val changed = repository.readingsOf(track, line)
        assertEquals("le" to "liǎo", changed.pieces[2].usual to changed.pieces[2].now)
        assertEquals(true, changed.isCorrected(changed.fix(le, null, lineKey(line.text)), everySong = false))
        assertEquals("said for the line, not the song", false, changed.isCorrected(changed.fix(le, null, null), everySong = false))

        repository.setReadings(track, everySong = false, changed.fix(le, null, lineKey(line.text)))
        assertEquals("le", repository.readingsOf(track, line).pieces[2].now)
        assertEquals("zǒu le" to "走了", before.fix(before.pieces.slice(1..2), null, null).let { it.from to it.text })
    }

    @Test
    fun `the spelling chosen for Cantonese is kept`() {
        assertEquals(CantoneseSpelling.JYUTPING, settings.current.cantoneseSpelling)
        settings.setCantoneseSpelling(CantoneseSpelling.YALE)
        assertEquals(CantoneseSpelling.YALE, SettingsStore(context).current.cantoneseSpelling)
    }
}
