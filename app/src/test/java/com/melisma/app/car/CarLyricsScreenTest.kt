package com.melisma.app.car

import android.content.Context
import androidx.car.app.HandshakeInfo
import androidx.car.app.OnDoneCallback
import androidx.car.app.model.Action
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.MapWithContentTemplate
import androidx.car.app.testing.ScreenController
import androidx.car.app.testing.TestCarContext
import androidx.car.app.versioning.CarAppApiLevels
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import com.melisma.app.MelismaApp
import com.melisma.app.lyrics.LyricsState
import com.melisma.app.media.PlaybackPosition
import com.melisma.app.media.PlayerSnapshot
import com.melisma.app.media.TrackInfo
import com.melisma.app.media.Transport
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * The lyrics screen as a car asks for it, through the library's own checks.
 *
 * A template that breaks one of its rules throws when it is built, and in a car that is the app gone.
 * So what matters here is mostly that an answer comes back at all, for a player offering everything.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CarLyricsScreenTest {

    private val app = ApplicationProvider.getApplicationContext<Context>() as MelismaApp
    private val surface = CarSurfaceState()
    private val car = TestCarContext.createCarContext(app).apply {
        updateHandshakeInfo(HandshakeInfo("com.example.host", CarAppApiLevels.LEVEL_7))
    }

    @Before
    fun play() {
        File(app.filesDir, "local-lyrics").apply { mkdirs() }.resolve("paper_boats-marrow-30.lrc").writeText(WORDS)
        File(app.filesDir, "local-lyrics").resolve("paper_boats-marrow_vine-30.lrc").writeText(WORDS)
        publish(
            app.container.media, "_snapshot",
            PlayerSnapshot(
                track = TrackInfo("Paper Boats", "Marrow & Vine", "Small Hours", 60_000),
                playback = PlaybackPosition(isPlaying = false, positionMs = 1_000, durationMs = 60_000),
                transport = Transport(playPause = true, skipNext = true, skipPrevious = true, seek = true),
            ),
        )
        publish(app.container.media, "_permissionGranted", true)
        waitForWords()
    }

    /** Puts [value] where the app would have, had a player and a listener been there to say it. */
    private fun publish(owner: Any, field: String, value: Any) {
        val held = owner.javaClass.getDeclaredField(field).apply { isAccessible = true }.get(owner)
        @Suppress("UNCHECKED_CAST")
        (held as MutableStateFlow<Any>).value = value
    }

    /** Words of the user's own, which need no connection, and the time it takes to read them. */
    private fun waitForWords() = runBlocking {
        withTimeout(20_000) { app.container.lyrics.state.first { it is LyricsState.Loaded } }
    }

    private fun template(): Template {
        val controller = ScreenController(CarLyricsScreen(car, surface)).moveToState(Lifecycle.State.STARTED)
        return controller.screen.onGetTemplate()
    }

    @Test
    fun `the plain screen comes back for a player offering everything`() {
        val pane = template() as PaneTemplate

        assertEquals("Paper boats along the kitchen floor", pane.pane.rows.first().title.toString())
        assertEquals(PANE_BUTTONS, pane.actionStrip?.actions?.size)
    }

    @Test
    fun `the full screen is still offered once the host has taken the surface back`() {
        surface.onDrawing()

        assertTrue(template() is MapWithContentTemplate)
    }

    @Test
    fun `the plain screen is what is left when the surface cannot be drawn on, or is not wanted`() {
        surface.onDrawing()
        app.container.settings.setCarSimpleScreen(true)
        assertTrue(template() !is MapWithContentTemplate)

        app.container.settings.setCarSimpleScreen(false)
        surface.onRefused()
        assertTrue(template() !is MapWithContentTemplate)
    }

    @Test
    fun `pressing twice before the car redraws undoes the first press`() {
        surface.onDrawing()
        val settings = app.container.settings
        val before = settings.current.showRomanization
        val screen = ScreenController(CarLyricsScreen(car, surface)).moveToState(Lifecycle.State.STARTED).screen
        // Words that can be both romanized and translated, so the first press only opens the choices.
        fun buttons() = (screen.onGetTemplate() as MapWithContentTemplate).mapController!!.mapActionStrip!!.actions
        fun press(action: Action) = action.onClickDelegate!!.sendClick(object : OnDoneCallback {})
        if (buttons().size == 3) press(buttons().first())

        val drawn = buttons().first()
        press(drawn)
        assertEquals(!before, settings.current.showRomanization)
        press(drawn)
        assertEquals(before, settings.current.showRomanization)
    }

    private companion object {
        const val WORDS = "[00:00.00]Paper boats along the kitchen floor\n[00:05.00]夜はまだ終わらない\n[00:10.00]遠い灯を数えて\n"
    }
}
