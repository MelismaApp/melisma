package com.melisma.app.lyrics.romanize

import com.melisma.app.lyrics.model.LineRole
import com.melisma.app.lyrics.model.LyricLine
import com.melisma.app.lyrics.model.LyricsDocument
import com.melisma.app.lyrics.model.LyricsKind
import com.melisma.app.lyrics.model.Syllable
import com.melisma.app.settings.ChineseReading
import com.melisma.app.lyrics.SpokenLanguage
import com.melisma.app.util.Script
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Japanese the analyser's own dictionary leaves unread, or reads as nothing. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class JapaneseWordsTest {

    private val romanizer = Romanizer()

    @Before
    fun prepare() = runBlocking { romanizer.prepareTokenizer() }

    private fun read(text: String) = romanizer.romanizeText(text, Script.JAPANESE)

    @Test
    fun `words the dictionary lacks are read`() {
        assertEquals("remon", read("檸檬"))
        assertEquals("uso", read("噓"))
        assertEquals("kirabiyaka", read("煌びやか"))
        assertEquals("utsu", read("鬱"))
        // In a line, with what is around it untouched.
        assertEquals("yoru no remon o kazoeru", read("夜の檸檬を数える"))
    }

    @Test
    fun `and when they inflect`() {
        val said = mapOf(
            "嗤う" to "warau", "嗤った" to "waratta", "嗤って" to "waratte", "嗤わない" to "warawanai", "嗤い" to "warai",
            "揺蕩って" to "tayutatte", "彷徨って" to "samayotte", "彷徨い" to "samayoi", "昏くて" to "kurakute",
        )
        for ((text, reading) in said) assertEquals(text, reading, read(text).orEmpty().replace(" ", ""))
        // What has no sound by itself is not set apart from what gives it one.
        assertEquals("waratta", read("嗤った"))
    }

    @Test
    fun `counters and repeated kanji are read as a word`() {
        assertEquals("ippon", read("一本"))
        assertEquals("sanbyaku", read("三百"))
        assertEquals("nakanaka", read("中々"))
        assertEquals("nihon", read("日本"))
    }

    @Test
    fun `but not out of the middle of another`() {
        // JMdict has 三日 as mikka and 今日は as konnichiwa.
        assertTrue(read("十三日").orEmpty(), "mikka" !in read("十三日").orEmpty())
        assertTrue(read("今日は雨").orEmpty(), read("今日は雨").orEmpty().startsWith("kyou wa"))
        assertTrue(read("倒さない").orEmpty(), read("倒さない").orEmpty().startsWith("taosa"))
        assertTrue(read("一度に").orEmpty(), "tabi" !in read("一度に").orEmpty())
    }

    @Test
    fun `a word with two readings is left to the sentence`() {
        assertEquals("sono soto ni deru", read("その外に出る"))
        assertTrue(read("好き好き大好き").orEmpty(), read("好き好き大好き").orEmpty().startsWith("sukisuki"))
        assertTrue(read("夢に入り込み").orEmpty(), "irigomi" !in read("夢に入り込み").orEmpty())
    }

    @Test
    fun `an ordinal counts in Chinese numerals`() {
        assertEquals("daiippo", read("第一歩").orEmpty().replace(" ", ""))
        assertTrue(read("第一期").orEmpty(), "ichigo" !in read("第一期").orEmpty())
        assertTrue(read("第三日").orEmpty(), "mikka" !in read("第三日").orEmpty())
    }

    @Test
    fun `ten minutes is not enough`() {
        for (text in listOf("あと十分待って", "あと十二分待って")) assertTrue(read(text).orEmpty(), "bun" !in read(text).orEmpty())
        assertTrue(read("もう十分だ").orEmpty(), "juubun" in read("もう十分だ").orEmpty())
    }

    @Test
    fun `a long vowel is written as it is spelled, and a particle as it is said`() {
        assertRead(
            "今日は遠い" to "kyou wa tooi", "大きい通りへ" to "ookii toori e", "先生を" to "sensei o", "そうして行こう" to "soushite ikou",
            "コーヒー" to "koohii", "こんにちは" to "konnichiwa",
        )
    }

    @Test
    fun `an ending is written with its word`() {
        assertRead(
            "ただ苦しくて" to "tada kurushikute", "涙を拭った" to "namida o nugutta", "降り止まない" to "furiyamanai", "愛されたい" to "aisaretai",
            "消えてしまう" to "kiete shimau", "歩いていく" to "aruite iku", "歌えば" to "utaeba", "泣いてばかり" to "naite bakari",
            "行けたなら" to "iketa nara", "夜だ" to "yoru da", "夜じゃない" to "yoru ja nai", "望んだ空" to "nozonda sora",
        )
        assertRead(
            "夜に響き渡る" to "yoru ni hibikiwataru", "花明かり" to "hanaakari", "きっとできるだろう" to "kitto dekiru darou", "終われない" to "owarenai",
            "いつの日も" to "itsuno hi mo", "歌い踊り" to "utai odori",
        )
        // 街 was the end of a word until it was corrected.
        assertRead("いつか街を" to "itsuka machi o")
    }

    @Test
    fun `and under its own syllable it is not set apart`() = runBlocking {
        val syllables = listOf("苦しく", "て", "夜は").mapIndexed { i, text -> Syllable(text = text, startMs = i * 300, endMs = i * 300 + 300, partOfWord = i > 0) }
        val line = LyricLine(role = LineRole.LEAD, startMs = 0, endMs = 900, text = "苦しくて夜は", syllables = syllables)
        val read = romanizer.annotate(LyricsDocument(LyricsKind.SYLLABLE, listOf(line), "Test", "test"), romanize = true, furigana = false).lines.single()
        assertEquals(listOf("kurushiku", "te", "yoru wa"), read.syllables.map { it.romanized })
        assertEquals(listOf(true, false, true), read.syllables.map { it.romanizedStartsWord })
    }

    private fun assertRead(vararg said: Pair<String, String>) {
        for ((text, reading) in said) assertEquals(text, reading, read(text))
    }

    @Test
    fun `people are counted as they are said`() {
        assertRead(
            "今夜も一人 眠る" to "konya mo hitori nemuru", "二人で歩く" to "futari de aruku", "2人の夜" to "futari no yoru",
            "一人一人の声" to "hitorihitori no koe",
        )
        for (text in listOf("十一人いる", "二十二人いる", "12人いる", "一人前になる")) {
            assertTrue(read(text).orEmpty(), listOf("hitori", "futari").none { it in read(text).orEmpty() })
        }
    }

    @Test
    fun `kimi is kun only after a name`() {
        assertRead(
            "夜も 君から届く" to "yoru mo kimi kara todoku", "今君に届く" to "ima kimi ni todoku", "いつか君と" to "itsuka kimi to",
            "山田君が来る" to "yamada kun ga kuru", "太郎君と" to "tarou kun to",
        )
        assertTrue(read("ジョン君が").orEmpty(), "kun" in read("ジョン君が").orEmpty())
    }

    @Test
    fun `beside someone is not a side of something`() {
        assertRead(
            "側にいる" to "soba ni iru", "窓の側で" to "mado no soba de", "傍にいる" to "soba ni iru",
            "こちら側の人" to "kochira gawa no hito", "右側に立つ" to "migigawa ni tatsu", "愛する側になる" to "aisuru gawa ni naru",
        )
        assertTrue(read("傍から見れば").orEmpty(), read("傍から見れば").orEmpty().startsWith("hata"))
    }

    @Test
    fun `the end of a longer word is not how it is said by itself`() {
        assertRead(
            "いつか街を出る" to "itsuka machi o deru", "他の誰か" to "hoka no dareka", "そんな風に" to "sonna fuu ni", "皆 歌う" to "minna utau",
            "何のため" to "nan no tame", "何を見る" to "nani o miru", "白い獣" to "shiroi kemono", "今 この手で" to "ima kono te de",
        )
        assertTrue(read("市街を").orEmpty(), "gai" in read("市街を").orEmpty())
        assertTrue(read("幸か不幸か").orEmpty(), read("幸か不幸か").orEmpty().startsWith("kou"))
        assertTrue(read("皆様").orEmpty(), "minna" !in read("皆様").orEmpty())
    }

    @Test
    fun `words with a reading songs use and one they do not`() {
        assertRead(
            "身体が熱い" to "karada ga atsui", "僕等の夜" to "bokura no yoru", "夜風に" to "yokaze ni", "火を煽れ" to "hi o aore",
            "目と目が" to "metome ga", "何時だって" to "itsudatte", "空という" to "sora toiu",
        )
        // Already said so, and its ending stays its own.
        assertRead("超えられる" to "koerareru")
    }

    @Test
    fun `verbs in the old spelling are read`() {
        assertRead(
            "空を想ひ" to "sora o omoi", "笑ふ花" to "warau hana", "願ひを込め" to "negai o kome", "会ひたい" to "aitai",
            "流るる時" to "nagaruru toki",
            // A word of its own after the noun.
            "歌ひとつ" to "uta hitotsu", "願ひとつ" to "negai hitotsu",
        )
    }

    @Test
    fun `and keep their own kana under the reading`() = runBlocking {
        val line = LyricLine(role = LineRole.LEAD, startMs = 0, endMs = 1_000, text = "空を想ひ")
        val read = romanizer.annotate(LyricsDocument(LyricsKind.LINE, listOf(line), "Test", "test"), romanize = true, furigana = true).lines.single()
        assertEquals(listOf("ソラ", "オモ"), read.furigana.orEmpty().map { it.kana })
        assertEquals("想ひ", romanizer.pieces(line, SpokenLanguage.JAPANESE, emptyList()).last().text)
    }

    @Test
    fun `a word the analyser knows only by itself stays whole in a line`() {
        assertRead("星に出逢えた" to "hoshi ni deaeta", "置いてけぼりの夜" to "oitekebori no yoru", "銀花が舞う" to "ginka ga mau", "君を帰す" to "kimi o kaesu")
    }

    @Test
    fun `every piece of a word timed in pieces has some of its reading`() = runBlocking {
        val syllables = listOf("檸", "檬", "の", "夜").mapIndexed { i, text -> Syllable(text = text, startMs = i * 300, endMs = i * 300 + 300) }
        val line = LyricLine(role = LineRole.LEAD, startMs = 0, endMs = 1_200, text = "檸檬の夜", syllables = syllables)
        val document = LyricsDocument(LyricsKind.SYLLABLE, listOf(line), "Test", "test")
        val read = romanizer.annotate(document, romanize = true, furigana = true).lines.single()
        assertEquals("remon", read.syllables[0].romanized.orEmpty().trim() + read.syllables[1].romanized.orEmpty().trim())
        assertEquals("レモン", read.syllables[0].kana.orEmpty() + read.syllables[1].kana.orEmpty())
    }

    @Test
    fun `a Chinese song with one kana in it is read as Chinese`() = runBlocking {
        val lines = listOf("我們等著天亮", "夜の港口", "你說雨會停").mapIndexed { i, text ->
            LyricLine(role = LineRole.LEAD, startMs = i * 1_000, endMs = i * 1_000 + 1_000, text = text)
        }
        // As the first song of a session, when no Japanese one has loaded the dictionary.
        val read = Romanizer().annotate(LyricsDocument(LyricsKind.LINE, lines, "Test", "test"), romanize = true, furigana = false)
        assertEquals("wǒ men děng zhe tiān liàng", read.lines[0].romanized)
        assertEquals("yè no gǎng kǒu", read.lines[1].romanized)
        assertEquals("zh", read.language)
    }

    @Test
    fun `a Japanese line in a song read as Hokkien keeps its own readings, timed by word too`() = runBlocking {
        fun timed(start: Int, text: String) = LyricLine(
            role = LineRole.LEAD, startMs = start, endMs = start + 1_000, text = text,
            syllables = text.mapIndexed { i, c -> Syllable(text = c.toString(), startMs = start + i * 100, endMs = start + i * 100 + 100) },
        )
        val lines = listOf(timed(0, "阮等著天光"), timed(1_000, "雨落佇厝頂"), timed(2_000, "僕の夜だ"), timed(3_000, "你講欲轉來"), timed(4_000, "你咧想啥"))
        val read = romanizer.annotate(
            LyricsDocument(LyricsKind.SYLLABLE, lines, "Test", "test"),
            romanize = true, furigana = false, chinese = ChineseReading.HOKKIEN,
        )
        assertEquals("boku", read.lines[2].syllables[0].romanized)
        assertEquals("gún", read.lines[0].syllables[0].romanized)
    }
}
