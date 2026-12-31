package com.melisma.app.util

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowActivityManager

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CrashLogTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val before = Thread.getDefaultUncaughtExceptionHandler()

    @After
    fun putBack() = Thread.setDefaultUncaughtExceptionHandler(before)

    @Test
    fun `an app that never closed by itself has nothing to say`() = assertNull(CrashLog.report(context))

    @Test
    fun `a crash is written down, and still goes where crashes go`() {
        val seen = mutableListOf<Throwable>()
        Thread.setDefaultUncaughtExceptionHandler { _, failure -> seen += failure }
        CrashLog.install(context)
        val failure = IllegalStateException("too large to draw")
        Thread.getDefaultUncaughtExceptionHandler()!!.uncaughtException(Thread.currentThread(), failure)
        assertEquals(listOf<Throwable>(failure), seen)
        val report = CrashLog.report(context).orEmpty()
        assertTrue(report, "too large to draw" in report && "CrashLogTest" in report)
    }

    @Test
    fun `being killed to make room is said in words, and being closed by hand is not a fault`() {
        fun exit(reason: Int) = ShadowActivityManager.ApplicationExitInfoBuilder.newBuilder()
            .setReason(reason).setTimestamp(1_000_000L).setRss(300_000).build()
        shadowOf(context.getSystemService(ActivityManager::class.java)).apply {
            addApplicationExitInfo(exit(ApplicationExitInfo.REASON_USER_REQUESTED))
            addApplicationExitInfo(exit(ApplicationExitInfo.REASON_LOW_MEMORY))
        }
        val report = CrashLog.report(context).orEmpty()
        assertTrue(report, "closed by Android to free memory" in report)
        assertEquals(report, 1, report.lines().count { ": closed" in it })
    }
}
