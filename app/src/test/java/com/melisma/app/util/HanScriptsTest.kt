package com.melisma.app.util

import org.junit.Assert.assertEquals
import org.junit.Test

/** Whether a song's Han characters are Japanese or Chinese, and a line's where the song has both. */
class HanScriptsTest {

    private fun song(vararg lines: String) = HanScripts.of(lines.toList())

    @Test
    fun `a Japanese song is Japanese, in its lines of nothing but kanji too`() {
        val scripts = song("夜はまだ終わらない", "遠い灯を数えて", "永遠", "一期一会", "窓の外は静かな雨")
        assertEquals(Script.JAPANESE, scripts.song)
        assertEquals(Script.JAPANESE, scripts.of("永遠"))
        assertEquals(Script.JAPANESE, scripts.of("一期一会"))
        // One line on its own, which is all a title or a test may give.
        assertEquals(Script.JAPANESE, song("君の窓").song)
    }

    @Test
    fun `a Chinese song stays one with a kana in it`() {
        val scripts = song("紙船靠了岸", "你畫了港口", "夜の港口", "等著天亮", "我們快到家")
        assertEquals(Script.CHINESE, scripts.song)
        assertEquals(Script.CHINESE, scripts.of("夜の港口"))
        assertEquals(Script.CHINESE, scripts.of("紙船靠了岸"))
    }

    @Test
    fun `neither a middle dot nor a long dash is kana`() {
        assertEquals(Script.CHINESE, song("紙船・港口", "啦ー啦ー", "雨落").song)
        assertEquals(Script.CHINESE, detectScript("紙船・港口ー"))
        assertEquals(Script.JAPANESE, detectScript("サヨナラー"))
    }

    @Test
    fun `an older form of a Japanese character is not Chinese`() {
        val scripts = song("黑猫の夜", "窓の外は静かな雨", "遠い灯を数えて")
        assertEquals(Script.JAPANESE, scripts.of("黑猫の夜"))
        assertEquals(Script.JAPANESE, song("黑猫の夜").song)
        assertEquals(Script.JAPANESE, song("說の綠").song)
    }

    @Test
    fun `a song with verses in both reads each as itself`() {
        val scripts = song("夜はまだ終わらない", "遠い灯を数えて", "我們等著天亮", "你還在這裡嗎", "窓の外は静かな雨")
        assertEquals(Script.JAPANESE, scripts.song)
        assertEquals(Script.CHINESE, scripts.of("我們等著天亮"))
        assertEquals(Script.CHINESE, scripts.of("我們の夜"))
        assertEquals(Script.JAPANESE, scripts.of("遠い灯を数えて"))
        // A Chinese word quoted in a Japanese line.
        assertEquals(Script.JAPANESE, scripts.of("「你好」とだけ言った"))
    }

    @Test
    fun `a Japanese line in a Chinese song is Japanese`() {
        val scripts = song("紙船靠了岸", "你畫了港口", "等著天亮", "さよならと言った", "我們快到家")
        assertEquals(Script.CHINESE, scripts.song)
        assertEquals(Script.JAPANESE, scripts.of("さよならと言った"))
    }

    @Test
    fun `Chinese in Simplified with no telltale characters is still Chinese by weight`() {
        assertEquals(Script.CHINESE, song("山高水长", "风雨之后", "花香", "の", "海角天涯", "明月清风").song)
    }

    @Test
    fun `everyday Japanese words with 在 and 不 in them do not make a line Chinese`() {
        val japanese = song("夜はまだ終わらない", "存在、不安、希望", "遠い灯を数えて", "窓の外は静かな雨")
        assertEquals(Script.JAPANESE, japanese.of("存在、不安、希望"))
        assertEquals(Script.JAPANESE, japanese.of("我不在"))
        // A character Japanese has no word with is another matter.
        assertEquals(Script.CHINESE, japanese.of("你的存在"))
        // And in a Chinese song they are still Chinese.
        assertEquals(Script.CHINESE, song("你說雨會停", "存在、不安、希望", "我們到家").of("存在、不安、希望"))
    }

    @Test
    fun `the Chinese in a song is what is left without its Japanese lines`() {
        val both = song("夜はまだ終わらない", "遠い灯を数えて", "你還在這裡", "la la la")
        assertEquals(listOf("你還在這裡"), both.chineseLines)
        assertEquals(true, both.hasChinese)
        assertEquals(false, song("夜はまだ終わらない", "永遠").hasChinese)
        assertEquals(false, song("la la la").hasChinese)
        // Hangul stays, for the detectors to weigh against the Chinese.
        assertEquals(2, song("我們到家", "사랑해").chineseLines.size)
    }
}
