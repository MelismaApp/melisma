package com.melisma.app.ui.background

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The port of Kawarp, Spicy Lyrics' background renderer.
 *
 * Reported as "Living looks different from Spicy Lyrics". Against the same cover — QUEEN by Kanaria,
 * blue at the edges with a grey figure and a red rose in the middle — Spicy's background sampled a
 * deep blue, rgb(0–19, 3–18, 166), and the app's a muddy brown. The old renderer over-scaled the
 * cover 2.6× so its edges were pushed off-screen, leaving the grey and red middle to average into
 * brown. Kawarp shows the whole cover, blurred, and the port sampled rgb(0–21, 0–13, 166).
 */
class KawarpTest {

    private fun image(size: Int, pixel: (x: Int, y: Int) -> Int) =
        IntArray(size * size) { pixel(it % size, it / size) }

    private fun rgb(p: Int) = Triple(p shr 16 and 255, p shr 8 and 255, p and 255)

    @Test
    fun `a cover with blue edges and a grey middle stays blue, which is the report`() {
        // The shape of QUEEN: blue all round, a grey figure in the centre, a red spot in it.
        val size = 256
        val cover = image(size) { x, y ->
            val dx = x - size / 2
            val dy = y - size / 2
            when {
                dx * dx + dy * dy < 20 * 20 -> 0xFFD0203A.toInt()
                abs(dx) < size / 4 && abs(dy) < size / 4 -> 0xFF8C8C96.toInt()
                else -> 0xFF1E28C8.toInt()
            }
        }
        val field = Kawarp.blurred(cover, size, size)
        val out = IntArray(72 * 128)
        Kawarp.render(out, 72, 128, field, null, 0f, 0f)

        // Every corner, where the old renderer put the grey middle.
        for (p in listOf(out[0], out[71], out[127 * 72], out[127 * 72 + 71])) {
            val (r, g, b) = rgb(p)
            assertTrue("corner should be blue, was ($r,$g,$b)", b > 3 * maxOf(r, g, 1))
        }
    }

    @Test
    fun `a pure blue cover comes out as the stylesheet's saturated, darkened blue`() {
        // Kawarp's saturation and Spicy's saturate(2.5) push blue to full, brightness(0.65) takes
        // it to 166 — the exact value Spicy's background measured at.
        val field = Kawarp.blurred(image(64) { _, _ -> 0xFF0000FF.toInt() }, 64, 64)
        val out = IntArray(16 * 16)
        Kawarp.render(out, 16, 16, field, null, 0f, 0f)
        assertEquals(Triple(0, 0, 166), rgb(out[8 * 16 + 8]))
    }

    @Test
    fun `blurring preserves a flat colour`() {
        val grey = 0xFF808080.toInt()
        val field = Kawarp.blurred(image(128) { _, _ -> grey }, 128, 128)
        assertTrue(field.all { abs(it - 128f / 255f) < 1e-4f })
    }

    @Test
    fun `the crossfade runs from the old cover to the new`() {
        val red = Kawarp.blurred(image(32) { _, _ -> 0xFFFF0000.toInt() }, 32, 32)
        val blue = Kawarp.blurred(image(32) { _, _ -> 0xFF0000FF.toInt() }, 32, 32)
        val start = IntArray(4)
        val end = IntArray(4)
        val alone = IntArray(4)
        Kawarp.render(start, 2, 2, red, blue, 0f, 3f)
        Kawarp.render(end, 2, 2, red, blue, 1f, 3f)
        Kawarp.render(alone, 2, 2, blue, null, 0f, 3f)
        assertTrue(rgb(start[0]).first > rgb(start[0]).third)
        assertEquals(alone.toList(), end.toList())
    }

    @Test
    fun `the easing is Kawarp's cosine`() {
        assertEquals(0f, Kawarp.ease(0f), 1e-6f)
        assertEquals(0.5f, Kawarp.ease(0.5f), 1e-6f)
        assertEquals(1f, Kawarp.ease(1f), 1e-6f)
    }

    @Test
    fun `the noise is the shader's`() {
        // Zero at the lattice origin by construction, and bounded, like the GLSL original.
        assertEquals(0f, Kawarp.snoise(0f, 0f), 1e-6f)
        var peak = 0f
        for (i in 0 until 400) {
            val v = Kawarp.snoise(i * 0.137f, i * 0.071f + 3f)
            peak = maxOf(peak, abs(v))
        }
        assertTrue("simplex noise should stay within ±1, peaked at $peak", peak <= 1.01f)
        assertTrue("and should actually vary", peak > 0.3f)
    }

    @Test
    fun `time moves the picture`() {
        val size = 64
        val cover = image(size) { x, _ -> if (x < size / 2) 0xFFFF0000.toInt() else 0xFF0000FF.toInt() }
        val field = Kawarp.blurred(cover, size, size)
        val before = IntArray(32 * 32)
        val after = IntArray(32 * 32)
        Kawarp.render(before, 32, 32, field, null, 0f, 0f)
        Kawarp.render(after, 32, 32, field, null, 0f, 60f)
        assertTrue(before.indices.any { before[it] != after[it] })
    }

    // ---- the optimised renderer against the plain one ----

    /** A cover with structure in every channel, so a wrong tap or a swapped channel shows. */
    private fun busyField(seed: Int): FloatArray {
        val size = 96
        val cover = image(size) { x, y ->
            val r = (x * 5 + seed * 31) and 255
            val g = (y * 7 + x * 3) and 255
            val b = ((x xor y) * 4 + seed * 17) and 255
            (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        return Kawarp.blurred(cover, size, size)
    }

    @Test
    fun `the rendered frame matches the straightforward renderer within one level`() {
        val from = busyField(1)
        val to = busyField(2)
        for ((width, height) in listOf(128 to 72, 72 to 128, 5 to 3)) {
            for (blend in listOf(0f, 0.37f, 1f)) {
                for (time in listOf(0f, 12.5f, 400f)) {
                    val got = IntArray(width * height)
                    val want = IntArray(width * height)
                    val next = if (blend == 0f) null else to
                    Kawarp.render(got, width, height, from, next, blend, time)
                    ReferenceKawarp.render(want, width, height, from, next, blend, time)
                    for (i in got.indices) {
                        val (r, g, b) = rgb(got[i])
                        val (wr, wg, wb) = rgb(want[i])
                        assertTrue(
                            "pixel $i of ${width}x$height at blend $blend, time $time: " +
                                "($r,$g,$b) against ($wr,$wg,$wb)",
                            abs(r - wr) <= 1 && abs(g - wg) <= 1 && abs(b - wb) <= 1,
                        )
                    }
                }
            }
        }
    }

    @Test
    fun `the folded shade is what the two gradients leave`() {
        // Composited black at alpha a over a pixel leaves (1 - a) of it, which is all the
        // drawn gradients do; they were Brush ramps of 0.3 -> 0 over the top 28% and
        // 0 -> 0.55 over the bottom 55%.
        val field = busyField(3)
        val width = 16
        val height = 64
        val plain = IntArray(width * height)
        val shaded = IntArray(width * height)
        Kawarp.render(plain, width, height, field, null, 0f, 5f)
        Kawarp.render(shaded, width, height, field, null, 0f, 5f, shaded = true)
        for (y in 0 until height) {
            val v = (y + 0.5f) / height
            val alphaTop = if (v < 0.28f) 0.3f * (1f - v / 0.28f) else 0f
            val alphaBottom = if (v > 0.45f) 0.55f * (v - 0.45f) / 0.55f else 0f
            val keep = (1f - alphaTop) * (1f - alphaBottom)
            for (x in 0 until width) {
                val (r, g, b) = rgb(plain[y * width + x])
                val (sr, sg, sb) = rgb(shaded[y * width + x])
                assertTrue("row $y: $r*$keep vs $sr", abs(r * keep - sr) <= 1.01f)
                assertTrue("row $y: $g*$keep vs $sg", abs(g * keep - sg) <= 1.01f)
                assertTrue("row $y: $b*$keep vs $sb", abs(b * keep - sb) <= 1.01f)
            }
        }
    }
}

/** [Kawarp.render] as it was before it was tuned: per-pixel everything, through arrays. */
private object ReferenceKawarp {
    private const val SIZE = Kawarp.SIZE
    private const val GRID = 17

    fun render(
        out: IntArray,
        outWidth: Int,
        outHeight: Int,
        current: FloatArray,
        next: FloatArray?,
        blend: Float,
        time: Float,
    ) {
        val warpX = FloatArray(GRID * GRID)
        val warpY = FloatArray(GRID * GRID)
        Kawarp.warpGrid(time * 0.05f, warpX, warpY)

        val mixing = next != null && blend > 0f
        val rgb = FloatArray(3)
        val other = FloatArray(3)
        val step = GRID - 1

        for (y in 0 until outHeight) {
            val v = (y + 0.5f) / outHeight
            val gy = v * step
            val gy0 = min(gy.toInt(), step - 1)
            val ty = gy - gy0
            for (x in 0 until outWidth) {
                val u = (x + 0.5f) / outWidth
                val gx = u * step
                val gx0 = min(gx.toInt(), step - 1)
                val tx = gx - gx0

                val i00 = gy0 * GRID + gx0
                val dx = Kawarp.lerp2(warpX[i00], warpX[i00 + 1], warpX[i00 + GRID], warpX[i00 + GRID + 1], tx, ty)
                val dy = Kawarp.lerp2(warpY[i00], warpY[i00 + 1], warpY[i00 + GRID], warpY[i00 + GRID + 1], tx, ty)
                val su = (u + dx).coerceIn(0f, 1f)
                val sv = (v + dy).coerceIn(0f, 1f)

                sample(current, su * SIZE, sv * SIZE, rgb)
                if (mixing) {
                    sample(next!!, su * SIZE, sv * SIZE, other)
                    for (c in 0..2) rgb[c] += (other[c] - rgb[c]) * blend
                }
                out[y * outWidth + x] = finish(rgb, u - 0.5f, v - 0.5f)
            }
        }
    }

    private fun finish(rgb: FloatArray, cx: Float, cy: Float): Int {
        val vignette = 1f - (cx * cx + cy * cy) * 0.3f
        var r = rgb[0] * vignette
        var g = rgb[1] * vignette
        var b = rgb[2] * vignette
        val gray = r * 0.299f + g * 0.587f + b * 0.114f
        r = (gray + (r - gray) * 1.5f).coerceIn(0f, 1f)
        g = (gray + (g - gray) * 1.5f).coerceIn(0f, 1f)
        b = (gray + (b - gray) * 1.5f).coerceIn(0f, 1f)
        val s = 2.5f
        val r2 = (0.2126f + 0.7874f * s) * r + (0.7152f - 0.7152f * s) * g + (0.0722f - 0.0722f * s) * b
        val g2 = (0.2126f - 0.2126f * s) * r + (0.7152f + 0.2848f * s) * g + (0.0722f - 0.0722f * s) * b
        val b2 = (0.2126f - 0.2126f * s) * r + (0.7152f - 0.7152f * s) * g + (0.0722f + 0.9278f * s) * b
        fun channel(value: Float) = (value.coerceIn(0f, 1f) * 0.65f * 255f + 0.5f).toInt()
        return (0xFF shl 24) or (channel(r2) shl 16) or (channel(g2) shl 8) or channel(b2)
    }

    private fun sample(texture: FloatArray, px: Float, py: Float, out: FloatArray) {
        val fx = px - 0.5f
        val fy = py - 0.5f
        val x0f = floor(fx)
        val y0f = floor(fy)
        val tx = fx - x0f
        val ty = fy - y0f
        val x0 = x0f.toInt().coerceIn(0, SIZE - 1)
        val y0 = y0f.toInt().coerceIn(0, SIZE - 1)
        val x1 = (x0f.toInt() + 1).coerceIn(0, SIZE - 1)
        val y1 = (y0f.toInt() + 1).coerceIn(0, SIZE - 1)
        val i00 = (y0 * SIZE + x0) * 3
        val i10 = (y0 * SIZE + x1) * 3
        val i01 = (y1 * SIZE + x0) * 3
        val i11 = (y1 * SIZE + x1) * 3
        for (c in 0..2) {
            out[c] = Kawarp.lerp2(texture[i00 + c], texture[i10 + c], texture[i01 + c], texture[i11 + c], tx, ty)
        }
    }
}
