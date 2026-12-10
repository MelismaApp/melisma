package com.melisma.app.lyrics.parse

import com.melisma.app.lyrics.model.LineRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Files that do not say everything a syllable needs.
 *
 * All three found by comparing against Spicy Lyrics 6.6.10, which fixed the same two in its own
 * parser. Hand-written TTML is where they come from: an entity typed as HTML, a span left without
 * an end, a word whose end was typed before its begin.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TtmlTimingGapsTest {

    private fun parse(body: String) = TtmlParser.parse(
        """
        <tt xmlns="http://www.w3.org/ns/ttml" itunes:timing="Word"
            xmlns:itunes="http://music.apple.com/lyric-ttml-internal">
          <body><div>$body</div></body>
        </tt>
        """.trimIndent(),
        "Test",
        "test",
    )

    private fun syllables(body: String) =
        parse(body)!!.lines.flatMap { line -> line.syllables.map { Triple(it.text, it.startMs, it.endMs) } }

    @Test
    fun `an HTML entity is read rather than losing the song`() {
        // XML defines five entities; an undefined one is fatal, so this used to parse to nothing.
        val document = parse(
            """<p begin="0:00.000" end="0:02.000"><span begin="0:00.000" end="0:01.000">Hello&nbsp;</span>""" +
                """<span begin="0:01.000" end="0:02.000">world&hellip;</span></p>""",
        )
        assertNotNull(document)
        // Read as the word gap it is: a no-break space is trimmed like any other, as the rest of
        // the parser already treats the spaces between syllables.
        assertEquals("Hello world…", document!!.lines.single().text)
    }

    @Test
    fun `an escaped ampersand is left as the text it spells`() {
        val document = parse("""<p begin="0:00.000" end="0:01.000">Me &amp;nbsp; you &amp; them</p>""")
        assertEquals("Me &nbsp; you & them", document!!.lines.single().text)
    }

    @Test
    fun `a span with no end runs until the next one starts`() {
        assertEquals(
            listOf(Triple("no-end", 0, 2000), Triple("ok", 2000, 3000)),
            syllables("""<p begin="0:00.000" end="0:03.000"><span begin="0:00.000">no-end</span>""" +
                """<span begin="0:02.000" end="0:03.000">ok</span></p>"""),
        )
    }

    @Test
    fun `an end written before its begin is treated as missing`() {
        assertEquals(
            listOf(Triple("bad", 2000, 2500), Triple("ok", 2500, 3000)),
            syllables("""<p begin="0:00.000" end="0:03.000"><span begin="0:02.000" end="0:01.000">bad</span>""" +
                """<span begin="0:02.500" end="0:03.000">ok</span></p>"""),
        )
    }

    @Test
    fun `a run of untimed spans shares the gap evenly`() {
        assertEquals(
            listOf(Triple("a", 0, 1000), Triple("b", 1000, 2000), Triple("c", 2000, 3000)),
            syllables("""<p begin="0:00.000" end="0:03.000"><span>a</span><span>b</span>""" +
                """<span begin="0:02.000" end="0:03.000">c</span></p>"""),
        )
    }

    @Test
    fun `the last span with no end runs to the line's end`() {
        assertEquals(
            listOf(Triple("ok", 0, 1000), Triple("trailing", 1000, 3000)),
            syllables("""<p begin="0:00.000" end="0:03.000"><span begin="0:00.000" end="0:01.000">ok</span>""" +
                """<span begin="0:01.000">trailing</span></p>"""),
        )
    }

    @Test
    fun `a time this parser invented is not read as a held note`() {
        val line = parse("""<p begin="0:00.000" end="0:03.000"><span begin="0:00.000">no-end</span>""" +
            """<span begin="0:02.000" end="0:03.000">ok</span></p>""")!!.lines.single()
        assertEquals(listOf(true, false), line.syllables.map { it.endInferred })
    }

    @Test
    fun `a span that says when it begins keeps that, rather than being spaced evenly`() {
        assertEquals(
            listOf(Triple("one", 1000, 3000), Triple("two", 3000, 4000), Triple("three", 4000, 5000)),
            syllables("""<p begin="0:01.000" end="0:05.000"><span begin="0:01.000">one</span>""" +
                """<span begin="0:03.000">two</span><span begin="0:04.000" end="0:05.000">three</span></p>"""),
        )
    }

    @Test
    fun `overlapping spans are left as the file wrote them`() {
        // A legal thing for a file to say, and not something to repair.
        assertEquals(
            listOf(Triple("over", 1000, 3000), Triple("lap", 2000, 2500)),
            syllables("""<p begin="0:01.000" end="0:03.000"><span begin="0:01.000" end="0:03.000">over</span>""" +
                """<span begin="0:02.000" end="0:02.500">lap</span></p>"""),
        )
    }

    @Test
    fun `a backing vocal gets its times filled in too`() {
        val lines = parse(
            """<p begin="0:00.000" end="0:04.000"><span begin="0:00.000" end="0:02.000">lead</span>""" +
                """<span ttm:role="x-bg" begin="0:02.000" end="0:04.000"><span begin="0:02.000">ooh</span>""" +
                """<span begin="0:03.000" end="0:04.000">aah</span></span></p>""",
        )!!.lines
        val background = lines.single { it.role == LineRole.BACKGROUND }
        assertEquals(listOf(Triple("ooh", 2000, 3000), Triple("aah", 3000, 4000)), background.syllables.map { Triple(it.text, it.startMs, it.endMs) })
        assertEquals(listOf(true, false), background.syllables.map { it.endInferred })
    }

    @Test
    fun `a fully timed span is never drawn into the repair beside it`() {
        // "one" has no end and "two" begins at the same moment: there is no room for "one", and
        // taking it from "two" would be inventing a timing the file already gave.
        val body = """<p begin="0:01.000" end="0:02.000"><span begin="0:01.000">one</span>""" +
            """<span begin="0:01.000" end="0:02.000">two</span></p>"""
        assertEquals(listOf(Triple("one", 1000, 1000), Triple("two", 1000, 2000)), syllables(body))
        assertEquals(listOf(true, false), parse(body)!!.lines.single().syllables.map { it.endInferred })
    }

    @Test
    fun `an explicit begin survives an overlap before it`() {
        assertEquals(
            listOf(Triple("held", 1000, 3000), Triple("under", 2000, 3000), Triple("after", 3000, 4000)),
            syllables("""<p begin="0:01.000" end="0:04.000"><span begin="0:01.000" end="0:03.000">held</span>""" +
                """<span begin="0:02.000">under</span><span begin="0:03.000" end="0:04.000">after</span></p>"""),
        )
    }

    @Test
    fun `a backing vocal is timed inside its own window, not the whole line's`() {
        val lines = parse(
            """<p begin="0:00.000" end="0:08.000"><span begin="0:00.000" end="0:02.000">lead</span>""" +
                """<span ttm:role="x-bg" begin="0:02.000" end="0:04.000"><span>ooh</span>""" +
                """<span>aah</span></span></p>""",
        )!!.lines
        val background = lines.single { it.role == LineRole.BACKGROUND }
        assertEquals(
            listOf(Triple("ooh", 2000, 3000), Triple("aah", 3000, 4000)),
            background.syllables.map { Triple(it.text, it.startMs, it.endMs) },
        )
    }

    @Test
    fun `with no end written anywhere a trailing syllable still has a length`() {
        val body = """<p begin="0:01.000"><span begin="0:01.000" end="0:02.000">timed</span>""" +
            """<span begin="0:02.000">trailing</span></p>"""
        assertEquals(listOf(Triple("timed", 1000, 2000), Triple("trailing", 2000, 3000)), syllables(body))
    }

    @Test
    fun `a file with no timing anywhere is left untimed rather than made to look word-synced`() {
        val document = parse("""<p><span>one</span><span>two</span></p><p><span>three</span><span>four</span></p>""")!!
        assertEquals(
            listOf(Triple("one", 0, 0), Triple("two", 0, 0), Triple("three", 0, 0), Triple("four", 0, 0)),
            document.lines.flatMap { line -> line.syllables.map { Triple(it.text, it.startMs, it.endMs) } },
        )
    }

    @Test
    fun `two backing groups on one line keep the gap between them`() {
        val lines = parse(
            """<p begin="0:00.000" end="0:08.000"><span begin="0:00.000" end="0:01.000">lead</span>""" +
                """<span ttm:role="x-bg" begin="0:02.000" end="0:03.000"><span>ooh</span></span>""" +
                """<span ttm:role="x-bg" begin="0:06.000" end="0:07.000"><span>aah</span></span></p>""",
        )!!.lines
        assertEquals(
            listOf(Triple("ooh", 2000, 3000), Triple("aah", 6000, 7000)),
            lines.single { it.role == LineRole.BACKGROUND }.syllables.map { Triple(it.text, it.startMs, it.endMs) },
        )
    }

    @Test
    fun `an entity inside CDATA stays the text it spells, and one outside is still read`() {
        val document = parse(
            """<p begin="0:00.000" end="0:01.000"><![CDATA[Type &nbsp; for a space]]></p>""" +
                """<p begin="0:01.000" end="0:02.000">then&nbsp;this</p>""",
        )!!
        // Outside a span the no-break space survives as itself, which is what was written.
        assertEquals(listOf("Type &nbsp; for a space", "then\u00a0this"), document.lines.map { it.text })
    }

    @Test
    fun `spans that say only when they begin are still given lengths`() {
        // No end on the paragraph and none on any span, but the begins are timing in themselves.
        assertEquals(
            // The last one gets the default half-second: nothing in the line says how long a
            // word lasts, so there is no average to take.
            listOf(Triple("one", 1000, 3000), Triple("two", 3000, 3500)),
            syllables("""<p><span begin="0:01.000">one</span><span begin="0:03.000">two</span></p>"""),
        )
    }

    @Test
    fun `a backing group with no room at its end does not borrow from the next group`() {
        val lines = parse(
            """<p begin="0:00.000" end="0:08.000"><span begin="0:00.000" end="0:01.000">lead</span>""" +
                """<span ttm:role="x-bg" begin="0:02.000" end="0:04.000">""" +
                """<span begin="0:02.000" end="0:04.000">full</span><span>squeezed</span></span>""" +
                """<span ttm:role="x-bg" begin="0:06.000" end="0:07.000"><span>later</span></span></p>""",
        )!!.lines
        assertEquals(
            listOf(Triple("full", 2000, 4000), Triple("squeezed", 4000, 4000), Triple("later", 6000, 7000)),
            lines.single { it.role == LineRole.BACKGROUND }.syllables.map { Triple(it.text, it.startMs, it.endMs) },
        )
    }

    @Test
    fun `a file that times everything is left exactly as it wrote it`() {
        val body = """<p begin="0:00.000" end="0:02.000"><span begin="0:00.000" end="0:00.900">one</span>""" +
            """<span begin="0:01.000" end="0:02.000">two</span></p>"""
        assertEquals(listOf(Triple("one", 0, 900), Triple("two", 1000, 2000)), syllables(body))
        assertEquals(listOf(false, false), parse(body)!!.lines.single().syllables.map { it.endInferred })
    }
}
