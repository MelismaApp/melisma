package com.melisma.app.lyrics

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.melisma.app.settings.SettingsStore
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread

/** Asking the cache server for corrections: rarely, cheaply, and keeping the last good answer. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ServerCorrectionsTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val server = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
    private val asked = java.util.Collections.synchronizedList(ArrayList<List<String>>())
    @Volatile private var answer = "404 Not Found" to ""
    private lateinit var settings: SettingsStore
    private var clock = 1_800_000_000_000L

    private val file get() = File(context.filesDir, "server-corrections.json")
    private fun corrections() = ServerCorrections(context, settings, now = { clock })
    private val said = Corrections(everywhere = listOf(LyricsRepository.SINGS_LIAO.copy(at = 4)))

    @Before
    fun start() {
        context.getSharedPreferences("melisma", Context.MODE_PRIVATE).edit().clear().commit()
        file.delete()
        settings = SettingsStore(context)
        settings.setDeveloperMode(true)
        settings.updateCacheServerUrl("http://127.0.0.1:${server.localPort}/")
        thread(isDaemon = true) {
            while (true) {
                val client = runCatching { server.accept() }.getOrNull() ?: break
                client.use {
                    val reader = it.getInputStream().bufferedReader()
                    asked += generateSequence { reader.readLine()?.takeIf(String::isNotEmpty) }.toList()
                    val (status, body) = answer
                    val bytes = body.toByteArray()
                    it.getOutputStream().write(
                        "HTTP/1.1 $status\r\nETag: \"v1\"\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n".toByteArray() + bytes,
                    )
                }
            }
        }
    }

    @After
    fun stop() = server.close()

    @Test
    fun `they are kept, and asked for again only later and only if changed`() = runBlocking {
        answer = "200 OK" to said.toJson()
        val first = corrections()
        assertEquals(ServerCorrections.Outcome.UPDATED, first.refresh())
        assertEquals(said, first.current())
        assertTrue(asked.single().first().startsWith("GET /v1/corrections "))
        assertEquals(ServerCorrections.Outcome.NOT_DUE, first.refresh())
        assertEquals(1, asked.size)

        // The app restarted.
        answer = "304 Not Modified" to ""
        val next = corrections()
        assertEquals(ServerCorrections.Outcome.UNCHANGED, next.refresh())
        assertEquals(said, next.current())
        assertTrue(asked.last().any { it.equals("If-None-Match: \"v1\"", ignoreCase = true) })

        clock += 2 * 60 * 60 * 1_000
        assertEquals(ServerCorrections.Outcome.UNCHANGED, next.refresh())
    }

    @Test
    fun `an answer that is no use leaves the last one standing`() = runBlocking {
        answer = "200 OK" to said.toJson()
        val held = corrections().also { it.refresh() }
        for ((given, outcome) in listOf(
            ("200 OK" to "<html>") to ServerCorrections.Outcome.FAILED,
            ("500 Oops" to "") to ServerCorrections.Outcome.FAILED,
            ("401 No" to "") to ServerCorrections.Outcome.WRONG_KEY,
            ("404 Not Found" to "") to ServerCorrections.Outcome.NONE,
        )) {
            answer = given
            assertEquals(outcome, held.refresh(force = true))
            assertEquals(said, held.current())
        }
    }

    @Test
    fun `another server's, or none's, are not used`() = runBlocking {
        answer = "200 OK" to said.toJson()
        val held = corrections().also { it.refresh() }
        settings.updateCacheServerUrl("http://127.0.0.1:1")
        assertEquals(Corrections(), held.current())
        settings.updateCacheServerUrl("")
        assertEquals(Corrections(), held.current())
        assertEquals(ServerCorrections.Outcome.NO_SERVER, held.refresh())
    }
}
