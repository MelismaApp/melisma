package com.melisma.app.media

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PendingSeekTest {

    private val seek = PendingSeek("session", "song", fromMs = 60_000, toMs = 20_000, atElapsedRealtime = 1_000)

    private fun report(positionMs: Long, at: Long, playing: Boolean = true) =
        PlaybackPosition(playing, positionMs, at, 1f, 200_000)

    @Test
    fun `a report from before the seek is known for one`() {
        assertTrue(seek.predates(report(59_000, at = 0), nowElapsed = 1_100))
        assertTrue("carried along with a new cover", seek.predates(report(60_900, at = 1_900), nowElapsed = 1_900))
    }

    @Test
    fun `the player's answer is taken`() {
        assertFalse(seek.predates(report(20_000, at = 1_200), nowElapsed = 1_300))
        assertFalse("loading first", seek.predates(report(20_000, at = 1_200, playing = false), nowElapsed = 2_000))
        assertFalse("somewhere else altogether", seek.predates(report(100_000, at = 1_200), nowElapsed = 1_300))
        assertFalse("a line too close to tell apart", PendingSeek("s", "song", 60_000, 60_500, 1_000).predates(report(60_100, 1_100), 1_100))
    }

    @Test
    fun `a player that refused is believed in the end`() {
        assertFalse(seek.predates(report(62_000, at = 3_000), nowElapsed = 3_000))
        assertTrue(seek.isOver(3_000))
    }
}
