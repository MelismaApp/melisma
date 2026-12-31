package com.melisma.app.ui.lyrics

import com.melisma.app.lyrics.model.LineRole
import com.melisma.app.lyrics.model.LyricLine
import com.melisma.app.lyrics.model.LyricsDocument
import com.melisma.app.lyrics.model.LyricsKind
import com.melisma.app.lyrics.model.Syllable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The second voice of a duet keeps to the right edge as closely as the first does to the left. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RightAlignedTest {

    private val metrics = LyricsMetrics(fontSizePx = 30f, simpleMode = false, showSecondaryLine = true)

    private fun layout(kind: LyricsKind): LyricsLayout {
        val words = listOf("one", "two", "three", "four", "five", "six", "seven", "eight", "nine")
        fun line(i: Int, right: Boolean) = LyricLine(
            role = LineRole.LEAD, startMs = i * 9_000, endMs = i * 9_000 + 8_900, text = words.joinToString(" "), oppositeAligned = right, translated = "meaning",
            syllables = if (kind != LyricsKind.SYLLABLE) emptyList() else words.mapIndexed { n, word ->
                Syllable(word, i * 9_000 + n * 900, i * 9_000 + n * 900 + 800, romanized = word)
            },
        )
        return LyricsLayoutBuilder.build(
            document = LyricsDocument(kind, listOf(line(0, false), line(1, true)), "test", "test"),
            metrics = metrics, widthPx = 400f, useRomanization = true, showTranslation = true,
        )
    }

    @Test
    fun `every row of it ends at the edge of the page, sung or not`() {
        for (kind in listOf(LyricsKind.SYLLABLE, LyricsKind.LINE)) {
            val (left, right) = layout(kind).lines
            assertEquals(0f, left.left, 0f)
            assertTrue(left.flatRows.all { it.x == 0f })

            assertTrue("$kind wraps", right.flatRows.size > 1)
            for (row in right.flatRows) assertEquals("$kind", 400f, right.left + row.x + metrics.leadPaint.measureText(row.text), 0.5f)
            for (row in right.units.groupBy { it.baseline }.values) assertEquals("$kind", 400f, right.left + row.maxOf { it.x + it.width }, 0.5f)
            for (row in right.secondaryRows) assertEquals(400f, right.left + row.x + metrics.secondaryPaint.measureText(row.text), 0.5f)
            assertTrue("and keeps clear of the other side", right.left > 0f && right.flatRows.all { it.x >= -0.5f })
        }
    }
}
