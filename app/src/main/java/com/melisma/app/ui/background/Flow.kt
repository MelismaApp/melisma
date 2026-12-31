package com.melisma.app.ui.background

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The background that goes with Flow: the blurred cover turning slowly, with two smaller copies of it
 * circling over it the other ways, so a colour from one corner of the picture wanders the screen as a
 * soft light. Darker and calmer than [Kawarp], and worked out the same way: a small frame, scaled up.
 */
internal object Flow {

    private const val SIZE = 128
    private const val SATURATION = 1.55f
    private const val BRIGHTNESS = 0.6f

    /** One copy of the cover: how wide its disc is, how far out it circles, and how fast. */
    private class Copy(val radius: Float, val orbit: Float, val orbitSpeed: Float, val spin: Float, val phase: Float)

    private val copies = listOf(
        Copy(radius = 0.85f, orbit = 0.45f, orbitSpeed = 0.11f, spin = -0.17f, phase = 0.6f),
        Copy(radius = 0.62f, orbit = 0.6f, orbitSpeed = -0.16f, spin = 0.23f, phase = 3.4f),
    )

    /** As [Kawarp.render]. */
    fun render(
        out: IntArray,
        outWidth: Int,
        outHeight: Int,
        current: FloatArray,
        next: FloatArray?,
        blend: Float,
        time: Float,
    ) {
        // From the middle, with every corner 1 away.
        val unit = 2f / sqrt((outWidth * outWidth + outHeight * outHeight).toFloat())
        val t = time % (200f * PI.toFloat())
        val turn = t * 0.13f
        val cosA = cos(turn)
        val sinA = sin(turn)
        val n = copies.size
        val centreX = FloatArray(n)
        val centreY = FloatArray(n)
        val cosB = FloatArray(n)
        val sinB = FloatArray(n)
        for (i in 0 until n) {
            val c = copies[i]
            val around = c.phase + t * c.orbitSpeed
            // The screen is longer one way than the other, and the circle with it.
            centreX[i] = cos(around) * c.orbit * outWidth * unit
            centreY[i] = sin(around) * c.orbit * outHeight * unit
            cosB[i] = cos(c.phase + t * c.spin)
            sinB[i] = sin(c.phase + t * c.spin)
        }
        val rgb = FloatArray(3)
        val over = FloatArray(3)
        for (y in 0 until outHeight) {
            val shade = Kawarp.rowShade((y + 0.5f) / outHeight) * BRIGHTNESS
            val py = (y + 0.5f - outHeight / 2f) * unit
            for (x in 0 until outWidth) {
                val px = (x + 0.5f - outWidth / 2f) * unit
                sample(current, next, blend, px * cosA - py * sinA, px * sinA + py * cosA, rgb)
                for (i in 0 until n) {
                    val dx = (px - centreX[i]) / copies[i].radius
                    val dy = (py - centreY[i]) / copies[i].radius
                    val far = dx * dx + dy * dy
                    if (far >= 1f) continue
                    val edge = 1f - far
                    val cover = edge * edge * (3f - 2f * edge) * 0.9f
                    sample(current, next, blend, dx * cosB[i] - dy * sinB[i], dx * sinB[i] + dy * cosB[i], over)
                    for (k in 0..2) rgb[k] += (over[k] - rgb[k]) * cover
                }
                val luma = rgb[0] * 0.2126f + rgb[1] * 0.7152f + rgb[2] * 0.0722f
                // Brightness is held back where there is a lot of it: a white cover is not a white screen.
                val held = shade / (0.75f + 0.7f * luma)
                var colour = 0xFF
                for (k in 0..2) {
                    val v = ((luma + (rgb[k] - luma) * SATURATION) * held).coerceIn(0f, 1f)
                    colour = (colour shl 8) or (v * 255f + 0.5f).toInt()
                }
                out[y * outWidth + x] = colour
            }
        }
    }

    /** The cover at ([x], [y]) from its middle, where 1 is just past an edge and short of a corner. */
    private fun sample(cover: FloatArray, next: FloatArray?, blend: Float, x: Float, y: Float, into: FloatArray) {
        val fx = ((0.5f + x * 0.6f) * SIZE - 0.5f).coerceIn(0f, SIZE - 1.001f)
        val fy = ((0.5f + y * 0.6f) * SIZE - 0.5f).coerceIn(0f, SIZE - 1.001f)
        val x0 = floor(fx).toInt()
        val y0 = floor(fy).toInt()
        val sx = fx - x0
        val sy = fy - y0
        val at = (y0 * SIZE + x0) * 3
        for (k in 0..2) {
            var v = mix(cover, at + k, sx, sy)
            if (next != null && blend > 0f) v += (mix(next, at + k, sx, sy) - v) * blend
            into[k] = v
        }
    }

    private fun mix(from: FloatArray, at: Int, sx: Float, sy: Float): Float {
        val top = from[at] + (from[at + 3] - from[at]) * sx
        val bottom = from[at + SIZE * 3] + (from[at + SIZE * 3 + 3] - from[at + SIZE * 3]) * sx
        return top + (bottom - top) * sy
    }
}
