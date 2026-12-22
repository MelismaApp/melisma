package com.melisma.app.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A song told which language it is stays told, and Auto forgets. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChineseReadingSettingsTest {

    @Test
    fun `a song's reading is kept and Auto forgets it`() {
        val store = SettingsStore(ApplicationProvider.getApplicationContext<Context>())
        // A key can contain anything a title can, including the characters used to store it.
        val key = "愛到明仔載\t|蔡佩軒|104"
        store.setChineseReading(key, ChineseReading.HOKKIEN)
        store.setChineseReading("sp:abc", ChineseReading.MANDARIN)
        assertEquals(ChineseReading.HOKKIEN, store.current.chineseReadings[key])
        assertEquals(ChineseReading.HOKKIEN, SettingsStore(ApplicationProvider.getApplicationContext<Context>()).current.chineseReadings[key])

        // Preferences are stored as XML, which cannot hold most control characters.
        val stored = ApplicationProvider.getApplicationContext<Context>()
            .getSharedPreferences("melisma", Context.MODE_PRIVATE).getStringSet("chinese_readings", null)!!
        assertTrue(stored.all { entry -> entry.none { it < ' ' && it != '\t' } })

        store.setChineseReading(key, ChineseReading.AUTO)
        assertTrue(key !in store.current.chineseReadings)
        assertEquals(ChineseReading.MANDARIN, store.current.chineseReadings["sp:abc"])
    }

    @Test
    fun `lines keep their own readings, song by song, and Auto forgets them`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SettingsStore(context)
        val key = "愛到明仔載\t|蔡佩軒|104"
        store.setLineReading(key, setOf("a1", "b2"), ChineseReading.MANDARIN)
        store.setLineReading(key, setOf("b2"), ChineseReading.CANTONESE)
        store.setLineReading("sp:abc", setOf("a1"), ChineseReading.HOKKIEN)

        val expected = mapOf(
            key to mapOf("a1" to ChineseReading.MANDARIN, "b2" to ChineseReading.CANTONESE),
            "sp:abc" to mapOf("a1" to ChineseReading.HOKKIEN),
        )
        assertEquals(expected, SettingsStore(context).current.lineReadings)

        store.setLineReading(key, setOf("a1", "b2"), ChineseReading.AUTO)
        assertEquals(setOf("sp:abc"), store.current.lineReadings.keys)
    }

    @Test
    fun `a song sung with liao is remembered, and forgotten when switched off`() {
        val store = SettingsStore(ApplicationProvider.getApplicationContext<Context>())
        store.setSingsLiao("過海|王赫野|227", true)
        assertTrue("過海|王赫野|227" in SettingsStore(ApplicationProvider.getApplicationContext<Context>()).current.liaoTracks)
        store.setSingsLiao("過海|王赫野|227", false)
        assertTrue(store.current.liaoTracks.isEmpty())
    }
}
