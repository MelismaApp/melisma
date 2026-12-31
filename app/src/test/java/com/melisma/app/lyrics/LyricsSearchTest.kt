package com.melisma.app.lyrics

import com.melisma.app.lyrics.model.LineRole
import com.melisma.app.lyrics.model.LyricLine
import com.melisma.app.lyrics.model.LyricsDocument
import com.melisma.app.lyrics.model.LyricsKind
import com.melisma.app.lyrics.model.Syllable
import org.junit.Assert.assertEquals
import org.junit.Test

class LyricsSearchTest {

    private fun line(text: String, romanized: String? = null, translated: String? = null, syllables: List<Syllable> = emptyList(), role: LineRole = LineRole.LEAD) =
        LyricLine(role = role, startMs = 0, endMs = 1, text = text, romanized = romanized, translated = translated, syllables = syllables)

    private val song = LyricsDocument(
        LyricsKind.LINE,
        listOf(
            line("The boat's left, the harbour"),
            line("我們等著天亮", romanized = "wǒ men děng zhe tiān liàng", translated = "We wait for daybreak"),
            line("夜空", syllables = listOf(Syllable("夜", 0, 1, romanized = "yo"), Syllable("空", 0, 1, romanized = "zora"))),
            line("", role = LineRole.INTERLUDE),
        ),
        "test", "test",
    )

    private fun find(query: String) = LyricsSearch.find(song, query)

    @Test
    fun `a line is found as written, whatever its punctuation and spacing`() {
        assertEquals(listOf(0), find("boats left the"))
        assertEquals(listOf(0), find("HARBOUR"))
        assertEquals("the other way of writing it", listOf(1), find("我们等着"))
    }

    @Test
    fun `and by how it is said or what it means`() {
        assertEquals(listOf(1), find("deng zhe"))
        assertEquals(listOf(1), find("daybreak"))
        assertEquals(listOf(2), find("yozora"))
    }

    @Test
    fun `a character that takes two of Java's is still one`() {
        val rare = "\uD842\uDFB7"
        val lines = LyricsDocument(LyricsKind.LINE, listOf(line("野家"), line(rare + "野家")), "test", "test")
        assertEquals(listOf(1), LyricsSearch.find(lines, rare))
    }

    @Test
    fun `nothing asked for is nothing found`() {
        assertEquals(emptyList<Int>(), find("  !"))
        assertEquals(emptyList<Int>(), find("zebra"))
    }
}
