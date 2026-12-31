package com.melisma.app.ui.lyrics

/**
 * Where the light has got to along a line in Flow, as one distance through all its words.
 *
 * The words' own timings are the only thing it goes by, joined into a curve rather than a run of
 * straight pieces: it hurries through quick words, slows into a held one and stops where the singer
 * breathes, without the change of pace showing as a jerk. The curve is a monotone cubic, so it never
 * goes back and is exactly at the edge of each word when that word begins and ends.
 */
internal class FlowSweep(units: List<PlacedUnit>) {

    /** How far along the line each unit begins. */
    val begins = FloatArray(units.size)
    val length: Float

    private val times: FloatArray
    private val places: FloatArray
    private val slopes: FloatArray

    init {
        val t = ArrayList<Float>(units.size * 2)
        val x = ArrayList<Float>(units.size * 2)
        var along = 0f
        for ((i, unit) in units.withIndex()) {
            begins[i] = along
            val last = t.lastOrNull()
            // A breath is a gap worth stopping for; less than that is only how the timing was typed.
            if (last == null || unit.startMs - last > BREATH_MS) {
                t += unit.startMs.toFloat()
                x += along
            }
            along += unit.width
            val next = units.getOrNull(i + 1)?.startMs
            val end = if (next != null && next - unit.endMs <= BREATH_MS) next else unit.endMs
            // Two words at once, or one with no length, still take their turn.
            t += maxOf(end.toFloat(), t.last() + 1f)
            x += along
        }
        length = along
        times = t.toFloatArray()
        places = x.toFloatArray()
        slopes = FloatArray(times.size)
        val steep = FloatArray((times.size - 1).coerceAtLeast(0)) { (places[it + 1] - places[it]) / (times[it + 1] - times[it]) }
        for (i in slopes.indices) {
            val before = steep.getOrNull(i - 1)
            val after = steep.getOrNull(i)
            slopes[i] = when {
                before == null -> after ?: 0f
                after == null -> before
                before <= 0f || after <= 0f -> 0f
                else -> 2f * before * after / (before + after)
            }
        }
    }

    /** How far along the line the light is at [positionMs]. */
    fun at(positionMs: Int): Float {
        if (times.isEmpty() || positionMs <= times[0]) return 0f
        if (positionMs >= times.last()) return length
        var i = times.binarySearch(positionMs.toFloat())
        if (i < 0) i = -i - 2
        val span = times[i + 1] - times[i]
        val u = (positionMs - times[i]) / span
        val u2 = u * u
        val u3 = u2 * u
        return places[i] * (2 * u3 - 3 * u2 + 1) + slopes[i] * span * (u3 - 2 * u2 + u) +
            places[i + 1] * (3 * u2 - 2 * u3) + slopes[i + 1] * span * (u3 - u2)
    }

    private companion object {
        const val BREATH_MS = 120f
    }
}
