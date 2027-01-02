package com.melisma.app.lyrics.romanize

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Telling Taiwanese Hokkien from Mandarin written in the same characters.
 *
 * Checked by hand against 31 real songs while it was built — Hokkien pop from 茄子蛋, 伍佰, 江蕙,
 * 五月天, 蕭煌奇, 吳宗憲 and 蔡佩軒 against Mandarin and Cantonese — which cannot live here, being
 * lyrics. These are the same kind of sentence, written for the test.
 */
class HokkienDetectorTest {

    private val hokkien = listOf(
        "我毋知影你佇佗位", "阮兜的囡仔攏足乖", "伊講明仔載欲來揣我", "你莫閣講矣", "查某囡仔真媠",
    )
    private val mandarin = listOf(
        "我不知道你在哪裡", "我們家的孩子都很乖", "他說明天要來找我", "你不要再說了", "那個女孩真漂亮",
    )

    @Test
    fun `Hokkien is told from Mandarin`() {
        assertTrue(HokkienDetector.isHokkien(hokkien))
        assertFalse(HokkienDetector.isHokkien(mandarin))
    }

    @Test
    fun `a Hokkien pop song in mostly shared characters is told by a few of its words`() {
        val song = listOf(
            "我甲意妳穿紅色的外套", "阮的心內只有妳的笑容", "這個世界的感覺真快樂", "我用力唱歌給妳聽", "讓我們看看明天的太陽",
        )
        assertTrue(HokkienDetector.isHokkien(song))
        assertFalse("without them it could be either", HokkienDetector.isHokkien(song.drop(2) + song.drop(2)))
    }

    @Test
    fun `Mandarin with a Hokkien word inside one of its own is still Mandarin`() {
        // 在乎你 and 在乎我, around 乎你 and 乎我.
        val song = listOf("我在乎你的感覺", "你在乎我的未來", "想要看看海邊的月光", "心內的花開滿山", "有人來到這個所在")
        assertFalse(HokkienDetector.isHokkien(song))
        val shared = listOf("這個世界的感覺真快樂", "我用力唱歌給妳聽", "讓我們看看明天的太陽", "想要看看海邊的月光")
        // 靠攏 and 收攏, around 攏; 衣袂, around 袂.
        assertFalse(HokkienDetector.isHokkien(shared + listOf("你的手慢慢向我靠攏", "他把散開的花收攏", "風吹過你的衣袂")))
    }

    @Test
    fun `one Hokkien word once is not enough`() {
        val shared = listOf("這個世界的感覺真快樂", "我用力唱歌給妳聽", "讓我們看看明天的太陽", "想要看看海邊的月光")
        assertFalse(HokkienDetector.isHokkien(shared + "花攏是紅色的"))
        assertFalse("nor the same one again in the chorus", HokkienDetector.isHokkien(shared + "花攏是紅色的" + shared + "花攏是紅色的"))
        assertTrue(HokkienDetector.isHokkien(shared + "花攏是紅色的" + "越頭看到你"))
    }

    @Test
    fun `simplified Hokkien is still Hokkien`() {
        assertTrue(HokkienDetector.isHokkien(hokkien.map(HokkienWords::fold)))
    }

    @Test
    fun `credits do not count`() {
        // Written in Mandarin whatever the song is in, and several lines long on NetEase.
        val credits = List(12) { "作词 : 某某某/作曲 : 某某某/编曲 : 某某某/制作人 : 某某某" }
        assertTrue(HokkienDetector.isHokkien(credits + hokkien))
    }

    @Test
    fun `too little text decides nothing`() {
        assertFalse(HokkienDetector.isHokkien(listOf("毋知影")))
    }

    @Test
    fun `written Cantonese is not Hokkien`() {
        assertFalse(HokkienDetector.isHokkien(listOf("我唔知你喺邊度", "佢哋啲嘢好靚", "你食咗飯未呀", "我哋今日冇嘢做")))
    }

    @Test
    fun `a song not written in Chinese characters is not Hokkien`() {
        // Hangul was counted as Han, and Korean scored as Hokkien: ATEEZ's BAD lost its romanization.
        val korean = listOf("어지러워 너의 그 미소", "눈이 멀어 Stuck in your halo", "빠져버려 난 이제 포로", "너의 눈빛에 갇혀버린 나")
        assertFalse(HokkienDetector.isHokkien(korean))
        // Mostly Korean, with Hokkien lines that would pass on their own.
        assertTrue(HokkienDetector.isHokkien(hokkien))
        assertFalse(HokkienDetector.isHokkien(korean + korean + hokkien))
    }

    @Test
    fun `English lines do not count against a Hokkien song`() {
        val song = List(8) { "Spent a lifetime seeking love, thought you would be the one" } +
            listOf("我毋知影你佇佗位", "阮兜的囡仔攏足乖", "伊講明仔載欲來揣我")
        assertTrue(HokkienDetector.isHokkien(song))
    }
}
