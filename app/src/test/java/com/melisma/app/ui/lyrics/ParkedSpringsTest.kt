package com.melisma.app.ui.lyrics

import android.graphics.Bitmap
import android.graphics.Canvas
import com.melisma.app.lyrics.model.LineRole
import com.melisma.app.lyrics.model.LyricLine
import com.melisma.app.lyrics.model.LyricsDocument
import com.melisma.app.lyrics.model.LyricsKind
import com.melisma.app.lyrics.model.Syllable
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A line that nobody is singing keeps its springs where its state puts them, without being
 * told so again every frame; what it must not do is stay put when its state changes.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ParkedSpringsTest {

    private val metrics = LyricsMetrics(fontSizePx = 20f, simpleMode = false, showSecondaryLine = false)
    private val canvas = Canvas(Bitmap.createBitmap(400, 600, Bitmap.Config.ARGB_8888))

    private val document = LyricsDocument(
        kind = LyricsKind.SYLLABLE,
        lines = List(6) { i ->
            val start = i * 2_000
            LyricLine(
                role = LineRole.LEAD,
                startMs = start,
                endMs = start + 1_900,
                text = "one two",
                syllables = listOf(
                    Syllable("one", start, start + 900),
                    Syllable("two", start + 1_000, start + 1_900),
                ),
            )
        },
        providerName = "test",
        providerId = "test",
    )

    private val renderer = LyricsRenderer(
        LyricsLayoutBuilder.build(
            document = document, metrics = metrics, widthPx = 400f,
            useRomanization = false, showTranslation = false,
        ),
    ).apply { viewportHeight = 600f }

    private var clock = 1_000_000_000L

    private fun play(fromMs: Int, toMs: Int) {
        var at = fromMs
        while (at <= toMs) {
            clock += 16_000_000L
            renderer.draw(canvas, at, clock)
            at += 16
        }
    }

    private fun scaleOf(line: Int) = renderer.layout.lines[line].units[0].springs.scale.value

    @Test
    fun `lines park at sung, or unsung, and come back from a seek`() {
        play(0, 5_000)
        assertEquals(LyricsAnim.wordScale.at(1f), scaleOf(0), 1e-4f)
        assertEquals(LyricsAnim.wordScale.at(0f), scaleOf(5), 1e-4f)

        // Back to the start: the first line is the one being sung again, and then the last is
        // unsung, which it already was; the one that was sung must have been let go.
        play(0, 100)
        assertEquals(LyricsAnim.wordScale.at(0f), scaleOf(2), 1e-4f)
        play(10_000, 10_100)
        assertEquals(LyricsAnim.wordScale.at(1f), scaleOf(0), 1e-4f)
        assertEquals(LyricsAnim.wordScale.at(1f), scaleOf(4), 1e-4f)
    }
}
