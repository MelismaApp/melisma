package com.melisma.app.lyrics.romanize

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test

/** Taiwanese Hokkien in Tâi-lô and POJ, from dictionary words rather than lyrics. */
class HokkienWordsTest {

    @Test
    fun `syllables of a word are hyphenated and words are spaced`() {
        assertEquals("kóng tâi-gí", HokkienWords.romanize("講台語"))
        assertEquals("tsa-bóo-gín-á", HokkienWords.romanize("查某囡仔"))
        assertEquals("bîn-á-tsài", HokkienWords.romanize("明仔載"))
        // "--" before a neutral tone, as the dictionaries write it.
        assertEquals("tsia̍h-pá--buē", HokkienWords.romanize("食飽未"))
    }

    @Test
    fun `a character only Wiktionary has is read as in Taiwan where it says`() {
        // By itself it lists only readings from elsewhere, or none marked; in a word, Taiwan's.
        assertEquals("jīm", HokkienWords.romanize("賃"))
        assertEquals("jû", HokkienWords.romanize("臾"))
        assertEquals("heh", HokkienWords.romanize("嘿"))
        assertEquals("tsuā", HokkienWords.romanize("趟"))
    }

    @Test
    fun `each character's reading says whether it starts a word`() {
        val readings = HokkienWords.readings("原來")!!
        assertEquals("guân", readings[0]!!.syllable)
        assertEquals("", readings[0]!!.join)
        assertEquals("lâi", readings[1]!!.syllable)
        assertEquals("-", readings[1]!!.join)
    }

    @Test
    fun `a character lyrics write the Mandarin way is sung as the Hokkien word`() {
        // 會 is ē, "will", on its own; the dictionaries' default is huē, as in 會議.
        assertEquals("sim ē thiànn", HokkienWords.romanize("心會痛"))
        // Inside a listed word it keeps the word's reading.
        assertEquals("put-kò", HokkienWords.romanize("不過"))
    }

    @Test
    fun `know is sung as the Hokkien word however the lyric writes it`() {
        assertEquals("lí tsai-iánn bô", HokkienWords.romanize("你知道嗎"))
        assertEquals("lí tsai-iánn bô", HokkienWords.romanize("你知影嗎"))
        assertEquals("guá m̄ tsai-iánn", HokkienWords.romanize("我不知道"))
        assertEquals("lí tsai-iánn bô", HokkienWords.romanize("你知道吗"))
        // And offered when either character's reading is changed.
        assertEquals(true, "iánn" in HokkienWords.alternatives('道').take(8))
        assertEquals(true, "bô" in HokkienWords.alternatives('嗎').take(8))
    }

    @Test
    fun `a word spelled as Mandarin spells it is read as the Hokkien one`() {
        assertEquals("án-tsuánn", HokkienWords.romanize("怎麼"))
        assertEquals("uī-siánn-mih", HokkienWords.romanize("為什麼"))
        assertEquals("tsi̍t ê", HokkienWords.romanize("一個"))
        assertEquals("tńg-lâi", HokkienWords.romanize("回來"))
        assertEquals("khuànn bē kìnn", HokkienWords.romanize("看不見"))
        assertEquals("iû-guân", HokkienWords.romanize("猶原"))
        assertEquals("ba̍k-sái", HokkienWords.romanize("眼淚"))
        assertEquals("sī khuànn-māi", HokkienWords.romanize("是跨麥"))
    }

    @Test
    fun `a syllable songs never sing is replaced inside words too`() {
        assertEquals("gún", HokkienWords.romanize("阮"))
        assertEquals("gún-tau", HokkienWords.romanize("阮兜"))
        assertEquals("jû-kim", HokkienWords.romanize("如今"))
        assertEquals("hōo-siong", HokkienWords.romanize("互相"))
    }

    @Test
    fun `characters borrowed for their sound are read as the word they stand for`() {
        // 乎 for 予, 嘸 for 毋, 擱 for 閣, 尚 for 上, 抹 for 袂.
        assertEquals("hōo lí", HokkienWords.romanize("乎你"))
        assertEquals("m̄ tsai", HokkienWords.romanize("嘸知"))
        assertEquals("koh lâi", HokkienWords.romanize("擱來"))
        assertEquals("siōng ài", HokkienWords.romanize("尚愛"))
        assertEquals("bē khì", HokkienWords.romanize("抹去"))
        // Not inside a word that spells its own.
        assertEquals("ko-siōng", HokkienWords.romanize("高尚"))
        assertEquals("kam-guān", HokkienWords.romanize("甘願"))
        assertEquals("thian-tông", HokkienWords.romanize("天堂"))
        // The same in Simplified, where 后 and 系 are characters of their own.
        assertEquals("koh lâi", HokkienWords.romanize("搁来"))
        assertEquals("lâi ê sī āu", HokkienWords.romanize("来的系后"))
    }

    @Test
    fun `changing a reading offers how the character is sung before the rarer readings`() {
        assertEquals(listOf("tō", "tio̍h", "tiō", "tsiū"), HokkienWords.alternatives('就').take(4))
        assertEquals(listOf("gún", "guán"), HokkienWords.alternatives('阮').take(2))
        assertEquals(listOf("tī", "tsāi", "teh"), HokkienWords.alternatives('在').take(3))
        // Either half of 眼淚, which is sung 目屎.
        assertTrue("ba̍k" in HokkienWords.alternatives('眼').take(2))
        assertTrue("sái" in HokkienWords.alternatives('淚').take(2))
        // Simplified, through the Traditional character it stands for.
        assertTrue("sái" in HokkienWords.alternatives('泪').take(3))
        assertEquals(HokkienWords.alternatives('就'), HokkienWords.alternatives('就').distinct())
    }

    @Test
    fun `simplified characters read the same as traditional`() {
        assertEquals("bô-îng", HokkienWords.romanize("無閒"))
        assertEquals("bô-îng", HokkienWords.romanize("无闲"))
        // OpenCC does not fold 著 to 着, which Simplified lyrics use for tio̍h.
        assertEquals(HokkienWords.romanize("著"), HokkienWords.romanize("着"))
        assertEquals("tio̍h", HokkienWords.romanize("着"))
        // A Simplified line is read through folded words; 鉅大 folds to 巨大 but reads differently.
        assertEquals("kī-tāi", HokkienWords.romanize("巨大说")?.substringBefore(' '))
    }

    @Test
    fun `what has no reading is left as it was`() {
        assertEquals("Hello lí hó", HokkienWords.romanize("Hello 你好"))
        assertEquals("（guân-lâi）", HokkienWords.romanize("（原來）"))
        assertEquals("tsai-iánn！", HokkienWords.romanize("知影！"))
        assertNull(HokkienWords.romanize("Hello"))
    }

    @Test
    fun `a character outside the basic plane is read whole`() {
        assertEquals("gâu", HokkienWords.romanize("𠢕"))
    }

    @Test
    fun `POJ is spelled as the dictionary spells it`() {
        assertEquals("sim-koaⁿ", HokkienWords.romanize("心肝", poj = true))
        assertEquals("cha-bó͘-gín-á", HokkienWords.romanize("查某囡仔", poj = true))
        // POJ marks the u of ui, where Tâi-lô marks the i.
        assertEquals("lí tī tó-ūi", HokkienWords.romanize("你佇佗位", poj = true))
    }

    @Test
    fun `a syllable the dictionary never spells in POJ is converted by rule`() {
        assertEquals("kóa", TaiLo.toPoj("kuá"))
        assertEquals("chhiūⁿ", TaiLo.toPoj("tshiūnn"))
        assertEquals("seng", TaiLo.toPoj("sing"))
        assertEquals("thó͘", TaiLo.toPoj("thóo"))
        assertEquals("ôe", TaiLo.toPoj("uê"))
    }

    @Test
    fun `dropping tone marks keeps the dot of POJ's o`() {
        assertEquals("ko͘-toaⁿ kiann", HokkienWords.stripTones("ko͘-toaⁿ kiânn"))
        assertEquals("tsa-boo", HokkienWords.stripTones("tsa-bóo"))
    }

    @Test
    fun `a downloaded dictionary is read first, where it disagrees`() {
        val before = HokkienWords.revision.value
        try {
            val changed = HokkienWords.useDictionary(
                mapOf(
                    // Disagrees: the dictionary wins.
                    "聽著" to listOf("thiann--tio̍h"),
                    // Lists the bundled reading among its own: the bundled one stays.
                    "心肝" to listOf("sin-kuann", "sim-kuann"),
                    // A single character is never taken from it.
                    "人" to listOf("jîn"),
                    // A word the bundled tables do not have.
                    "八字骹" to listOf("pat-jī-kha"),
                ),
            )
            assertEquals(2, changed)
            assertTrue(HokkienWords.revision.value != before)
            assertEquals("thiann--tio̍h", HokkienWords.romanize("聽著"))
            assertEquals("sim-kuann", HokkienWords.romanize("心肝"))
            assertEquals("lâng", HokkienWords.romanize("人"))
            assertEquals("pat-jī-kha", HokkienWords.romanize("八字骹"))
            // Simplified lyrics are read through it too.
            assertEquals("thiann--tio̍h", HokkienWords.romanize("听着"))
        } finally {
            HokkienWords.useDictionary(null)
        }
        assertEquals("thiann-tio̍h", HokkienWords.romanize("聽著"))
    }
}
