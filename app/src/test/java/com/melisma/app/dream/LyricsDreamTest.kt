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
    fun `what wanders moves too slowly to see, stays on the page and does not settle`() {
        val hour = (0..3_600).map { wander(it.toFloat()) }
        assertTrue(hour.all { (x, y) -> abs(x) <= 1f && abs(y) <= 1f })
        assertTrue(hour.zipWithNext().all { (a, b) -> abs(a.first - b.first) < 0.02f && abs(a.second - b.second) < 0.02f })
        // Nowhere is it for more than a small part of the hour.
        val spots = hour.groupingBy { (x, y) -> (x * 5).toInt() to (y * 5).toInt() }.eachCount()
        assertTrue(spots.values.max() < 3_600 / 8)
    }
}
