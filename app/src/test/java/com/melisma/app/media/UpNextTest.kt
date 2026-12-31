package com.melisma.app.media

import android.media.AudioDeviceInfo
import android.media.session.PlaybackState
import com.melisma.app.ui.components.nearlyOver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpNextTest {

    private fun song(title: String, artist: String = "Marrow") = TrackInfo(title, artist, "", 0)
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
        assertEquals(QueueJump.To(13), jumpTo(song("Four"), queued, next or PlaybackState.ACTION_SKIP_TO_QUEUE_ITEM))
        assertEquals(QueueJump.Skip(1), jumpTo(song("Two"), queued, next))
        assertEquals(QueueJump.Skip(3), jumpTo(song("Four"), queued, next))
        assertEquals(null, jumpTo(song("Four"), queued, PlaybackState.ACTION_PLAY))
        assertEquals("gone from the queue since", null, jumpTo(song("Elsewhere"), queued, next))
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
