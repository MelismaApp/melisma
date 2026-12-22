package com.melisma.app.ui.lyrics

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/**
 * A unit the sweep has not reached, or has passed, is drawn in one flat colour rather than
 * through a gradient whose band lies off the glyphs. That has to look the same, and the reason it
 * stops at a glowing unit is here too.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class SolidFillTest {

    private val dim = Color.argb(89, 255, 255, 255)

    private fun draw(glow: Boolean, setup: (Paint) -> Unit): IntArray {
        val bitmap = Bitmap.createBitmap(200, 80, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(40, 10, 120))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.textSize = 40f
        paint.isSubpixelText = true
        setup(paint)
        if (glow) paint.setShadowLayer(6f, 0f, 0f, Color.argb(80, 255, 255, 255))
        canvas.drawText("Mama go", 10f, 50f, paint)
        val out = IntArray(200 * 80)
        bitmap.getPixels(out, 0, 200, 0, 0, 200, 80)
        return out
    }

    private fun worstDifference(a: IntArray, b: IntArray): Int {
        var worst = 0
        for (i in a.indices) {
            for (shift in listOf(0, 8, 16)) {
                worst = maxOf(worst, abs((a[i] shr shift and 255) - (b[i] shr shift and 255)))
            }
        }
        return worst
    }

    private fun gradient() =
        LinearGradient(0f, 0f, 0f, 8f, Color.WHITE, dim, Shader.TileMode.CLAMP)

    @Test
    fun `a flat gradient and the colour it settles to draw the same`() {
        val shader = draw(glow = false) { it.shader = gradient() }
        val flat = draw(glow = false) { it.color = dim }
        assertTrue(worstDifference(shader, flat) <= 1)
    }

    @Test
    fun `under a glow they do not, which is why a glowing unit keeps its gradient`() {
        val shader = draw(glow = true) { it.shader = gradient() }
        val flat = draw(glow = true) { it.color = dim }
        assertTrue(worstDifference(shader, flat) > 8)
    }

    @Test
    fun `a blur recorded at full strength and faded as a layer is the blur at that strength, to rounding`() {
        // The cached line is drawn once with an opaque white shadow, and each frame's alpha is
        // applied to the whole layer; the direct path puts the alpha in the shadow's colour.
        val alpha = 0.4f
        val direct = draw(glow = false) {
            it.color = Color.TRANSPARENT
            it.setShadowLayer(5f, 0f, 0f, Color.argb((alpha * 255).toInt(), 255, 255, 255))
        }

        val layer = Bitmap.createBitmap(200, 80, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 40f
            isSubpixelText = true
            color = Color.TRANSPARENT
            setShadowLayer(5f, 0f, 0f, Color.WHITE)
        }
        Canvas(layer).drawText("Mama go", 10f, 50f, paint)
        val bitmap = Bitmap.createBitmap(200, 80, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.rgb(40, 10, 120))
        canvas.drawBitmap(layer, 0f, 0f, Paint().apply { this.alpha = (alpha * 255).toInt() })
        val cached = IntArray(200 * 80)
        bitmap.getPixels(cached, 0, 200, 0, 0, 200, 80)

        val worst = worstDifference(direct, cached)
        assertTrue("worst $worst", worst <= 3)
    }

    @Test
    fun `a recorded blur is not cast by an opaque colour`() {
        // Android 11 and older give an opaque shadow the alpha of its text, which is drawn clear:
        // every line but the one being sung disappeared. Nothing newer, this included, does that.
        assertTrue(Color.alpha(LyricsRenderer.RECORDED_SHADOW) in 250..254)
    }
}
