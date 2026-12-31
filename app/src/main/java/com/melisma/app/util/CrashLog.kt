package com.melisma.app.util

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import android.os.Debug
import android.text.format.Formatter
import androidx.annotation.RequiresApi
import com.melisma.app.BuildConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

/**
 * Why the app last closed, for whoever it closed on: the crash itself, and what Android says of the
 * last few endings, which is the only word there is when it was killed to make room.
 *
 * Kept on the device and sent nowhere. A television has no other way to say, short of a computer.
 */
object CrashLog {

    private const val FILE = "last-crash.txt"
    private const val SHORT = "last-low-memory.txt"
    private const val SHORT_EVERY_MS = 60_000L
    private const val MOST = 6_000
    private const val EXITS = 5

    /** From here on a crash is written down before Android has it. */
    fun install(context: Context) {
        val app = context.applicationContext
        val before = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, failure ->
            // Whatever goes wrong in here must not stand in the way of the crash being reported.
            runCatching { write(app, thread.name, failure) }
            before?.uncaughtException(thread, failure)
        }
    }

    internal fun write(context: Context, thread: String, failure: Throwable, at: Long = System.currentTimeMillis()) {
        val heap = Runtime.getRuntime().let { "${(it.totalMemory() - it.freeMemory()) shr 20} of ${it.maxMemory() shr 20} MB" }
        file(context).writeText(
            "Melisma ${BuildConfig.VERSION_NAME}, ${time(at)}\nThread $thread, memory $heap\n\n" + failure.stackTraceToString().take(MOST),
        )
    }

    @Volatile
    private var lastShort = 0L

    /**
     * Android asking for memory back, which is what comes before it closes the app for it. What the app
     * was using is written down here, since nothing is left to ask afterwards.
     */
    fun shortOfMemory(context: Context, level: Int, at: Long = System.currentTimeMillis()) {
        if (at - lastShort < SHORT_EVERY_MS) return
        lastShort = at
        // Adding it up takes long enough to miss a frame.
        thread(name = "memory-note") {
            runCatching {
                val used = Debug.MemoryInfo().also(Debug::getMemoryInfo)
                fun mb(stat: String) = (used.getMemoryStat("summary.$stat")?.toLongOrNull() ?: 0L) / 1024
                val device = ActivityManager.MemoryInfo().also { context.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }
                File(context.filesDir, SHORT).writeText(
                    "${time(at)}, level $level: java ${mb("java-heap")} MB, native ${mb("native-heap")} MB, graphics ${mb("graphics")} MB, " +
                        "code ${mb("code")} MB, all ${mb("total-pss")} MB; device has ${device.availMem shr 20} of ${device.totalMem shr 20} MB free",
                )
            }
        }
    }

    /** What there is to say, or null when it has never closed by itself. */
    fun report(context: Context): String? {
        val crash = runCatching { file(context).takeIf { it.exists() }?.readText() }.getOrNull()
        val short = runCatching { File(context.filesDir, SHORT).takeIf { it.exists() }?.readText() }.getOrNull()
        val exits = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) runCatching { exits(context) }.getOrDefault(emptyList()) else emptyList()
        if (crash == null && exits.isEmpty()) return null
        return buildString {
            append("Android ${Build.VERSION.RELEASE}, ${Build.MANUFACTURER} ${Build.MODEL}\n")
            if (exits.isNotEmpty()) append("\nLast closed:\n").append(exits.joinToString("\n")).append('\n')
            if (short != null) append("\nLast short of memory:\n").append(short).append('\n')
            if (crash != null) append("\nLast crash:\n").append(crash)
        }.trim()
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun exits(context: Context): List<String> =
        context.getSystemService(ActivityManager::class.java)
            .getHistoricalProcessExitReasons(null, 0, 0)
            // Not the browser a Spotify token is got with: its processes go down as this app's.
            .filter { it.processName.isNullOrEmpty() || it.processName == context.packageName }
            .filter { it.reason !in ORDINARY }
            .take(EXITS)
            .map { exit ->
                val size = Formatter.formatShortFileSize(context, exit.rss * 1024)
                listOfNotNull(
                    "${time(exit.timestamp)}: ${reason(exit.reason)}",
                    if (exit.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE) "while on screen" else "while in the background",
                    "using $size".takeIf { exit.rss > 0 },
                    exit.description?.take(200),
                ).joinToString(", ")
            }

    /** Closed by whoever uses it, or by an update. */
    @RequiresApi(Build.VERSION_CODES.R)
    private val ORDINARY = setOf(
        ApplicationExitInfo.REASON_USER_REQUESTED, ApplicationExitInfo.REASON_USER_STOPPED, ApplicationExitInfo.REASON_PERMISSION_CHANGE,
        // PACKAGE_UPDATED and PACKAGE_STATE_CHANGE, which the versions this runs on do not all name.
        15, 16,
    )

    @RequiresApi(Build.VERSION_CODES.R)
    internal fun reason(code: Int): String = when (code) {
        ApplicationExitInfo.REASON_CRASH -> "crashed"
        ApplicationExitInfo.REASON_CRASH_NATIVE -> "crashed in native code"
        ApplicationExitInfo.REASON_ANR -> "stopped answering"
        ApplicationExitInfo.REASON_LOW_MEMORY -> "closed by Android to free memory"
        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "closed by Android for using too much"
        ApplicationExitInfo.REASON_SIGNALED -> "killed by the system"
        ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "could not start"
        ApplicationExitInfo.REASON_DEPENDENCY_DIED -> "closed with something it needed"
        ApplicationExitInfo.REASON_EXIT_SELF -> "closed itself"
        else -> "closed, reason $code"
    }

    private fun time(at: Long): String = SimpleDateFormat("d MMM HH:mm", Locale.US).format(Date(at))

    private fun file(context: Context) = File(context.filesDir, FILE)
}
