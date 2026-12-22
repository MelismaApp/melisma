package com.melisma.app.lyrics

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.melisma.app.lyrics.provider.LocalLyricsStore
import com.melisma.app.lyrics.romanize.Romanizer
import com.melisma.app.lyrics.translate.LyricsTranslator
import com.melisma.app.media.IsrcStore
import com.melisma.app.settings.CantoneseSpelling
import com.melisma.app.settings.ChineseReading
import com.melisma.app.settings.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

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

    private val repository = LyricsRepository(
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
    )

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

    @Test
    fun `this phone's choice is kept and wins over the tag`() {
        languages.put("song", "zh")
        settings.setChineseReading("song", ChineseReading.CANTONESE)

        assertEquals(ChineseReading.CANTONESE, SettingsStore(context).current.chineseReadings["song"])
        assertEquals(ChineseReading.CANTONESE, repository.chineseReading("song"))
    }

    @Test
    fun `selected lines say what they are read as, and nothing when they differ`() {
        repository.setLineReading("song", listOf("原來，心肝"), ChineseReading.HOKKIEN)

        assertEquals(ChineseReading.HOKKIEN, repository.lineReading("song", listOf("原来心肝")))
        assertEquals(ChineseReading.AUTO, repository.lineReading("song", listOf("別的")))
        assertEquals(null, repository.lineReading("song", listOf("原來心肝", "別的")))
        assertEquals(ChineseReading.AUTO, repository.lineReading("another", listOf("原來心肝")))
        // Lyrics have no place in the settings, which go into a backup.
        val stored = context.getSharedPreferences("melisma", Context.MODE_PRIVATE).getStringSet("line_readings", null)
        assertEquals(false, stored.toString().contains("心肝"))
    }

    @Test
    fun `the spelling chosen for Cantonese is kept`() {
        assertEquals(CantoneseSpelling.JYUTPING, settings.current.cantoneseSpelling)
        settings.setCantoneseSpelling(CantoneseSpelling.YALE)
        assertEquals(CantoneseSpelling.YALE, SettingsStore(context).current.cantoneseSpelling)
    }
}
