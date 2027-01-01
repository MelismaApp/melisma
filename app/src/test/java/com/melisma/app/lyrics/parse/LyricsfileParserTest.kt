package com.melisma.app.lyrics.parse

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** LRCLIB's own format, as it writes it. The words are made up. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LyricsfileParserTest {

    private val file = """
version: '1.0'
metadata:
  title: Paper Boats
  instrumental: false
lines:
- text: it's a paper boat
  start_ms: 1000
  end_ms: 2400
  words:
  - text: 'it''s '
    start_ms: 1000
  - text: 'a '
    start_ms: 1300
  - text: pa
    start_ms: 1500
  - text: 'per '
    start_ms: 1700
  - text: "boat"
    start_ms: 2000
- text: and this one
    goes on
  start_ms: 3000
  end_ms: 6000
  words:
  - text: 'and '
    start_ms: 3000
  - text: 'this '
    start_ms: 3300
  - text: 'one '
    start_ms: 3500
  - text: 'goes '
    start_ms: 3900
  - text: on
    start_ms: 4200
plain: |-
  it's a paper boat
  start_ms: 5
""".trimStart()

    @Test
    fun `each word has its time, and a word in pieces stays one`() {
        val lines = LyricsfileParser.parse(file)!!
        assertEquals(listOf("it's a paper boat", "and this one goes on"), lines.map { it.text })
        val words = lines[0].syllables
        assertEquals(listOf("it's", "a", "pa", "per", "boat"), words.map { it.text })
        assertEquals(listOf(1000, 1300, 1500, 1700, 2000), words.map { it.startMs })
        assertEquals(listOf(1300, 1500, 1700, 2000, 2400), words.map { it.endMs })
        assertEquals(listOf(false, false, false, true, false), words.map { it.partOfWord })
    }

    @Test
    fun `a line with a time for only some of its words keeps them all, by the line`() {
        val first = file.substring(file.indexOf("- text: it"), file.indexOf("- text: and"))
        val more = file.replace("lines:\n", "lines:\n$first$first")
        val lines = LyricsfileParser.parse(more.replace("  - text: 'this '\n    start_ms: 3300\n", ""))!!
        assertEquals("and this one goes on", lines.last().text)
        assertEquals(0, lines.last().syllables.size)
        assertEquals(5, lines[0].syllables.size)
    }

    @Test
    fun `a whole phrase as one word is not timing by the word`() {
        fun phrase(text: String) = "- text: $text\n  start_ms: 1000\n  end_ms: 2000\n  words:\n  - text: $text\n    start_ms: 1000\n"
        assertNull(LyricsfileParser.parse("lines:\n" + phrase("紙の船が夜を渡る") + phrase("窓の灯りが揺れている")))
        assertNull(LyricsfileParser.parse("lines:\n" + phrase("a boat made of paper")))
        assertNull(LyricsfileParser.parse("not one"))
    }
}
