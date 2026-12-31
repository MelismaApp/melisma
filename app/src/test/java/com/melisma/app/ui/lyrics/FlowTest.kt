package com.melisma.app.ui.lyrics

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.melisma.app.lyrics.model.LineRole
import com.melisma.app.lyrics.model.LyricLine
import com.melisma.app.lyrics.model.LyricsDocument
import com.melisma.app.lyrics.model.LyricsKind
import com.melisma.app.lyrics.model.Syllable
import com.melisma.app.ui.background.Flow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FlowTest {

    private fun unit(startMs: Int, endMs: Int, width: Float = 100f) = PlacedUnit("x", 0f, 0f, width, startMs, endMs, 0f, 0f)

    @Test
    fun `the light is at each word's edge when that word begins and ends, and never goes back`() {
        val sweep = FlowSweep(listOf(unit(1_000, 1_200), unit(1_200, 1_300), unit(1_300, 3_300), unit(4_000, 4_200)))
        assertEquals(0f, sweep.at(900), 0f)
        assertEquals(100f, sweep.at(1_200), 0.01f)
        assertEquals(200f, sweep.at(1_300), 0.01f)
        assertEquals(300f, sweep.at(3_300), 0.01f)
        assertEquals("a breath", 300f, sweep.at(3_700), 0.01f)
        assertEquals(400f, sweep.at(9_000), 0f)
        val course = (900..4_300 step 10).map(sweep::at)
        assertTrue(course.zipWithNext().all { (a, b) -> b >= a - 0.01f })
        // Into the held word and out of it without a jerk: no step is much more than the last.
        val pace = (1_000..3_300 step 10).map(sweep::at).zipWithNext { a, b -> b - a }
        assertTrue(pace.zipWithNext().maxOf { (a, b) -> kotlin.math.abs(a - b) } < 4f)
    }

    @Test
    fun `words that overlap, take no time or are barely apart still go forward`() {
        val sweep = FlowSweep(listOf(unit(0, 500), unit(400, 400), unit(400, 900), unit(950, 1_200)))
        val course = (0..1_300 step 5).map(sweep::at)
        assertTrue(course.zipWithNext().all { (a, b) -> b >= a - 0.01f })
        assertTrue("no stop for 50 ms", sweep.at(940) > sweep.at(900))
        assertEquals(0f, FlowSweep(emptyList()).at(100), 0f)
    }

    private fun page(kind: LyricsKind): LyricsRenderer {
        val lines = List(8) { i ->
            val start = i * 2_000
            LyricLine(
                role = LineRole.LEAD, startMs = start, endMs = start + 1_900, text = "one twooo",
                syllables = if (kind != LyricsKind.SYLLABLE) emptyList() else listOf(Syllable("one", start, start + 400), Syllable("twooo", start + 400, start + 1_900)),
            )
        }
        val layout = LyricsLayoutBuilder.build(
            document = LyricsDocument(kind, lines, "test", "test"),
            metrics = LyricsMetrics(fontSizePx = 30f, simpleMode = false, showSecondaryLine = false),
            widthPx = 400f, useRomanization = false, showTranslation = false,
        )
        return LyricsRenderer(layout).apply { viewportHeight = 600f; flow = true; blurEnabled = false }
    }

    private val bitmap = Bitmap.createBitmap(400, 600, Bitmap.Config.ARGB_8888)

    private fun brightest(renderer: LyricsRenderer, line: Int): Int {
        val top = (renderer.layout.lines[line].top - renderer.scrollY).toInt()
        return (0 until 390 step 1).maxOf { x -> (top until top + 40).filter { it in 0 until 600 }.maxOf { y -> Color.alpha(bitmap.getPixel(x, y)) } }
    }

    @Test
    fun `what is sung is lit, a line still to come waits dimly, and a seek needs no time to settle`() {
        for (kind in listOf(LyricsKind.SYLLABLE, LyricsKind.LINE)) {
            val renderer = page(kind)
            var clock = 1_000_000_000L
            fun at(ms: Int) { bitmap.eraseColor(0); clock += 16_000_000L; renderer.draw(Canvas(bitmap), ms, clock) }
            at(0)
            at(9_800)
            assertTrue("$kind", brightest(renderer, 4) > 240)
            assertTrue("$kind", brightest(renderer, 5) < 120)
            at(1_800)
            assertTrue("$kind", brightest(renderer, 0) > 240)
        }
    }

    @Test
    fun `a held word's glow keeps behind the light, so no letter brightens, dims and brightens again`() {
        val renderer = page(LyricsKind.SYLLABLE)
        var clock = 1_000_000_000L
        val unit = renderer.layout.lines[0].units.last()
        val last = unit.letters!!.last()
        val inked = ArrayList<Int>()
        for (ms in 0..1_880 step 16) {
            bitmap.eraseColor(0); clock += 16_000_000L; renderer.draw(Canvas(bitmap), ms, clock)
            if (ms < unit.startMs) continue
            val top = (renderer.layout.lines[0].top - renderer.scrollY).toInt()
            val from = (renderer.contentLeftPx + last.x).toInt()
            inked += (from until (from + last.width).toInt()).sumOf { x -> (top - 6 until top + 46).sumOf { y -> Color.alpha(bitmap.getPixel(x.coerceIn(0, 399), y.coerceIn(0, 599))) } }
        }
        val most = inked.max()
        val steps = inked.zipWithNext { a, b -> b - a }
        // Up to its brightest without going back, and then only the glow lets go, a little at a time. In type
        // this small, a letter settling onto the next pixel is a step of its own.
        assertTrue("$inked", steps.take(inked.indexOf(most)).all { it > -most * 0.01f })
        assertTrue("$inked", steps.all { it > -most * 0.06f } && inked.last() > most * 0.8f)
        assertTrue(most > inked.first() * 2)
    }

    @Test
    fun `the lines below follow the page a little late, and a paused page waits for them`() {
        val renderer = page(LyricsKind.SYLLABLE)
        var clock = 1_000_000_000L
        var ms = 0
        while (ms < 1_990) { clock += 16_000_000L; renderer.draw(Canvas(bitmap), ms, clock); ms += 16 }
        val scrollBefore = renderer.scrollY
        while (ms < 2_100) { clock += 16_000_000L; renderer.draw(Canvas(bitmap), ms, clock); ms += 16 }
        assertTrue(renderer.isSettling)
        // Mid-way, the line under a finger is the one drawn there: the last ones have not set off yet.
        val far = renderer.layout.lines[4]
        assertTrue(renderer.scrollY - scrollBefore > 4f)
        assertEquals(4, renderer.lineAtViewY(far.bottom - 3f - scrollBefore)?.index)
        repeat(400) { clock += 16_000_000L; renderer.draw(Canvas(bitmap), ms, clock) }
        assertTrue(!renderer.isSettling)
    }

    @Test
    fun `the background is opaque, moves, and fades between covers`() {
        val red = FloatArray(128 * 128 * 3) { if (it % 3 == 0) (it / 3 % 128) / 128f else 0f }
        val blue = FloatArray(128 * 128 * 3) { if (it % 3 == 2) 0.8f else 0f }
        fun frame(next: FloatArray?, blend: Float, time: Float) = IntArray(36 * 64).also { Flow.render(it, 36, 64, red, next, blend, time) }
        val first = frame(null, 0f, 0f)
        assertTrue(first.all { Color.alpha(it) == 255 })
        assertNotEquals(first.toList(), frame(null, 0f, 5f).toList())
        assertEquals(frame(null, 0f, 0f).toList(), first.toList())
        assertTrue(frame(blue, 1f, 0f).all { Color.blue(it) > Color.red(it) })
    }
}
