package com.melisma.app.lyrics.romanize

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A Japanese reading typed in kana or in Roman letters, kept in hiragana, and said like any other word. */
class KanaTest {

    @Test
    fun `Roman letters become kana, however they are spelled`() {
        val typed = mapOf(
            "sora" to "そら", "Sadame" to "さだめ", "shunkan" to "しゅんかん", "syunkan" to "しゅんかん", "tsuki" to "つき",
            "kitto" to "きっと", "matcha" to "まっちゃ", "zasshi" to "ざっし", "konna" to "こんな", "onna" to "おんな",
            "hon'ya" to "ほんや", "kinen" to "きねん", "jibun" to "じぶん", "toukyou" to "とうきょう", "tōkyō" to "とうきょう",
            "maji" to "まじ", "ra-men" to "らーめん", "fureau" to "ふれあう", "ri aru" to "りある", "wo" to "を", "n" to "ん",
        )
        assertEquals(typed, typed.keys.associateWith { Kana.parse(it) })
    }

    @Test
    fun `either kana is taken`() {
        assertEquals("そら", Kana.parse("そら"))
        assertEquals("まじ", Kana.parse("マジ"))
        assertEquals("half width", "まじ", Kana.parse("ﾏｼﾞ"))
    }

    @Test
    fun `what is not a reading is refused`() {
        for (typed in listOf("", " ", "空", "sora!", "xq", "sorq", "空ra", "ー".repeat(31))) assertNull(typed, Kana.parse(typed))
    }

    @Test
    fun `a long vowel is said the way the dictionary says its own`() {
        fun said(reading: String, text: String) = Romaji.fromKana(Kana.pronounced(reading, text))
        assertEquals("tookyoo", said("とうきょう", "東京"))
        assertEquals("kuuki", said("くうき", "空気"))
        assertEquals("the う of a verb is its own", "omou", said("おもう", "思う"))
        assertEquals("sora", said("そら", "宇宙"))
    }

    @Test
    fun `every reading offered is one, and the word is written with kanji`() {
        val words = listOf("宇宙", "運命", "明日", "行く", "何", "微笑む")
        for (word in words) assertTrue(word, SungReadings.of(word).isNotEmpty())
        for (word in words) assertTrue(word, SungReadings.of(word).all(Kana::isReading))
        assertTrue(SungReadings.of("知らない").isEmpty())
    }
}
