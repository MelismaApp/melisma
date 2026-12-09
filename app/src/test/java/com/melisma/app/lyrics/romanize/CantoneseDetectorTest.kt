package com.melisma.app.lyrics.romanize

import com.melisma.app.settings.ChineseReading
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Only Cantonese written as it is spoken can be told from the page. The sentences are made up, not lyrics. */
class CantoneseDetectorTest {

    private val spoken = listOf(
        "我哋喺度等咗你好耐",
        "佢哋話唔記得嗰啲嘢",
        "你睇吓呢個係乜嘢嚟",
        "我諗咗好耐都唔明",
    )

    private val mandarin = listOf(
        "我們在這裡等了你很久",
        "他們說不記得那些事情",
        "你看看這個是什麼東西",
        "我想了很久都不明白",
    )

    @Test
    fun `Cantonese written as it is spoken is recognised, in either script`() {
        assertTrue(CantoneseDetector.isCantonese(spoken))
        assertTrue(CantoneseDetector.isCantonese(listOf("我哋喺度等咗你好耐", "佢哋话唔记得嗰啲嘢", "你睇吓呢个系乜嘢嚟")))
        assertEquals(ChineseReading.CANTONESE, detectChineseReading(spoken))
    }

    @Test
    fun `standard written Chinese is not, whoever sings it`() {
        assertFalse(CantoneseDetector.isCantonese(mandarin))
        assertEquals(ChineseReading.MANDARIN, detectChineseReading(mandarin))
    }

    @Test
    fun `a Mandarin song that quotes a line of Cantonese is still Mandarin`() {
        assertFalse(CantoneseDetector.isCantonese(mandarin + mandarin + mandarin + "我哋喺度"))
    }

    @Test
    fun `words Hakka and Hokkien also write are not enough on their own`() {
        assertFalse(CantoneseDetector.isCantonese(listOf("佢講唔使驚冇問題", "佢話唔知係乜人", "佢唔會來冇辦法")))
    }

    @Test
    fun `too little to go on, a credit line, or another language's song is not Cantonese`() {
        assertFalse(CantoneseDetector.isCantonese(listOf("我哋喺度")))
        assertFalse(CantoneseDetector.isCantonese(listOf("作詞：我哋喺度等咗你好耐佢哋話唔記得嗰啲嘢你睇吓")))
        val korean = List(6) { "사랑해요 사랑해요 사랑해요 사랑해요 사랑해요" }
        assertFalse(CantoneseDetector.isCantonese(korean + spoken))
    }
}
