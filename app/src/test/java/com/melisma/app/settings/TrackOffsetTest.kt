package com.melisma.app.settings

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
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

    @Test
    fun `the car's own is added on the car's screen and nowhere else`() {
        store.setSyncOffset(-100)
        store.setTrackOffset(key, -400)
        store.setCarSyncOffset(-250)

        assertEquals(-750, store.current.carOffsetFor(key))
        assertEquals(-500, store.current.offsetFor(key))
        assertEquals(-250, SettingsStore(context).current.carSyncOffsetMs)
        // A television is not a car, whoever's phone its settings came from.
        assertTrue("car_sync_offset_ms" !in store.settingsForTelevision())
        assertTrue("car_sync_offset_ms" in store.exportableSettings())

        store.setCarSyncOffset(Int.MIN_VALUE)
        assertEquals(SettingsStore.SYNC_OFFSET_RANGE.first, store.current.carSyncOffsetMs)
    }

    @Test
    fun `each pair of headphones keeps its own, starting from the one there was before`() {
        store.setSyncOffset(-200)
        store.setAudioOutput("Some Buds")
        assertEquals(-200, store.current.syncOffsetMs)
        store.setSyncOffset(-350)
        store.setAudioOutput("speaker")
        store.setSyncOffset(0)
        assertEquals(0, store.current.offsetFor(null))

        store.setAudioOutput("Some Buds")
        assertEquals(-350, store.current.offsetFor(null))
        store.setAudioOutput("Never seen")
        assertEquals(-200, store.current.offsetFor(null))
        // Kept in a backup, and not sent to a television, which is not heard through them.
        assertTrue("output_offsets" in store.exportableSettings())
        assertTrue("output_offsets" !in store.settingsForTelevision())
    }

    @Test
    fun `the bar holds what it is told to`() {
        val usual = setOf(BarButton.ROMANIZATION, BarButton.TRANSLATION, BarButton.CINEMA, BarButton.SETTINGS)
        assertEquals(usual, store.current.barButtons)
        store.setBarButton(BarButton.SEARCH, true)
        store.setBarButton(BarButton.CINEMA, false)
        assertEquals(usual + BarButton.SEARCH - BarButton.CINEMA, SettingsStore(context).current.barButtons)
        BarButton.entries.forEach { store.setBarButton(it, false) }
        assertEquals(emptySet<BarButton>(), SettingsStore(context).current.barButtons)
    }

    @Test
    fun `a television's bar starts with the screensaver too`() {
        shadowOf(context.getSystemService(UiModeManager::class.java)).setCurrentModeType(Configuration.UI_MODE_TYPE_TELEVISION)
        assertEquals(BarButton.USUAL + BarButton.SCREENSAVER, SettingsStore(context).current.barButtons)
    }

    @Test
    fun `each car keeps its own, and those that do not say share one`() {
        store.setCarName(null)
        store.setCarSyncOffset(-200)

        store.setCarName("Toyota Corolla 2021")
        // Nothing of its own yet, so it starts from what the others have.
        assertEquals(-200, store.current.carSyncOffsetMs)
        store.setCarSyncOffset(0)
        store.setCarName("Honda Fit")
        store.setCarSyncOffset(-700)

        store.setCarName("Toyota Corolla 2021")
        assertEquals(0, store.current.carSyncOffsetMs)
        assertEquals(-700, store.apply { setCarName("Honda Fit") }.current.carOffsetFor(null))
        store.setCarName(null)
        assertEquals(-200, store.current.carSyncOffsetMs)

        // The offsets are worth keeping; which car the phone was in is not.
        assertTrue("car_offsets" in store.exportableSettings())
        assertTrue("car_name" !in store.exportableSettings())
        assertTrue("car_offsets" !in store.settingsForTelevision())
    }

    @Test
    fun `the car's text size is kept in range`() {
        assertEquals(1.25f, store.current.carTextScale, 0f)
        store.setCarTextScale(9f)
        assertEquals(1.6f, SettingsStore(context).current.carTextScale, 0f)
    }
}
