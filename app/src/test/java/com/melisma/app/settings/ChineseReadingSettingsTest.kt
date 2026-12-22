package com.melisma.app.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.melisma.app.lyrics.Chosen
import com.melisma.app.lyrics.Corrections
import com.melisma.app.lyrics.LyricsRepository
import com.melisma.app.lyrics.SongIdentity
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What was said about a song's readings outlives the app, and a restored backup adds to it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChineseReadingSettingsTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val song = SongIdentity(title = "愛到明仔載\t|", artist = "蔡佩軒", durationMs = 208_000)

    @Before
    fun freshPhone() {
        context.getSharedPreferences("melisma", Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun SettingsStore.say(reading: ChineseReading?, at: Long) =
        correct { known -> known.withSong(song) { it.copy(language = Chosen(reading, at)) } }

    @Test
    fun `what was said is kept`() {
        val store = SettingsStore(context)
        store.say(ChineseReading.HOKKIEN, 5)
        store.correct { it.copy(everywhere = listOf(LyricsRepository.SINGS_LIAO)) }

        val kept = SettingsStore(context).current.corrections
        assertEquals(Chosen(ChineseReading.HOKKIEN, 5), kept.forSong(song)?.language)
        assertEquals(listOf(LyricsRepository.SINGS_LIAO), kept.everywhere)
    }

    @Test
    fun `a backup adds to what is here, and the newer of two stands`() {
        val store = SettingsStore(context)
        store.say(ChineseReading.HOKKIEN, 5)
        val other = Corrections().withSong(SongIdentity(title = "別首", artist = "某人")) { it.copy(language = Chosen(ChineseReading.CANTONESE, 1)) }
        val older = Corrections().withSong(song) { it.copy(language = Chosen(ChineseReading.MANDARIN, 4)) }

        store.restore(mapOf("corrections" to other.mergedWith(older).toJson()), emptyMap())

        val kept = store.current.corrections
        assertEquals(ChineseReading.HOKKIEN, kept.forSong(song)?.language?.value)
        assertEquals(2, kept.songs.size)
    }

    @Test
    fun `choices from before the record still count`() {
        context.getSharedPreferences("melisma", Context.MODE_PRIVATE).edit()
            .putStringSet("chinese_readings", setOf("sp:abc\tHOKKIEN", "song\t|someone|104\tMANDARIN"))
            .putStringSet("liao_tracks", setOf("過海|王赫野|227"))
            .commit()
        val store = SettingsStore(context)
        assertEquals(ChineseReading.HOKKIEN, store.current.chineseReadings["sp:abc"])
        assertEquals(setOf("過海|王赫野|227"), store.current.liaoTracks)

        // And one is let go of when the song is spoken for again.
        store.correct(replaces = "sp:abc") { it }
        assertEquals(setOf("song\t|someone|104"), store.current.chineseReadings.keys)
    }
}
