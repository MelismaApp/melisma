package com.melisma.app.lyrics.provider

import com.melisma.app.lyrics.model.LyricsKind
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread

/** LRCLIB has the same song many times over, and only some of them have their words timed. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LrcLibWordsTest {

    private class Credentials(override val lrcLibBaseUrl: String) : ProviderCredentials {
        override val neteaseBaseUrl = ""
        override val amllBaseUrl = ""
        override val cacheServerUrl: String? = null
        override val cacheServerKey: String? = null
        override val spotifyBrowserTokenEnabled = false
        override val neteaseCookie: String? = null
        override val appleDeveloperToken: String? = null
        override val appleMusicUserToken: String? = null
        override val appleStorefront = "us"
        override val spicyLyricsKey: String? = null
        override val spotifyWebToken: String? = null
        override var spDcCookie: String? = null
        override var cachedSpotifyToken: String? = null
        override var cachedSpotifyTokenExpiresAt = 0L
    }

    private fun entry(duration: Int, words: Boolean): String {
        val file = "lines:\\n- text: one two three\\n  start_ms: 1000\\n  end_ms: 2000\\n  words:\\n  - text: 'one '\\n    start_ms: 1000\\n" +
            "  - text: 'two '\\n    start_ms: 1300\\n  - text: three\\n    start_ms: 1600\\n"
        return """{"trackName":"Paper Boats","artistName":"Marrow","duration":$duration,"hasWordSync":$words,"syncedLyrics":"[00:01.00]one two three","lyricsfile":"$file"}"""
    }

    private fun fetch(exact: String, found: String) = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1")).use { socket ->
        thread(isDaemon = true) {
            while (!socket.isClosed) runCatching {
                socket.accept().use {
                    val reader = it.getInputStream().bufferedReader()
                    val path = reader.readLine()
                    while (!reader.readLine().isNullOrEmpty()) Unit
                    val body = (if ("/api/get" in path) exact else found).toByteArray()
                    it.getOutputStream().write("HTTP/1.1 200 OK\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n".toByteArray() + body)
                }
            }
        }
        val credentials = Credentials("http://127.0.0.1:${socket.localPort}")
        runBlocking { LrcLibProvider(credentials).fetch(LyricsRequest("Paper Boats", "Marrow", "", 200_000)) }!!
    }

    @Test
    fun `another copy of the same length lends its timing, and one of another length does not`() {
        assertEquals(LyricsKind.SYLLABLE, fetch(entry(200, true), "[]").kind)
        assertEquals(LyricsKind.SYLLABLE, fetch(entry(200, false), "[${entry(201, true)}]").kind)
        assertEquals(LyricsKind.LINE, fetch(entry(200, false), "[${entry(206, true)}]").kind)
        // Nor when it is the only one there is.
        assertEquals(LyricsKind.LINE, fetch("{}", "[${entry(206, true)}]").kind)
    }
}
