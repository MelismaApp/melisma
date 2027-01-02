package com.melisma.app.media

import android.media.AudioDeviceInfo
import android.media.session.PlaybackState
import com.melisma.app.ui.components.nearlyOver
import com.melisma.app.settings.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpNextTest {

    private fun song(title: String, artist: String = "Marrow") = TrackInfo(title, artist, "", 0)
    @Test
    fun `how much of the queue is looked up early`() {
        val queued = upNext(queue, 10, song("One"))
        fun early(next: Boolean, more: Boolean) =
            lookUpEarly(queued, Settings(prefetchNextTrack = next, prefetchQueue = more)).map { it.title }
        assertEquals(listOf("Two"), early(next = true, more = false))
        assertEquals(listOf("Two", "Three", "Four", "Five"), early(next = true, more = true))
        assertEquals("off is off", emptyList<String>(), early(next = false, more = true))
    }

    private val queue = listOf("One", "Two", "Three", "Four", "Five", "Six").mapIndexed { i, title -> QueueEntry(i + 10L, song(title)) }

    @Test
    fun `the songs after the one the player says is playing`() {
        assertEquals(listOf("Two", "Three", "Four", "Five"), upNext(queue, 10, song("One")).map { it.track.title })
        assertEquals(listOf("Six"), upNext(queue, 14, song("Five")).map { it.track.title })
        assertEquals(emptyList<QueueEntry>(), upNext(queue, 15, song("Six")))
    }

    @Test
    fun `one that does not say is gone by the song's name, unless that is not enough`() {
        assertEquals("Four", upNext(queue, null, song("Three")).first().track.title)
        assertEquals("Four", upNext(queue, -1, song("Three")).first().track.title)
        assertEquals(emptyList<QueueEntry>(), upNext(queue, null, song("Elsewhere")))
        assertEquals("two of that name", emptyList<QueueEntry>(), upNext(queue + QueueEntry(20, song("Three")), null, song("Three")))
        assertEquals(emptyList<QueueEntry>(), upNext(queue, null, null))
    }

    @Test
    fun `a song tapped is jumped to where the player allows it, and skipped to where it does not`() {
        val queued = upNext(queue, 10, song("One"))
        val next = PlaybackState.ACTION_SKIP_TO_NEXT
        assertEquals(QueueJump.To(13), jumpTo(queued[2], queued, next or PlaybackState.ACTION_SKIP_TO_QUEUE_ITEM))
        assertEquals(QueueJump.Skip(1), jumpTo(queued[0], queued, next))
        assertEquals(QueueJump.Skip(3), jumpTo(queued[2], queued, next))
        assertEquals(null, jumpTo(queued[2], queued, PlaybackState.ACTION_PLAY))
        assertEquals("gone from the queue since", null, jumpTo(QueueEntry(30, song("Elsewhere")), queued, next))
    }

    @Test
    fun `an entry with no name is not shown, and is still a press of next away`() {
        val queued = upNext(listOf(queue[0], QueueEntry(20, song("")), queue[1]), 10, song("One"))
        assertEquals(listOf("Two"), queued.map { it.track.title })
        assertEquals(QueueJump.Skip(2), jumpTo(queued[0], queued, PlaybackState.ACTION_SKIP_TO_NEXT))
    }

    @Test
    fun `a song behind a long run of entries with no name is only jumped to, never pressed all the way to`() {
        val far = upNext(listOf(queue[0]) + List(100) { QueueEntry(100L + it, song("")) } + queue[1], 10, song("One"))
        assertEquals(null, jumpTo(far[0], far, PlaybackState.ACTION_SKIP_TO_NEXT))
        assertFalse(far[0].reachable(Transport(skipNext = true)))
        assertEquals(QueueJump.To(11), jumpTo(far[0], far, PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_QUEUE_ITEM))
        assertTrue(far[0].reachable(Transport(skipNext = true, skipToQueued = true)))
        val near = upNext(queue, 10, song("One"))
        assertTrue(near.all { it.reachable(Transport(skipNext = true)) })
        assertFalse(near[0].reachable(Transport(playPause = true)))
    }

    @Test
    fun `a song queued twice is played where it was tapped, even once the queue has moved on`() {
        val twice = queue.take(3) + QueueEntry(20, song("Two"))
        val shown = upNext(twice, 10, song("One"))
        val next = PlaybackState.ACTION_SKIP_TO_NEXT
        assertEquals(QueueJump.Skip(3), jumpTo(shown[2], shown, next))
        assertEquals(QueueJump.To(20), jumpTo(shown[2], shown, PlaybackState.ACTION_SKIP_TO_QUEUE_ITEM))
        assertEquals(QueueJump.Skip(2), jumpTo(shown[2], upNext(twice, 11, song("Two")), next))
    }

    @Test
    fun `it is said near the end, and not all through a short song`() {
        assertTrue(nearlyOver(185_000, 200_000))
        assertFalse(nearlyOver(100_000, 200_000))
        assertFalse("past the end", nearlyOver(200_001, 200_000))
        assertFalse(nearlyOver(20_000, 30_000))
        assertFalse("no length", nearlyOver(5_000, 0))
    }

    @Test
    fun `headphones go by their own name and the speaker by none`() {
        assertEquals("Some Buds", AudioOutputs.outputName(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, " Some Buds "))
        assertEquals("Bluetooth", AudioOutputs.outputName(AudioDeviceInfo.TYPE_BLE_HEADSET, null))
        assertEquals("Wired headphones", AudioOutputs.outputName(AudioDeviceInfo.TYPE_WIRED_HEADSET, "Pixel"))
        assertEquals("HDMI", AudioOutputs.outputName(AudioDeviceInfo.TYPE_HDMI, "TV"))
        assertEquals(AudioOutputs.SPEAKER, AudioOutputs.outputName(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, "Pixel"))
    }
}
