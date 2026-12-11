package com.melisma.app.update

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.melisma.app.settings.SettingsStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The build that goes to Google Play, which does not update itself.
 *
 * Play rejects the permissions the updater needs and forbids an app installing its own updates,
 * so the `playRelease` build type sets `SELF_UPDATE` to false. What is checked here is that the
 * flag is load-bearing rather than decorative: with it off nothing reaches the network and
 * nothing reaches an installer, so there is no path left that the missing permissions would have
 * to refuse. The tests themselves are the debug build, where the real flag is always true, which
 * is why it is a constructor seam.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlayBuildTest {

    private lateinit var context: Context
    private lateinit var settings: SettingsStore

    private val release = AvailableRelease(
        versionName = "9.9.9",
        notes = "",
        apkUrl = "https://example.invalid/melisma.apk",
        apkSizeBytes = 4,
        pageUrl = "https://example.invalid/releases/9.9.9",
    )

    /** How often the releases API was asked, and what was handed to an installer. */
    private var looked = 0
    private val handedOver = ArrayList<String>()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        settings = SettingsStore(context)
        settings.setAutoUpdateCheck(true)
        looked = 0
        handedOver.clear()
    }

    private fun updater(selfUpdating: Boolean) = Updater(
        context,
        settings,
        fetchLatest = {
            looked++
            release
        },
        updatableInPlace = true,
        fetchApk = { _, target, _ -> target.writeText("apk!") },
        handOver = { file ->
            handedOver += file.name
            true
        },
        selfUpdating = selfUpdating,
    )

    @Test
    fun `the Play build does not ask GitHub what the newest release is`() = runBlocking {
        val updater = updater(selfUpdating = false)

        updater.check(automatic = true)
        // Not even when the user asks: there would be nothing to do with the answer.
        updater.check(automatic = false)

        assertEquals(0, looked)
        assertEquals(Updater.State.Idle, updater.state.value)
        assertFalse(updater.selfUpdates)
    }

    @Test
    fun `the Play build hands nothing to an installer, even told to install`() = runBlocking {
        val updater = updater(selfUpdating = false)

        updater.install(release)

        assertTrue(handedOver.isEmpty())
        assertEquals(Updater.State.Idle, updater.state.value)
    }

    @Test
    fun `the build people download still looks and still installs`() = runBlocking {
        val updater = updater(selfUpdating = true)

        updater.check(automatic = true)
        assertEquals(1, looked)
        assertTrue(updater.state.value is Updater.State.Available)
        assertTrue(updater.selfUpdates)

        updater.downloadAndInstall(release)
        assertEquals(listOf("melisma-9.9.9.apk"), handedOver)
    }
}
