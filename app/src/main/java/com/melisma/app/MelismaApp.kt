package com.melisma.app

import android.app.Application
import android.content.Context
import com.melisma.app.lyrics.ServerCorrections
import com.melisma.app.lyrics.LyricsCache
import com.melisma.app.lyrics.LyricsRepository
import com.melisma.app.lyrics.HokkienDictionary
import com.melisma.app.lyrics.SpokenLanguageStore
import com.melisma.app.lyrics.provider.AmllTtmlProvider
import com.melisma.app.lyrics.provider.AppleMusicProvider
import com.melisma.app.lyrics.provider.CacheServerProvider
import com.melisma.app.lyrics.provider.SpicyLyricsProvider
import com.melisma.app.lyrics.provider.LocalLyricsStore
import com.melisma.app.lyrics.provider.LrcLibProvider
import com.melisma.app.lyrics.provider.LrcRedProvider
import com.melisma.app.lyrics.provider.LyricsProvider
import com.melisma.app.lyrics.provider.NeteaseProvider
import com.melisma.app.lyrics.provider.BrowserTokenService
import com.melisma.app.lyrics.provider.RemoteBrowserToken
import com.melisma.app.lyrics.provider.SpotifyWebToken
import com.melisma.app.lyrics.provider.SpotifyLyricsProvider
import com.melisma.app.lyrics.romanize.Romanizer
import com.melisma.app.lyrics.translate.LyricsTranslator
import com.melisma.app.lyrics.translate.TranslationStore
import com.melisma.app.media.MediaSessionRepository
import com.melisma.app.media.NowPlayingExtras
import com.melisma.app.media.SpotifyExtras
import com.melisma.app.settings.AutoBackup
import com.melisma.app.settings.DocumentFolder
import com.melisma.app.settings.PowerSaveWatcher
import com.melisma.app.settings.Saving
import com.melisma.app.settings.SettingsBackup
import com.melisma.app.settings.SettingsStore
import com.melisma.app.update.Updater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.melisma.app.media.ArtworkSearch
import com.melisma.app.settings.ArtworkSource
import android.graphics.Bitmap
import com.melisma.app.media.CanvasLink
import com.melisma.app.media.CanvasPlan
import com.melisma.app.media.CanvasVideo
import com.melisma.app.media.CanvasVideoCache
import com.melisma.app.media.SpotifyCanvas
import com.melisma.app.media.canvasPlan
import com.melisma.app.media.canvasShowable
import com.melisma.app.settings.CanvasMode
import com.melisma.app.media.TrackInfo
import com.melisma.app.media.AppleArtwork
import com.melisma.app.media.APPLE_IMAGE_SIZE
import com.melisma.app.media.CacheServerExtras
import com.melisma.app.media.ExtrasStore
import com.melisma.app.media.IsrcStore
import com.melisma.app.media.ServerSource
import com.melisma.app.media.MediaNotificationListener
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Hand-rolled container instead of a DI framework: there are eight objects, they are
 * all singletons, and the wiring between them is the one interesting line in the file.
 */
class AppContainer(context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val settings = SettingsStore(context)
    val media = MediaSessionRepository(context, settings)

    private val powerSave = PowerSaveWatcher(context)

    /**
     * What the app is giving up to save power, right now.
     *
     * One flow rather than each reader asking the system for itself: the background, the
     * screen-awake flag and the prefetch all act on it, and all three have to change the moment
     * battery saver is switched on rather than at the next track.
     */
    val saving: StateFlow<Saving> = combine(
        settings.settings,
        powerSave.saving,
    ) { current, systemSaverOn -> Saving.of(current, systemSaverOn) }
        .stateIn(scope, SharingStarted.Eagerly, Saving.NONE)

    /** Re-read the system's battery saver, for a resume that may have missed the broadcast. */
    fun refreshPowerSave() = powerSave.refresh()

    /** Drops the reading tables and the covers of songs gone by. Both come back when they are wanted. */
    fun releaseMemory() {
        com.melisma.app.lyrics.romanize.Table.releaseAll()
        media.releaseMemory()
    }

    private val cache = LyricsCache(context, limitBytes = { settings.current.lyricsLimitBytes })
    private val romanizer = Romanizer(context.noBackupFilesDir)
    private val translator = LyricsTranslator(TranslationStore(context))
    val localLyrics = LocalLyricsStore(context)
    /**
     * ISRCs the app has learned, remembered across launches.
     *
     * The tokens that produce them expire; an ISRC does not. So a track played once with a token
     * in hand — or once against a cache server that had one — is matched exactly from then on.
     */
    private val isrcStore = IsrcStore(context)

    /** The language the cache server says each track is in, across launches. */
    private val spokenLanguages = SpokenLanguageStore(context)

    /** The Ministry of Education's Taiwanese dictionary, when it has been downloaded. */
    val hokkienDictionary = HokkienDictionary(context, scope)

    /** Every provider that exists; Settings decides which are asked and in what order. */
    val providers: List<LyricsProvider> = listOf(
        localLyrics,
        CacheServerProvider(settings, spokenLanguages),
        SpicyLyricsProvider(settings),
        AppleMusicProvider(settings),
        LrcRedProvider(),
        AmllTtmlProvider(settings),
        SpotifyLyricsProvider(settings),
        NeteaseProvider(settings),
        LrcLibProvider(settings),
    )

    /** The corrections other phones made, as the cache server sends them. */
    val serverCorrections = ServerCorrections(context, settings)

    /** Ask the server for corrections, if there is one and it is a while since. For opening the app. */
    fun refreshCorrectionsInBackground() {
        scope.launch { serverCorrections.refresh() }
    }

    val lyrics = LyricsRepository(
        context = context,
        settingsStore = settings,
        cache = cache,
        romanizer = romanizer,
        translator = translator,
        localStore = localLyrics,
        isrcStore = isrcStore,
        spokenLanguages = spokenLanguages,
        providers = providers,
        scope = scope,
        serverCorrections = serverCorrections,
    )

    /**
     * Below this on the short edge, a cover is soft enough behind full-screen lyrics to be worth
     * replacing. Matches the threshold [ArtworkSearch] uses to decide the same thing.
     */
    private val ARTWORK_GOOD_ENOUGH_PX = 500

    /** Finds and installs new releases, since nothing else will. */
    val updater = Updater(context, settings)

    private val spotifyExtras = SpotifyExtras(settings)
    private val appleArtwork = AppleArtwork(settings)
    private val cacheServerExtras = CacheServerExtras(settings, identifyTracks = { settings.current.identifyTracks })

    private val artworkSearch = ArtworkSearch()

    /** Tempo and artwork addresses, kept so an expired token cannot take them away. */
    private val extrasStore = ExtrasStore(context)

    private val _extras = MutableStateFlow(NowPlayingExtras())

    /**
     * The parts of "now playing" only Spotify can tell us: the artist's image, the cover
     * at full size, and the tempo. Empty without a cookie, and empty the instant the track
     * changes so a stale artist image never lingers over the wrong song.
     */
    val extras: StateFlow<NowPlayingExtras> = _extras.asStateFlow()

    /** True when a Spotify cookie is present, so Settings can say whether extras will work. */
    val spotifyExtrasAvailable: Boolean get() = spotifyExtras.isAvailable

    private val spotifyCanvas = SpotifyCanvas(settings, available = { spotifyExtras.isAvailable })
    private val canvasCache = CanvasVideoCache(java.io.File(context.cacheDir, "canvas"))
    private val connectivity =
        context.getSystemService(android.net.ConnectivityManager::class.java)
    private val _canvasVideo = MutableStateFlow<CanvasVideo?>(null)

    /**
     * The playing track's Canvas, when Canvas is on and Spotify has one: a still of it while the
     * video downloads, then the video on disk.
     *
     * Null the moment the track changes, so a video never plays over the wrong song. Tagged with the
     * track so the screen can check it is still the one playing.
     */
    val canvasVideo: StateFlow<CanvasVideo?> = _canvasVideo.asStateFlow()

    /** What the cache server says about its own sources, for the developer menu. */
    suspend fun cacheServerStatus(): List<ServerSource>? = cacheServerExtras.status()

    /** How much disk the cached lyrics take, for the settings screen. */
    suspend fun lyricsCacheSizeBytes(): Long = cache.sizeBytes()

    /** What a settings backup may carry of the cache; the cache decides what may travel. */
    suspend fun exportableLyrics(): Map<String, String> = cache.exportable()

    /** Bring the cache inside its limit, for the moment that limit is lowered. */
    suspend fun enforceLyricsLimit() = cache.enforceLimit()

    /**
     * Put a backup's lyrics back, and say how many songs arrived.
     *
     * The limit is applied either way: a settings-only file can still have lowered it, and nothing
     * else would notice until the next lookup — which may never come for someone playing what they
     * already have.
     */
    suspend fun restoreLyrics(entries: Map<String, String>): Int =
        if (entries.isEmpty()) {
            cache.enforceLimit()
            0
        } else {
            cache.restore(entries)
        }

    /** Put back everything in [found], and say what that was. */
    internal suspend fun restore(found: SettingsBackup.Restore.Ready): String {
        settings.restore(found.settings, found.credentials)
        val songs = restoreLyrics(found.lyrics)
        val tokens = if (found.credentials.isEmpty()) "" else " and its tokens"
        val words = if (songs == 0) "" else ", $songs songs' lyrics"
        return "Restored ${found.settings.size} settings$tokens$words."
    }

    /** A backup opened from another app, until it has been asked about. */
    val offeredBackup = MutableStateFlow<String?>(null)

    /**
     * A file another app opened with this one: a backup to ask about, or lyrics for the song playing.
     *
     * Lyrics are taken from any text at all and replace what the song had, so JSON is never tried as
     * them: it is offered as a backup even when it is not one, and the question says so.
     */
    suspend fun open(uri: android.net.Uri) {
        var isBackup = resolver.getType(uri) == "application/json" || uri.path?.endsWith(".json", ignoreCase = true) == true
        val backup = withContext(Dispatchers.IO) {
            runCatching {
                resolver.openInputStream(uri)?.buffered()?.use { input ->
                    val head = ByteArray(HEAD_BYTES)
                    var read = 0
                    while (read < head.size) {
                        val count = input.read(head, read, head.size - read)
                        if (count < 0) break
                        read += count
                    }
                    if (!SettingsBackup.isBackup(String(head, 0, read))) return@use null
                    isBackup = true
                    val whole = java.io.ByteArrayOutputStream().apply { write(head, 0, read) }
                    val chunk = ByteArray(64 * 1024)
                    while (true) {
                        val count = input.read(chunk)
                        if (count < 0) break
                        whole.write(chunk, 0, count)
                        // What the app writes stops well short of this; see LyricsCache.exportable.
                        if (whole.size() > MAX_BACKUP_BYTES) return@use null
                    }
                    whole.toByteArray().decodeToString()
                }
            }.getOrNull()
        }
        if (isBackup) offeredBackup.value = backup.orEmpty() else lyrics.importLocal(uri)
    }

    /**
     * Whether any of the app's own windows are on screen. Set by the activity.
     *
     * Part of the idle test rather than the whole of it: the app should keep watching while it is
     * open with nothing playing, and while something is playing with the app closed. It is only both
     * at once — closed *and* silent — that there is nothing to watch for.
     */
    private val _uiVisible = MutableStateFlow(false)

    var uiVisible: Boolean
        get() = _uiVisible.value
        set(value) {
            _uiVisible.value = value
            if (value) lastActivityAt = System.currentTimeMillis()
        }

    /**
     * Whether a car screen of ours is up. Set by the Android Auto session.
     *
     * Separate from [uiVisible] rather than folded into it, because the two are independent and
     * either one is a reason to keep watching: a phone can be face-down in a cradle with the lyrics
     * on the car screen, and one flag would have the activity's `onStop` switch the car off.
     */
    private val _carConnected = MutableStateFlow(false)

    var carConnected: Boolean
        get() = _carConnected.value
        set(value) {
            _carConnected.value = value
            if (value) lastActivityAt = System.currentTimeMillis()
        }

    /** Whether the screensaver is up. Set by it, and apart from the others for the same reason. */
    private val _dreaming = MutableStateFlow(false)

    var dreaming: Boolean
        get() = _dreaming.value
        set(value) {
            _dreaming.value = value
            if (value) lastActivityAt = System.currentTimeMillis()
        }

    /** Whether the window on screen is the floating one. Set by the activity. */
    private val _inPopup = MutableStateFlow(false)

    var inPopup: Boolean
        get() = _inPopup.value
        set(value) {
            _inPopup.value = value
        }

    /** Somewhere of ours is on screen — a window, a floating window, a car, or the screensaver. */
    private val attention: Flow<Boolean> =
        combine(_uiVisible, _carConnected, _dreaming) { window, car, dream -> window || car || dream }

    @Volatile
    private var lastActivityAt = System.currentTimeMillis()

    /**
     * Release the notification listener once there has been nothing to watch for a while.
     *
     * The reason this is needed at all: an enabled notification listener is a bound service, so
     * Android keeps the process resident and hands it every notification on the device — a wake-up
     * per notification, from every app, indefinitely. An app the user finished with hours ago has no
     * business doing that, and it is why this one never appeared to close.
     *
     * Checked on a slow tick rather than driven by events, because the condition is "nothing has
     * happened for a while" and there is no event for that. A minute of granularity on a timeout
     * measured in tens of minutes costs nothing.
     */
    private suspend fun watchForIdle() {
        while (true) {
            delay(IDLE_CHECK_INTERVAL_MS)

            val timeout = settings.current.backgroundTimeoutMinutes
            val playing = media.snapshot.value.playback.isPlaying
            if (timeout <= 0 || playing || uiVisible || carConnected || dreaming) {
                lastActivityAt = System.currentTimeMillis()
                continue
            }
            // Already stood down. Wait for the app to be opened rather than ticking once a minute
            // forever to discover it, which is the sort of thing this whole mechanism exists to
            // stop.
            //
            // The binding is re-checked on a slow timer as well, and that backstop is the point:
            // `_uiVisible` is a conflated flow, so an app opened and closed again before this
            // coroutine is scheduled leaves nothing to observe — but `isBound` still reflects what
            // actually happened. Without it, one quick open-and-close left the listener bound for
            // the rest of the process's life.
            if (!MediaNotificationListener.isBound) {
                while (!MediaNotificationListener.isBound) {
                    val onScreen = withTimeoutOrNull(IDLE_CHECK_INTERVAL_MS) { attention.first { it } }
                    // Rebinding takes a moment after the app comes back, and until it lands the
                    // wait above returns at once; without a pause this spun.
                    if (onScreen != null) delay(REBIND_POLL_MS)
                }
                continue
            }

            val idleFor = System.currentTimeMillis() - lastActivityAt
            if (idleFor < timeout * 60_000L) continue

            // Let go of everything that was keeping this process awake — and this is the only place
            // that does, deliberately. Stopping the repository when the activity stopped froze the
            // playback snapshot this loop reads: closing the app mid-song left it believing music
            // was still playing and nothing ever stood down.
            //
            // What remains has no bound service and no window, which makes it an empty background
            // process: no callbacks, no wake-ups, and first in line when the system wants memory.
            //
            // On the main thread, and both together: this loop runs on a background dispatcher,
            // where letting go of the sessions means clearing a map that the framework's callbacks
            // are writing to on the main one. Doing it here rather than leaning on the repository's
            // own hop also keeps the order — detach the callbacks, then release the binding.
            withContext(Dispatchers.Main) {
                media.stop()
                MediaNotificationListener.standDown()
            }
        }
    }

    /**
     * Delete cached lyrics that have outlived their source's limit, off the main thread.
     *
     * Run when the process starts and again when the app is opened, since the notification
     * listener can keep one process alive for weeks.
     */
    fun sweepCache() {
        scope.launch { cache.sweepIfDue() }
    }

    private val resolver = context.contentResolver

    /** Held while access is taken or given up, so a folder just picked is not let go as unused. */
    private val folderAccess = Any()

    /**
     * The daily copy of the settings, if one is due and a folder has been chosen.
     *
     * Beside the cache sweep and for the same reason: the alternative is an alarm that wakes a
     * phone for an app nobody is using.
     */
    private val autoBackup = AutoBackup(
        settings = settings,
        folder = { uri ->
            runCatching { android.net.Uri.parse(uri) }.getOrNull()
                ?.let { DocumentFolder(context, it) }
        },
        contents = {
            AutoBackup.Contents(
                settings = settings.exportableSettings(),
                credentials = settings.exportableCredentials(),
                lyrics = if (settings.current.backupLyrics) cache.exportable() else emptyMap(),
            )
        },
        releaseExcept = ::releaseBackupFolders,
    )

    private fun releaseBackupFolders(needed: Set<String>) = synchronized(folderAccess) {
        // Backup folders are the only lasting access this app ever asks for.
        for (held in resolver.persistedUriPermissions) {
            val uri = held.uri.toString()
            if (uri == settings.current.backupFolder || uri in needed) continue
            runCatching { resolver.releasePersistableUriPermission(held.uri, FOLDER_ACCESS) }
        }
    }

    /**
     * Write the daily copy to [tree] from now on, or nowhere when it is null. False, and nothing
     * changed, when the folder will not give lasting access: it would be out of reach after a
     * reboot, and the copies would stop without a word.
     *
     * The old folder is let go by the pass this starts, once anything on its way there is settled.
     */
    fun chooseBackupFolder(tree: android.net.Uri?): Boolean {
        synchronized(folderAccess) {
            if (tree != null && runCatching {
                    resolver.takePersistableUriPermission(tree, FOLDER_ACCESS)
                }.isFailure
            ) {
                return false
            }
            settings.setBackupFolder(tree?.toString())
        }
        backUpIfDueInBackground()
        return true
    }

    /** Write today's backup when one is due. Answers so the settings sheet can say what happened. */
    internal suspend fun backUpIfDue(force: Boolean = false): AutoBackup.Outcome = autoBackup.run(force)

    /** Today's copy, if due, without waiting for it: for process start and for opening the app. */
    fun backUpIfDueInBackground() {
        scope.launch { autoBackup.run() }
    }

    private val _searchedArtwork = MutableStateFlow<Bitmap?>(null)

    /**
     * A larger cover found by searching, when the player's own is small and a source is on.
     *
     * Separate from [extras] because it has nothing to do with Spotify and must keep working
     * for someone who has pasted no tokens at all.
     */
    val searchedArtwork: StateFlow<Bitmap?> = _searchedArtwork.asStateFlow()

    /** The track, and the way of finding its extras, that what is published belongs to. */
    private var extrasShownFor: Any? = null

    // Below every property: what it starts runs on other threads at once, and one declared further
    // down would still be null when they read it.
    init {
        scope.launch { watchForIdle() }

        // Words from a source the app no longer has are not shown from the cache either. Once,
        // because after the sweep nothing can put them back.
        if (!settings.isDone(SettingsStore.KEY_MUSIXMATCH_PURGED)) {
            scope.launch {
                // Only a pass that saw every entry counts; an incomplete one is tried again next start.
                if (cache.forget("musixmatch") != null) settings.markDone(SettingsStore.KEY_MUSIXMATCH_PURGED)
            }
        }

        sweepCache()
        backUpIfDueInBackground()
        // And whenever the server becomes another one, typed in or sent from a phone: its corrections
        // are wanted now, not the next time the app is opened. Settled for a moment first, so an
        // address being typed is asked once.
        scope.launch {
            settings.settings.map { it.cacheServerUrl.takeIf { _ -> it.cacheServerActive } to it.cacheServerKey }
                .distinctUntilChanged()
                .collectLatest {
                    delay(CORRECTIONS_SETTLE_MS)
                    serverCorrections.refresh()
                }
        }

        // The only place with both a Context and the settings. Installed unconditionally; whether it
        // ever runs is decided per call by `spotifyBrowserTokenEnabled`.
        SpotifyWebToken.harvester = RemoteBrowserToken(context)
        // A harvest has to outlive the lookup that noticed it was needed: a lookup gets twelve
        // seconds for every source together, and a browser loading the whole player needs longer
        // than that by itself.
        SpotifyWebToken.externalScope = scope

        // Get the token now rather than letting the first lookup discover it is missing. That lookup
        // could only report the fact and start a harvest for the *next* one, which is why the first
        // source test after a launch failed and a second one worked. Does nothing when a valid token
        // is already cached, or when the feature is off.
        SpotifyWebToken.warmUp(settings)

        // And keep one from then on, renewed five minutes before it expires rather than when a
        // lookup finds it dead. A harvest takes the best part of a minute, so noticing at the moment
        // of use is always too late: the lookup that notices is the lookup that fails.
        SpotifyWebToken.keepFresh(settings)

        // Turning a player off has to take effect now, not at the next track change — which for the
        // only player on the device could be never. Same for the prefetch, which decides whether the
        // queue is read at all: a player can go three minutes without saying anything.
        scope.launch {
            settings.settings
                .map { listOf(it.ignoredPlayers, it.prefetchNextTrack, it.prefetchQueue, it.showUpNext) }
                .distinctUntilChanged()
                .collect { media.republish() }
        }

        // Each pair of headphones has its own offset. Asked again every few seconds while music plays
        // and something of ours shows it, because moving between two connected ones is not announced.
        val outputs = com.melisma.app.media.AudioOutputs(context) { settings.setAudioOutput(it) }
        outputs.start()
        scope.launch {
            combine(attention, media.snapshot.map { it.playback.isPlaying }) { seen, playing -> seen && playing }
                .distinctUntilChanged()
                .collectLatest { watching ->
                    outputs.refresh()
                    while (watching) {
                        delay(OUTPUT_POLL_MS)
                        outputs.refresh()
                    }
                }
        }

        // The whole app in one line: whatever the phone is playing decides what we look up.
        scope.launch {
            media.snapshot
                .map { it.track }
                // The player's id as well as the key: a player that publishes its id a moment after
                // the names is still the same track, but one that can now be identified.
                .distinctUntilChanged { old, new ->
                    old?.cacheKey == new?.cacheKey && old?.playerId == new?.playerId
                }
                .collect { track -> lyrics.setTrack(track) }
        }

        // Warm the cache for whatever is queued next, when the player says what that is — unless
        // battery saver is on and has been allowed to skip it. Not worth re-evaluating when the
        // saver changes: this is a guess about a track that has not started, so losing one is
        // nothing, and the track itself is looked up properly when it plays.
        scope.launch {
            media.snapshot
                .map { it.lookUpEarly }
                .distinctUntilChanged { old, new -> old.map { it.cacheKey } == new.map { it.cacheKey } }
                .collect { queued ->
                    lyrics.prefetch(if (saving.value.skipPrefetch) emptyList() else queued)
                }
        }

        // Keyed on the settings as well as the track: turning "use extras from Spotify"
        // off has to drop the artist image and tempo now rather than at the next track, and
        // pasting a cookie has to take effect on what is playing rather than being invisible
        // until the song changes.
        scope.launch {
            combine(media.snapshot, settings.settings) { snapshot, settings ->
                ExtrasInputs(
                    track = snapshot.track,
                    // The player's own artwork is an input, not just a fallback: a session that
                    // publishes a URI sends the track first with no bitmap and the bitmap after,
                    // and once that arrives a searched cover may no longer be an improvement.
                    playerArtworkSize = snapshot.artwork
                        ?.let { minOf(it.width, it.height) }
                        ?: 0,
                    enabled = settings.useSpotifyExtras,
                    artworkSource = settings.artworkSource,
                    // Every credential the chain consults. Keyed on the values, so pasting a token
                    // takes effect on the track that is playing rather than the one after it.
                    spotifyToken = settings.spotifyWebToken.orEmpty() + settings.spDcCookie.orEmpty() +
                        settings.spotifyBrowserTokenActive,
                    appleToken = settings.appleDeveloperToken.orEmpty() + settings.appleStorefront,
                    server = if (settings.cacheServerExtrasActive) {
                        settings.cacheServerUrl.orEmpty() + settings.cacheServerKey.orEmpty() +
                            settings.cacheServerExtrasMode
                    } else {
                        ""
                    },
                )
            }
                .distinctUntilChanged()
                // collectLatest, not collect: a track change must abandon the previous track's
                // downloads instead of queueing behind them, or the tempo of the song that just
                // ended gets applied to the one that just started.
                .collectLatest { inputs -> loadExtras(inputs) }
        }

        // Canvas on its own path rather than inside the extras: it has its own switch, its own
        // host, and nothing the extras chain would want to wait for.
        scope.launch {
            val surfaces = combine(_uiVisible, _inPopup, _carConnected) { window, popup, car ->
                Triple(window, popup, car)
            }
            combine(media.snapshot, settings.settings, saving, surfaces) { snapshot, settings, saving, (window, popup, car) ->
                CanvasInputs(
                    trackId = snapshot.track?.spotifyTrackId,
                    // Only while something on screen would show it: music playing with the app
                    // closed, or behind a floating window held still, would otherwise download a
                    // video for every track. Coming back fetches the one playing then.
                    wanted = canvasShowable(
                        settings,
                        window = window,
                        popup = popup,
                        car = car,
                        blurAvailable = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S,
                    ),
                    spotifyToken = settings.spotifyWebToken.orEmpty() + settings.spDcCookie.orEmpty() +
                        settings.spotifyBrowserTokenActive,
                    server = settings.cacheServerExtrasActive,
                    serverOnly = settings.cacheServerExtrasOnly,
                    serverAddress = settings.cacheServerUrl.orEmpty() + settings.cacheServerKey.orEmpty(),
                    held = saving.stillBackground,
                    heldStill = saving.stillCanvas,
                    dataSaverStill = settings.dataSaverStillCanvas,
                )
            }
                .distinctUntilChanged()
                .collectLatest { inputs -> loadCanvas(inputs) }
        }
    }

    private data class CanvasInputs(
        val trackId: String?,
        val wanted: Boolean,
        val spotifyToken: String,
        val server: Boolean,
        val serverOnly: Boolean,
        val serverAddress: String,
        val held: Boolean,
        val heldStill: Boolean,
        val dataSaverStill: Boolean,
    )

    private suspend fun loadCanvas(inputs: CanvasInputs) {
        _canvasVideo.value = null
        val trackId = inputs.trackId ?: return
        if (!inputs.wanted) return
        val plan = canvasPlan(inputs.held, inputs.heldStill, dataSaverOn(), inputs.dataSaverStill)
        if (plan == CanvasPlan.NONE) return

        // The phone's own token first, as with the artwork: it is about the track playing now. The
        // server when the phone could not ask Spotify, or when it is to be the only source.
        var link = if (inputs.serverOnly) null else spotifyCanvas.canvasFor(trackId)
        if (link == null && inputs.server && (inputs.serverOnly || !spotifyCanvas.hasAnswered(trackId))) {
            val track = media.snapshot.value.track?.takeIf { it.spotifyTrackId == trackId } ?: return
            val extras = runCatching { cacheServerExtras.fetch(track) }.getOrNull()
            link = extras?.canvasUrl?.let { CanvasLink(it, extras.canvasPosterUrl) }
        }
        val canvas = link ?: return

        if (plan == CanvasPlan.STILL) {
            val poster = canvas.posterUrl?.let { canvasCache.poster(it) } ?: return
            _canvasVideo.value = CanvasVideo(trackId, file = null, poster = poster)
            return
        }

        // A video played before is on disk already. One that is not shows its still while it
        // downloads, and keeps showing it if the download never finishes.
        canvasCache.cached(canvas.videoUrl)?.let {
            _canvasVideo.value = CanvasVideo(trackId, it)
            return
        }
        val poster = canvas.posterUrl?.let { canvasCache.poster(it) }
        if (poster != null) _canvasVideo.value = CanvasVideo(trackId, file = null, poster = poster)
        val file = canvasCache.fileFor(canvas.videoUrl) ?: return
        _canvasVideo.value = CanvasVideo(trackId, file, poster)
    }

    /** Data Saver on a metered network: a video per track is exactly what it asks apps not to do. */
    private fun dataSaverOn(): Boolean {
        val manager = connectivity ?: return false
        return manager.isActiveNetworkMetered &&
            manager.restrictBackgroundStatus ==
            android.net.ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED
    }

    /**
     * Everything the artwork chain reads.
     *
     * A data class rather than a tuple because the list kept growing and the bug it caused was
     * invisible: the flow de-duplicated on a Spotify track id, so for any player that publishes
     * none — most of them — every track looked identical to the last and the Apple and cache-server
     * steps never ran at all.
     */
    private data class ExtrasInputs(
        val track: TrackInfo?,
        val playerArtworkSize: Int,
        val enabled: Boolean,
        val artworkSource: ArtworkSource,
        val spotifyToken: String,
        val appleToken: String,
        val server: String,
    )

    private suspend fun loadExtras(inputs: ExtrasInputs) {
        // A different track, or a different way of finding its extras, starts from nothing. The
        // same track run again because its bitmap arrived or its metadata was corrected keeps what
        // it shows until something replaces it, rather than blinking empty.
        val shownFor = inputs.copy(track = null, playerArtworkSize = 0) to inputs.track?.cacheKey
        if (shownFor != extrasShownFor) {
            _extras.value = NowPlayingExtras()
            _searchedArtwork.value = null
            extrasShownFor = shownFor
        }
        if (!inputs.enabled) return

        val track = inputs.track?.takeIf { !it.isEmpty } ?: return
        val trackId = track.spotifyTrackId
        val settingsNow = settings.current
        // Testing the server's extras: nothing the phone can reach itself is asked. What is already
        // remembered on the phone still counts, as the phone's lyrics cache does for the lyrics.
        val serverOnly = settingsNow.cacheServerExtrasOnly

        // What was learned about this track before anything expired. The tempo goes up immediately:
        // it needs no download, and it is the one field here that a token may never be able to
        // supply again. The images follow from addresses that need no credential at all, which is why
        // artwork keeps working months after the token that found it stopped.
        val remembered = extrasStore.get(track.cacheKey)
        if (remembered != null) {
            _extras.value = _extras.value.copy(trackId = trackId, tempo = remembered.tempo)
            val cover = remembered.coverUrl?.let { url ->
                runCatching { spotifyExtras.image(url) }.getOrNull()
            }
            val artist = remembered.artistImageUrl?.let { url ->
                runCatching { spotifyExtras.image(url) }.getOrNull()
            }
            if (media.snapshot.value.track?.cacheKey != track.cacheKey) return
            if (cover != null || artist != null) {
                _extras.value = NowPlayingExtras(
                    trackId = trackId,
                    artistImage = artist,
                    cover = cover,
                    tempo = remembered.tempo,
                )
                // A cover is the expensive thing to find. With one in hand there is nothing left
                // worth a token, so the sources below are not troubled at all.
                if (cover != null) return
            }
        }

        if (trackId != null && !serverOnly) {
            // Spotify's endpoints report an outage by throwing rather than returning null, so
            // a 503 here would otherwise take down the whole collector.
            val details = runCatching { spotifyExtras.extrasFor(trackId) }.getOrNull()
            if (details != null) {
                // The token expires within the hour; this does not.
                details.isrc?.let { isrc ->
                    media.snapshot.value.track?.let { lyrics.noteIsrc(it, isrc) }
                }
                // Written down for the same reason as the ISRC above: the token expires within
                // the hour, and Spotify has closed the analysis endpoint to new applications, so a
                // tempo not kept now may never be obtainable again.
                extrasStore.put(
                    track.cacheKey,
                    tempo = details.tempo,
                    coverUrl = details.coverUrl,
                    artistImageUrl = details.artistImageUrl,
                )
                // Publish the tempo straight away; the images arrive when they arrive.
                _extras.value = _extras.value.copy(trackId = trackId, tempo = details.tempo)

                val cover = details.coverUrl?.let { url ->
                    runCatching { spotifyExtras.image(url) }.getOrNull()
                }
                val artist = details.artistImageUrl?.let { url ->
                    runCatching { spotifyExtras.image(url) }.getOrNull()
                }

                // Guard against a track change while the images were downloading.
                if (media.snapshot.value.track?.spotifyTrackId != trackId) return
                _extras.value = NowPlayingExtras(
                    trackId = trackId,
                    artistImage = artist,
                    cover = cover,
                    tempo = details.tempo,
                )
                if (cover != null || artist != null) return
            }
        }

        // Nothing from Spotify — no token, no match, or an expired token. Apple next: it can
        // only match on name, but its token lasts months rather than an hour.
        if (appleArtwork.isAvailable && !serverOnly) {
            val images = runCatching { appleArtwork.imagesFor(track) }.getOrNull()
            if (images != null) {
                // The developer token alone gets this, so it works without a subscription.
                images.isrc?.let { lyrics.noteIsrc(track, it) }
                extrasStore.put(
                    track.cacheKey,
                    coverUrl = images.coverUrl,
                    artistImageUrl = images.artistImageUrl,
                )
                val cover = images.coverUrl?.let { url ->
                    runCatching { appleArtwork.image(url, APPLE_IMAGE_SIZE) }.getOrNull()
                }
                val artist = images.artistImageUrl?.let { url ->
                    runCatching { appleArtwork.image(url, APPLE_IMAGE_SIZE) }.getOrNull()
                }
                if (cover != null || artist != null) {
                    if (media.snapshot.value.track?.cacheKey != track.cacheKey) return
                    _extras.value = _extras.value.copy(artistImage = artist, cover = cover)
                    return
                }
            }
        }

        // Whatever the server found for itself, back when it had a token.
        if (settingsNow.cacheServerExtrasActive) {
            val cached = runCatching { cacheServerExtras.fetch(track) }.getOrNull()
            if (cached != null) {
                // The server collects these from its own tokens. This is how a phone with none
                // still gets an exact match.
                cached.isrc?.let { lyrics.noteIsrc(track, it) }
                extrasStore.put(
                    track.cacheKey,
                    tempo = cached.tempo,
                    coverUrl = cached.coverUrl,
                    artistImageUrl = cached.artistImageUrl,
                )
                val cover = cached.coverUrl?.let { url ->
                    runCatching { cacheServerExtras.image(url) }.getOrNull()
                }
                val artist = cached.artistImageUrl?.let { url ->
                    runCatching { cacheServerExtras.image(url) }.getOrNull()
                }
                if (cover != null || artist != null || cached.tempo != null) {
                    if (media.snapshot.value.track?.cacheKey != track.cacheKey) return
                    _extras.value = NowPlayingExtras(
                        trackId = trackId,
                        artistImage = artist,
                        cover = cover,
                        tempo = cached.tempo,
                    )
                    if (cover != null) return
                }
            }
        }

        // Last: the keyless search, if a source is chosen for it.
        //
        // Reached whenever nothing above actually produced a cover — which is the fix for a real
        // failure, not a nicety. It used to stand down whenever a token merely *existed*, so an
        // expired Apple token or a cache server holding nothing for this track left the screen with
        // the player's thumbnail and no way to improve on it.
        if (!serverOnly) searchForArtwork(track, inputs)
    }

    /**
     * A bigger cover from a keyless source, when nothing with a token could supply one.
     *
     * Judged against the artwork the player published *now*, from the same snapshot the flow keyed
     * on — not by re-reading it. A session that publishes a URI sends the bitmap in a later
     * emission, and this function runs again for that emission; deciding from a live read would let
     * the two disagree about which artwork it was comparing.
     */
    private suspend fun searchForArtwork(track: TrackInfo, inputs: ExtrasInputs) {
        // Nothing above found one, so there is something to improve on by definition — but the
        // player's own may already be good enough, including once a bitmap it sent late arrives.
        if (inputs.playerArtworkSize >= ARTWORK_GOOD_ENOUGH_PX) {
            _searchedArtwork.value = null
            return
        }

        // The address the player itself published comes first: it is the right cover, not a search
        // for one, and it is the player's own, so it is allowed whatever source is chosen below.
        val published = track.coverUrl?.let { url -> runCatching { artworkSearch.load(url) }.getOrNull() }
        val found = published
            ?: if (inputs.artworkSource == ArtworkSource.PLAYER) {
                return
            } else {
                runCatching { artworkSearch.find(track, inputs.artworkSource) }.getOrNull() ?: return
            }
        if (media.snapshot.value.track?.cacheKey != track.cacheKey) return
        // And only if it is actually an improvement on what the player gave us.
        if (minOf(found.width, found.height) <= inputs.playerArtworkSize) {
            _searchedArtwork.value = null
            return
        }
        _searchedArtwork.value = found
    }

    private companion object {
        /** A minute. The timeout it serves is measured in tens of them. */
        const val IDLE_CHECK_INTERVAL_MS = 60_000L

        const val OUTPUT_POLL_MS = 3_000L

        /** How often to look for the listener's rebinding while something of ours is on screen. */
        const val REBIND_POLL_MS = 500L

        const val CORRECTIONS_SETTLE_MS = 1_000L

        /** Enough of an opened file to tell a backup from lyrics. */
        const val HEAD_BYTES = 4 * 1024
        const val MAX_BACKUP_BYTES = 64 * 1024 * 1024
    }
}

class MelismaApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        // There for one web page, which needs none of what follows.
        if (getProcessName().endsWith(BrowserTokenService.PROCESS)) return
        com.melisma.app.util.CrashLog.install(this)
        container = AppContainer(this)
    }

    /** Lets go of what can be had again before Android closes the app for its memory, as televisions do. */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (!::container.isInitialized) return
        // Leaving the screen is not a shortage: the next song's readings are still wanted.
        if (level < TRIM_MEMORY_RUNNING_LOW || level == TRIM_MEMORY_UI_HIDDEN) return
        com.melisma.app.util.CrashLog.shortOfMemory(this, level)
        container.releaseMemory()
    }
}

private const val FOLDER_ACCESS =
    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
        android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
