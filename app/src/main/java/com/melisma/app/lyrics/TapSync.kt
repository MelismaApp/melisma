package com.melisma.app.lyrics

import kotlin.math.abs

/**
 * An offset worked out from taps made as each line is heard to start.
 *
 * Each tap says how far the player's clock was from the line it was meant for, and the middle one of
 * them is taken, so a tap that was early, late or for no line at all does not count for much.
 */
class TapSync(
    /** When each line starts, in order. */
    private val starts: List<Int>,
    /** The offset in use when it began. */
    private val was: Int,
) {
    private val said = ArrayList<Int>()

    /** How many taps were near enough to a line to count. */
    val taps: Int get() = said.size

    /** What to use, once there are enough taps to say. */
    val offset: Int? get() = if (said.size < NEEDED) null else Math.round(middle() / 10f) * 10

    /** A tap with the player at [playerMs]. False when no line starts near there. */
    fun tap(playerMs: Long): Boolean {
        val expected = playerMs + if (said.isEmpty()) was else middle()
        val line = starts.minByOrNull { abs(it - expected) } ?: return false
        if (abs(line - expected) > REACH_MS) return false
        said += (line - playerMs).toInt()
        return true
    }

    private fun middle(): Int = said.sorted().let { (it[(it.size - 1) / 2] + it[it.size / 2]) / 2 }

    companion object {
        const val NEEDED = 3
        private const val REACH_MS = 2_000
    }
}
