package com.melisma.app.media

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SteadyCoverTest {

    private val green = Color.rgb(30, 215, 96)

    private fun track(title: String, player: String = "com.spotify.music") =
        TrackInfo(title, "Marrow", "Album", 200_000, packageName = player)

    private fun picture(back: Int, front: Int = back): Bitmap =
        Bitmap.createBitmap(300, 300, Bitmap.Config.ARGB_8888).apply {
            eraseColor(back)
            Canvas(this).drawCircle(150f, 150f, 90f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = front })
        }

    @Test
    fun `the logo in the middle of a song leaves the cover up`() {
        val covers = SteadyCover()
        val cover = picture(Color.rgb(90, 160, 180), Color.rgb(30, 50, 90))
        assertSame(cover, covers.of(track("One"), cover))
        assertSame(cover, covers.of(track("One"), picture(Color.BLACK, green)))
        assertSame(cover, covers.of(track("One"), null))
        // And a better picture of it still takes its place.
        val better = picture(Color.rgb(90, 160, 181))
        assertSame(better, covers.of(track("One"), better))
    }

    @Test
    fun `Spotify's app for televisions has the same logo, on nothing at all`() {
        val covers = SteadyCover()
        val song = track("One", player = "com.spotify.tv.android")
        val cover = picture(Color.WHITE, Color.BLUE)
        repeat(3) {
            assertSame(cover, covers.of(song, cover))
            assertSame(cover, covers.of(song, picture(Color.TRANSPARENT, green)))
        }
    }

    @Test
    fun `another copy of the same picture is not a new one`() {
        val covers = SteadyCover()
        val cover = picture(Color.RED, Color.BLUE)
        assertSame(cover, covers.of(track("One"), cover))
        assertSame(cover, covers.of(track("One"), cover.copy(Bitmap.Config.ARGB_8888, false)))
        val other = picture(Color.RED, Color.CYAN)
        assertSame(other, covers.of(track("One"), other))
    }

    @Test
    fun `the next song does not keep it`() {
        val covers = SteadyCover()
        covers.of(track("One"), picture(Color.RED))
        assertNull(covers.of(track("Two"), null))
        assertNull(covers.of(track("Two"), picture(Color.BLACK, green)))
    }

    @Test
    fun `only Spotify's green on nothing else is its logo`() {
        assertTrue(looksLikeSpotifyLogo(picture(Color.BLACK, green)))
        assertTrue(looksLikeSpotifyLogo(picture(green, Color.BLACK)))
        assertTrue(looksLikeSpotifyLogo(picture(Color.WHITE, green)))
        assertFalse("a black cover", looksLikeSpotifyLogo(picture(Color.BLACK)))
        assertFalse("another green", looksLikeSpotifyLogo(picture(Color.BLACK, Color.rgb(20, 90, 30))))
        assertFalse("other colours too", looksLikeSpotifyLogo(picture(Color.rgb(120, 60, 40), green)))
        val other = picture(Color.BLACK, green)
        assertSame(other, SteadyCover().of(track("One", player = "com.example.player"), other))
    }
}
