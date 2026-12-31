package com.melisma.app.media

import android.graphics.Bitmap
import android.graphics.Color

/**
 * The cover of the track playing, kept through a moment when its player publishes none or its own logo.
 *
 * Spotify on a television does both in the middle of a song, at each press of the volume for one. Everything drawn from the cover, the
 * colours and the background too, went green and black and then came back.
 */
internal class SteadyCover {

    private var track: String? = null
    private var held: Bitmap? = null

    /** The last one looked at: the same metadata is read again on every change of state. */
    private var judged: Bitmap? = null
    private var judgedLogo = false

    /** What to show for [track], whose player now publishes [art]. Null for nothing worth showing. */
    fun of(track: TrackInfo, art: Bitmap?): Bitmap? {
        // Not the cache key: a Spotify id can come and go with the picture.
        val key = "${track.packageName}|${track.title}|${track.artist}|${track.album}"
        if (key != this.track) {
            this.track = key
            held = null
        }
        if (art == null || track.packageName?.startsWith(SPOTIFY) == true && isLogo(art)) return held
        // Every reading of a session's metadata is a new copy of the picture in it. Passed on, each was
        // blurred, had its colours worked out and was faded to, as if it were the next song's: with a
        // player that reports every second, a paused screen never stopped drawing.
        if (held?.sameAs(art) != true) held = art
        return held
    }

    private fun isLogo(art: Bitmap): Boolean {
        if (art !== judged) {
            judgedLogo = runCatching { looksLikeSpotifyLogo(art) }.getOrDefault(false)
            judged = art
        }
        return judgedLogo
    }

    private companion object {
        /** Its app for televisions, com.spotify.tv.android, is the one that does this most. */
        const val SPOTIFY = "com.spotify."
    }
}

/** Spotify's green on black or white, or the other way round, and nothing else. */
internal fun looksLikeSpotifyLogo(art: Bitmap): Boolean {
    val readable = if (art.config == Bitmap.Config.HARDWARE) art.copy(Bitmap.Config.ARGB_8888, false) else art
    val hsv = FloatArray(3)
    var green = 0
    var other = 0
    for (row in 0 until SAMPLES) for (column in 0 until SAMPLES) {
        val pixel = readable.getPixel(
            (column * 2 + 1) * readable.width / (SAMPLES * 2),
            (row * 2 + 1) * readable.height / (SAMPLES * 2),
        )
        Color.colorToHSV(pixel, hsv)
        val plain = Color.alpha(pixel) < 128 || hsv[2] < 0.2f || hsv[1] < 0.1f && hsv[2] > 0.9f
        when {
            plain -> Unit
            hsv[0] in 132f..152f && hsv[1] > 0.7f && hsv[2] > 0.6f -> green++
            else -> other++
        }
    }
    val all = SAMPLES * SAMPLES
    // The edges of the mark are neither colour, so a few of the rest are expected.
    return green > all / 20 && other < all / 10
}

private const val SAMPLES = 24
