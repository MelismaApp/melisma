package com.melisma.app.ui

import android.app.UiModeManager
import android.content.ComponentName
import android.content.Context
import android.content.res.Configuration
import android.view.KeyEvent
import androidx.test.core.app.ApplicationProvider
import com.melisma.app.media.MediaNotificationListener
import com.melisma.app.settings.SettingsStore
import com.melisma.app.settings.ViewMode
import com.melisma.app.util.isTelevision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RemoteTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun onTelevision() {
        val modes = context.getSystemService(UiModeManager::class.java)
        shadowOf(modes).setCurrentModeType(Configuration.UI_MODE_TYPE_TELEVISION)
    }

    @Test
    fun `up and down move the page and the middle brings the controls back`() {
        assertEquals(RemoteCommand.PAGE_UP, remoteCommand(KeyEvent.KEYCODE_DPAD_UP))
        assertEquals(RemoteCommand.PAGE_DOWN, remoteCommand(KeyEvent.KEYCODE_DPAD_DOWN))
        assertEquals(RemoteCommand.SHOW_CONTROLS, remoteCommand(KeyEvent.KEYCODE_DPAD_CENTER))
        assertEquals(RemoteCommand.SHOW_CONTROLS, remoteCommand(KeyEvent.KEYCODE_DPAD_RIGHT))
    }

    @Test
    fun `back, volume and the transport keys are not taken`() {
        assertNull(remoteCommand(KeyEvent.KEYCODE_BACK))
        assertNull(remoteCommand(KeyEvent.KEYCODE_VOLUME_UP))
        assertNull(remoteCommand(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE))
        assertNull(remoteCommand(KeyEvent.KEYCODE_MEDIA_NEXT))
    }

    @Test
    fun `the command names the service that is really there`() {
        val service = ComponentName(context, MediaNotificationListener::class.java)

        assertTrue(notificationAccessCommand(context.packageName).endsWith(" " + service.flattenToString()))
    }

    @Test
    fun `a phone is not a television and opens on the lyrics`() {
        assertFalse(context.isTelevision())
        assertEquals(ViewMode.LYRICS, SettingsStore(context).current.viewMode)
    }

    @Test
    fun `a television opens with the cover beside the words`() {
        onTelevision()

        assertTrue(context.isTelevision())
        assertEquals(ViewMode.CINEMA, SettingsStore(context).current.viewMode)
    }

    @Test
    fun `a Fire TV is a television by Amazon's own name for it`() {
        shadowOf(context.packageManager).setSystemFeature("amazon.hardware.fire_tv", true)

        assertTrue(context.isTelevision())
    }

    @Test
    fun `a view chosen on a television is kept`() {
        onTelevision()
        SettingsStore(context).toggleViewMode()

        assertEquals(ViewMode.LYRICS, SettingsStore(context).current.viewMode)
    }

    @Test
    fun `backups sent to the app's folder are listed newest first and nothing else is`() {
        val folder = requireNotNull(context.getExternalFilesDir(null))
        File(folder, "older.json").apply { writeText("{}") }.setLastModified(1_000_000)
        File(folder, "newer.JSON").apply { writeText("{}") }.setLastModified(2_000_000)
        File(folder, "song.lrc").writeText("")
        File(folder, "folder.json").mkdir()

        assertEquals(listOf("newer.JSON", "older.json"), sentBackups(folder).map { it.name })
        assertEquals(emptyList<File>(), sentBackups(null))
    }

    @Test
    fun `what a phone sends leaves the television its own screen`() {
        val phone = SettingsStore(context)
        phone.setViewMode(ViewMode.LYRICS)
        phone.setSyncOffset(-200)
        phone.setShowRomanization(false)

        val sent = phone.settingsForTelevision()

        assertTrue("view_mode" !in sent && "sync_offset_ms" !in sent)
        assertEquals(false, sent["show_romanization"])
    }
}
