package com.melisma.app.lyrics.romanize

import com.melisma.app.settings.ChineseReading
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** A reading typed on a phone keyboard, stored the way the tables store theirs. */
class SpellingTest {

    private fun pinyin(typed: String, count: Int = 1) = Spelling.parse(typed, ChineseReading.MANDARIN, count)
    private fun tailo(typed: String, count: Int = 1) = Spelling.parse(typed, ChineseReading.HOKKIEN, count)
    private fun jyutping(typed: String, count: Int = 1) = Spelling.parse(typed, ChineseReading.CANTONESE, count)

    @Test
    fun `tone numbers become marks, on the vowel that carries them`() {
        assertEquals("liǎo", pinyin("liao3"))
        assertEquals("hǎo liǎo", pinyin(" Hao3 liao3 ", 2))
        assertEquals(listOf("guì", "liú", "dōu", "xuě", "nǚ", "le", "le"), listOf("gui4", "liu2", "dou1", "xue3", "nv3", "le5", "le").map { pinyin(it) })
        assertEquals(listOf("guân", "tsuí", "kiû", "hôo", "m̄", "n̂g", "tsi̍t", "sann"), listOf("guan5", "tsui2", "kiu5", "hoo5", "m7", "ng5", "tsit8", "sann1").map { tailo(it) })
    }

    @Test
    fun `marks are taken as they are`() {
        assertEquals("liǎo", pinyin("liǎo"))
        assertEquals("guân lâi", tailo("guân-lâi", 2))
        assertEquals("nei5 hou2", jyutping("nei5 hou2", 2))
    }

    @Test
    fun `what cannot be a reading is not one`() {
        assertNull(pinyin(""))
        assertNull("one for each character", pinyin("liao3", 2))
        assertNull(pinyin("liao9"))
        assertNull("marked twice", pinyin("liǎo3"))
        assertNull(pinyin("了"))
        assertNull("no vowel to mark", pinyin("zh3"))
        assertNull("Jyutping has its tone", jyutping("nei"))
        assertNull(jyutping("néih"))
    }
}
