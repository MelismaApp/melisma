package com.melisma.app.media

import android.content.ComponentName
import android.content.Context
import com.melisma.app.settings.SettingsStore
import android.content.pm.PackageManager
import android.graphics.Bitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Watches every media session on the device and publishes whichever one is
 * actually playing music, together with a playhead we can extrapolate from.
 *
 * This is what makes the app standalone: no Spotify login, no Web API, no account.
 * Spotify (or YouTube Music, or Apple Music, or a local player) publishes a
 * `MediaSession`; once the user grants notification access we can read it.
 *
 * **Everything inside runs on the main thread.** The state here — the watched controllers, when each
 * last played, which one is selected — is reached from framework callbacks, and those are delivered
 * on the main looper because that is the handler we register with. Nothing is synchronised, so a
 * caller from anywhere else would be iterating the same map another thread is inserting into: a
 * `ConcurrentModificationException` in the middle of a track change, or a snapshot assembled from
 * two different moments. The public methods therefore hop to the main thread themselves rather than
 * trusting every caller to know, which is what a settings collector on a background dispatcher did
 * not.
 */
class MediaSessionRepository(
    private val context: Context,
    /**
     * Consulted for which players to follow, and told about the ones it has seen.
     *
     * The alternative was filtering further downstream, but a session that is going to be ignored
     * should not be watched at all — an ignored player's notifications would otherwise still drive
     * every republish on the device.
     */
    private val settings: SettingsStore,
) {

    private val handler = Handler(Looper.getMainLooper())
    private val listenerComponent =
        ComponentName(context, MediaNotificationListener::class.java)

    private val sessionManager: MediaSessionManager? =
        context.getSystemService(MediaSessionManager::class.java)

    private val _snapshot = MutableStateFlow(PlayerSnapshot())
    val snapshot: StateFlow<PlayerSnapshot> = _snapshot.asStateFlow()

    private val _permissionGranted = MutableStateFlow(false)
    val permissionGranted: StateFlow<Boolean> = _permissionGranted.asStateFlow()

    /** Controllers we have callbacks attached to, keyed by session token identity. */
    private val watched = LinkedHashMap<MediaController, ControllerWatcher>()

    /** Last time each controller reported that it was playing. Breaks ties. */
    private val lastPlayingAt = HashMap<String, Long>()

    /** Covers fetched from a URI, keyed by it. Small: a handful of recent tracks. */
    private val artworkCache = LinkedHashMap<String, Bitmap>()
    private val steadyCover = SteadyCover()

    /** URIs already tried, so a failure is not retried on every metadata change. */
    private val artworkAttempted = HashSet<String>()

    private val artworkScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var started = false
    private var selected: MediaController? = null
    private var bindAttempts = 0

    private val activeSessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            rebind(controllers.orEmpty())
        }

    /**
     * Run on the main thread: now if we are already there, otherwise as soon as it is free.
     *
     * Inline when possible rather than always posting, so a call from the UI keeps happening in the
     * same frame — the transport buttons and `onStart` depend on that, and a posted `start()` would
     * leave the first read of the sessions until after the activity had drawn.
     */
    private fun onMain(block: () -> Unit) {
        if (Looper.myLooper() == handler.looper) block() else handler.post(block)
    }

    /** Drops the covers kept in case their songs come round again. */
    fun releaseMemory() = onMain { artworkCache.clear() }

    fun isPermissionGranted(): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context)
            .contains(context.packageName)

    fun notificationAccessIntent() =
        android.content.Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)

    fun start() = onMain {
        val granted = isPermissionGranted()
        _permissionGranted.value = granted
        if (!granted || started || sessionManager == null) return@onMain

        started = true
        try {
            sessionManager.addOnActiveSessionsChangedListener(
                activeSessionsListener,
                listenerComponent,
                handler,
            )
            rebind(sessionManager.getActiveSessions(listenerComponent))
            bindAttempts = 0
        } catch (e: SecurityException) {
            // The toggle is on but the system has not bound our listener service yet.
            // This is the normal path immediately after the user grants access: coming
            // back to the app is not enough on its own, so keep asking for a few seconds
            // rather than leaving the screen stuck on "nothing playing".
            Log.w(TAG, "Not allowed to read sessions yet: ${e.message}")
            started = false
            scheduleBindRetry()
        }
    }

    private fun scheduleBindRetry() {
        if (bindAttempts >= MAX_BIND_ATTEMPTS) return
        val delay = BIND_RETRY_BASE_MS shl bindAttempts
        bindAttempts++
        handler.postDelayed({ if (!started) start() }, delay)
    }

    fun stop() = onMain {
        if (!started) return@onMain
        started = false
        runCatching { sessionManager?.removeOnActiveSessionsChangedListener(activeSessionsListener) }
        watched.values.forEach { it.detach() }
        watched.clear()
        selected = null
    }

    /** Call from `onResume`: picks up a permission that was granted while we were away. */
    fun refresh() = onMain {
        val granted = isPermissionGranted()
        _permissionGranted.value = granted
        if (!granted) {
            stop()
            _snapshot.value = PlayerSnapshot()
            return@onMain
        }
        if (!started) {
            // Coming back from the settings screen: allow a fresh round of retries.
            bindAttempts = 0
            start()
        } else {
            runCatching { rebind(sessionManager?.getActiveSessions(listenerComponent).orEmpty()) }
        }
    }

    private fun rebind(controllers: List<MediaController>) {
        val incoming = controllers.filter { it.packageName != context.packageName }

        // Every player that turns up gets remembered, including the ones being ignored — a list you
        // cannot see is a list you cannot change your mind about.
        for (controller in incoming) {
            settings.notePlayerSeen(controller.packageName, appLabel(controller.packageName))
        }

        // Drop watchers for sessions that went away.
        val gone = watched.keys.filter { existing -> incoming.none { it.sameSession(existing) } }
        gone.forEach { watched.remove(it)?.detach() }

        // Attach to sessions we have not seen yet.
        for (controller in incoming) {
            if (watched.keys.none { it.sameSession(controller) }) {
                val watcher = ControllerWatcher(controller)
                watched[controller] = watcher
                watcher.attach()
            }
        }

        publish()
    }

    private fun MediaController.sameSession(other: MediaController): Boolean =
        sessionToken == other.sessionToken

    /**
     * Re-runs the choice of session, for when the settings changed rather than the sessions did.
     *
     * Without this, turning a player off left whatever it was playing on screen until something else
     * happened — which, if it was the only player, could be a long time.
     */
    fun republish() = onMain { publish() }

    /**
     * Decide which session the lyrics should follow, then publish it.
     *
     * Preference order: something that is playing right now, then whatever played
     * most recently, then anything with usable metadata at all. That keeps the
     * screen on the paused track you were listening to instead of jumping to a
     * silent video session that happens to exist.
     */
    private fun publish() {
        // Read per publish rather than held: switching a player off in Settings should take effect on
        // the next thing that happens, without wiring an observer through to here.
        val ignored = settings.current.ignoredPlayers
        val winner = chooseSession(watched.keys.map { it.asCandidate() }, ignored)?.owner
        if (winner == null) {
            // Which includes "the only thing playing is a player you switched off". Publishing an
            // empty snapshot rather than that player is what makes the rest of the app agree that
            // nothing is playing — the idle timer, the screen-awake flag and the background all
            // read this and nothing else.
            selected = null
            _snapshot.value = PlayerSnapshot()
            return
        }

        selected = winner
        _snapshot.value = winner.toSnapshot()
    }

    /** Read once per publish, rather than metadata and state over again for each question. */
    private fun MediaController.asCandidate(): Candidate<MediaController> = Candidate(
        packageName = packageName,
        hasMetadata = !metadata?.getString(MediaMetadata.METADATA_KEY_TITLE).isNullOrBlank(),
        isPlaying = playbackState?.state == PlaybackState.STATE_PLAYING,
        lastPlayingAt = lastPlayingAt[packageName] ?: 0L,
        owner = this,
    )

    /**
     * What the player has queued after the song playing; see [upNext].
     *
     * Every step can fail on a real player: a queue may be absent, stale, or published without saying
     * which item is active.
     */
    private fun MediaController.queued(playing: TrackInfo): List<QueueEntry> {
        // Reading the queue is a call across to the player for a list that can be a whole album,
        // and this runs on every metadata and state change of every session on the device. Nobody
        // pays for it unless one of the two things that use it is on.
        if (!settings.current.prefetchNextTrack && !settings.current.showUpNext) return emptyList()

        queuedNow = emptyList()
        val items = runCatching { queue }.getOrNull()?.takeIf { it.size > 1 } ?: return emptyList()
        val entries = items.map { item ->
            val next = item.description
            QueueEntry(
                item.queueId,
                TrackInfo(
                    title = next.title?.toString()?.trim().orEmpty(),
                    // A queue entry has a subtitle, not an artist field; players put the artist
                    // there. Album and duration are simply not published, and the lyrics lookup
                    // treats both as unknown rather than as blank.
                    artist = next.subtitle?.toString()?.trim().orEmpty(),
                    album = "",
                    durationMs = next.extras
                        ?.getLong(MediaMetadata.METADATA_KEY_DURATION, 0L)
                        ?.coerceAtLeast(0L) ?: 0L,
                    mediaId = next.mediaId,
                    artworkUri = next.iconUri?.toString(),
                    packageName = packageName,
                ),
            )
        }
        return upNext(entries, playbackState?.activeQueueItemId, playing).also { queuedNow = it }
    }

    private fun MediaController.track(md: MediaMetadata?): TrackInfo = TrackInfo(
        title = md?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty().trim(),
        artist = (
            md?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                ?: md?.getString(MediaMetadata.METADATA_KEY_AUTHOR)
            ).orEmpty().trim(),
        album = md?.getString(MediaMetadata.METADATA_KEY_ALBUM).orEmpty().trim(),
        durationMs = (md?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L).coerceAtLeast(0L),
        mediaId = mediaIdOf(md?.getString(MediaMetadata.METADATA_KEY_MEDIA_ID), md?.getString(ALEXA_TRACK_ID)),
        artworkUri = md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)
            ?: md?.getString(MediaMetadata.METADATA_KEY_ART_URI)
            ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI),
        packageName = packageName,
        coverUrl = coverUrlOf(
            spotifyArtUrl = md?.getString(SPOTIFY_ART_HTTPS_URI),
            artworkUri = md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI),
        ),
    )

    private fun MediaController.toSnapshot(): PlayerSnapshot {
        val md = metadata
        val state = playbackState
        val duration = md?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        val track = track(md)

        val isPlaying = state?.state == PlaybackState.STATE_PLAYING
        val reported = PlaybackPosition(
            isPlaying = isPlaying,
            positionMs = state?.position?.coerceAtLeast(0L) ?: 0L,
            atElapsedRealtime = state?.lastPositionUpdateTime?.takeIf { it > 0L }
                ?: SystemClock.elapsedRealtime(),
            speed = state?.playbackSpeed?.takeIf { it > 0.05f } ?: 1f,
            durationMs = duration.coerceAtLeast(0L),
        )
        val playback = pendingSeek?.takeIf { it.session == sessionToken && it.track == track.cacheKey && it.predates(reported, SystemClock.elapsedRealtime()) }
            ?.let { reported.copy(positionMs = it.toMs, atElapsedRealtime = it.atElapsedRealtime) } ?: reported

        val art = md?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: md?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: md?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
            // Some players publish only a URI. Reading it needs I/O, so it cannot happen
            // here on the main thread — the snapshot goes out without it and the bitmap
            // arrives in a later one.
            ?: artworkCache[track.artworkUri].also { if (it == null) loadArtwork(track) }

        val queued = queued(track)
        return PlayerSnapshot(
            track = track,
            playback = playback,
            artwork = steadyCover.of(track, art),
            nextTrack = queued.firstOrNull()?.track.takeIf { settings.current.prefetchNextTrack },
            upNext = queued,
            sourcePackage = packageName,
            sourceLabel = appLabel(packageName),
            transport = state.transport(),
        )
    }

    /**
     * Fetch artwork that was published as a URI rather than a bitmap.
     *
     * One attempt per URI, cached, and the result is published by re-running [publish] so
     * it reaches the UI through the same path as everything else. `content://` covers most
     * players; `http(s)://` happens too, and both are read the same way through the
     * resolver's stream.
     */
    private fun loadArtwork(track: TrackInfo) {
        val uri = track.artworkUri?.takeIf { it.isNotBlank() } ?: return
        if (!artworkAttempted.add(uri)) return

        artworkScope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                runCatching {
                    val parsed = android.net.Uri.parse(uri)
                    when (parsed.scheme) {
                        "http", "https" ->
                            java.net.URL(uri).openStream().use { ArtworkDecoding.decode(it) }

                        else -> context.contentResolver.openInputStream(parsed)
                            ?.use { ArtworkDecoding.decode(it) }
                    }
                }.getOrNull()
            } ?: return@launch

            // Bounded: a long listening session must not accumulate covers.
            if (artworkCache.size >= ARTWORK_CACHE_SIZE) {
                artworkCache.keys.firstOrNull()?.let(artworkCache::remove)
            }
            artworkCache[uri] = bitmap
            publish()
        }
    }

    /**
     * What this session says it will accept.
     *
     * `ACTION_PLAY_PAUSE` is the combined flag some players use instead of naming both, so
     * either spelling counts.
     */
    private fun PlaybackState?.transport(): Transport {
        val actions = this?.actions ?: return Transport()
        fun has(flag: Long) = actions and flag != 0L
        return Transport(
            playPause = has(PlaybackState.ACTION_PLAY) ||
                has(PlaybackState.ACTION_PAUSE) ||
                has(PlaybackState.ACTION_PLAY_PAUSE),
            skipNext = has(PlaybackState.ACTION_SKIP_TO_NEXT),
            skipPrevious = has(PlaybackState.ACTION_SKIP_TO_PREVIOUS),
            seek = has(PlaybackState.ACTION_SEEK_TO),
            skipToQueued = has(PlaybackState.ACTION_SKIP_TO_QUEUE_ITEM),
        )
    }

    /**
     * The player's display name.
     *
     * Android 11 hides other packages from us unless the manifest declares an interest
     * in them, and even with the `<queries>` block a player that exposes no media
     * service stays invisible — so fall back to something readable rather than showing
     * `com.example.someplayer` in the UI.
     */
    private fun appLabel(pkg: String): String = runCatching {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    }.getOrElse { prettifyPackageName(pkg) }

    private fun prettifyPackageName(pkg: String): String =
        pkg.substringAfterLast('.')
            .replace('_', ' ')
            .split(' ')
            .joinToString(" ") { part ->
                part.replaceFirstChar { it.uppercaseChar() }
            }
            .ifBlank { pkg }

    /**
     * Every session on the device, as *Developer → What players publish* shows it: what each one
     * publishes, and whether the lyrics follow it.
     */
    suspend fun describeSessions(): String = withContext(Dispatchers.Main.immediate) {
        val header = listOf(
            "Melisma" to com.melisma.app.BuildConfig.VERSION_NAME,
            "Android" to "${android.os.Build.VERSION.RELEASE} (SDK ${android.os.Build.VERSION.SDK_INT})",
            "Device" to "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}",
            // Who installed this copy: Android skips the confirmation on an update only when the
            // updater is the installer of record, so this says why an update asked.
            "Installed by" to installerOfRecord(),
        )
        val controllers = try {
            sessionManager?.getActiveSessions(listenerComponent).orEmpty()
        } catch (e: SecurityException) {
            return@withContext formatSessionReports(
                header + ("Sessions" to "unreadable: notification access is off"),
                emptyList(),
            )
        }
        val now = SystemClock.elapsedRealtime()
        val ignored = settings.current.ignoredPlayers
        val reports = controllers.map { controller ->
            val track = runCatching { controller.track(controller.metadata) }.getOrNull()
            val status = sessionStatus(
                own = controller.packageName == context.packageName,
                followed = selected?.sessionToken == controller.sessionToken,
                ignored = controller.packageName in ignored,
                hasTitle = !track?.title.isNullOrBlank(),
                playing = runCatching { controller.playbackState?.state }.getOrNull() ==
                    PlaybackState.STATE_PLAYING,
                lastPlayingAgoMs = lastPlayingAt[controller.packageName]?.let { now - it },
            )
            controller.report(appLabel(controller.packageName), status, track, now)
        }
        formatSessionReports(header, reports)
    }

    private fun installerOfRecord(): String = runCatching {
        val pm = context.packageManager
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            pm.getInstallSourceInfo(context.packageName).installingPackageName
        } else {
            @Suppress("DEPRECATION")
            pm.getInstallerPackageName(context.packageName)
        }
    }.getOrNull() ?: "unknown"

    // ---- transport controls -------------------------------------------------

    fun togglePlayPause() = onMain {
        val controller = selected ?: return@onMain
        if (controller.playbackState?.state == PlaybackState.STATE_PLAYING) {
            controller.transportControls.pause()
        } else {
            controller.transportControls.play()
        }
    }

    fun skipNext() = onMain {
        handler.removeCallbacksAndMessages(jumping)
        selected?.transportControls?.skipToNext()
    }

    /** Marks the presses of next still to come of a [playQueued], which another choice of song calls off. */
    private val jumping = Any()

    /** Plays [entry], one of [PlayerSnapshot.upNext]. */
    fun playQueued(entry: QueueEntry) = onMain {
        handler.removeCallbacksAndMessages(jumping)
        val controller = selected ?: return@onMain
        when (val jump = jumpTo(entry, queuedNow, controller.playbackState?.actions ?: 0L)) {
            is QueueJump.To -> controller.transportControls.skipToQueueItem(jump.id)
            // Apart, since a player still changing song may take two presses for one.
            is QueueJump.Skip -> repeat(jump.times) { press ->
                handler.postDelayed(
                    { if (selected?.sessionToken == controller.sessionToken) controller.transportControls.skipToNext() },
                    jumping,
                    press * SKIP_APART_MS,
                )
            }
            null -> Unit
        }
    }

    fun skipPrevious() = onMain {
        handler.removeCallbacksAndMessages(jumping)
        selected?.transportControls?.skipToPrevious()
    }

    fun seekTo(positionMs: Long) = onMain {
        val controller = selected ?: return@onMain
        val target = positionMs.coerceAtLeast(0L)
        val now = SystemClock.elapsedRealtime()
        pendingSeek = PendingSeek(controller.sessionToken, _snapshot.value.track?.cacheKey, _snapshot.value.playback.currentMs(now), target, now)
        controller.transportControls.seekTo(target)
        // Optimistically move our own playhead so the lyrics jump immediately
        // instead of waiting for the player to echo the seek back.
        _snapshot.value = _snapshot.value.let { current ->
            current.copy(playback = current.playback.copy(positionMs = target, atElapsedRealtime = now))
        }
        // And then ask where it really went. A player that lands elsewhere, or refuses, need not
        // say so, and the lyrics would stay as far out as that until something else changed.
        handler.removeCallbacks(checkSeek)
        for (delay in SEEK_CHECKS_MS) handler.postDelayed(checkSeek, delay)
    }

    private var pendingSeek: PendingSeek? = null

    /** What was last offered as next, with the ids it is asked for by. */
    private var queuedNow: List<QueueEntry> = emptyList()

    private val checkSeek = Runnable {
        if (pendingSeek?.isOver(SystemClock.elapsedRealtime()) == true) pendingSeek = null
        publish()
    }

    fun openSourceApp() {
        val pkg = _snapshot.value.sourcePackage ?: return
        val intent = context.packageManager.getLaunchIntentForPackageCompat(pkg) ?: return
        intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    private fun PackageManager.getLaunchIntentForPackageCompat(pkg: String) =
        runCatching { getLaunchIntentForPackage(pkg) }.getOrNull()

    // ---- per-controller callbacks ------------------------------------------

    private inner class ControllerWatcher(private val controller: MediaController) {

        /**
         * Whether anything this session says can change what is on screen.
         *
         * An ignored player is watched but not published — the sessions it is competing with are
         * chosen from the ones that are not ignored, so republishing on its behalf can only ever
         * produce the snapshot that is already showing. That matters because the usual reason to
         * ignore a player is that it talks constantly: a video app that reports a new position
         * every second would otherwise drive a full re-read of every session on the device, once a
         * second, for as long as it is open.
         */
        private fun ignored(): Boolean =
            controller.packageName in settings.current.ignoredPlayers

        private val callback = object : MediaController.Callback() {
            override fun onMetadataChanged(metadata: MediaMetadata?) {
                if (!ignored()) publish()
            }

            // The queue usually arrives after the metadata does, and changes whenever the
            // user reorders it, so the next track is only known by listening for it.
            override fun onQueueChanged(queue: MutableList<MediaSession.QueueItem>?) {
                if (!ignored()) publish()
            }

            override fun onPlaybackStateChanged(state: PlaybackState?) {
                if (state?.state == PlaybackState.STATE_PLAYING) {
                    // Recorded even for an ignored player: it decides the tie-break, and un-ignoring
                    // one should not make it look like it has never played.
                    lastPlayingAt[controller.packageName] = SystemClock.elapsedRealtime()
                }
                if (!ignored()) publish()
            }

            override fun onSessionDestroyed() {
                watched.remove(controller)?.detach()
                publish()
            }
        }

        fun attach() {
            if (controller.playbackState?.state == PlaybackState.STATE_PLAYING) {
                lastPlayingAt[controller.packageName] = SystemClock.elapsedRealtime()
            }
            controller.registerCallback(callback, handler)
        }

        fun detach() {
            runCatching { controller.unregisterCallback(callback) }
        }
    }

    private companion object {
        const val TAG = "MediaSessionRepo"

        const val SKIP_APART_MS = 350L

        /** Roughly 0.4 s, 0.8 s, 1.6 s, 3.2 s, 6.4 s — long enough to cover the bind. */
        const val MAX_BIND_ATTEMPTS = 5
        const val BIND_RETRY_BASE_MS = 400L
        /**
         * Decoded covers, so the count is a memory budget rather than a convenience. Three: the
         * track on screen, the one before it, and one in flight.
         */
        const val ARTWORK_CACHE_SIZE = 3

        /** The last is once [PendingSeek] has given up waiting. */
        val SEEK_CHECKS_MS = longArrayOf(700L, PendingSeek.PATIENCE_MS + 50L, 5_000L)

        /** Spotify's own key for the 640 px cover's https address. */
        const val SPOTIFY_ART_HTTPS_URI = "com.spotify.music.extra.ART_HTTPS_URI"

        /** Where a player on a Fire TV names the track for Alexa. */
        const val ALEXA_TRACK_ID = "com.amazon.alexa.externalmediaplayer.metadata.TRACK_ID"
    }
}
