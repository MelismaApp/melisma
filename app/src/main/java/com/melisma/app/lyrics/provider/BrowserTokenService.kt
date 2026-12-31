package com.melisma.app.lyrics.provider

import android.app.ActivityManager
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.Process
import android.os.SystemClock
import android.util.Log
import android.webkit.WebView
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * [SpotifyBrowserToken] in a process of its own, which ends when it has answered.
 *
 * A WebView takes some 400 MB between this process and Chromium's two, and gives little of it back: what
 * it loads into an app stays for as long as the app does, and its own processes linger. On a television
 * with less than two gigabytes that had Android closing Melisma itself. Ending the process is the one
 * thing that returns all of it, Chromium's included.
 */
class BrowserTokenService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val inbox = Messenger(
        object : Handler(Looper.getMainLooper()) {
            override fun handleMessage(message: Message) {
                val reply = message.replyTo ?: return
                val cookie = message.data.getString(COOKIE) ?: return
                val timeoutMs = message.data.getLong(TIMEOUT)
                scope.launch {
                    val result = SpotifyBrowserToken(this@BrowserTokenService).harvest(cookie, timeoutMs)
                    runCatching { reply.send(Message.obtain().apply { data = result.toBundle() }) }
                }
            }
        },
    )

    override fun onCreate() {
        super.onCreate()
        // Two processes may not share the one directory.
        runCatching { WebView.setDataDirectorySuffix("browser") }
    }

    override fun onBind(intent: Intent): IBinder = inbox.binder

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
        Process.killProcess(Process.myPid())
    }

    companion object {
        /** As in the manifest. The app itself is not built there. */
        const val PROCESS = ":browser"

        private const val COOKIE = "cookie"
        private const val TIMEOUT = "timeout"

        internal fun ask(cookie: String, timeoutMs: Long, replyTo: Messenger): Message = Message.obtain().apply {
            data = Bundle().apply {
                putString(COOKIE, cookie)
                putLong(TIMEOUT, timeoutMs)
            }
            this.replyTo = replyTo
        }
    }
}

/** Asks [BrowserTokenService], and lets go of it as soon as it has answered. */
class RemoteBrowserToken(private val context: Context) : SpotifyBrowserToken(context) {

    override suspend fun harvest(spDcCookie: String, timeoutMs: Long): Result {
        val memory = ActivityManager.MemoryInfo().also { context.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }
        if (memory.lowMemory) return Result.Failed("the device is short of memory just now")
        // What the browser kept when it ran in this process, the cookie among it.
        File(context.dataDir, "app_webview").takeIf { it.exists() }?.deleteRecursively()

        val started = SystemClock.elapsedRealtime()
        val answer = CompletableDeferred<Result>()
        val replies = Messenger(
            object : Handler(Looper.getMainLooper()) {
                override fun handleMessage(message: Message) {
                    answer.complete(resultFrom(message.data))
                }
            },
        )
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName, service: IBinder) {
                runCatching { Messenger(service).send(BrowserTokenService.ask(spDcCookie, timeoutMs, replies)) }
                    .onFailure { answer.complete(CLOSED) }
            }

            override fun onServiceDisconnected(name: ComponentName) {
                answer.complete(CLOSED)
            }
        }
        val bound = runCatching {
            context.bindService(Intent(context, BrowserTokenService::class.java), connection, Context.BIND_AUTO_CREATE)
        }.getOrDefault(false)
        return try {
            val result = if (!bound) CLOSED else withTimeoutOrNull(timeoutMs + STARTING_MS) { answer.await() } ?: CLOSED
            Log.i("BrowserToken", "after ${SystemClock.elapsedRealtime() - started} ms: ${(result as? Result.Failed)?.reason ?: "a token"}")
            result
        } finally {
            // Nothing else holds it, so this is what ends its process.
            runCatching { context.unbindService(connection) }
        }
    }

    private companion object {
        /** On top of what the page is given, for the process and Chromium to start. */
        const val STARTING_MS = 20_000L
        val CLOSED = Result.Failed("the browser was closed before it answered, most likely for memory")
    }
}

private const val TOKEN = "token"
private const val EXPIRES = "expires"
private const val REASON = "reason"
private const val FINAL = "final"

internal fun SpotifyBrowserToken.Result.toBundle(): Bundle = Bundle().also {
    when (this) {
        is SpotifyBrowserToken.Result.Harvested -> {
            it.putString(TOKEN, token)
            expiresAt?.let { at -> it.putLong(EXPIRES, at) }
        }
        is SpotifyBrowserToken.Result.Failed -> {
            it.putString(REASON, reason)
            it.putBoolean(FINAL, untilChanged)
        }
    }
}

internal fun resultFrom(bundle: Bundle): SpotifyBrowserToken.Result {
    val token = bundle.getString(TOKEN)
        ?: return SpotifyBrowserToken.Result.Failed(bundle.getString(REASON) ?: "no answer", bundle.getBoolean(FINAL))
    return SpotifyBrowserToken.Result.Harvested(token, if (bundle.containsKey(EXPIRES)) bundle.getLong(EXPIRES) else null)
}
