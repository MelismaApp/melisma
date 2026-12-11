package com.melisma.app.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A song given an offset of its own keeps it, and it is added to the phone's rather than replacing
 * it: the two correct different things.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TrackOffsetTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val store = SettingsStore(context).also {
        context.getSharedPreferences("melisma", Context.MODE_PRIVATE).edit().clear().commit()
    }

    private val key = "Live at Budokan\t|某人|214"

    @Test
    fun `an offset is kept per song and survives a restart`() {
        store.setTrackOffset(key, -400)
        store.setTrackOffset("other", 250)

        assertEquals(-400, store.current.trackOffsets[key])
        assertEquals(-400, SettingsStore(context).current.trackOffsets[key])
        assertEquals(250, store.current.trackOffsets["other"])
    }

    @Test
    fun `it is added to the phone's offset, not used instead of it`() {
        store.setSyncOffset(-100)
        store.setTrackOffset(key, -400)

        assertEquals(-500, store.current.offsetFor(key))
        // A song that was never given one follows the phone's alone.
        assertEquals(-100, store.current.offsetFor("untouched"))
        assertEquals(-100, store.current.offsetFor(null))
    }

    @Test
    fun `zero forgets the song rather than storing it`() {
        store.setTrackOffset(key, 300)
        store.setTrackOffset(key, 0)

        assertTrue(store.current.trackOffsets.isEmpty())
        assertEquals(0, store.current.offsetFor(key))
    }

    @Test
    fun `an offset beyond the range is brought back into it`() {
        store.setTrackOffset(key, Int.MAX_VALUE)
        assertEquals(SettingsStore.SYNC_OFFSET_RANGE.last, store.current.trackOffsets[key])

        store.setTrackOffset(key, Int.MIN_VALUE)
        assertEquals(SettingsStore.SYNC_OFFSET_RANGE.first, store.current.trackOffsets[key])
    }

    @Test
    fun `a stored line that is not a number, or is out of range, is ignored`() {
        context.getSharedPreferences("melisma", Context.MODE_PRIVATE).edit()
            .putStringSet(
                SettingsStore.KEY_TRACK_OFFSETS,
                setOf("good\t-250", "bad\tsoon", "huge\t99999999", "nokey", "empty\t"),
            )
            .commit()

        val offsets = SettingsStore(context).current.trackOffsets
        assertEquals(mapOf("good" to -250), offsets)
    }
}
