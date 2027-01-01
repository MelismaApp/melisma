package com.melisma.app.lyrics.provider

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Where Apple puts the lyrics file when it is asked for the romanization too. */
class AppleMusicAnswerTest {

    private val plain = "<tt>a</tt>"
    private val read = "<tt><transliteration/>a</tt>"

    private fun answer(attributes: String) = AppleMusicProvider.ttmlsOf("""{"data":[{"attributes":{$attributes}}]}""").firstOrNull()

    @Test
    fun `the file with the romanization is the one taken`() {
        assertEquals(read, answer(""""ttml":"$plain","ttmlLocalizations":"$read""""))
        assertEquals(read, answer(""""ttmlLocalizations":{"en-US":"$plain","ja":"$read"}"""))
        assertEquals(read, answer(""""ttmlLocalizations":[{"language":"ja","ttml":"$read"}]"""))
    }

    @Test
    fun `where a recording was made for says what it is sung in`() {
        fun spoken(locale: String) = AppleMusicProvider.spoken(kotlinx.serialization.json.buildJsonObject { put("audioLocale", kotlinx.serialization.json.JsonPrimitive(locale)) })
        for ((locale, said) in listOf("zh-Hant-HK" to "yue", "yue" to "yue", "nan" to "nan", "zh-Hans-CN" to "zh", "zh-Hant-TW" to "zh", "ja" to null, "ko" to null)) {
            assertEquals(locale, said, spoken(locale))
        }
        assertNull(AppleMusicProvider.spoken(null))
    }

    @Test
    fun `and the plain one when there is no other`() {
        assertEquals(plain, answer(""""ttml":"$plain""""))
        assertEquals(plain, answer(""""ttmlLocalizations":"$plain""""))
        assertNull(answer(""""ttml":"""""))
        assertEquals(emptyList<String>(), AppleMusicProvider.ttmlsOf("not json"))
        // Both, so that one that cannot be read is not the end of it.
        assertEquals(listOf(read, plain), AppleMusicProvider.ttmlsOf("""{"data":[{"attributes":{"ttml":"$plain","ttmlLocalizations":"$read"}}]}"""))
    }
}
