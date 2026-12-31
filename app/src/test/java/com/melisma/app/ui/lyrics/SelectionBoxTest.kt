package com.melisma.app.ui.lyrics

import com.melisma.app.lyrics.model.LineRole
import com.melisma.app.lyrics.model.LyricLine
import com.melisma.app.lyrics.model.LyricsDocument
import com.melisma.app.lyrics.model.LyricsKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SelectionBoxTest {

    @Test
    fun `the boxes of two selected lines beside each other do not touch`() {
        for (compact in listOf(false, true)) for (translated in listOf(null, "what it means")) {
            val layout = LyricsLayoutBuilder.build(
                document = LyricsDocument(
                    LyricsKind.LINE,
                    List(4) { LyricLine(LineRole.LEAD, it * 1_000, it * 1_000 + 900, "a line that is long enough to wrap", translated = translated) },
                    "test", "test",
                ),
                metrics = LyricsMetrics(fontSizePx = 30f, simpleMode = false, showSecondaryLine = translated != null, compact = compact),
                widthPx = 300f, useRomanization = false, showTranslation = true,
            )
            val lines = layout.lines
            assertEquals(lines.indices.toList(), lines.map { it.index })
            for ((one, next) in lines.zipWithNext()) {
                val bottom = one.top + one.contentHeight + highlightRoom(one, lines, 100f)
                assertTrue("compact $compact, $translated: $bottom", bottom < next.top - highlightRoom(next, lines, 100f))
            }
            assertEquals("no more than is asked for", 1f, highlightRoom(lines[1], lines, 1f), 0f)
        }
    }
}
