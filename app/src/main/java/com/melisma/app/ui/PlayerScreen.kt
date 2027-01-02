package com.melisma.app.ui

import android.media.AudioManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.melisma.app.AppContainer
import com.melisma.app.BuildConfig
import com.melisma.app.dream.DreamContent
import com.melisma.app.lyrics.SongRules
import com.melisma.app.lyrics.LyricsState
import com.melisma.app.lyrics.model.LyricsDocument
import com.melisma.app.lyrics.model.LyricsKind
import com.melisma.app.settings.CanvasMode
import com.melisma.app.settings.ChineseReading
import com.melisma.app.settings.MediaPanelSide
import com.melisma.app.settings.Settings
import com.melisma.app.settings.ViewMode
import com.melisma.app.ui.background.ArtworkColors
import com.melisma.app.ui.background.CanvasFraming
import com.melisma.app.ui.background.CanvasVideoBackground
import com.melisma.app.ui.background.canvasFraming
import com.melisma.app.ui.background.DynamicBackground
import com.melisma.app.ui.components.AppIcons
import com.melisma.app.ui.components.InsetMenu
import com.melisma.app.ui.components.MediaPanel
import com.melisma.app.ui.components.NowBar
import com.melisma.app.ui.components.ROMANIZATION_MARK
import com.melisma.app.ui.components.TransportFocus
import com.melisma.app.ui.components.VolumeRow
import com.melisma.app.ui.lyrics.LyricsView
import com.melisma.app.settings.TranslationSource
import com.melisma.app.ui.theme.AccentTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import com.melisma.app.update.Updater
import com.melisma.app.util.HanScripts
import com.melisma.app.util.Script
import com.melisma.app.settings.BarButton
import com.melisma.app.ui.components.UpNextCard
import com.melisma.app.util.isTelevision

/** How long the controls stay on a television after the last press. */
private const val CONTROLS_LINGER_MS = 8_000L

/** How long what is queued stays up after the song's name is tapped. */
private const val UP_NEXT_LINGER_MS = 10_000L

/** How long a track or a button stays up after its player has taken it back. */
private const val STEADY_MS = 1_500L

@Composable
fun PlayerScreen(
    container: AppContainer,
    inPopup: StateFlow<Boolean>,
    onOpenNotificationAccess: () -> Unit,
    onEnterPopup: () -> Unit,
    onRest: (Rest) -> Unit,
    modifier: Modifier = Modifier,
) {
    val published by container.media.snapshot.collectAsStateWithLifecycle()
    val permissionGranted by container.media.permissionGranted.collectAsStateWithLifecycle()
    val lyricsState by container.lyrics.state.collectAsStateWithLifecycle()
    val settings by container.settings.settings.collectAsStateWithLifecycle()
    val popup by inPopup.collectAsStateWithLifecycle()
    val extras by container.extras.collectAsStateWithLifecycle()
    val canvas by container.canvasVideo.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val haptics = LocalHapticFeedback.current
    val saving by container.saving.collectAsStateWithLifecycle()

    val television = remember(context) { context.isTelevision() }
    val snapshot = steady(published)

    var demoMode by remember { mutableStateOf(false) }
    // Spotify's full-size cover beats the thumbnail a media session publishes, so prefer it
    // for the background, the palette and the artwork everywhere it is shown.
    val searchedArtwork by container.searchedArtwork.collectAsStateWithLifecycle()
    // Spotify's full-size cover first, then one found by searching, then whatever the player
    // published. In that order because each is a better claim about this exact track than the
    // next: an id beats a title match, and a title match only beats a thumbnail because the
    // thumbnail is too small to look at.
    val artwork = when {
        demoMode -> DemoLyrics.artwork
        else -> extras.cover ?: searchedArtwork ?: snapshot.artwork
    }
    val colors = remember(artwork) { ArtworkColors.from(artwork) }
    var showSettings by remember { mutableStateOf(false) }

    var showWelcome by remember { mutableStateOf(false) }
    // First run only. Deliberately not gated on the permission: the guide is what explains
    // why the permission is needed in the first place.
    LaunchedEffect(settings.welcomeSeen) {
        // Not on a television, where a remote jumps past the reading to the buttons: the screen
        // underneath says the one thing that has to be done first.
        if (!settings.welcomeSeen && !television) showWelcome = true
    }
    /** Whether the screensaver is up, asked for or after being left alone. */
    var resting by remember { mutableStateOf(false) }
    var selectionMode by remember { mutableStateOf(false) }
    /** Whether the lines being selected are to be read differently, rather than copied. */
    var correcting by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(emptySet<Int>()) }
    /** The line whose readings are being changed. */
    var readingLine by remember { mutableStateOf<com.melisma.app.lyrics.model.LyricLine?>(null) }

    // Ask about updates once the screen is up. Respects the setting, and says nothing at all when
    // there is nothing to say.
    //
    // On every resume rather than once per composition: a media app is left running for days, so
    // "on launch" alone means a process that never dies never looks again. The first look of a run
    // always goes out and the rest are held off by the updater's interval, so coming back to the app
    // after a while checks, and flicking away and back does not.
    val updateState by container.updater.state.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(Unit) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            container.updater.check(automatic = true)
        }
    }

    // Anything the user asked for that has something to report — which for now is the manual
    // re-lookup, a button that otherwise gave no sign of having worked.
    LaunchedEffect(Unit) {
        container.lyrics.announcements.collect { message ->
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    /** Finding the offset by ear; see [SyncPanel]. */
    var syncing by remember { mutableStateOf(false) }
    /** What it has found so far, tried on the lyrics and not kept until said so. */
    var triedOffset by remember { mutableStateOf<Int?>(null) }
    // Found by ear through one thing, it says nothing of another.
    LaunchedEffect(settings.audioOutput) { syncing = false }
    LaunchedEffect(syncing) { if (!syncing) triedOffset = null }

    // A floating window is the size of a postage stamp; whatever was covering the lyrics
    // has to get out of the way, or shrinking the app hands the user a miniature settings
    // sheet instead of the thing they wanted to keep watching.
    LaunchedEffect(popup) {
        if (popup) {
            showSettings = false
            showWelcome = false
            selectionMode = false
            readingLine = null
            syncing = false
        }
    }

    if (!popup && !showWelcome && !resting) {
        AccentTheme(colors.accent) {
            UpdatePrompt(
                state = updateState,
                currentVersion = container.updater.currentVersion,
                onInstall = {
                    // Both states, because pressing Install after cancelling Android's installer has to
                    // hand the same file over again rather than doing nothing — which, with the only
                    // button in the dialog, is what left it stuck.
                    val release = when (val state = updateState) {
                        is Updater.State.Available -> state.release
                        is Updater.State.ReadyToInstall -> state.release
                        else -> null
                    }
                    release?.let { container.updater.install(it) }
                },
                onSkip = {
                    (updateState as? Updater.State.Available)?.let {
                        container.updater.skip(it.release)
                    }
                },
                onDismiss = { container.updater.dismiss() },
            )
        }
    }
    val offeredBackup by container.offeredBackup.collectAsStateWithLifecycle()
    if (!popup) {
        offeredBackup?.let { text ->
            key(text) { RestoreDialog(container, text) { container.offeredBackup.value = null } }
        }
    }
    var settingsAt by remember { mutableStateOf<String?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    val shownLines = remember { MutableSharedFlow<Int>(extraBufferCapacity = 1) }
    var choosingButtons by remember { mutableStateOf(false) }
    /** Counts taps on the song's name, each of which shows what is queued for a while. */
    var askedNext by remember { mutableIntStateOf(0) }
    var showingNext by remember { mutableStateOf(false) }
    LaunchedEffect(askedNext) {
        if (askedNext == 0) return@LaunchedEffect
        showingNext = true
        delay(UP_NEXT_LINGER_MS)
        showingNext = false
    }

    // Leaving selection mode should not leave a highlight behind.
    LaunchedEffect(selectionMode) { if (!selectionMode) selected = emptySet() }
    LaunchedEffect(snapshot.track?.cacheKey) {
        selectionMode = false
        readingLine = null
        showingNext = false
        syncing = false
        searching = false
    }

    var remotePresses by remember { mutableIntStateOf(0) }
    /** Counts touches, which with [remotePresses] is how long the app has been left alone. */
    var touches by remember { mutableIntStateOf(0) }
    val busy = showSettings || menuOpen || choosingButtons || syncing || selectionMode || searching || readingLine != null || popup || showWelcome || !permissionGranted
    LaunchedEffect(settings.screensaverAfterMinutes, touches, remotePresses, busy, resting) {
        if (settings.screensaverAfterMinutes == 0 || busy || resting) return@LaunchedEffect
        // Away from the screen is not left alone on it, so the wait begins again on coming back.
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            delay(settings.screensaverAfterMinutes * 60_000L)
            resting = true
        }
    }
    if (popup) resting = false
    if (resting) Resting { resting = false }
    var clockShown by remember { mutableStateOf(false) }
    val rest = if (!resting) Rest.NONE else if (clockShown) Rest.CLOCK else Rest.SONG
    LaunchedEffect(rest) { onRest(rest) }

    // On a television the controls stay out of the way until the remote is touched, and leave again
    // once it has been put down. Not while the permission is missing: that screen has a button.
    var controlsAsked by remember { mutableStateOf(false) }
    val controlsAway = television && !controlsAsked && !syncing && !popup && (permissionGranted || demoMode)
    val screenFocus = remember { FocusRequester() }
    val controlsFocus = remember { FocusRequester() }
    val transportFocus = remember { TransportFocus() }
    var controlsStart by remember { mutableStateOf<FocusRequester?>(null) }
    val pageTurns = remember { MutableSharedFlow<Int>(extraBufferCapacity = 1) }
    val controlsAlpha by animateFloatAsState(if (controlsAway) 0f else 1f, label = "controls")
    LaunchedEffect(controlsAsked, remotePresses, showSettings, menuOpen, choosingButtons) {
        if (controlsAsked && !showSettings && !menuOpen && !choosingButtons) {
            delay(CONTROLS_LINGER_MS)
            controlsAsked = false
        }
    }
    LaunchedEffect(controlsAway, resting) {
        if (!television) return@LaunchedEffect
        when {
            controlsAway || resting -> screenFocus.requestFocus()
            else -> {
                // The button asked for, or else play, so that two presses pause; a player that takes
                // no commands has neither.
                val wanted = listOfNotNull(controlsStart, transportFocus.play, controlsFocus)
                wanted.firstOrNull { focus -> runCatching { focus.requestFocus() }.getOrDefault(false) }
            }
        }
    }
    val remote = if (!television) {
        Modifier
    } else {
        Modifier
            .focusRequester(screenFocus)
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) remotePresses++
                if (resting) {
                    // The volume and the song can be changed without waking it.
                    if (remoteCommand(event.nativeKeyEvent.keyCode) == null && event.key != Key.Back) return@onPreviewKeyEvent false
                    // Once it is let go of, or the release would press whatever comes back.
                    if (event.type == KeyEventType.KeyUp) {
                        resting = false
                        controlsAsked = false
                    }
                    return@onPreviewKeyEvent true
                }
                // Before Compose sees it: with a button highlighted it spends the first Back on
                // letting go of that.
                if (controlsAsked && !syncing && event.key == Key.Back) {
                    if (event.type == KeyEventType.KeyUp) controlsAsked = false
                    return@onPreviewKeyEvent true
                }
                val command = remoteCommand(event.nativeKeyEvent.keyCode)
                if (!controlsAway || command == null) return@onPreviewKeyEvent false
                val down = event.type == KeyEventType.KeyDown
                when (command) {
                    // On the way up, or the release would land on the button that has just been
                    // given the highlight and press it.
                    RemoteCommand.SHOW_CONTROLS -> if (!down) {
                        controlsStart = when (event.key) {
                            Key.DirectionLeft -> transportFocus.previous
                            Key.DirectionRight -> transportFocus.next
                            else -> null
                        }
                        controlsAsked = true
                    }
                    RemoteCommand.PAGE_UP -> if (down) pageTurns.tryEmit(-1)
                    RemoteCommand.PAGE_DOWN -> if (down) pageTurns.tryEmit(1)
                }
                true
            }
            .focusable()
    }

    val document = when {
        demoMode -> DemoLyrics.document
        else -> (lyricsState as? LyricsState.Loaded)?.document
    }
    // Selected lines are indices into one document. Looking the track up again or importing a
    // file replaces it under the same track, and the indices would then pick out other lines. A
    // translation arriving keeps the lines, so it keeps the selection.
    val documentLines = remember(document) { document?.lines?.map { it.text } }
    LaunchedEffect(documentLines) { selectionMode = false }

    val audioManager = remember { context.getSystemService(AudioManager::class.java) }
    var volume by remember { mutableFloatStateOf(audioManager.musicVolume()) }
    LaunchedEffect(settings.showVolumeSlider) {
        if (!settings.showVolumeSlider) return@LaunchedEffect
        // Poll so the slider still reflects the hardware keys — but only while there is a slider
        // on screen to reflect them on. Reading the volume is a call into the audio service, and
        // a composition outlives the window it was drawn in: unguarded, this went on asking twice
        // a second for as long as the process lived.
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                volume = audioManager.musicVolume()
                delay(500)
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = container.lyrics.importLocal(uri)
                Toast.makeText(
                    context,
                    if (ok) "Lyrics file loaded" else "Melisma can't read that file as lyrics",
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    fun copyText(text: String, message: String) {
        if (text.isBlank()) return
        scope.launch {
            clipboard.setClipEntry(
                ClipEntry(android.content.ClipData.newPlainText("Lyrics", text)),
            )
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    // A floating window is small and often on screen for a long time; a still background there is
    // both calmer and cheaper. Battery saver asks for the same thing more directly.
    val popupStill = popup && settings.popupStillBackground
    val preferStill = popupStill || saving.stillBackground
    // The window always freezes Living rather than swapping it: at that size the two look alike.
    val stillAsCover = saving.stillAsCover && !popupStill
    // Only the playing track's, and where the background is held still, only a still of it.
    val video = canvas?.takeIf {
        settings.canvasMode != CanvasMode.OFF && !popupStill && !demoMode &&
            (!saving.stillBackground || it.file == null) &&
            it.trackId == snapshot.track?.spotifyTrackId
    }
    var videoShowing by remember { mutableStateOf(false) }
    val framing = canvasFraming(
        landscape = LocalConfiguration.current.run { screenWidthDp > screenHeightDp },
        mode = settings.canvasMode,
        // The conditions MainContent shows Cinema's panel under; the floating window has none.
        cinemaPanel = !popup && settings.viewMode == ViewMode.CINEMA && snapshot.track != null,
    )
    val canvasCard: (@Composable (Modifier) -> Unit)? =
        if (video != null && framing == CanvasFraming.CARD) {
            { mod ->
                // The track, not the file: the still and then the video are one Canvas.
                key(video.trackId) {
                    CanvasVideoBackground(
                        file = video.file,
                        poster = video.poster,
                        blurred = false,
                        playing = snapshot.playback.isPlaying,
                        onShowing = { videoShowing = it },
                        modifier = mod,
                        framing = CanvasFraming.CARD,
                    )
                }
            }
        } else {
            null
        }

    val touched = Modifier.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.type == PointerEventType.Press) touches++
                if (resting) {
                    event.changes.forEach { it.consume() }
                    if (event.type == PointerEventType.Release) resting = false
                }
            }
        }
    }
    Box(modifier.fillMaxSize().then(remote).then(touched)) {
        if (resting) {
            // In place of the page and not over it, or both would be drawn.
            DreamContent(container, onClock = { clockShown = it })
            return@Box
        }
        DynamicBackground(
            artwork = artwork,
            colors = colors,
            style = settings.backgroundStyle,
            blurRadius = settings.backgroundBlur,
            preferStill = preferStill,
            stillAsCover = stillAsCover,
            // Paused music stops the drift, which stops the redraws. The demo is exempt: it
            // exists to show the renderer off, and there is no playhead behind it to stop. A video
            // covering it stops it too, since nothing of it is visible.
            playing = (snapshot.playback.isPlaying || demoMode) &&
                !(videoShowing && framing == CanvasFraming.FILL),
            artistImage = extras.artistImage,
            tempoBpm = extras.tempo,
        )

        if (video != null && framing != CanvasFraming.CARD) {
            // The track, not the file: the still and then the video are one Canvas.
            key(video.trackId) {
                CanvasVideoBackground(
                    file = video.file,
                    poster = video.poster,
                    blurred = settings.canvasMode == CanvasMode.BLURRED || framing == CanvasFraming.COLUMN,
                    playing = snapshot.playback.isPlaying,
                    onShowing = { videoShowing = it },
                    framing = framing,
                )
            }
        }

        if (popup) {
            PopupContent(
                document = document,
                settings = settings,
                creditRequired = document != null && container.lyrics.creditRequired(document),
                snapshot = snapshot,
                artwork = artwork,
                positionProvider = rememberPositionProvider(snapshot, settings),
            )
        } else {
            // What the last song offered, while the next one's words are being found, so the bar does
            // not dim and light again with every song.
            val loadedNow = lyricsState as? LyricsState.Loaded
            var offered by remember { mutableStateOf<LyricsState.Loaded?>(null) }
            LaunchedEffect(lyricsState) { if (lyricsState != LyricsState.Loading) offered = loadedNow }
            val offers = loadedNow ?: offered.takeIf { lyricsState == LyricsState.Loading }
            val offeredDocument = document ?: offers?.document
            val serverSaid by container.serverCorrections.held.collectAsStateWithLifecycle()
            val identified by container.lyrics.identifications.collectAsStateWithLifecycle()
            // Not the last song's, unlike the rest of the bar: it is said of this one.
            val ownDocument = document ?: loadedNow?.document
            val readAs by produceState<ChineseReading?>(null, ownDocument, snapshot.track?.cacheKey, settings, serverSaid, identified) {
                val track = snapshot.track
                value = if (demoMode || track == null || ownDocument == null) null else container.lyrics.readAs(track, ownDocument, settings)
            }
            Column(
                // Some televisions still trim the edges of the picture.
                Modifier.fillMaxSize()
                    .then(if (television) Modifier.padding(horizontal = 24.dp, vertical = 12.dp) else Modifier),
            ) {
                val controls: @Composable () -> Unit = {
                    ViewControls(
                        // Faded rather than removed, so the lyrics are not laid out again each time.
                        modifier = Modifier.graphicsLayer { alpha = controlsAlpha },
                        chipFocus = controlsFocus,
                        television = television,
                        sourceLabel = if (demoMode) "Renderer preview" else snapshot.sourceLabel,
                        // A line kept for it even when empty, or the bar changes height between songs.
                        providerName = providerLabel(demoMode, lyricsState) ?: " ".takeIf { snapshot.sourceLabel != null },
                        settings = settings,
                        accent = colors.accent,
                        romanizationAvailable = demoMode || offers?.romanizationAvailable == true,
                        translationAvailable = demoMode || offers?.translationPossible == true,
                        hasDocument = offeredDocument != null,
                        freeReadAvailable = offeredDocument?.isSynced == true,
                        popupAvailable = settings.popupLyricsEnabled && !television,
                        onToggleRomanization = {
                            container.settings.setShowRomanization(!settings.showRomanization)
                        },
                        onToggleTranslation = {
                            val loaded = lyricsState as? LyricsState.Loaded
                            val supplied = loaded?.translationAvailable == true
                            val now = container.settings.toggleTranslation(supplied)
                            // Falling through to the on-device translator is the right
                            // answer but a surprising one, so it is said out loud — and it
                            // is the moment to mention the download, not after it starts.
                            if (now == TranslationSource.DEVICE && !supplied) {
                                Toast.makeText(
                                    context,
                                    "This source has no translation — translating on this " +
                                        "device instead. The first language downloads a model.",
                                    Toast.LENGTH_LONG,
                                ).show()
                            }
                        },
                        onToggleCinema = { container.settings.toggleViewMode() },
                        onSwapSide = { container.settings.toggleMediaPanelSide() },
                        onEnterPopup = onEnterPopup,
                        onToggleFreeRead = { container.settings.setFreeRead(!settings.freeRead) },
                        onStartSelection = {
                            correcting = false
                            selectionMode = document != null
                        },
                        correctable = !demoMode && remember(documentLines) { documentLines.orEmpty().any { line -> line.any(::isHan) } },
                        nextKnown = snapshot.upNext.isNotEmpty(),
                        onUpNext = { askedNext++ },
                        onScreensaver = { resting = true },
                        onStartCorrecting = {
                            correcting = true
                            selectionMode = document != null
                        },
                        onImport = { importLauncher.launch(arrayOf("*/*")) },
                        onRetry = { container.lyrics.retry() },
                        onSettings = { showSettings = true },
                        readAs = readAs,
                        onThisSong = {
                            settingsAt = "track"
                            showSettings = true
                        },
                        onSearch = { searching = true },
                        onSync = {
                            when {
                                !snapshot.playback.isPlaying ->
                                    Toast.makeText(context, "Start the song first", Toast.LENGTH_SHORT).show()
                                document?.isSynced == true -> syncing = true
                            }
                        },
                        onMenu = { menuOpen = it },
                        onChooseButtons = { choosingButtons = true },
                    )
                }

                if (settings.controlsPosition == com.melisma.app.settings.ControlsPosition.TOP) {
                    Box(Modifier.statusBarsPadding()) { controls() }
                } else {
                    Spacer(Modifier.statusBarsPadding())
                }

                Box(Modifier.weight(1f).fillMaxWidth()) {
                    MainContent(
                        container = container,
                        settings = triedOffset?.let { settings.copy(syncOffsetMs = it) } ?: settings,
                        snapshot = snapshot,
                        artwork = artwork,
                        colors = colors,
                        permissionGranted = permissionGranted,
                        lyricsState = lyricsState,
                        demoMode = demoMode,
                        document = document,
                        selectionMode = selectionMode,
                        selected = selected,
                        volume = volume,
                        shownLines = shownLines,
                        onTitle = { askedNext++ },
                        onVolumeChange = {
                            volume = it
                            audioManager.setMusicVolume(it)
                        },
                        onSelectLine = { index ->
                            selected = if (index in selected) selected - index else selected + index
                        },
                        onLongPressLine = { line ->
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            copyText(line.text, "Line copied")
                        },
                        onGrantPermission = onOpenNotificationAccess,
                        onStartDemo = { demoMode = true },
                        canvasCard = canvasCard,
                        canvasShowing = videoShowing,
                        transportFocus = transportFocus,
                        pageTurns = pageTurns.takeIf { television },
                    )
                    if (settings.showUpNext && !selectionMode && !syncing) {
                        AccentTheme(colors.accent) {
                            UpNextCard(
                                snapshot.upNext,
                                snapshot.playback,
                                showingNext,
                                playing = { entry -> if (entry.reachable(snapshot.transport)) ({ container.media.playQueued(entry) }) else null },
                                onMore = { askedNext++ },
                                onLess = { showingNext = false },
                                Modifier.align(Alignment.BottomCenter),
                            )
                        }
                    }
                }

                if (selectionMode && correcting) {
                    val track = snapshot.track
                    // Only Chinese has a language to choose: a Japanese song's kanji are Japanese.
                    val chineseLines = remember(documentLines, selected) {
                        val lines = documentLines.orEmpty()
                        val scripts = HanScripts.of(lines)
                        selected.mapNotNull(lines::getOrNull)
                            .filter { line -> line.any(::isHan) && scripts.of(line) == Script.CHINESE }
                    }
                    val serverSaid by container.serverCorrections.held.collectAsStateWithLifecycle()
                    val rules by produceState(SongRules.NONE, track?.cacheKey, document, settings.corrections, serverSaid) {
                        value = track?.let { container.lyrics.rulesFor(it) } ?: SongRules.NONE
                    }
                    AccentTheme(colors.accent) {
                        CorrectingPanel(
                            count = selected.size,
                            readAs = container.lyrics.lineReading(chineseLines, rules),
                            onReadAs = if (chineseLines.isEmpty() || track == null) {
                                null
                            } else {
                                { reading ->
                                    scope.launch { container.lyrics.setLineReading(track, chineseLines, reading) }
                                    val lines = if (chineseLines.size == 1) "Line" else "${chineseLines.size} lines"
                                    val said = if (reading == ChineseReading.AUTO) "read like the song" else "read as ${reading.label}"
                                    val shown = if (settings.showRomanization) "" else ". Turn romanization on to see it"
                                    Toast.makeText(context, "$lines $said$shown", Toast.LENGTH_SHORT).show()
                                    selectionMode = false
                                }
                            },
                            // One line at a time: a reading is chosen for a character or a word in it.
                            onChangeReading = selected.singleOrNull()?.let { document?.lines?.getOrNull(it) }
                                ?.takeIf { line -> track != null && line.text.any(::isHan) }
                                ?.let { line ->
                                    {
                                        readingLine = line
                                        selectionMode = false
                                    }
                                },
                            onCancel = { selectionMode = false },
                        )
                    }
                } else if (selectionMode) {
                    AccentTheme(colors.accent) {
                        SelectionPanel(
                            count = selected.size,
                            onCopy = {
                                val doc = document
                                if (doc != null) {
                                    copyText(
                                        doc.textForLines(selected),
                                        if (selected.size == 1) "Line copied" else "${selected.size} lines copied",
                                    )
                                }
                                selectionMode = false
                            },
                            onSelectAll = {
                                selected = document?.lines?.indices
                                    ?.filter { document.lines[it].text.isNotBlank() }
                                    ?.toSet()
                                    .orEmpty()
                            },
                            onCancel = { selectionMode = false },
                        )
                    }
                } else if (syncing && document != null) {
                    val key = snapshot.track?.cacheKey
                    val playback by rememberUpdatedState(snapshot.playback)
                    AccentTheme(colors.accent) {
                        SyncPanel(
                            starts = remember(document) {
                                document.lines.filter { !it.isInterlude && it.role != com.melisma.app.lyrics.model.LineRole.BACKGROUND && it.text.isNotBlank() }
                                    .map { it.startMs }
                            },
                            songOffsetMs = settings.offsetFor(key) - settings.syncOffsetMs,
                            offsetMs = triedOffset ?: settings.syncOffsetMs,
                            outputName = outputLabel(settings.audioOutput, television),
                            playerMs = { playback.currentMs() },
                            onTry = { triedOffset = it },
                            onKeep = {
                                container.settings.setSyncOffset(it)
                                syncing = false
                            },
                            onCancel = { syncing = false },
                        )
                    }
                } else if (settings.viewMode == ViewMode.LYRICS) {
                    // One navigation-bar inset for the pair of them. Applying it to the bar
                    // and again to the volume row put the whole bar's worth of gap between
                    // them, which is where the empty band above the slider came from.
                    Column(Modifier.navigationBarsPadding()) {
                        snapshot.track?.let { track ->
                            NowBar(
                                track = track,
                                playback = snapshot.playback,
                                artwork = artwork,
                                accent = colors.accent,
                                transport = snapshot.transport,
                                onTogglePlay = { container.media.togglePlayPause() },
                                onNext = { container.media.skipNext() },
                                onPrevious = { container.media.skipPrevious() },
                                onSeek = { container.media.seekTo(it) },
                                onOpenSource = { container.media.openSourceApp() },
                                onTitle = { askedNext++ },
                                transportFocus = transportFocus,
                            )
                        }
                        if (settings.showVolumeSlider && snapshot.track != null && !television) {
                            Box(Modifier.padding(horizontal = 18.dp)) {
                                VolumeRow(
                                    volume = volume,
                                    accent = colors.accent,
                                    onVolumeChange = {
                                        volume = it
                                        audioManager.setMusicVolume(it)
                                    },
                                )
                            }
                        }
                    }
                }

                if (settings.controlsPosition ==
                    com.melisma.app.settings.ControlsPosition.BOTTOM
                ) {
                    Box(Modifier.navigationBarsPadding()) { controls() }
                } else if (settings.viewMode == ViewMode.CINEMA && !selectionMode && !syncing) {
                    // Cinema view puts the transport buttons at the bottom of the artwork
                    // panel, and with the controls moved to the top there was nothing below
                    // to hold the navigation bar off them — so the system bar sat on top of
                    // play and skip. Reserve the inset explicitly.
                    Spacer(Modifier.navigationBarsPadding())
                }
            }
        }

        if (showWelcome) {
            AccentTheme(colors.accent) {
                WelcomeSheet(
                    accent = colors.accent,
                    permissionGranted = permissionGranted,
                    onGrantPermission = {
                        container.settings.setWelcomeSeen(true)
                        showWelcome = false
                        onOpenNotificationAccess()
                    },
                    onOpenSettings = {
                        container.settings.setWelcomeSeen(true)
                        showWelcome = false
                        showSettings = true
                    },
                    onDismiss = {
                        container.settings.setWelcomeSeen(true)
                        showWelcome = false
                    },
                )
            }
        }

        readingLine?.let { line ->
        snapshot.track?.let { track ->
            AccentTheme(colors.accent) {
                ReadingSheet(
                    container = container,
                    track = track,
                    line = line,
                    accent = colors.accent,
                    onDismiss = { readingLine = null },
                )
            }
        }
    }

    if (showSettings) {
            AccentTheme(colors.accent) {
                SettingsSheet(
                    container = container,
                    settings = settings,
                    accent = colors.accent,
                    songWriters = (lyricsState as? LyricsState.Loaded)?.document?.songWriters
                        ?: emptyList(),
                    onCopyAll = {
                        val doc = document
                        if (doc != null) copyText(doc.allText(), "Lyrics copied")
                    },
                    onShowWelcome = {
                        showSettings = false
                        showWelcome = true
                    },
                    onScreensaver = {
                        showSettings = false
                        resting = true
                    },
                    onDismiss = {
                        showSettings = false
                        settingsAt = null
                    },
                    openAt = settingsAt,
                )
            }
        }
        if (searching && document != null) {
            AccentTheme(colors.accent) {
                LyricsSearchSheet(
                    document = document,
                    accent = colors.accent,
                    creditRequired = container.lyrics.creditRequired(document),
                    onCredit = sourceTap(context, container.lyrics.sourceLink(document), document)?.let { open -> { open(null) } },
                    onPick = { index ->
                        searching = false
                        // Someone reading freely is looking for the words, not asking for the song to jump:
                        // tapping the line it lands on does that.
                        val seeks = document.isSynced && settings.tapLineToSeek && snapshot.transport.seek && !settings.freeRead
                        if (seeks) {
                            container.media.seekTo(document.lines[index].startMs - settings.offsetFor(snapshot.track?.cacheKey).toLong())
                        }
                        // Somewhere the player is not sent to is still somewhere to read.
                        if (!seeks) shownLines.tryEmit(index)
                    },
                    onDismiss = { searching = false },
                )
            }
        }
        if (choosingButtons) {
            AccentTheme(colors.accent) {
                BarButtonsSheet(
                    shown = settings.barButtons,
                    television = television,
                    onChange = container.settings::setBarButton,
                    onDismiss = { choosingButtons = false },
                )
            }
        }
    }
}

/** What the app's own screensaver is showing, which decides the system bars and whether the screen may go off. */
enum class Rest { NONE, SONG, CLOCK }

/** What goes with the app's own screensaver being up: back ends it, and so does leaving the app. */
@Composable
private fun Resting(onEnd: () -> Unit) {
    val end by rememberUpdatedState(onEnd)
    BackHandler { end() }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { end() }
}

/** Recomputed only when the playhead report or the offset changes, never per frame. */
@Composable
private fun rememberPositionProvider(
    snapshot: com.melisma.app.media.PlayerSnapshot,
    settings: Settings,
): () -> Long {
    val playback = snapshot.playback
    val offset = settings.offsetFor(snapshot.track?.cacheKey)
    return remember(playback, offset) { { playback.currentMs() + offset } }
}

private fun providerLabel(demoMode: Boolean, state: LyricsState): String? = when {
    demoMode -> DemoLyrics.document.providerName
    (state as? LyricsState.Loaded)?.translating == true -> "translating…"
    else -> (state as? LyricsState.Loaded)?.document?.providerName
}

private fun LyricsDocument.textForLines(indices: Set<Int>): String =
    lines.withIndex()
        .filter { it.index in indices && it.value.text.isNotBlank() }
        .joinToString("\n") { it.value.text }

private fun LyricsDocument.allText(): String =
    lines.filter { it.text.isNotBlank() }.joinToString("\n") { it.text }

private fun AudioManager?.musicVolume(): Float {
    if (this == null) return 0f
    val max = getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    return getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max
}

private fun AudioManager?.setMusicVolume(fraction: Float) {
    if (this == null) return
    val max = getStreamMaxVolume(AudioManager.STREAM_MUSIC)
    runCatching {
        setStreamVolume(
            AudioManager.STREAM_MUSIC,
            (fraction.coerceIn(0f, 1f) * max).toInt(),
            0,
        )
    }
}

// ---- content ------------------------------------------------------------------

@Composable
private fun MainContent(
    container: AppContainer,
    settings: Settings,
    snapshot: com.melisma.app.media.PlayerSnapshot,
    artwork: android.graphics.Bitmap?,
    colors: ArtworkColors,
    permissionGranted: Boolean,
    lyricsState: LyricsState,
    demoMode: Boolean,
    document: LyricsDocument?,
    selectionMode: Boolean,
    selected: Set<Int>,
    onTitle: () -> Unit,
    shownLines: Flow<Int>,
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    onSelectLine: (Int) -> Unit,
    onLongPressLine: (com.melisma.app.lyrics.model.LyricLine) -> Unit,
    onGrantPermission: () -> Unit,
    onStartDemo: () -> Unit,
    /** A Canvas for Cinema's panel, in place of the cover. */
    canvasCard: (@Composable (Modifier) -> Unit)?,
    canvasShowing: Boolean,
    transportFocus: TransportFocus,
    /** Presses of up and down on a remote, or null where there is a finger. */
    pageTurns: Flow<Int>?,
) {
    when {
        !permissionGranted && !demoMode -> PermissionGate(
            accent = colors.accent,
            onGrant = onGrantPermission,
            onCheck = { container.media.refresh() },
        )

        !snapshot.hasTrack && !demoMode -> StatusMessage(
            title = "Nothing playing",
            body = "Start a song in Spotify — or any player — and the lyrics will show up here.",
            action = if (BuildConfig.DEBUG) "Preview the renderer" else null,
            accent = colors.accent,
            onAction = onStartDemo,
        )

        else -> {
            val words: @Composable (Modifier) -> Unit = { mod ->
                if (document == null) {
                    Box(mod) { LyricsStatus(lyricsState, colors.accent, canImport = pageTurns == null) }
                } else {
                    val positionProvider = rememberPositionProvider(snapshot, settings)
                    val sourceTap = sourceTap(LocalContext.current, container.lyrics.sourceLink(document), document)
                    Column(mod) {
                        LyricsView(
                            document = document,
                            settings = settings,
                            positionMsProvider = positionProvider,
                            // The offset taken back off: the renderer adds it to the player's position,
                            // so seeking to a line's own time would light the neighbour instead.
                            onSeek = { container.media.seekTo(it - settings.offsetFor(snapshot.track?.cacheKey)) },
                            selectionMode = selectionMode,
                            selectedIndices = selected,
                            onSelectLine = onSelectLine,
                            onLongPressLine = onLongPressLine,
                            // Up and down already read ahead on a remote, and the button to leave this is not there.
                            // A page being picked from holds still, or the line reached for has moved on.
                            freeRead = settings.freeRead && pageTurns == null || selectionMode,
                            creditRequired = container.lyrics.creditRequired(document),
                            onSourceTap = sourceTap,
                            shownLines = shownLines,
                            pageTurns = pageTurns,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        )
                        UnsyncedNotice(visible = document.kind == LyricsKind.STATIC)
                    }
                }
            }

            val track = snapshot.track
            if (settings.viewMode == ViewMode.CINEMA && track != null) {
                // Kept up between songs, with only the words' side changing: taken down for each
                // lookup, it flashed past, and took the button a remote was on with it.
                CinemaLayout(
                    side = settings.mediaPanelSide,
                    media = { mod ->
                        MediaPanel(
                            track = track,
                            playback = snapshot.playback,
                            artwork = artwork,
                            accent = colors.accent,
                            transport = snapshot.transport,
                            showVolume = settings.showVolumeSlider && pageTurns == null,
                            volume = volume,
                            onVolumeChange = onVolumeChange,
                            onTogglePlay = { container.media.togglePlayPause() },
                            onNext = { container.media.skipNext() },
                            onPrevious = { container.media.skipPrevious() },
                            onSeek = { container.media.seekTo(it) },
                            onOpenSource = { container.media.openSourceApp() },
                            onTitle = onTitle,
                            modifier = mod,
                            backdrop = canvasCard,
                            hideCover = canvasCard != null && canvasShowing,
                            transportFocus = transportFocus,
                        )
                    },
                    lyrics = words,
                )
            } else {
                words(Modifier.fillMaxSize())
            }
        }
    }
}

/** What stands where the words would, when there are none. */
@Composable
private fun LyricsStatus(state: LyricsState, accent: Color, canImport: Boolean) {
    when (state) {
        LyricsState.Idle -> StatusMessage("Waiting for a track", null)

        LyricsState.Loading -> LoadingLyrics(accent = accent)

        LyricsState.NotFound -> StatusMessage(
            title = "No lyrics found",
            body = "None of the enabled sources have this one." +
                if (canImport) " You can load your own .lrc or .ttml file from the ⋯ menu." else "",
        )

        LyricsState.Offline -> StatusMessage(
            title = "You're offline",
            body = "This song isn't saved on this device yet.",
        )

        is LyricsState.Failed -> StatusMessage("Couldn't load lyrics", state.message)

        is LyricsState.Loaded -> Unit // the words themselves
    }
}

/**
 * [published], except that a player falling silent for a moment is not believed at once.
 *
 * Between two songs a player may name no track, or take back its buttons, and give them again a
 * moment later. Followed exactly, that takes the screen down and puts it up again, and with it the
 * button a remote is on.
 */
@Composable
private fun steady(published: com.melisma.app.media.PlayerSnapshot): com.melisma.app.media.PlayerSnapshot {
    var last by remember { mutableStateOf(published) }
    var held by remember { mutableStateOf(com.melisma.app.media.HeldTransport(published.sourcePackage, published.transport)) }
    var gone by remember { mutableStateOf(!published.hasTrack) }
    LaunchedEffect(published) { if (published.hasTrack) last = published }
    LaunchedEffect(published.hasTrack) {
        if (!published.hasTrack) delay(STEADY_MS)
        gone = !published.hasTrack
    }
    LaunchedEffect(published.sourcePackage, published.transport) {
        val another = published.sourcePackage != null && published.sourcePackage != held.from
        if (!another && held.transport.offersMoreThan(published.transport)) delay(STEADY_MS)
        held = com.melisma.app.media.HeldTransport(published.sourcePackage, published.transport)
    }
    return published.steadied(last, held, gone)
}

/** Opens [link] in the browser when the credit under the lyrics is tapped; nothing when there is none. */
/**
 * Opens the source's page, or the page of the person a tapped credit row names. Null when neither
 * the source nor anyone credited has one, so the footer stays a plain footer.
 */
private fun sourceTap(
    context: android.content.Context,
    link: String?,
    document: com.melisma.app.lyrics.model.LyricsDocument,
): ((String?) -> Unit)? {
    if (link == null && document.credits.none { it.url != null }) return null
    return { rowLink ->
        (rowLink ?: link)?.let { target ->
            runCatching {
                context.startActivity(
                    android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(target))
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
    }
}

/**
 * Cinema view: the album art beside the words in landscape, above them in portrait.
 *
 * Which side is [MediaPanelSide], flipped by the swap button — the same affordance Spicy
 * Lyrics' NowBar has.
 */
@Composable
private fun CinemaLayout(
    side: MediaPanelSide,
    media: @Composable (Modifier) -> Unit,
    lyrics: @Composable (Modifier) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val landscape = maxWidth > maxHeight
        if (landscape) {
            Row(Modifier.fillMaxSize()) {
                if (side == MediaPanelSide.START) {
                    media(Modifier.weight(0.42f).fillMaxHeight())
                    lyrics(Modifier.weight(0.58f).fillMaxHeight())
                } else {
                    lyrics(Modifier.weight(0.58f).fillMaxHeight())
                    media(Modifier.weight(0.42f).fillMaxHeight())
                }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                if (side == MediaPanelSide.START) {
                    media(Modifier.weight(0.44f).fillMaxWidth())
                    lyrics(Modifier.weight(0.56f).fillMaxWidth())
                } else {
                    lyrics(Modifier.weight(0.56f).fillMaxWidth())
                    media(Modifier.weight(0.44f).fillMaxWidth())
                }
            }
        }
    }
}

/**
 * The floating window.
 *
 * Deliberately almost nothing: the system draws the transport buttons itself from the
 * activity's [android.app.RemoteAction]s, so all this has to do is put the lyrics — and
 * optionally the cover and title — in a very small space.
 */
@Composable
private fun PopupContent(
    document: LyricsDocument?,
    settings: Settings,
    creditRequired: Boolean,
    snapshot: com.melisma.app.media.PlayerSnapshot,
    artwork: android.graphics.Bitmap?,
    positionProvider: () -> Long,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Captured before the Row/Column below: inside those scopes `maxWidth` would be
        // ambiguous between the box's constraints and the layout scope.
        val boxWidth = maxWidth
        val boxHeight = maxHeight
        val wide = boxWidth > boxHeight * 1.2f
        // Follows the main window rather than deciding for itself: the popup is the same
        // screen made small, so shrinking it should not add a panel that was not there.
        // Cinema view is what shows the artwork, so that is the condition.
        val showArt = settings.popupShowArtwork &&
            settings.viewMode == ViewMode.CINEMA &&
            artwork != null

        val lyrics: @Composable (Modifier) -> Unit = { mod ->
            if (document != null) {
                // Not read freely: picture-in-picture passes no touches to the app, so a page
                // that did not follow the song could never be scrolled to where it is.
                LyricsView(
                    document = document,
                    settings = settings,
                    positionMsProvider = positionProvider,
                    onSeek = {},
                    compact = true,
                    creditRequired = creditRequired,
                    modifier = mod,
                )
            } else {
                Box(mod, contentAlignment = Alignment.Center) {
                    Text(
                        text = snapshot.track?.title ?: "Nothing playing",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }
        }

        if (!showArt) {
            lyrics(Modifier.fillMaxSize())
            return@BoxWithConstraints
        }

        if (wide) {
            Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                PopupArtwork(artwork, Modifier.padding(8.dp).size(boxHeight * 0.66f))
                lyrics(Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                PopupArtwork(artwork, Modifier.padding(8.dp).size(boxWidth * 0.42f))
                lyrics(Modifier.weight(1f).fillMaxWidth())
            }
        }
    }
}

@Composable
private fun PopupArtwork(artwork: android.graphics.Bitmap?, modifier: Modifier) {
    val art = artwork ?: return
    val image = remember(art) { art.asImageBitmap() }
    androidx.compose.foundation.Image(
        bitmap = image,
        contentDescription = null,
        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
        modifier = modifier.clip(RoundedCornerShape(8.dp)),
    )
}

// ---- chrome -------------------------------------------------------------------

@Composable
private fun ViewControls(
    sourceLabel: String?,
    providerName: String?,
    settings: Settings,
    accent: Color,
    romanizationAvailable: Boolean,
    /** False dims the translate chip: nothing here could translate this track. */
    translationAvailable: Boolean,
    hasDocument: Boolean,
    /** Only synced lyrics follow the song; unsynced ones are already read freely. */
    freeReadAvailable: Boolean,
    popupAvailable: Boolean,
    onToggleRomanization: () -> Unit,
    onToggleTranslation: () -> Unit,
    onToggleCinema: () -> Unit,
    onSwapSide: () -> Unit,
    onEnterPopup: () -> Unit,
    onToggleFreeRead: () -> Unit,
    onStartSelection: () -> Unit,
    /** Whether there is a character in this song whose reading could be wrong. */
    correctable: Boolean,
    onStartCorrecting: () -> Unit,
    /** Whether the player says what comes after this song. */
    nextKnown: Boolean,
    onUpNext: () -> Unit,
    onScreensaver: () -> Unit,
    onImport: () -> Unit,
    onRetry: () -> Unit,
    onSettings: () -> Unit,
    /** What the song's Chinese is read as, or null when it has none. */
    readAs: ChineseReading?,
    onThisSong: () -> Unit,
    onSearch: () -> Unit,
    onSync: () -> Unit,
    /** The menu opened or closed. */
    onMenu: (Boolean) -> Unit,
    onChooseButtons: () -> Unit,
    modifier: Modifier = Modifier,
    chipFocus: FocusRequester = remember { FocusRequester() },
    /** Leaves out what a remote cannot do or does without: fewer buttons are fewer presses. */
    television: Boolean = false,
) {
    // Two shapes, chosen by how much room there is rather than by orientation, so a tablet and
    // a split-screen window each get the one that fits. Stacked, the labels and the buttons cost
    // about 85dp of height — a fifth of a phone held sideways, taken from the lyrics, while the
    // width beside a two-word source label sat empty.
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val sideBySide = maxWidth >= 560.dp

        val labels: @Composable () -> Unit = {
            if (sourceLabel != null || providerName != null) {
                Column {
                    if (sourceLabel != null) {
                        Text(
                            text = sourceLabel,
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (providerName != null) {
                        Text(
                            text = providerName,
                            color = Color.White.copy(alpha = 0.4f),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (!sideBySide) Spacer(Modifier.height(6.dp))
            }
        }

        val noWords = "No lyrics to do that with".takeUnless { hasDocument }
        val untimed = "This song's lyrics are not timed"
        val actions = listOfNotNull(
            BarAction(
                BarButton.ROMANIZATION, "Toggle romanization", settings.showRomanization, onToggleRomanization,
                unavailable = "Nothing to romanize in this song".takeUnless { romanizationAvailable },
            ),
            BarAction(
                BarButton.TRANSLATION,
                // Which source is in use is a Settings decision; here it is on or off.
                when (settings.translationSource) {
                    TranslationSource.OFF -> "Show translation"
                    TranslationSource.PROVIDER -> "Translation from the source — tap to hide"
                    TranslationSource.DEVICE -> "Translation on this device — tap to hide"
                },
                settings.translationSource != TranslationSource.OFF, onToggleTranslation,
                // Neither source could produce one: an English song read in English, say.
                unavailable = "Nothing to translate in this song".takeUnless { translationAvailable },
            ),
            BarAction(BarButton.CINEMA, "Cinema view", settings.viewMode == ViewMode.CINEMA, onToggleCinema),
            BarAction(BarButton.SWAP_SIDE, "Swap which side the artwork is on", false, onSwapSide)
                .takeIf { settings.viewMode == ViewMode.CINEMA },
            BarAction(BarButton.POPUP, "Popup lyrics", false, onEnterPopup).takeIf { popupAvailable },
            BarAction(BarButton.SCREENSAVER, "Screensaver", false, onScreensaver),
            BarAction(
                BarButton.FREE_READ,
                if (settings.freeRead) "Free reading — tap to follow the song again" else "Read freely",
                settings.freeRead, onToggleFreeRead,
                unavailable = "$untimed, so they are already read freely".takeUnless { freeReadAvailable },
            ),
            BarAction(BarButton.SELECT, "Select lines", false, onStartSelection, unavailable = noWords),
            BarAction(
                BarButton.CORRECT, "Correct a reading", false, onStartCorrecting,
                unavailable = noWords ?: "No Chinese characters or kanji in this song".takeUnless { correctable },
            ),
            BarAction(BarButton.SEARCH, "Search this song", false, onSearch, unavailable = noWords),
            BarAction(
                BarButton.UP_NEXT, "Up next", false, onUpNext,
                unavailable = "This player does not say what is next".takeUnless { nextKnown },
            ).takeIf { settings.showUpNext },
            // Only a song with Chinese in it has a language to choose, and it says which it has now.
            BarAction(
                BarButton.THIS_SONG,
                if (readAs == null) "Change this song's source or timing" else "Change this song's source, timing or language",
                false,
                onThisSong,
                label = if (readAs == null) "Source or timing" else BarButton.THIS_SONG.label,
                detail = readAs?.let { "Read as ${it.label}" },
            ),
            BarAction(BarButton.SYNC, "Sync by tapping", false, onSync, unavailable = noWords ?: untimed.takeUnless { freeReadAvailable }),
            BarAction(BarButton.IMPORT, "Load a lyrics file", false, onImport),
            BarAction(BarButton.LOOK_UP, "Look up again", false, onRetry),
            BarAction(BarButton.SETTINGS, "Settings", false, onSettings),
        ).filter { !television || it.button !in NOT_ON_TELEVISION }

        // Beside the labels rather than pushed to the far edge — across a landscape screen that left
        // a hand's width of nothing between the credit and the buttons, and they stopped reading as
        // one bar. Scrollable, for whoever puts more in it than fits; the menu stays put at the end.
        val chips: @Composable (Modifier) -> Unit = { modifier ->
            Row(modifier.focusRequester(chipFocus).focusGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    Modifier.weight(1f, fill = false).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // A button this song has no use for is dimmed where it stands. Taken away instead,
                    // the rest of the bar moved with every song.
                    for (action in actions) {
                        if (action.button !in settings.barButtons) continue
                        if (action.icon == null) {
                            LabelChip(ROMANIZATION_MARK, action.description, action.active, accent, action.onClick, action.unavailable)
                        } else {
                            ActionChip(action.icon, action.description, action.active, accent, action.onClick, action.unavailable)
                        }
                    }
                }
                BarMenu(actions.filter { it.button !in settings.barButtons }, accent, onMenu, onChooseButtons)
            }
        }

        if (sideBySide) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // As wide as the text, capped so a long provider credit cannot crowd out the
                // buttons — but never narrower than it has been: the source goes unnamed while the
                // next song is looked up, and the buttons would step left and back with every one.
                var widest by remember { mutableIntStateOf(0) }
                val least = with(LocalDensity.current) { widest.toDp() }
                Box(
                    Modifier.widthIn(min = least, max = 260.dp).onSizeChanged { if (it.width > widest) widest = it.width },
                ) { labels() }
                Spacer(Modifier.width(10.dp))
                chips(Modifier.weight(1f))
            }
        } else {
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) {
                labels()
                chips(Modifier.fillMaxWidth())
            }
        }
    }
}

/** One thing the bar over the lyrics can do, wherever in it that is. */
private class BarAction(
    val button: BarButton,
    val description: String,
    val active: Boolean,
    val onClick: () -> Unit,
    val unavailable: String? = null,
    /** In the menu. */
    val label: String = button.label,
    /** Under [label], for what it is set to. */
    val detail: String? = null,
) {
    val icon = button.icon
}

/** What is not in the bar, by name. */
@Composable
private fun BarMenu(actions: List<BarAction>, accent: Color, onMenu: (Boolean) -> Unit, onChooseButtons: () -> Unit) {
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    fun show(value: Boolean) {
        open = value
        onMenu(value)
    }
    Box {
        ActionChip(AppIcons.More, "More", open, accent, { show(true) })
        AccentTheme(accent) {
            val scheme = MaterialTheme.colorScheme
            InsetMenu(open, onDismiss = { show(false) }) {
                var kind = actions.firstOrNull()?.button?.kind
                for (action in actions) {
                    if (action.button.kind != kind) MenuDivider()
                    kind = action.button.kind
                    val tint = when {
                        action.unavailable != null -> scheme.onSurface.copy(alpha = 0.38f)
                        action.active -> scheme.primary
                        else -> scheme.onSurface
                    }
                    MenuRow(action.icon, action.label, tint, on = action.active, detail = action.detail) {
                        show(false)
                        if (action.unavailable == null) action.onClick() else Toast.makeText(context, action.unavailable, Toast.LENGTH_SHORT).show()
                    }
                }
                if (actions.isNotEmpty()) MenuDivider()
                MenuRow(AppIcons.Edit, "Customize bar buttons", scheme.onSurface) {
                    show(false)
                    onChooseButtons()
                }
            }
        }
    }
}

@Composable
private fun MenuDivider() = HorizontalDivider(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)

@Composable
private fun MenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    label: String,
    tint: Color,
    on: Boolean = false,
    detail: String? = null,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = {
            Column {
                Text(label, color = tint, fontSize = 15.sp, fontWeight = FontWeight.Normal)
                if (detail != null) Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, fontWeight = FontWeight.Normal)
            }
        },
        leadingIcon = {
            Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                if (icon == null) {
                    Text(ROMANIZATION_MARK, color = tint, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, softWrap = false)
                } else {
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                }
            }
        },
        trailingIcon = if (on) {
            { Icon(AppIcons.Check, contentDescription = "On", tint = tint, modifier = Modifier.size(20.dp)) }
        } else {
            null
        },
        contentPadding = PaddingValues(horizontal = 16.dp),
        onClick = onClick,
    )
}

/** What a button is to do with, which is where the menu draws its lines. */
private val BarButton.kind: Int
    get() = when (this) {
        BarButton.ROMANIZATION, BarButton.TRANSLATION, BarButton.CINEMA, BarButton.SWAP_SIDE, BarButton.POPUP, BarButton.SCREENSAVER -> 0
        BarButton.FREE_READ, BarButton.SELECT, BarButton.CORRECT, BarButton.SEARCH -> 1
        BarButton.UP_NEXT, BarButton.THIS_SONG, BarButton.SYNC, BarButton.IMPORT, BarButton.LOOK_UP -> 2
        BarButton.SETTINGS -> 3
    }

@Composable
private fun ActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
    /** Why pressing it would do nothing for this song, said when it is pressed; null when it would. */
    unavailable: String? = null,
) {
    val context = LocalContext.current
    Box(
        Modifier
            .size(38.dp)
            .graphicsLayer { alpha = if (unavailable == null) 1f else 0.4f }
            .clip(CircleShape)
            .background(if (active) accent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.08f))
            .semantics { if (active) stateDescription = "On" }
            .clickable {
                if (unavailable == null) onClick() else Toast.makeText(context, unavailable, Toast.LENGTH_SHORT).show()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (active) Color.White else Color.White.copy(alpha = 0.72f),
            modifier = Modifier.size(19.dp),
        )
    }
}

@Composable
private fun LabelChip(
    label: String,
    description: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
    /** Why pressing it would do nothing for this song, said when it is pressed; null when it would. */
    unavailable: String? = null,
) {
    val context = LocalContext.current
    Box(
        Modifier
            .size(38.dp)
            .graphicsLayer { alpha = if (unavailable == null) 1f else 0.4f }
            .clip(CircleShape)
            .background(if (active) accent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.08f))
            .semantics { if (active) stateDescription = "On" }
            .semantics { contentDescription = description }
            .clickable {
                if (unavailable == null) onClick() else Toast.makeText(context, unavailable, Toast.LENGTH_SHORT).show()
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (active) Color.White else Color.White.copy(alpha = 0.72f),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun PermissionGate(accent: Color, onGrant: () -> Unit, onCheck: () -> Unit) {
    val context = LocalContext.current
    val television = remember(context) { context.isTelevision() }
    if (television) {
        // Granted from a computer, nothing brings the app back to the front to notice.
        LaunchedEffect(Unit) {
            while (true) {
                delay(2_000)
                onCheck()
            }
        }
    }
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Let Melisma see what's playing",
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = if (television) {
                "Lyrics follow the song playing on this TV, and seeing it needs “notification " +
                    "access”. Turn that on for Melisma with the button below. If no such screen opens, " +
                    "as on Fire TV, run this from a computer connected with adb:\n\n" +
                    notificationAccessCommand(context.packageName)
            } else {
                "Android shares the song, artist and position of whatever is playing, and the lyrics follow that. Seeing it needs notification access.\n\nOnly the title and artist leave your phone, and only to look lyrics up."
            },
            color = Color.White.copy(alpha = 0.68f),
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(26.dp))
        Box(
            Modifier
                .clip(RoundedCornerShape(24.dp))
                .background(accent.copy(alpha = 0.9f))
                .clickable(onClick = onGrant)
                .padding(horizontal = 26.dp, vertical = 13.dp),
        ) {
            Text(
                text = "Open notification access",
                color = Color.Black.copy(alpha = 0.86f),
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
            )
        }

        if (television) return@Column

        // Android 13 greys the switch out for an app installed from a browser until the user
        // allows it once from the app's own settings page, and says only "Restricted setting".
        // The step is not findable from the message, so it is spelled out here, with the way there.
        Spacer(Modifier.height(28.dp))
        Text(
            text = "Switch greyed out, or “Restricted setting”? Tap it once anyway, then in " +
                "Melisma's app settings open the ⋮ menu → Allow restricted settings, and try again.",
            color = Color.White.copy(alpha = 0.5f),
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Open Melisma's app settings",
            color = accent,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .clickable {
                    runCatching {
                        context.startActivity(
                            android.content.Intent(
                                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                android.net.Uri.parse("package:${context.packageName}"),
                            ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                }
                .padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun StatusMessage(
    title: String,
    body: String?,
    action: String? = null,
    accent: Color = Color.White,
    onAction: () -> Unit = {},
) {
    Column(
        Modifier.fillMaxSize().padding(36.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = title,
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 19.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        if (body != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = body,
                color = Color.White.copy(alpha = 0.55f),
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
            )
        }
        if (action != null) {
            Spacer(Modifier.height(20.dp))
            Box(
                Modifier
                    .clip(RoundedCornerShape(22.dp))
                    .background(accent.copy(alpha = 0.22f))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 20.dp, vertical = 11.dp),
            ) {
                Text(action, color = Color.White, fontSize = 14.sp)
            }
        }
    }
}

/** Three dots pulsing in turn — the same motif the renderer uses for instrumentals. */
@Composable
private fun LoadingLyrics(accent: Color) {
    val transition = rememberInfiniteTransition(label = "loading")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(1_500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "phase",
    )

    Row(
        Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(3) { index ->
            val distance = kotlin.math.abs(phase - index).coerceAtMost(1f)
            val strength = 1f - distance
            Box(
                Modifier
                    .padding(horizontal = 5.dp)
                    .size((7 + 5 * strength).dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.35f + 0.6f * strength)),
            )
        }
    }
}

@Composable
private fun UnsyncedNotice(visible: Boolean) {
    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
        Text(
            text = "Unsynced lyrics — no timings available for this track",
            color = Color.White.copy(alpha = 0.45f),
            fontSize = 11.sp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 4.dp),
        )
    }
}
