package com.melisma.app.lyrics.romanize

import com.melisma.app.lyrics.ReadingFix
import com.melisma.app.lyrics.SongRules
import com.melisma.app.lyrics.SpokenLanguage
import com.melisma.app.lyrics.model.LineRole
import com.melisma.app.lyrics.model.LyricLine
import com.melisma.app.lyrics.model.LyricsDocument
import com.melisma.app.lyrics.model.LyricsKind
import com.melisma.app.lyrics.model.Syllable
import com.melisma.app.settings.CantoneseSpelling
import com.melisma.app.settings.ChineseReading
import com.melisma.app.settings.HokkienSpelling
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A reading someone corrected is the one shown, where they said and nowhere else. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReadingFixTest {

    private val romanizer = Romanizer()

    private fun plain(text: String, romanized: String? = null) =
        LyricLine(role = LineRole.LEAD, startMs = 0, endMs = 1_000, text = text, romanized = romanized)

    private fun timed(vararg parts: Pair<String, String?>) = LyricLine(
        role = LineRole.LEAD,
        startMs = 0,
        endMs = 250 * parts.size,
        text = parts.joinToString("") { it.first },
        syllables = parts.mapIndexed { i, (text, romanized) -> Syllable(text, i * 250, (i + 1) * 250, romanized = romanized) },
    )

    private fun fix(
        text: String,
        reading: String,
        from: String? = null,
        line: String? = null,
        position: Int? = null,
        language: SpokenLanguage = SpokenLanguage.MANDARIN,
    ) = ReadingFix(language, text, from, reading, 1, line?.let(::lineKey), position)

    private fun read(
        vararg lines: LyricLine,
        fixes: List<ReadingFix>,
        song: ChineseReading = ChineseReading.MANDARIN,
        strip: Boolean = false,
        hokkien: HokkienSpelling = HokkienSpelling.TAILO,
        cantonese: CantoneseSpelling = CantoneseSpelling.JYUTPING,
    ) = runBlocking {
        romanizer.annotate(
            LyricsDocument(kind = LyricsKind.LINE, lines = lines.toList(), providerName = "Test", providerId = "test"),
            romanize = true,
            furigana = false,
            stripDiacritics = strip,
            chinese = song,
            hokkienSpelling = hokkien,
            cantoneseSpelling = cantonese,
            rules = SongRules(fixes = fixes),
        ).lines
    }

    @Test
    fun `one place changes, each time its line comes, and no other`() {
        val here = fix("了", "liǎo", line = "走了，走了", position = 3)
        val lines = read(plain("走了，走了"), plain("走了"), plain("走了 走了"), fixes = listOf(here))
        assertEquals("zǒu le zǒu liǎo", lines[0].romanized!!.replace(" ，", ""))
        assertEquals("zǒu le", lines[1].romanized)
        // Another source's copy of the line, with a space for the comma.
        assertEquals("zǒu le zǒu liǎo", lines[2].romanized)
    }

    @Test
    fun `one character for a song changes only where it was said that way`() {
        val lines = read(plain("我走了"), plain("我了解"), fixes = listOf(fix("了", "liǎo", from = "le"), fix("了", "lè", from = "never")))
        assertEquals("wǒ zǒu liǎo", lines[0].romanized)
        assertEquals("wǒ liǎo jiě", lines[1].romanized)
        // And the other way about: 了解 changes and the particle does not.
        val other = read(plain("我走了"), plain("我了解"), fixes = listOf(fix("了", "lè", from = "liǎo")))
        assertEquals(listOf("wǒ zǒu le", "wǒ lè jiě"), other.map { it.romanized })
    }

    @Test
    fun `a word changes wherever it is, in either script, and before one character does`() {
        val fixes = listOf(fix("長大", "cháng dà"), fix("大", "dài", from = "dà"))
        assertEquals("wǒ cháng dà", read(plain("我长大"), fixes = fixes).single().romanized)
        assertEquals("wǒ dài", read(plain("我大"), fixes = fixes).single().romanized)
    }

    @Test
    fun `timed syllables are changed one by one, and what a source sent stays on the others`() {
        val line = timed("我" to "ngo", "走" to "zou", "了" to "le")
        val out = read(line, fixes = listOf(fix("了", "liǎo", from = "le"))).single()
        assertEquals(listOf("ngo", "zou", "liǎo"), out.syllables.map { it.romanized })
        assertEquals("ngo zou liǎo", out.romanized)
        assertEquals("ngo zou liao", read(line, fixes = listOf(fix("了", "liǎo", from = "le")), strip = true).single().romanized)
    }

    @Test
    fun `a held 了 someone said is le stays le`() {
        val words = Array(24) { "好" to null as String? }
        val held = timed(*words).let { it.copy(syllables = it.syllables + Syllable("了", 6_000, 9_000), text = it.text + "了") }
        assertTrue(read(held, fixes = emptyList()).single().romanized!!.endsWith("liǎo"))
        assertTrue(read(held, fixes = listOf(fix("了", "le", line = held.text, position = 24))).single().romanized!!.endsWith("le"))
        // And the sheet says what is on screen for it.
        val shown = read(held, fixes = emptyList()).single()
        val last = runBlocking { romanizer.pieces(shown, SpokenLanguage.MANDARIN, emptyList()) }.last()
        assertEquals("le" to "liǎo", last.usual to last.now)
    }

    @Test
    fun `Hokkien and Cantonese are corrected in their own spellings, and only when read as them`() {
        val nan = listOf(fix("心", "tsim", language = SpokenLanguage.HOKKIEN))
        assertEquals("tsim-kuann", read(plain("心肝"), fixes = nan, song = ChineseReading.HOKKIEN).single().romanized)
        assertEquals("tsim-kuann", read(timed("心" to null, "肝" to null), fixes = nan, song = ChineseReading.HOKKIEN).single().romanized!!.replace(" ", ""))
        assertEquals("chim-koaⁿ", read(plain("心肝"), fixes = nan, song = ChineseReading.HOKKIEN, hokkien = HokkienSpelling.POJ).single().romanized)
        assertEquals("xīn gān", read(plain("心肝"), fixes = nan).single().romanized)

        val yue = listOf(fix("你", "lei5", language = SpokenLanguage.CANTONESE))
        assertEquals("lei5 hou2", read(plain("你好"), fixes = yue, song = ChineseReading.CANTONESE).single().romanized)
        assertEquals("léih hóu", read(timed("你" to null, "好" to null), fixes = yue, song = ChineseReading.CANTONESE, cantonese = CantoneseSpelling.YALE).single().romanized)
    }

    @Test
    fun `another script in the line does not shift where a correction lands`() {
        val line = "사랑 baby 我走了"
        val out = read(plain(line), fixes = listOf(fix("了", "liǎo", line = line, position = 8))).single().romanized!!
        assertTrue(out, out.endsWith("wǒ zǒu liǎo"))
    }

    @Test
    fun `a character timed together with Korean is corrected too`() {
        val out = read(timed("가 " to null, "사랑了好" to null), fixes = listOf(fix("好", "hào", from = "hǎo"), fix("了", "liǎo", from = "le"))).single()
        assertEquals("sarang liǎo hào", out.syllables[1].romanized)
    }

    @Test
    fun `the ways a character is said are offered, likeliest first`() = runBlocking {
        val le = romanizer.alternatives("了", SpokenLanguage.MANDARIN)
        assertEquals("le", le.first())
        assertTrue("$le", "liǎo" in le)
        assertTrue("dí" in romanizer.alternatives("的", SpokenLanguage.MANDARIN))
        assertEquals("lok6", romanizer.alternatives("樂", SpokenLanguage.CANTONESE).first())
        assertTrue("ngok6" in romanizer.alternatives("樂", SpokenLanguage.CANTONESE))
        assertTrue(romanizer.alternatives("大", SpokenLanguage.HOKKIEN).containsAll(listOf("tuā", "tāi")))
    }
}
