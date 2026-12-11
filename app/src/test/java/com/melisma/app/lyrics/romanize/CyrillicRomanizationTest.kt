package com.melisma.app.lyrics.romanize

import com.melisma.app.util.Script
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Cyrillic as a lyric page writes it. ICU answers with scientific transliteration — хорошо as
 * `horošo` — which is right for a catalogue and wrong for someone trying to sing along.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CyrillicRomanizationTest {

    private val romanizer = Romanizer()

    private fun read(text: String) = romanizer.romanizeText(text, Script.CYRILLIC)

    @Test
    fun `the letters ICU spells with carons are written as digraphs`() {
        assertEquals("khorosho", read("хорошо"))
        assertEquals("zhizn", read("жизнь"))
        assertEquals("chay", read("чай"))
        assertEquals("shchi", read("щи"))
        assertEquals("tsel", read("цель"))
    }

    @Test
    fun `the vowels carrying a y are written with it`() {
        assertEquals("yolka", read("ёлка"))
        assertEquals("eto", read("это"))
        assertEquals("yod", read("йод"))
        assertEquals("ya", read("я"))
        assertEquals("yubka", read("юбка"))
    }

    @Test
    fun `the soft sign is a glide before a vowel and nothing at the end of a word`() {
        assertEquals("schastye", read("счастье"))
        assertEquals("obyat", read("объять"))
        assertEquals("lyubov", read("любовь"))
    }

    @Test
    fun `a sign before a vowel that already brings a y does not add a second`() {
        assertEquals("semya", read("семья"))
        assertEquals("vyuga", read("вьюга"))
        // The hard sign glides too, before a vowel that has no y of its own.
        assertEquals("podyezd", read("подъезд"))
    }

    @Test
    fun `a capital letter keeps its capital`() {
        assertEquals("Shkola", read("Школа"))
        assertEquals("Zhenya", read("Женя"))
        assertEquals("Kharkov", read("Харьков"))
        // ICU marks an upper-case sign with a combining mark, which goes with the sign.
        assertEquals("PODYEZD", read("ПОДЪЕЗД"))
        // A word in capitals throughout keeps them, rather than title-casing each expansion.
        assertEquals("KHOROSHO", read("ХОРОШО"))
        // Decided inside the word, not from the one after the comma.
        assertEquals("MALYSH, privet", read("МАЛЫШ, привет"))
    }

    @Test
    fun `an h this introduces is not then read as an х`() {
        // ш is sh; the h in it must not become kh on a second look.
        assertEquals("sheya", read("шея"))
        assertEquals("dusha", read("душа"))
    }

    @Test
    fun `what has nothing to change is handed back as it came`() {
        assertEquals("dom", read("дом"))
        assertEquals("mama", read("мама"))
    }
}
