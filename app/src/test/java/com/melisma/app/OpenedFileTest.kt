package com.melisma.app

import android.content.Context
import android.net.ConnectivityManager
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.melisma.app.media.TrackInfo
import com.melisma.app.settings.SettingsBackup
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

/** What happens to a file another app opens with this one. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OpenedFileTest {

    private val app = ApplicationProvider.getApplicationContext<Context>() as MelismaApp

    private fun open(text: String, name: String = "opened") = runBlocking {
        val uri = Uri.parse("content://files/$name")
        shadowOf(app.contentResolver).registerInputStreamSupplier(uri) { text.byteInputStream() }
        app.container.open(uri)
    }

    @Test
    fun `a backup is asked about and changes nothing until then`() {
        val before = app.container.settings.current.showRomanization
        val backup = SettingsBackup.write(mapOf("show_romanization" to !before, "padding" to "x".repeat(9_000)), emptyMap(), null)

        open(backup)

        assertEquals(backup, app.container.offeredBackup.value)
        assertEquals(before, app.container.settings.current.showRomanization)

        val ready = SettingsBackup.read(backup) as SettingsBackup.Restore.Ready
        assertEquals("Restored 2 settings.", runBlocking { app.container.restore(ready) })
        assertEquals(!before, app.container.settings.current.showRomanization)
    }

    @Test
    fun `lyrics are not taken for a backup`() {
        open("[00:01.00] placeholder")

        assertNull(app.container.offeredBackup.value)
    }

    @Test
    fun `other JSON does not replace the lyrics of the song playing`() {
        // Offline, so nothing is looked up for the song.
        shadowOf(app.getSystemService(ConnectivityManager::class.java)).setActiveNetworkInfo(null)
        fun saved() = File(app.filesDir, "local-lyrics").listFiles().orEmpty().map { it.readText() }
        runBlocking {
            withTimeout(10_000) {
                while (saved().isEmpty()) {
                    // Each time: the app, starting up, may say after us that nothing is playing.
                    app.container.lyrics.setTrack(TrackInfo("Placeholder", "Nobody", "", 60_000))
                    open("[00:01.00] placeholder")
                    delay(20)
                }
            }
        }
        val before = saved()

        open("{\"something\": \"else\"}", name = "other.json")

        assertEquals(before, saved())
        // Asked about, and the question says it is not a backup.
        assertEquals("", app.container.offeredBackup.value)
    }
}
