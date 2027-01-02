package com.melisma.app.lyrics.romanize

import com.melisma.app.lyrics.model.LineRole
import com.melisma.app.lyrics.model.LyricLine
import com.melisma.app.lyrics.model.LyricsDocument
import com.melisma.app.lyrics.model.LyricsKind
import com.melisma.app.lyrics.model.Syllable
import com.melisma.app.settings.CantoneseSpelling
import com.melisma.app.settings.ChineseReading
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A song read as Cantonese, end to end through the romanizer. The sentences are made up, not lyrics. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CantoneseRomanizationTest {

    private val romanizer = Romanizer()

    private fun timed(vararg parts: String) = LyricLine(
        role = LineRole.LEAD,
        startMs = 0,
        endMs = 500 * parts.size,
        text = parts.joinToString(""),
        syllables = parts.mapIndexed { i, text -> Syllable(text = text, startMs = i * 500, endMs = (i + 1) * 500) },
    )

    private fun plain(text: String, romanized: String? = null) =
        LyricLine(role = LineRole.LEAD, startMs = 0, endMs = 1_000, text = text, romanized = romanized)

    private fun document(vararg lines: LyricLine) =
        LyricsDocument(kind = LyricsKind.SYLLABLE, lines = lines.toList(), providerName = "Test", providerId = "test")

    private fun annotate(
        document: LyricsDocument,
        chinese: ChineseReading = ChineseReading.CANTONESE,
        spelling: CantoneseSpelling = CantoneseSpelling.JYUTPING,
        strip: Boolean = false,
    ) = runBlocking {
        romanizer.annotate(document, romanize = true, furigana = false, stripDiacritics = strip, chinese = chinese, cantoneseSpelling = spelling)
    }

    private fun read(text: String, spelling: CantoneseSpelling = CantoneseSpelling.JYUTPING, strip: Boolean = false) =
        annotate(document(plain(text)), spelling = spelling, strip = strip).lines.single().romanized

    @Test
    fun `a plain line is read in Jyutping`() {
        assertEquals("nei5 hou2", read("你好"))
        assertEquals("ngo5 dei6", read("我哋"))
    }

    @Test
    fun `the word decides a character with several readings`() {
        // 樂 alone is lok6, 重 cung5 and 行 hang4.
        assertEquals("lok6", read("樂"))
        assertEquals("jam1 ngok6", read("音樂"))
        assertEquals("zung6 jiu3", read("重要"))
        assertEquals("ngan4 hong4", read("銀行"))
    }

    @Test
    fun `a lyric's usual meaning is the default, and a listed word keeps its own`() {
        assertEquals("ngo5 wui5", read("我會"))
        assertEquals("gei1 wui6", read("機會"))
        assertEquals("wai6 nei5", read("為你"))
        assertEquals("sing4 wai4", read("成為"))
    }

    @Test
    fun `words are read as they are sung`() {
        assertEquals("hing1 hing1", read("輕輕"))
        assertEquals("ting1 nei5", read("聽你"))
        assertEquals("hou2 teng1", read("好聽"))
        assertEquals("fong2 fat1", read("彷彿"))
        assertEquals("cung4 jyu6", read("重遇"))
    }

    @Test
    fun `a word reads the same however it is written`() {
        // The dictionary's 爲, the usual 為 and the Simplified 为.
        assertEquals("jan1 wai6", read("因爲"))
        assertEquals("jan1 wai6", read("因為"))
        assertEquals("jan1 wai6", read("因为"))
        assertEquals("jam1 ngok6", read("音乐"))
    }

    @Test
    fun `a Simplified character that merges two is read as the one a lyric means`() {
        assertEquals("sam1 leoi5", read("心里"))
        assertEquals("gung1 lei5", read("公里"))
    }

    @Test
    fun `timed syllables each take their own character's reading, by the word`() {
        val line = annotate(document(timed("音", "樂", "好", "聽"))).lines.single()
        assertEquals(listOf("jam1", "ngok6", "hou2", "teng1"), line.syllables.map { it.romanized })
        assertEquals("jam1 ngok6 hou2 teng1", line.romanized)
    }

    @Test
    fun `syllables the source timed as one word are still read a syllable apart`() {
        // TTML and YRC mark adjacent characters as part of one word when there is no space between.
        val line = timed("你", "好").let { it.copy(syllables = listOf(it.syllables[0], it.syllables[1].copy(partOfWord = true))) }
        val read = annotate(document(line)).lines.single()
        assertEquals("nei5 hou2", read.romanized)
        assertEquals(listOf<Boolean?>(true, true), read.syllables.map { it.romanizedStartsWord })
    }

    @Test
    fun `what has no reading is left in one piece`() {
        assertEquals("nei5 hou2 2024", read("你好2024"))
        assertEquals("nei5 hou2， sai3 gaai3", read("你好，世界"))
        assertEquals("「nei5 hou2」", read("「你好」"))
    }

    @Test
    fun `another script timed together with the Chinese is romanized as itself`() {
        val line = annotate(document(timed("你好 사랑"))).lines.single()
        val romanized = line.syllables.single().romanized!!
        assertTrue(romanized, romanized.startsWith("nei5 hou2 "))
        assertTrue(romanized, romanized.none { it in '\uac00'..'\ud7a3' })
    }

    @Test
    fun `what a provider shipped is replaced, so the song is spelled one way`() {
        val text = annotate(document(plain("你好", romanized = "ni hao"))).lines.single()
        assertEquals("nei5 hou2", text.romanized)

        val shipped = timed("你", "好").let { line ->
            line.copy(romanized = "ni hao", syllables = line.syllables.map { it.copy(romanized = "x") })
        }
        val syllables = annotate(document(shipped)).lines.single()
        assertEquals(listOf("nei5", "hou2"), syllables.syllables.map { it.romanized })
        assertEquals("nei5 hou2", syllables.romanized)
    }

    @Test
    fun `Yale writes the tones as marks and an h`() {
        val pairs = listOf(
            "nei5" to "néih", "hou2" to "hóu", "jyut6" to "yuht", "hoeng1" to "hēung", "gong2" to "góng",
            "m4" to "m̀h", "ng5" to "ńgh", "goi1" to "gōi", "ngo5" to "ngóh", "sik6" to "sihk",
            "jan4" to "yàhn", "zou2" to "jóu", "san4" to "sàhn", "ceoi1" to "chēui", "ze6" to "jeh",
            "gwong2" to "gwóng", "waa2" to "wá", "gaau3" to "gaau", "saam1" to "sāam", "jyun5" to "yúhn",
            "syu1" to "syū", "keoi5" to "kéuih", "zoek6" to "jeuhk", "oi3" to "oi", "aa3" to "a",
        )
        for ((jyutping, yale) in pairs) {
            assertEquals(jyutping, java.text.Normalizer.normalize(yale, java.text.Normalizer.Form.NFC), CantoneseWords.spell(jyutping, CantoneseSpelling.YALE))
        }
        assertEquals("néih hóu", read("你好", spelling = CantoneseSpelling.YALE))
    }

    @Test
    fun `dropping tone marks drops the numbers, and Yale's marks and h`() {
        assertEquals("nei hou", read("你好", strip = true))
        assertEquals("nei hou", read("你好", spelling = CantoneseSpelling.YALE, strip = true))
        val line = annotate(document(timed("你", "好")), strip = true).lines.single()
        assertEquals(listOf("nei", "hou"), line.syllables.map { it.romanized })
    }

    @Test
    fun `a character outside the basic plane is read whole`() {
        assertEquals("daap3 lip1", read("搭𨋢"))
        val line = annotate(document(timed("搭", "𨋢"))).lines.single()
        assertEquals(listOf("daap3", "lip1"), line.syllables.map { it.romanized })
    }

    @Test
    fun `another language in the line is left as it is`() {
        assertEquals("ngo5 dei6 love nei5", read("我哋 love 你"))
        val line = annotate(document(timed("我", "哋", " love ", "你"))).lines.single()
        assertEquals(listOf("ngo5", "dei6", null, "nei5"), line.syllables.map { it.romanized })
    }

    @Test
    fun `Mandarin keeps its pinyin`() {
        val line = annotate(document(plain("你好")), chinese = ChineseReading.MANDARIN).lines.single()
        assertFalse(line.romanized!!.any { it.isDigit() })
    }

    @Test
    fun `Auto reads a song written as Cantonese is spoken in Jyutping, and any other in pinyin`() {
        val spoken = document(
            plain("我哋喺度等咗你好耐"),
            plain("佢哋話唔記得嗰啲嘢"),
            plain("你睇吓呢個係乜嘢嚟"),
        )
        assertEquals("ngo5 dei6 hai2 dou6 dang2 zo2 nei5 hou2 noi6", annotate(spoken, ChineseReading.AUTO).lines.first().romanized)

        val standard = document(plain("我們在這裡等了你很久"), plain("他們說不記得那些事情"), plain("你看看這個是什麼東西"))
        assertFalse(annotate(standard, ChineseReading.AUTO).lines.first().romanized!!.any { it.isDigit() })
    }

    @Test
    fun `text with nothing to read has no reading`() {
        assertNull(CantoneseWords.romanize("hello", CantoneseSpelling.JYUTPING))
        assertNull(CantoneseWords.readings(""))
        assertTrue(CantoneseWords.isAvailable)
    }
}
