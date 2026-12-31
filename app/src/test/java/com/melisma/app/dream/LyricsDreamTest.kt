package com.melisma.app.dream

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.service.dreams.DreamService
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import com.melisma.app.MelismaApp
import com.melisma.app.settings.SettingsStore
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LyricsDreamTest {

    @Test
    fun `the system can find it, and only the system can start it`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val found = context.packageManager.queryIntentServices(Intent(DreamService.SERVICE_INTERFACE), PackageManager.MATCH_ALL).single().serviceInfo
        assertEquals(ComponentName(context, LyricsDreamService::class.java), ComponentName(found.packageName, found.name))
        assertEquals("android.permission.BIND_DREAM_SERVICE", found.permission)
    }

    @Test
    fun `it may lose its window before it is told to stop`() {
        val dream = Robolectric.buildService(LyricsDreamService::class.java).create().get()
        val app = (dream.applicationContext as MelismaApp).container
        dream.lifecycle.let { (it as LifecycleRegistry).currentState = Lifecycle.State.RESUMED }
        app.dreaming = true
        dream.onDetachedFromWindow()
        dream.onDreamingStopped()
        assertEquals(Lifecycle.State.DESTROYED, dream.lifecycle.currentState)
        assertFalse(app.dreaming)
    }

    @Test
    fun `the cover changes sides with each song, and during a very long one`() {
        assertFalse(otherSide(1, 0))
        assertFalse(otherSide(1, 899))
        assertTrue(otherSide(1, 900))
        assertTrue(otherSide(2, 0))
        assertFalse(otherSide(3, 200))
    }

    @Test
    fun `the wait before it starts is kept, and stays with the screen it was chosen for`() {
        val store = SettingsStore(ApplicationProvider.getApplicationContext())
        assertEquals("not unless asked for", 0, store.current.screensaverAfterMinutes)
        store.setScreensaverAfterMinutes(20)
        assertEquals(20, SettingsStore(ApplicationProvider.getApplicationContext()).current.screensaverAfterMinutes)
        assertFalse(store.settingsForTelevision().values.contains(20))
    }

    @Test
    fun `what wanders moves too slowly to see, stays on the page and does not settle`() {
        val hour = (0..3_600).map { wander(it.toFloat()) }
        assertTrue(hour.all { (x, y) -> abs(x) <= 1f && abs(y) <= 1f })
        assertTrue(hour.zipWithNext().all { (a, b) -> abs(a.first - b.first) < 0.02f && abs(a.second - b.second) < 0.02f })
        // Nowhere is it for more than a small part of the hour.
        val spots = hour.groupingBy { (x, y) -> (x * 5).toInt() to (y * 5).toInt() }.eachCount()
        assertTrue(spots.values.max() < 3_600 / 8)
    }
}
