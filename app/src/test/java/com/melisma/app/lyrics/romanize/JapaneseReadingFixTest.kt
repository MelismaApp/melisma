package com.melisma.app.lyrics.romanize

import com.melisma.app.lyrics.ReadingFix
import com.melisma.app.lyrics.SongRules
import com.melisma.app.lyrics.SpokenLanguage
import com.melisma.app.lyrics.model.LineRole
import com.melisma.app.lyrics.model.LyricLine
import com.melisma.app.lyrics.model.LyricsDocument
import com.melisma.app.lyrics.model.LyricsKind
import com.melisma.app.lyrics.model.Syllable
import com.melisma.app.settings.ChineseReading
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A Japanese word sung as something the dictionary does not say, in the romaji and over the kanji. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class JapaneseReadingFixTest {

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

    private fun fix(text: String, reading: String, from: String? = null, line: String? = null, position: Int? = null) =
        ReadingFix(SpokenLanguage.JAPANESE, text, from, reading, 1, line?.let(::lineKey), position)

    private fun read(vararg lines: LyricLine, fixes: List<ReadingFix>, romanize: Boolean = true, furigana: Boolean = true) = runBlocking {
        romanizer.annotate(
            LyricsDocument(kind = LyricsKind.LINE, lines = lines.toList(), providerName = "Test", providerId = "test"),
            romanize = romanize,
            furigana = furigana,
            chinese = ChineseReading.AUTO,
            rules = SongRules(fixes = fixes),
        ).lines
    }

    private fun LyricLine.glosses() = furigana.map { text.substring(it.start, it.end) to it.kana }

    @Test
    fun `a word changes in the romaji and over the kanji, and the words round it do not`() {
        val lines = read(plain("宇宙を見る"), plain("空を見る"), fixes = listOf(fix("宇宙", "そら")))
        assertEquals("sora o miru", lines[0].romanized)
        assertEquals(listOf("宇宙" to "ソラ", "見" to "ミ"), lines[0].glosses())
        assertEquals("sora o miru", lines[1].romanized)
        assertEquals("uchuu o miru", read(plain("宇宙を見る"), fixes = emptyList()).single().romanized)
    }

    @Test
    fun `it changes with only one of the two shown`() {
        val both = listOf(fix("宇宙", "そら"))
        assertEquals(listOf("宇宙" to "ソラ", "見" to "ミ"), read(plain("宇宙を見る"), fixes = both, romanize = false).single().glosses())
        assertEquals("sora o miru", read(plain("宇宙を見る"), fixes = both, furigana = false).single().romanized)
    }

    @Test
    fun `timed syllables share the new reading, and what a source sent stays on the others`() {
        val out = read(timed("宇" to "u", "宙" to "chuu", "を" to "wo", "見" to "mi", "る" to "ru"), fixes = listOf(fix("宇宙", "そら"))).single()
        assertEquals(listOf("so", "ra", "wo", "mi", "ru"), out.syllables.map { it.romanized })
        assertEquals(listOf("ソ", "ラ", null), out.syllables.take(3).map { it.kana })
    }

    @Test
    fun `the ending of a word the dictionary lacks keeps its sounds over its own kana`() {
        val out = read(timed("嗤" to null, "っ" to null, "て" to null, "い" to null, "る" to null), fixes = emptyList()).single()
        assertEquals(listOf("wara", "t", "te"), out.syllables.take(3).map { it.romanized })
        val counted = read(timed("一" to null, "回" to null, "だ" to null), fixes = emptyList()).single()
        assertEquals(listOf("ik", "kai", "da"), counted.syllables.map { it.romanized })
        val four = read(timed("盛" to null, "者" to null, "必" to null, "衰" to null, "だ" to null), fixes = emptyList()).single()
        assertEquals(listOf("jo", "usha", "hi", "ssui", "da"), four.syllables.map { it.romanized })
        assertEquals(listOf("ジョ", "ウシャ", "ヒ", "ッスイ"), four.syllables.take(4).map { it.kana })
    }

    @Test
    fun `a reading shorter than its syllables leaves none of the characters showing`() {
        val out = read(timed("永" to null, "久" to null, "に" to null), fixes = listOf(fix("永久", "え"))).single()
        assertEquals(listOf(SILENT, "e", "ni"), out.syllables.map { it.romanized })
        assertEquals("e ni", out.romanized!!.trim())
    }

    @Test
    fun `none of the kana over a word timed in pieces is lost`() {
        fun over(reading: String, vararg parts: String): List<String?> {
            val line = timed(*parts.map { it to null as String? }.toTypedArray(), "を" to null)
            return read(line, fixes = listOf(fix(parts.joinToString(""), reading))).single().syllables.dropLast(1).map { it.kana }
        }
        assertEquals("nothing of its own kana in it", listOf("ユウ", null, "ヤケ"), over("ゆうやけ", "赤", "い", "空"))
        assertEquals("its own kana where they are", listOf("オモ", null, "デ"), over("おもいで", "思", "い", "出"))
        assertEquals("in one piece", listOf("ユウヤケ"), over("ゆうやけ", "赤い空"))
    }

    @Test
    fun `what the source sent for a whole line gives way`() {
        assertEquals("sora o miru", read(plain("宇宙を見る", romanized = "uchuu wo miru"), fixes = listOf(fix("宇宙", "そら"))).single().romanized)
    }

    @Test
    fun `a reading a kana at a time is not used, and one by the word is`() {
        fun given(reading: String) = read(*Array(3) { plain("夜の船が", romanized = reading) }, fixes = emptyList()).first().romanized
        assertEquals("yoru no fune ga", given("yo ru no fu ne ga"))
        assertEquals("yoru no hune ga", given("yoru no hune ga"))
        // Short words are words.
        assertEquals("ai no hi ni", given("ai no hi ni"))
    }

    @Test
    fun `and its words are apart when it is timed as well`() {
        val line = timed("夜" to null, "の" to null, "船" to null, "が" to null).let { line ->
            line.copy(romanized = "yo ru no fu ne ga", syllables = line.syllables.mapIndexed { i, s -> s.copy(partOfWord = i > 0) })
        }
        assertEquals("yoru no fune ga", read(line, line, fixes = emptyList()).first().romanized)
        val mixed = timed("夜の" to null, "never" to null, "again" to null)
        assertEquals("yoru no never again", read(mixed, fixes = emptyList()).single().romanized)
        assertEquals("raamen", read(timed("ラ" to null, "ー" to null, "メン" to null), fixes = emptyList()).single().romanized!!.replace("rāmen", "raamen"))
    }

    @Test
    fun `a Chinese line in such a song keeps the reading it came with`() {
        val lines = read(*Array(3) { plain("夜の船が", romanized = "yo ru no fu ne ga") }, plain("日", romanized = "hi"), plain("你我他", romanized = "ni wo ta"), fixes = emptyList())
        assertEquals("nor one syllable", "hi", lines[3].romanized)
        assertEquals("yoru no fune ga", lines.first().romanized)
        assertEquals("ni wo ta", lines.last().romanized)
    }

    @Test
    fun `one place changes and the same word elsewhere does not`() {
        val line = "明日、また明日"
        val lines = read(plain(line), plain("明日も"), fixes = listOf(fix("明日", "あす", line = line, position = 4)))
        val said = lines[0].glosses().map { it.second }
        assertEquals("アス", said.last())
        assertTrue("$said", said.first() != "アス")
        assertTrue(lines[1].glosses().single().second != "アス")
    }

    @Test
    fun `for a song only a whole word is that word`() {
        val lines = read(plain("私は私立に行く"), fixes = listOf(fix("私", "あたし", from = "わたし")))
        assertTrue(lines[0].romanized!!, lines[0].romanized!!.startsWith("atashi wa shiritsu"))
        // And one character only where it was read that way.
        assertTrue(read(plain("私は行く"), fixes = listOf(fix("私", "あたし", from = "わたくし"))).single().romanized!!.startsWith("watashi"))
    }

    @Test
    fun `words the dictionary splits can be said as one, and okurigana keeps its place`() {
        val lines = read(plain("赤い空を行く"), fixes = listOf(fix("赤い空", "ゆうやけ"), fix("行く", "ゆく")))
        assertEquals("yuuyake o yuku", lines[0].romanized)
        assertEquals(listOf("赤い空" to "ユウヤケ", "行" to "ユ"), lines[0].glosses())
    }

    @Test
    fun `a word can be changed where the dictionary cuts it elsewhere`() {
        val line = "私立に行く"
        val out = read(plain(line), fixes = listOf(fix("私", "わたし", line = line, position = 0))).single()
        assertTrue(out.romanized!!, out.romanized!!.startsWith("watashi "))
        assertTrue(out.romanized!!, out.romanized!!.endsWith("ni iku"))
        assertEquals("私" to "ワタシ", out.glosses().first())
    }

    @Test
    fun `a correction for one word of a counted thing outlasts their being read together`() {
        assertEquals("ippon da", read(plain("一本だ"), fixes = emptyList()).single().romanized)
        val out = read(plain("一本だ"), fixes = listOf(fix("本", "もと"))).single()
        assertTrue(out.romanized!!, out.romanized!!.endsWith(" moto da"))
        assertEquals("hitomoto da", read(plain("一本だ"), fixes = listOf(fix("一本", "ひともと"))).single().romanized)
    }

    @Test
    fun `a correction for Chinese does nothing here, nor one for Japanese to Chinese`() {
        val zh = ReadingFix(SpokenLanguage.MANDARIN, "宇宙", null, "yǔ zhòu", 1)
        assertEquals("uchuu o miru", read(plain("宇宙を見る"), fixes = listOf(zh)).single().romanized)
        assertEquals("yǔ zhòu", read(plain("宇宙"), fixes = listOf(fix("宇宙", "そら"))).single().romanized)
    }

    @Test
    fun `a line is offered a word at a time, with what it is and what it was`() = runBlocking {
        val fixes = listOf(fix("赤い空", "ゆうやけ"))
        val pieces = romanizer.pieces(plain("赤い空、baby 行くよ"), SpokenLanguage.JAPANESE, fixes)
        assertEquals(listOf("赤い空", "行く", "よ"), pieces.map { it.text })
        assertEquals("あかいそら" to "ゆうやけ", pieces[0].usual to pieces[0].now)
        assertEquals("いく" to "いく", pieces[1].usual to pieces[1].now)
        assertEquals("yuuyake", pieces[0].romaji)
        // The particle, kept as it is written and said as it is sung.
        val particle = romanizer.pieces(plain("私は行く"), SpokenLanguage.JAPANESE, emptyList())[1]
        assertEquals("は" to "wa", particle.now to particle.romaji)
        assertEquals("letters and digits before it", 7, pieces[1].position)
        assertEquals(listOf("そら", "うちゅう"), romanizer.alternatives("宇宙", SpokenLanguage.JAPANESE))
    }
}
