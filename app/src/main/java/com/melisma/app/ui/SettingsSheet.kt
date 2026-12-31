package com.melisma.app.ui

import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import com.melisma.app.car.CarInstallCheck
import com.melisma.app.lyrics.ServerCorrections
import com.melisma.app.lyrics.LyricsCache
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.melisma.app.AppContainer
import com.melisma.app.settings.BackgroundStyle
import com.melisma.app.settings.CanvasMode
import com.melisma.app.settings.ControlsPosition
import com.melisma.app.settings.FuriganaMode
import com.melisma.app.settings.LyricsFont
import com.melisma.app.settings.MediaPanelSide
import com.melisma.app.settings.PopupShape
import com.melisma.app.settings.Settings
import com.melisma.app.settings.AutoBackup
import com.melisma.app.settings.SettingsBackup
import com.melisma.app.settings.SettingsStore
import com.melisma.app.settings.LyricsStyle
import com.melisma.app.settings.TextAnimationStyle
import com.melisma.app.settings.ViewMode
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import com.melisma.app.ui.components.AppIcons
import com.melisma.app.ui.components.CARD_INSET
import com.melisma.app.ui.components.InsetMenu
import com.melisma.app.ui.components.ListRow
import com.melisma.app.ui.components.ReorderableColumn
import com.melisma.app.ui.components.SettingsCard
import com.melisma.app.ui.components.SheetHandle
import com.melisma.app.ui.components.leaveOnUpAndDown
import com.melisma.app.settings.TranslationSource
import com.melisma.app.settings.CacheServerMode
import com.melisma.app.settings.ExtrasServerMode
import com.melisma.app.lyrics.LyricsRepository
import com.melisma.app.lyrics.HokkienDictionary
import com.melisma.app.lyrics.LyricsState
import com.melisma.app.lyrics.provider.CacheServerProvider
import com.melisma.app.lyrics.romanize.detectChineseReading
import com.melisma.app.settings.CantoneseSpelling
import com.melisma.app.settings.ChineseReading
import com.melisma.app.settings.HokkienSpelling
import com.melisma.app.ui.components.remoteIsOn
import com.melisma.app.ui.components.toCardEdges
import com.melisma.app.util.HanScripts
import com.melisma.app.util.isTelevision
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.Image
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.melisma.app.R
import com.melisma.app.update.UpdateChecker
import com.melisma.app.util.CrashLog
import com.melisma.app.update.Updater
import com.melisma.app.settings.ArtworkSource
import com.melisma.app.media.ServerSource
import com.melisma.app.lyrics.provider.SpicyLyricsProvider
import com.melisma.app.lyrics.provider.SpotifyWebToken

/**
 * Whether the long-form explanations are showing.
 *
 * A composition local rather than a parameter on every row: the flag is read by a dozen
 * leaf composables and threading it through each call site would drown the settings list
 * it is meant to clarify.
 */
private val LocalSettingsHelp = androidx.compose.runtime.compositionLocalOf { false }

/**
 * Keeps what is left of a scroll from the sheet, which would move by it: a scroll that reached the top
 * went on to drag the sheet, which hopped back or closed. On a television the scrolling is only ever
 * the highlight being brought into view, and no finger is there to let go of the sheet. What does not
 * scroll, its bar and its title, still moves it.
 */
internal object SheetStaysPut : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset = available
    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity = available
}

/** Sections about a window over other apps, a car or a battery: a television has none of them. */
private val handheldOnly = setOf("Popup lyrics", "Android Auto", "Battery")

/** The sections on the page showing, by their headings. */
private val LocalSections = androidx.compose.runtime.compositionLocalOf { emptyList<String>() }

/** Whether to leave out [handheldOnly]. */
private val LocalTelevision = androidx.compose.runtime.compositionLocalOf { false }

/** What a search result pointed at, until it has been scrolled to and shown. */
private class SettingsFocus {
    var row by mutableStateOf<String?>(null)
    var section by mutableStateOf<String?>(null)

    /** Set by the row once it is drawn, so its section's heading knows not to stand in for it. */
    var rowDrawn = false

    fun point(section: String, row: String?) {
        rowDrawn = false
        this.section = section
        this.row = row
    }

    fun clear() {
        row = null
        section = null
    }
}

private val LocalSettingsFocus = androidx.compose.runtime.compositionLocalOf { SettingsFocus() }

/**
 * Long enough for a section to finish unfolding and the keyboard to leave, so the row is scrolled
 * to where it ends up.
 */
private const val SECTION_UNFOLD_MS = 450L

/** Longer than a row takes to be scrolled to and shown. */
private const val FOCUS_GIVEN_UP_MS = 4_000L

/**
 * Marks the row or section heading named [name] as somewhere a search result can lead: when it is
 * the one asked for, it is scrolled into view and tinted for a moment.
 *
 * A heading stands in for a row that is not drawn — one that needs another setting on first — so
 * the result still leads to where the row would be.
 */
@Composable
private fun Modifier.searchTarget(name: String, accent: Color, heading: Boolean = false): Modifier {
    val focus = LocalSettingsFocus.current
    if ((if (heading) focus.section else focus.row) != name) return this
    val requester = remember { BringIntoViewRequester() }
    val glow = remember { Animatable(0f) }
    // More than the row itself is asked into view, so it does not come to rest on the bottom edge
    // with what follows it out of sight; for a heading, enough to show the section it opened.
    val room = with(LocalDensity.current) { (if (heading) 600.dp else 280.dp).toPx() }
    LaunchedEffect(name) {
        if (!heading) {
            focus.rowDrawn = true
            glow.snapTo(SEARCH_TINT)
        }
        delay(SECTION_UNFOLD_MS)
        if (heading) {
            if (focus.rowDrawn) return@LaunchedEffect
            glow.snapTo(SEARCH_TINT)
        }
        requester.bringIntoView(Rect(0f, 0f, 1f, room))
        glow.animateTo(0f, tween(durationMillis = 1_800))
        focus.clear()
    }
    return bringIntoViewRequester(requester)
        .background(accent.copy(alpha = glow.value), RoundedCornerShape(10.dp))
}

private const val SEARCH_TINT = 0.3f

private const val FLICK_MS = 250L

@Composable
private fun Help(text: String) {
    if (!LocalSettingsHelp.current) return
    Text(
        text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 12.sp,
        modifier = Modifier.padding(start = 2.dp, bottom = 8.dp),
    )
}

private class ProviderInfo(
    val title: String,
    val description: String,
    /** Shown instead of the description when the provider is missing its credentials. */
    val needs: String? = null,
)

private val PROVIDER_INFO = mapOf(
    "local" to ProviderInfo(
        "Your own files",
        "Imported .lrc / .ttml. Always tried first and always wins.",
    ),
    "cacheserver" to ProviderInfo(
        "Cache server",
        "Your own server, holding what it has already fetched. Ranked first by default, because " +
            "an answer it already has cost nobody a request.",
        needs = "Needs a URL under Developer",
    ),
    "spicylyrics" to ProviderInfo(
        "Spicy Lyrics",
        "Hand-made community syncs first, then Apple Music's and Spotify's own lyrics, by the " +
            "exact recording. Credits the people who made each sync, as its terms ask.",
        needs = "Needs your own client key below — free, from Melisma's page in the Spicy Lyrics catalog",
    ),
    "applemusic" to ProviderInfo(
        "Apple Music",
        "Word-by-word, with official romanizations and translations. The best data there is.",
        needs = "Needs a developer token and a music user token below",
    ),
    "lrcred" to ProviderInfo(
        "lrc.red",
        "Apple Music's word-by-word lyrics, romanizations and translations by ISRC, with no " +
            "account. Exact for any song the app has identified; a title search otherwise.",
    ),
    "amll" to ProviderInfo(
        "AMLL TTML Database",
        "Community-timed, word-by-word, public domain. Hand-made syllable timings with " +
            "readings and translations, and no account needed.",
    ),
    "spotify" to ProviderInfo(
        "Spotify",
        "The lyrics the Spotify app shows, matched to the exact track.",
        needs = "Unavailable — Spotify closed the endpoint this needed",
    ),
    "netease" to ProviderInfo(
        "NetEase Cloud Music",
        "Word-by-word plus hand-checked romanization and translation. Best for Japanese, Korean and Chinese.",
    ),
    "lrclib" to ProviderInfo(
        "LRCLIB",
        "Open community database, no account needed.",
    ),
)

/**
 * How long to keep watching with nothing playing.
 *
 * Ten minutes by default: long enough to survive the gap between two songs, a phone call or a look
 * at something else, and short enough that an app finished with in the morning is not still resident
 * at lunchtime.
 */
private val BACKGROUND_TIMEOUTS = listOf(
    2 to "2 min",
    10 to "10 min",
    30 to "30 min",
    0 to "Never",
)

/** A short, practical list rather than every language ML Kit supports. */
private val TRANSLATION_TARGETS = listOf(
    "en" to "English", "es" to "Spanish", "fr" to "French", "de" to "German",
    "it" to "Italian", "pt" to "Portuguese", "nl" to "Dutch", "pl" to "Polish",
    "ru" to "Russian", "tr" to "Turkish", "ar" to "Arabic", "hi" to "Hindi",
    "id" to "Indonesian", "th" to "Thai", "vi" to "Vietnamese", "sv" to "Swedish",
    "ja" to "Japanese", "ko" to "Korean", "zh" to "Chinese",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    container: AppContainer,
    settings: Settings,
    accent: Color,
    songWriters: List<String>,
    onCopyAll: () -> Unit,
    onShowWelcome: () -> Unit,
    onScreensaver: () -> Unit,
    onDismiss: () -> Unit,
    /** The section to open with. */
    openAt: String? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val store = container.settings
    val updater = container.updater
    val context = LocalContext.current
    val television = remember(context) { context.isTelevision() }
    var showCredits by remember { mutableStateOf(false) }

    // One section open at a time.
    //
    // There are a hundred-odd controls here, and a single flat list of them buries the
    // three anybody actually came for. Collapsed headings turn it back into something you
    // can read: a dozen names, and the one you want. Not remembered between openings —
    // coming back to a sheet folded exactly as you left it is worse than coming back to a
    // list, because the thing you were looking at last time is rarely the thing you want now.
    var openSection by remember { mutableStateOf(openAt) }
    // Fifteen headings were still too many to read down, so they are kept a few to a page.
    var openGroup by remember { mutableStateOf(openAt?.let(SettingsSearch::groupOf)) }
    /** Opened at one page from outside: Back leaves rather than showing a list that was never seen. */
    var cameStraight by remember { mutableStateOf(openAt != null) }
    // Off by default: the one-line description under each row is enough most of the time,
    // and the longer explanations get in the way once you know what things do.
    var showHelp by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val focus = remember { SettingsFocus().apply { openAt?.let { point(SettingsSearch.sections.getValue(it), null) } } }
    // A result is let go of once it has had time to be shown, so a row that was not drawn — it
    // needs another setting on first — does not jump into view when that setting is switched on.
    LaunchedEffect(focus.section, focus.row) {
        if (focus.section != null) {
            delay(FOCUS_GIVEN_UP_MS)
            focus.clear()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        dragHandle = null,
    ) {
        SheetHandle()
        androidx.compose.runtime.CompositionLocalProvider(
            LocalSettingsHelp provides showHelp,
            LocalSettingsFocus provides focus,
            LocalTelevision provides television,
        ) {
        // Read in here: the sheet is a window of its own, and the one outside it is not the one
        // holding the keyboard.
        val focusManager = LocalFocusManager.current
        val sheetScroll = rememberScrollState()
        LaunchedEffect(openGroup) { sheetScroll.scrollTo(0) }
        val back = {
            when {
                showCredits -> showCredits = false
                query.isNotEmpty() -> query = ""
                else -> {
                    openGroup = null
                    openSection = null
                    cameStraight = false
                }
            }
        }
        BackHandler(enabled = showCredits || query.isNotEmpty() || openGroup != null && !cameStraight) { back() }
        // How far the page has been pulled to the right, which goes back once it is far enough.
        // Moved as the finger moves and not from a coroutine: one of those landing late stopped the
        // animation that finishes the pull, and left the page halfway off the screen.
        var pulled by remember { mutableFloatStateOf(0f) }
        var settling by remember { mutableStateOf<Job?>(null) }
        var width by remember { mutableIntStateOf(1) }
        val flung = with(LocalDensity.current) { 600.dp.toPx() }
        // A flick is known by how short it was as well as by its speed, which is often given as none: the
        // finger has stopped by the time it lifts.
        val flicked = with(LocalDensity.current) { 24.dp.toPx() }
        var pulledAt by remember { mutableLongStateOf(0L) }
        val pull = rememberDraggableState { by -> pulled = (pulled + by).coerceAtLeast(0f) }
        // Where the scrolling area is on screen, so dragging a source towards the top or bottom
        // of the sheet can scroll it. Measured on the node outside the scroll modifier, which is
        // the viewport rather than the content, so this settles once and does not change again
        // as the sheet scrolls.
        var viewport by remember { mutableStateOf(Rect.Zero) }
        // The same height whatever page is on it: a sheet that shrinks under a page change is left
        // where the taller one was, which on a television is most of the way off the screen.
        Column(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .onSizeChanged { width = it.width.coerceAtLeast(1) }
                .draggable(
                    pull,
                    Orientation.Horizontal,
                    onDragStarted = {
                        settling?.cancel()
                        pulledAt = SystemClock.uptimeMillis()
                    },
                    onDragStopped = { speed ->
                        val far = pulled > width * 0.3f && speed > -flung || pulled > flicked && (speed > flung || SystemClock.uptimeMillis() - pulledAt < FLICK_MS && speed > -flung)
                        settling = scope.launch {
                            if (far && !showCredits && query.isEmpty() && openGroup == null) {
                                // Nothing to go back to but the lyrics, as with Back itself.
                                sheetState.hide()
                                onDismiss()
                                return@launch
                            }
                            if (far) {
                                // At once, so what was pulled for is there as the finger lifts.
                                back()
                                pulled = width * -0.3f
                            }
                            animate(pulled, 0f, animationSpec = tween(durationMillis = 340, easing = LinearOutSlowInEasing)) { value, _ -> pulled = value }
                        }
                    },
                )
                .graphicsLayer {
                    translationX = pulled
                    alpha = 1f - (abs(pulled) / width * 0.8f).coerceAtMost(0.8f)
                },
        ) {
        if (!showCredits) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .heightIn(min = 56.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val page = openGroup.takeIf { query.isEmpty() }
                if (page != null) {
                    val arrow = remember { FocusRequester() }
                    IconButton(
                        onClick = back,
                        // The arrow itself, not the space around it, lines up with the cards.
                        modifier = Modifier.offset(x = (-12).dp).focusRequester(arrow),
                    ) {
                        Icon(AppIcons.ChevronRight, contentDescription = "All settings", modifier = Modifier.size(28.dp).rotate(180f))
                    }
                    // What a remote had highlighted went with the page it was on.
                    if (television) LaunchedEffect(page) { runCatching { arrow.requestFocus() } }
                }
                Text(
                    page?.title ?: "Settings",
                    fontSize = 24.sp,
                    modifier = Modifier.weight(1f),
                )
                IconToggleButton(
                    checked = showHelp,
                    onCheckedChange = { showHelp = it },
                    colors = IconButtonDefaults.iconToggleButtonColors(
                        checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                ) {
                    Icon(AppIcons.Help, contentDescription = "Explain what each setting does")
                }
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .onGloballyPositioned { viewport = it.boundsInWindow() }
                .nestedScroll(SheetStaysPut)
                .verticalScroll(sheetScroll)
                .padding(horizontal = 16.dp)
                .navigationBarsPadding(),
        ) {
            if (showCredits) {
                CreditsPanel(accent = accent, onBack = { showCredits = false })
                Spacer(Modifier.height(24.dp))
                return@Column
            }

            // A remote landing on the field opens the keyboard over half the sheet, on the way to
            // sections that are quicker to reach than to spell.
            if (!television) SearchField(query = query, onChange = { query = it })
            if (query.isNotBlank()) {
                SearchResults(
                    results = remember(query) { SettingsSearch.search(query) },
                    accent = accent,
                    onPick = { entry ->
                        query = ""
                        focusManager.clearFocus()
                        openSection = entry.section
                        openGroup = SettingsSearch.groupOf(entry.section)
                        cameStraight = false
                        focus.point(
                            section = SettingsSearch.sections.getValue(entry.section),
                            row = entry.title.takeUnless { entry.isSection },
                        )
                    },
                )
                Spacer(Modifier.height(24.dp))
                return@Column
            }

            val shownIn: (SettingsSearch.Group) -> List<String> = { group ->
                group.sections.map(SettingsSearch.sections::getValue).filterNot { television && it in handheldOnly }
            }
            val group = openGroup
            if (group == null) {
                val groups = SettingsSearch.groups.filter { shownIn(it).isNotEmpty() }
                groups.forEachIndexed { index, each ->
                    ListRow(
                        icon = groupIcons[each.title],
                        title = each.title,
                        about = if (television) each.aboutOnTelevision else each.about,
                        first = index == 0,
                        last = index == groups.lastIndex,
                        modifier = Modifier.clickable {
                            openGroup = each
                            openSection = null
                        },
                    ) {
                        Icon(AppIcons.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
                    }
                }
                Spacer(Modifier.height(24.dp))
                return@Column
            }
            CompositionLocalProvider(LocalSections provides shownIn(group)) {
            Spacer(Modifier.height(4.dp))

            Section(
                title = "View",
                subtitle = "Cinema, where the controls sit",
                open = openSection == "view",
                accent = accent,
                onToggle = { openSection = if (openSection == "view") null else "view" },
            ) {

                // The two that go together, for whoever does not want to find both halves.
                ChipGroup<LyricsStyle?>(
                    label = "Overall look",
                    options = LyricsStyle.entries.map { it to it.label },
                    selected = when (settings.lyricsStyle to settings.backgroundStyle) {
                        LyricsStyle.BOUNCE to BackgroundStyle.ANIMATED -> LyricsStyle.BOUNCE
                        LyricsStyle.FLOW to BackgroundStyle.FLOW -> LyricsStyle.FLOW
                        else -> null
                    },
                    accent = accent,
                    onSelect = { style ->
                        if (style != null) {
                            store.setLyricsStyle(style)
                            store.setBackgroundStyle(if (style == LyricsStyle.FLOW) BackgroundStyle.FLOW else BackgroundStyle.ANIMATED)
                        }
                    },
                )
                Hint("Sets the lyrics and the background together. Each can still be changed by itself below.")

                ChipGroup(
                    label = "Layout",
                    options = ViewMode.entries.map { it to it.label },
                    selected = settings.viewMode,
                    accent = accent,
                    onSelect = { store.setViewMode(it) },
                )
                Hint(
                    "Cinema puts the album art beside the words — above them on a phone held " +
                        "upright, to the side when it is turned.",
                )

                if (settings.viewMode == ViewMode.CINEMA) {
                    ChipGroup(
                        label = "Artwork on the",
                        options = MediaPanelSide.entries.map { it to it.label },
                        selected = settings.mediaPanelSide,
                        accent = accent,
                        onSelect = { store.setMediaPanelSide(it) },
                    )
                }

                ChipGroup(
                    label = "Controls",
                    options = ControlsPosition.entries.map {
                        it to if (it == ControlsPosition.TOP) "Top" else "Bottom"
                    },
                    selected = settings.controlsPosition,
                    accent = accent,
                    onSelect = { store.setControlsPosition(it) },
                )

                var choosingButtons by remember { mutableStateOf(false) }
                ActionRow(
                    title = "Buttons in the bar",
                    subtitle = "Which show over the lyrics; the rest are in its ⋯ menu",
                    accent = accent,
                    onClick = { choosingButtons = true },
                )
                if (choosingButtons) {
                    BarButtonsSheet(settings.barButtons, television, store::setBarButton) { choosingButtons = false }
                }

                ToggleRow(
                    title = "Show what plays next",
                    subtitle = "Near the end of a song, or when you tap its name",
                    checked = settings.showUpNext,
                    accent = accent,
                    onCheckedChange = { store.setShowUpNext(it) },
                )
                Help("Only for players that share their queue with Android, as Spotify does. One that does not never shows it.")

                if (!television) {
                    ToggleRow(
                        title = "Volume slider",
                        subtitle = "A volume band under the artwork and the now-playing bar",
                        checked = settings.showVolumeSlider,
                        accent = accent,
                        onCheckedChange = { store.setShowVolumeSlider(it) },
                    )
                    Help(
                        "Drives the phone's own music volume, not the player's mixer, so it moves with the hardware keys.",
                    )
                }

                ChipGroup(
                    label = "Look for bigger cover art",
                    options = ArtworkSource.entries.map { it to it.label },
                    selected = settings.artworkSource,
                    accent = accent,
                    onSelect = { store.setArtworkSource(it) },
                )
                Help(
                    "A media session's artwork is often 300 pixels or less — fine in a " +
                        "notification, visibly soft behind full-screen lyrics. Both of these " +
                        "are public and need no account: iTunes is one request and returns " +
                        "squares up to 1000px; the Cover Art Archive is community-run, slower, " +
                        "and reaches releases Apple does not carry. Either is only used when " +
                        "what the player gave us is too small to look at, and a match that " +
                        "does not look convincing is discarded — a wrong cover is worse than " +
                        "a soft one.",
                )

                ToggleRow(
                    title = "Artist image and full-size cover",
                    subtitle = "From Spotify if you have a token, otherwise Apple Music",
                    checked = settings.useSpotifyExtras,
                    accent = accent,
                    onCheckedChange = { store.setUseSpotifyExtras(it) },
                )
                Help(
                    "The artist's photo, the cover at full size rather than the thumbnail a " +
                        "media session publishes, and — from Spotify only — the tempo, which " +
                        "paces how fast the background drifts.\n\nSpotify goes first when " +
                        "there is a token, because it identifies the track by the id the " +
                        "player handed over and so cannot be matching the wrong song. Apple " +
                        "Music is next: it can only match on title and artist, but its " +
                        "developer token lasts months where Spotify's lasts an hour, so it is " +
                        "the one still working tomorrow. Both need a token pasted under " +
                        "Developer. With neither, the cover-art search above is used instead.",
                )

                ToggleRow(
                    title = "Compact mode",
                    subtitle = "Smaller type and tighter spacing, for split screen",
                    checked = settings.compactMode,
                    accent = accent,
                    onCheckedChange = { store.setCompactMode(it) },
                )
                Help(
                    "Meant for split screen or a small window. The floating window switches to it on its own, so you do not need this for that.",
                )
            }

            Section(
                title = "Popup lyrics",
                subtitle = "The floating window",
                open = openSection == "popup",
                accent = accent,
                onToggle = { openSection = if (openSection == "popup") null else "popup" },
            ) {

                ToggleRow(
                    title = "Popup lyrics",
                    subtitle = "Carry on in a floating window over other apps",
                    checked = settings.popupLyricsEnabled,
                    accent = accent,
                    onCheckedChange = { store.setPopupLyricsEnabled(it) },
                )

                if (settings.popupLyricsEnabled) {
                    ToggleRow(
                        title = "Shrink automatically",
                        subtitle = "Enter the window when you leave the app, the way YouTube does",
                        checked = settings.popupAutoEnter,
                        accent = accent,
                        onCheckedChange = { store.setPopupAutoEnter(it) },
                    )
                Help(
                    "On Android 12 and up the system does the shrinking itself, which is why it animates smoothly. Below that the app asks as you leave, which is a little more abrupt.",
                )
                    ChipGroup(
                        label = "Shape",
                        options = PopupShape.entries.map { it to it.label },
                        selected = settings.popupShape,
                        accent = accent,
                        onSelect = { store.setPopupShape(it) },
                    )
                    ToggleRow(
                        title = "Show the cover in the window",
                        subtitle = "Only in Cinema view · off leaves the whole window to the words",
                        checked = settings.popupShowArtwork,
                        accent = accent,
                        onCheckedChange = { store.setPopupShowArtwork(it) },
                    )
                    Help(
                        "The floating window follows the main one: it is the same screen made " +
                            "small, so it shows the cover when Cinema view does and only then. " +
                            "Shrinking the app should not add a panel that was not on screen a " +
                            "moment ago.",
                    )
                    Help(
                        "The window's background is held still rather than drifting, because it is " +
                            "on screen over whatever else you are doing for far longer than the " +
                            "app itself is. The switch for that is under Battery, with everything " +
                            "else that trades a little of the look for charge.",
                    )
                }
            }

            Section(
                title = "Android Auto",
                subtitle = "The lyrics on a car screen",
                open = openSection == "car",
                accent = accent,
                onToggle = { openSection = if (openSection == "car") null else "car" },
            ) {
                Hint(
                    "The car screen follows the settings on this page — view, background, text size, " +
                        "timing — with a size and an offset of its own on top. Its own buttons turn romanization and translation on or off, here " +
                        "too, and shift the lyrics for the car alone.",
                )
                Help(
                    "Android Auto only loads a car app whose install record says it came from Google " +
                        "Play. Its own Unknown sources developer setting does not help here: " +
                        "Google\u2019s testing guide says that switch covers media, messaging and " +
                        "parked apps and \u201cdoesn\u2019t apply to apps built using the Android for " +
                        "Cars App Library\u201d, which is what the car screen is built with.\n\nThe " +
                        "simplest way is to install Melisma from Play, where it is a closed test " +
                        "anyone can join. A copy from GitHub has to be installed by something that " +
                        "hands it to Android\u2019s own installer with Play named as the source \u2014 " +
                        "KingInstaller with Shizuku is what people report working. " +
                        "docs/ANDROID-AUTO.md has the steps for both, and the record below says " +
                        "whether this copy qualifies.",
                )

                CarInstallRows(accent = accent)

                SliderRow(
                    label = "Car text size",
                    value = settings.carTextScale,
                    range = SettingsStore.CAR_TEXT_SCALE_RANGE,
                    display = "${(settings.carTextScale * 100).toInt()}%",
                    accent = accent,
                    onChange = { store.setCarTextScale(it) },
                )
                Hint(
                    "Of the text size under Lyrics display. It stops growing where the lines before " +
                        "and after the current one would no longer fit.",
                )

                SliderRow(
                    label = "Car sync offset",
                    value = settings.carSyncOffsetMs.toFloat(),
                    range = -3000f..3000f,
                    display = "${settings.carSyncOffsetMs}ms",
                    accent = accent,
                    onChange = { store.setCarSyncOffset((it / 10).toInt() * 10) },
                    typed = TypedEntry(settings.carSyncOffsetMs, "ms", SettingsStore.SYNC_OFFSET_RANGE) {
                        store.setCarSyncOffset(it)
                    },
                )
                Hint(
                    when {
                        settings.carSyncOffsetMs == 0 -> "The same timing as this phone."
                        settings.carSyncOffsetMs > 0 -> "In the car, lyrics run ${settings.carSyncOffsetMs}ms earlier than here."
                        else -> "In the car, lyrics run ${-settings.carSyncOffsetMs}ms later than here."
                    },
                )
                settings.carName?.let { Hint("For the $it, the last car connected.") }
                Help(
                    "Added to the sync offset under Timing, on the car screen only. A car plays the " +
                        "song a little after the phone says it does, and not by the same amount as " +
                        "your earbuds. If the highlight reaches a word before you hear it, go " +
                        "negative. The car screen's own buttons change this too, a tenth of a second " +
                        "at a time.\n\nEach car keeps its own, told apart by the make and model it " +
                        "gives Android Auto. Cars that do not give one share an offset.",
                )

                ToggleRow(
                    title = "Plain screen in the car",
                    subtitle = "Two lines of text instead of the moving lyrics",
                    checked = settings.carSimpleScreen,
                    accent = accent,
                    onCheckedChange = { store.setCarSimpleScreen(it) },
                )
                Help(
                    "Off, a car gets the same lyrics this phone draws: the same renderer, the same " +
                        "background, the same album art in Cinema view. The movement is what makes " +
                        "your place in a line readable without studying it.\n\nOn, it is two lines of " +
                        "static text \u2014 the words now and the words next \u2014 and nothing else. " +
                        "Reach for it if the moving version pulls at your eyes, or if your car declines " +
                        "to give the app a screen to draw on, in which case you get this " +
                        "anyway.\n\nEither way the controls are the car's own buttons rather than " +
                        "ours: the host draws them, at the size it thinks a driver should be given.",
                )
            }

            Section(
                title = "Lyrics display",
                subtitle = "Size, font, effects",
                open = openSection == "display",
                accent = accent,
                onToggle = { openSection = if (openSection == "display") null else "display" },
            ) {

                SliderRow(
                    label = "Text size",
                    value = settings.fontScale,
                    range = 0.7f..1.6f,
                    display = "${(settings.fontScale * 100).toInt()}%",
                    accent = accent,
                    onChange = { store.setFontScale(it) },
                )

                ChipGroup(
                    label = "Font",
                    options = LyricsFont.entries.map { it to it.label },
                    selected = settings.font,
                    accent = accent,
                    onSelect = { store.setFont(it) },
                )

                ToggleRow(
                    title = "Depth blur",
                    subtitle = "Lines further from the current one fall out of focus",
                    checked = settings.lineBlur,
                    accent = accent,
                    onCheckedChange = { store.setLineBlur(it) },
                )
                Help(
                    "Lines away from the current one are drawn as a blur of themselves, which is what gives the page depth. It is done by drawing the glyphs transparent with a shadow behind them; if that renders oddly on your device, turn it off.",
                )

                ToggleRow(
                    title = "Simple mode",
                    subtitle = "Flatter contrast and no letter-by-letter emphasis",
                    checked = settings.simpleMode,
                    accent = accent,
                    onCheckedChange = { store.setSimpleMode(it) },
                )
                Help(
                    "Drops the letter-by-letter emphasis on long syllables and flattens the contrast between sung and unsung lines. Calmer, and cheaper to draw.",
                )

                ToggleRow(
                    title = "Minimal mode",
                    subtitle = "Sung lines shrink and leave the page instead of dimming",
                    checked = settings.minimalMode,
                    accent = accent,
                    onCheckedChange = { store.setMinimalMode(it) },
                )
                Help(
                    "Only the line being sung and the ones still to come stay on screen. Good for following along, less good for reading ahead or behind.",
                )

                ChipGroup(
                    label = "Lyrics style",
                    options = LyricsStyle.entries.map { it to it.label },
                    selected = settings.lyricsStyle,
                    accent = accent,
                    onSelect = { store.setLyricsStyle(it) },
                )
                Hint(settings.lyricsStyle.description)

                // Flow has its own clock, the words' timings and nothing else.
                if (settings.lyricsStyle == LyricsStyle.BOUNCE) {
                ChipGroup(
                    label = "Text animation",
                    options = TextAnimationStyle.entries.map { it to it.label },
                    selected = settings.textAnimationStyle,
                    accent = accent,
                    onSelect = { store.setTextAnimationStyle(it) },
                )
                Hint(settings.textAnimationStyle.description)
                Help(
                    "Calculate reads the playhead every frame, so it is always exactly right " +
                        "but only as smooth as the player's reporting. Animate starts a steady " +
                        "sweep when each syllable begins, which looks smoother but can drift a " +
                        "little across a seek — it snaps back if it drifts far.",
                )
                }

                if (!television) {
                    ToggleRow(
                        title = "Highlight the line you hold",
                        subtitle = "A tinted box appears under your finger; holding also copies the line",
                        checked = settings.lineTapHighlight,
                        accent = accent,
                        onCheckedChange = { store.setLineTapHighlight(it) },
                    )
                    Help(
                        "A desktop shows this when the mouse is over a line; a finger has no hover, so it appears while you hold — which is also the gesture that copies the line.",
                    )
                }

                ToggleRow(
                    title = "Duet indent",
                    subtitle = "Inset duet lines so the two voices read as separate columns",
                    checked = settings.duetLinePadding,
                    accent = accent,
                    onCheckedChange = { store.setDuetLinePadding(it) },
                )
                Help(
                    "Only affects songs whose lyrics mark two voices. Off gives every line the same small inset.",
                )

                ToggleRow(
                    title = "Show credits",
                    subtitle = "Songwriters and the lyrics source, after the last line",
                    checked = settings.showCredits,
                    accent = accent,
                    onCheckedChange = { store.setShowCredits(it) },
                )
                Help(
                    "Printed after the last line, inside the scroll rather than in the app's chrome, so it reads as the end of the song.",
                )
            }

            Section(
                title = "Background",
                subtitle = "What sits behind the words",
                open = openSection == "background",
                accent = accent,
                onToggle = { openSection = if (openSection == "background") null else "background" },
            ) {

                ChipGroup(
                    label = "Style",
                    options = BackgroundStyle.entries.map { it to it.label },
                    selected = settings.backgroundStyle,
                    accent = accent,
                    onSelect = { store.setBackgroundStyle(it) },
                )
                if (settings.backgroundStyle == BackgroundStyle.ARTIST_HEADER &&
                    !container.spotifyExtrasAvailable
                ) {
                    Hint(
                        "The artist background needs the Spotify cookie below — without it this " +
                            "falls back to the cover art.",
                    )
                }

                if (settings.backgroundStyle == BackgroundStyle.COVER_ART ||
                    settings.backgroundStyle == BackgroundStyle.AUTO
                ) {
                    SliderRow(
                        label = "Cover blur",
                        value = settings.backgroundBlur.toFloat(),
                        range = 0f..67f,
                        display = "${settings.backgroundBlur}px",
                        accent = accent,
                        onChange = { store.setBackgroundBlur(it.toInt()) },
                    )
                Help(
                    "The blur comes from how far the image is shrunk before being scaled back up, so 0 leaves the artwork nearly sharp and 67 leaves a wash of its colours.",
                )
                }

                ChipGroup(
                    label = "Spotify Canvas",
                    options = CanvasMode.entries.map { it to it.label },
                    selected = settings.canvasMode,
                    accent = accent,
                    onSelect = { store.setCanvasMode(it) },
                )
                if (settings.canvasMode != CanvasMode.OFF && !container.spotifyExtrasAvailable &&
                    !settings.cacheServerExtrasActive
                ) {
                    Hint("Canvas needs the same Spotify token as Spotify lyrics — without it, the style above shows.")
                }
                AnimatedVisibility(visible = settings.canvasMode != CanvasMode.OFF) {
                    Column(Modifier.fillMaxWidth()) {
                        ToggleRow(
                            title = "Show its still on Data Saver",
                            subtitle = "Off skips Canvas over mobile data",
                            checked = settings.dataSaverStillCanvas,
                            accent = accent,
                            onCheckedChange = { store.setDataSaverStillCanvas(it) },
                        )
                        Help(
                            "With Data Saver on over mobile data, a still of the Canvas instead of the video: a few dozen kilobytes a track rather than a few megabytes.",
                        )
                    }
                }
                Help(
                    "The looping video Spotify shows behind some tracks, in place of the style above. Tracks without one, other players and a floating window held still show the style above instead, battery saver shows a still of it or the style above, as set under Battery, and nothing is downloaded while the app is off screen. Needs a Spotify token, or a cache server that has the track's Canvas. Blurred needs Android 12 or later.\n\nA Canvas is portrait, so in landscape Full moves: into the cover's place in Cinema view, and down the middle, blurred, with the style above either side in the lyrics view.\n\nIn the car only Blurred plays: a full video is something to watch, and a driver should not be given one.",
                )
            }

            Section(
                title = "Timing",
                subtitle = "Offset, scrolling, taps",
                open = openSection == "timing",
                accent = accent,
                onToggle = { openSection = if (openSection == "timing") null else "timing" },
            ) {

                SliderRow(
                    label = "Sync offset",
                    value = settings.syncOffsetMs.toFloat(),
                    range = -3000f..3000f,
                    display = "${settings.syncOffsetMs}ms",
                    accent = accent,
                    onChange = { store.setSyncOffset((it / 10).toInt() * 10) },
                    typed = TypedEntry(settings.syncOffsetMs, "ms", SettingsStore.SYNC_OFFSET_RANGE) {
                        store.setSyncOffset(it)
                    },
                )
                Hint(
                    when {
                        settings.syncOffsetMs == 0 -> "In step with the player."
                        settings.syncOffsetMs > 0 -> "Lyrics run ${settings.syncOffsetMs}ms early."
                        else -> "Lyrics run ${-settings.syncOffsetMs}ms late."
                    } + " Bluetooth needs a negative value. This is for ${outputLabel(settings.audioOutput, television)}; " +
                        "each pair of headphones or speaker keeps its own.",
                )
                Help(
                    "Which way to go, in terms of what you notice rather than the sign: if the " +
                        "highlight reaches a word before you hear it, go negative. If you hear a " +
                        "word before the highlight gets there, go positive.\n\nBluetooth is " +
                        "almost always the first case, and needs a negative value. The player " +
                        "reports where it is in the file, but the earbuds are 150 to 250 " +
                        "milliseconds behind that — so the lyrics are running ahead of your ears " +
                        "and need holding back.\n\nTap the number to type an exact offset, to the " +
                        "millisecond, or use Sync by tapping in the ⋯ menu over the lyrics to find it by ear.\n\nThe scrubber and the times either side of it " +
                        "are deliberately not shifted. They report where the player actually is, " +
                        "which is what you want when tapping a line to jump.",
                )
                Row(Modifier.padding(bottom = 8.dp)) {
                    StepButton("−50") { store.setSyncOffset(settings.syncOffsetMs - 50) }
                    Spacer(Modifier.width(8.dp))
                    StepButton("Reset") { store.setSyncOffset(0) }
                    Spacer(Modifier.width(8.dp))
                    StepButton("+50") { store.setSyncOffset(settings.syncOffsetMs + 50) }
                }

                if (!television) {
                    ToggleRow(
                        title = "Tap a line to jump there",
                        subtitle = "Seeks the player to that line",
                        checked = settings.tapLineToSeek,
                        accent = accent,
                        onCheckedChange = { store.setTapLineToSeek(it) },
                    )
                    Help(
                        "Only works on lyrics that have timings. Holding a line still copies it either way.",
                    )
                }

                SliderRow(
                    label = "Take scrolling back after",
                    value = settings.autoScrollResumeMs / 1000f,
                    range = 0.5f..6f,
                    display = "%.1fs".format(settings.autoScrollResumeMs / 1000f),
                    accent = accent,
                    onChange = { store.setAutoScrollResumeMs((it * 1000).toInt()) },
                )
                Help(
                    "After you drag the lyrics by hand, this is how long they wait before scrolling themselves again.",
                )
            }

            Section(
                title = "Players to follow",
                subtitle = "Which apps count as music",
                open = openSection == "players",
                accent = accent,
                onToggle = { openSection = if (openSection == "players") null else "players" },
            ) {

                Hint(
                    "Anything that plays audio publishes the same kind of notification a music player " +
                        "does — a title, an artist, a length — so a video, a podcast or a browser tab " +
                        "arrives looking exactly like a song, gets looked up, and fills the cache with " +
                        "tracks that do not exist. Turn one off here and it is ignored entirely.",
                )
                Help(
                    "Entirely, in the sense that matters for the battery as well as for the " +
                        "lyrics: a player switched off here does not count as something playing. It " +
                        "cannot hold the screen awake, it cannot keep the drifting background " +
                        "moving, and it cannot stop the app standing down and letting go of the " +
                        "process. A video left running for an hour is a video, not a song.",
                )

                val players = settings.seenPlayers.entries.sortedBy { it.value.lowercase() }
                if (players.isEmpty()) {
                    Hint("Nothing yet. Play something and the app that played it appears here.")
                } else {
                    for ((packageName, label) in players) {
                        ToggleRow(
                            title = label,
                            subtitle = packageName,
                            checked = packageName !in settings.ignoredPlayers,
                            accent = accent,
                            // Stored the other way round — an ignore list rather than an allow list —
                            // so a player nobody has an opinion about is followed. Anything else would
                            // mean a new music app silently doing nothing until it was found in here.
                            onCheckedChange = { store.setPlayerIgnored(packageName, !it) },
                        )
                    }
                    ActionRow(
                        title = "Forget this list",
                        subtitle = "Clears the names above; they come back as each app plays again",
                        accent = accent,
                        onClick = { store.forgetSeenPlayers() },
                    )
                }
            }

            Section(
                title = "Language",
                subtitle = "Romanization, furigana, translation",
                open = openSection == "language",
                accent = accent,
                onToggle = { openSection = if (openSection == "language") null else "language" },
            ) {

                ToggleRow(
                    title = "Romanization",
                    subtitle = "Japanese, Korean, Chinese, Cyrillic and Greek in Latin letters",
                    checked = settings.showRomanization,
                    accent = accent,
                    onCheckedChange = { store.setShowRomanization(it) },
                )
                Help(
                    "Replaces the words with their Latin transcription, per syllable, so the karaoke fill still follows what you are singing. Japanese goes through a dictionary rather than a character table, because kanji have no fixed reading.",
                )

                if (settings.showRomanization) {
                    ToggleRow(
                        title = "Drop tone marks",
                        subtitle = "`ni hao` instead of `nǐ hǎo`",
                        checked = settings.romanizationStripsDiacritics,
                        accent = accent,
                        onCheckedChange = { store.setStripDiacritics(it) },
                    )
                    ToggleRow(
                        title = "Keep the characters",
                        subtitle = "Shown small under the reading, above any translation",
                        checked = settings.showOriginalUnderRomanization,
                        accent = accent,
                        onCheckedChange = { store.setShowOriginalUnderRomanization(it) },
                    )
                    Help(
                        "A reading cannot always be trusted on its own. Chinese characters are " +
                            "given one fixed reading each, whatever word they are in — 音乐 comes " +
                            "out `yin le` where it is said `yinyue`, and 的 is always `de` even " +
                            "where it is `dì`. The characters are what tells you which word it " +
                            "was. Costs a row of height per line.",
                    )

                    ToggleRow(
                        title = "Recognise Hokkien and Cantonese",
                        subtitle = "Off reads every Chinese song as Mandarin",
                        checked = settings.detectHokkien,
                        accent = accent,
                        onCheckedChange = { store.setDetectHokkien(it) },
                    )
                    Hint("One song read wrongly? While it plays, set it under This song → Read this song as.")
                    ChipGroup(
                        label = "Spell Hokkien in",
                        options = HokkienSpelling.entries.map { it to it.label },
                        selected = settings.hokkienSpelling,
                        accent = accent,
                        onSelect = { store.setHokkienSpelling(it) },
                    )
                    Help(
                        "Hokkien is written in the same characters as Mandarin, so a Hokkien song used " +
                            "to get pinyin. It is recognised by its words — 毋, 袂, 佇, 明仔載 — and " +
                            "read in Tâi-lô, the Ministry of Education's system, or POJ, the older church " +
                            "romanization. A song written only in characters both languages share can " +
                            "be missed; This song can say which it is.",
                    )
                    HokkienDictionaryRows(container.hokkienDictionary, accent)

                    ChipGroup(
                        label = "Spell Cantonese in",
                        options = CantoneseSpelling.entries.map { it to it.label },
                        selected = settings.cantoneseSpelling,
                        accent = accent,
                        onSelect = { store.setCantoneseSpelling(it) },
                    )
                    Help(
                        "Cantonese is read in Jyutping, with its tones as numbers, or Yale, with them " +
                            "as marks. Only a song written the way Cantonese is spoken — 我哋, 嘅, 咗, " +
                            "喺 — is recognised by itself. Most are written in standard Chinese and " +
                            "sung in Cantonese, which looks the same as Mandarin on the page; This " +
                            "track can say which it is.",
                    )
                }
                // Outside the romanization rows: a Japanese correction changes the furigana as well.
                CorrectionRows(container, settings, accent)

                ChipGroup(
                    label = "Furigana",
                    options = FuriganaMode.entries.map { it to it.label },
                    selected = settings.furigana,
                    accent = accent,
                    onSelect = { store.setFurigana(it) },
                )
                Hint(
                    if (settings.showRomanization) {
                        "Turn romanization off to see it: furigana is a gloss over the original " +
                            "Japanese, so the two are not shown together."
                    } else {
                        "Prints the kana reading in small type over the kanji, the way a " +
                            "songbook does. Japanese only, and the readings come from the same " +
                            "dictionary the romanization uses."
                    },
                )

                ChipGroup(
                    label = "Translation",
                    options = TranslationSource.entries.map { it to it.label },
                    selected = settings.translationSource,
                    accent = accent,
                    onSelect = { store.setTranslationSource(it) },
                )
                Hint(
                    when (settings.translationSource) {
                        TranslationSource.OFF -> "No translation under the lyrics."
                        TranslationSource.PROVIDER ->
                            "Whatever came with the lyrics. Free, instant, and written by a " +
                                "person — but in the language they chose."
                        TranslationSource.DEVICE ->
                            "Machine translation into the language you pick below. Downloads a " +
                                "model the first time."
                    },
                )
                Help(
                    "These are two different things, which is why they are two different " +
                        "choices. NetEase and the AMLL database ship human translations with the " +
                        "lyrics: nothing to download, nothing sent anywhere, available the " +
                        "instant the words are — but a Japanese song is usually translated into " +
                        "Chinese, because that is who transcribed it. On-device translation is " +
                        "ML Kit running on your phone, into the language you asked for, and it " +
                        "replaces whatever the source supplied rather than leaving you reading " +
                        "a language you did not choose. It still sends nothing anywhere; the " +
                        "cost is a one-off model download per language pair.",
                )

                if (settings.translationSource == TranslationSource.DEVICE) {
                    MenuRow(
                        label = "Translate into",
                        options = TRANSLATION_TARGETS,
                        selected = settings.translationTarget,
                        accent = accent,
                        onSelect = { store.setTranslationTarget(it) },
                    )
                    ToggleRow(
                        title = "Download models on Wi-Fi only",
                        subtitle = "Each language is roughly 30 MB",
                        checked = settings.translationWifiOnly,
                        accent = accent,
                        onCheckedChange = { store.setTranslationWifiOnly(it) },
                    )
                    Help(
                        "Only affects the one-off model download, not the translating itself, " +
                            "which is offline.",
                    )
                }
            }

            Section(
                title = "Where lyrics come from",
                subtitle = "Which sources, and in what order",
                open = openSection == "sources",
                accent = accent,
                onToggle = { openSection = if (openSection == "sources") null else "sources" },
            ) {
                Hint(
                    "Every enabled source is asked at once and the best answer wins — " +
                        "word-by-word beats line-by-line. Order breaks ties. Hold a handle to " +
                        "drag a source up or down.",
                )
                ToggleRow(
                    title = "Identify the recording",
                    subtitle = "Ask MusicBrainz and Deezer which recording is playing, so every " +
                        "source can match it exactly",
                    checked = settings.identifyTracks,
                    accent = accent,
                    onCheckedChange = { store.setIdentifyTracks(it) },
                )
                Help(
                    "A Deezer track is asked about by the id Deezer publishes, before any source " +
                        "is; everything else by title, artist and length, accepted only when all " +
                        "three agree. The recording's ISRC comes back and is remembered, so each " +
                        "track is asked about once and matched exactly from then on. Only the " +
                        "names and the id leave the phone.",
                )
                Help(
                    "Asking in parallel rather than in turn is why a track resolves in one round " +
                        "trip instead of five. A source you have not given a token to is skipped " +
                        "rather than queried, so leaving it enabled costs nothing. Results are " +
                        "cached for 30 days, so each source is asked at most once per track.",
                )

                // The cache server only appears once the developer options are on. Everyone else
                // would see a row for something they have never heard of and cannot use, and its
                // ranking would mean nothing.
                val listed = settings.providerOrder.filter {
                    it != "cacheserver" || settings.developerMode
                }
                ReorderableColumn(
                    items = listed,
                    keyOf = { it },
                    scroll = sheetScroll,
                    viewportInWindow = { viewport },
                    // The rows are a filtered view of the stored order, so the new order is
                    // written back over the slots that were visible and anything hidden — a cache
                    // server with developer options off — keeps the place it had.
                    onReordered = { order ->
                        store.setProviderOrder(settings.providerOrder.withVisibleOrder(order))
                    },
                ) { id, raised, handle ->
                    val info = PROVIDER_INFO[id] ?: ProviderInfo(id, "")
                    val provider = container.providers.firstOrNull { it.id == id }
                    val configured = provider?.isConfigured ?: true
                    ProviderRow(
                        title = info.title,
                        subtitle = if (configured) info.description else (info.needs ?: info.description),
                        warn = !configured,
                        enabled = id in settings.enabledProviders,
                        raised = raised,
                        handle = handle,
                        accent = accent,
                        onToggle = { store.setProviderEnabled(id, it) },
                    )
                }

                ToggleRow(
                    title = "Look up the next track early",
                    subtitle = "Only when the player says what is queued next",
                    checked = settings.prefetchNextTrack,
                    accent = accent,
                    onCheckedChange = { store.setPrefetchNextTrack(it) },
                )
                Help(
                    "Fetches the queued track's lyrics while the current one is still playing, " +
                        "so they are on screen the moment it changes — and are there later even " +
                        "with no signal. Most players publish no queue at all (Spotify among " +
                        "them), in which case this does nothing rather than guessing. It always " +
                        "waits for the track on screen to resolve first, and a track it fails to " +
                        "find is looked up again properly when it actually plays.",
                )
            }

            Section(
                title = "Tokens and endpoints",
                subtitle = "All optional, all stay on this device",
                open = openSection == "tokens",
                accent = accent,
                onToggle = { openSection = if (openSection == "tokens") null else "tokens" },
            ) {
                Hint(
                    "All optional. Every field here stays on this device, and each provider " +
                        "simply stays quiet without what it needs.",
                )
                Help(
                    "These are your own credentials, read from a browser session you are already " +
                        "signed in to — there is no app account and no server in between. They " +
                        "are stored in this app's private preferences and sent only to the " +
                        "service they belong to.",
                )

                SecretField(
                    label = "Spotify sp_dc cookie",
                    help = "No longer enough on its own. Turning the cookie into an access " +
                        "token meant an endpoint Spotify has closed — one address is blocked " +
                        "outright, the other refuses every caller with or without a cookie. " +
                        "The endpoints that token opened are still there, though, so paste " +
                        "the token itself under Developer instead. This field stays in case " +
                        "the mint reopens.",
                    value = settings.spDcCookie.orEmpty(),
                    accent = accent,
                    onChange = { store.updateSpDcCookie(it) },
                )

                SecretField(
                    label = "Apple Music developer token",
                    help = "A JWT, valid for months rather than an hour — which makes it the " +
                        "token worth having. Open music.apple.com, developer tools, Network " +
                        "tab, and copy the Authorization header off any request to " +
                        "amp-api.music.apple.com — the whole header or just the token, either " +
                        "works.\n\nOn its own this gets the artist image " +
                        "and the full-size cover art, no subscription needed. Syllable-level " +
                        "lyrics need the music user token below as well, and a subscription.",
                    value = settings.appleDeveloperToken.orEmpty(),
                    accent = accent,
                    onChange = { store.updateAppleDeveloperToken(it) },
                )

                SecretField(
                    label = "Apple Music user token",
                    help = "The `media-user-token` cookie from a signed-in music.apple.com " +
                        "session. Needs an active subscription.",
                    value = settings.appleMusicUserToken.orEmpty(),
                    accent = accent,
                    onChange = { store.updateAppleMusicUserToken(it) },
                )

                SecretField(
                    label = "Apple Music storefront",
                    help = "Two-letter country code for the catalogue to search, e.g. us, gb, jp.",
                    value = settings.appleStorefront,
                    accent = accent,
                    onChange = { store.updateAppleStorefront(it) },
                )

                SecretField(
                    label = "Spicy Lyrics client key",
                    help = "Your own key, so the limit is yours alone. Open Melisma's page in the " +
                        "Spicy Lyrics catalog and press Add Melisma to my account — it makes an " +
                        "application for you, no developer account needed, with two keys. Paste " +
                        "the client key (sl_pk_). The secret key (sl_sk_) is refused: that kind " +
                        "belongs on a server and must never be in an app. Community syncs are " +
                        "credited to the people who made them under the lyrics, and tapping a " +
                        "name opens their page.",
                    value = settings.spicyLyricsKey.orEmpty(),
                    accent = accent,
                    onChange = { store.updateSpicyLyricsKey(it) },
                )
                ActionRow(
                    title = "Get a Spicy Lyrics key",
                    subtitle = "Melisma's page in the Spicy Lyrics catalog",
                    accent = accent,
                    onClick = { openUrl(context, SpicyLyricsProvider.CATALOG_URL) },
                )

                SecretField(
                    label = "AMLL TTML instance",
                    help = "The community lyrics index. The default is the project's own server, " +
                        "run by volunteers — if you use it heavily, run your own copy of " +
                        "amll-ttml-api and point this at it.",
                    value = settings.amllBaseUrl,
                    accent = accent,
                    onChange = { store.updateAmllBaseUrl(it) },
                )

                SecretField(
                    label = "LRCLIB instance",
                    help = "Point at your own mirror if you run one.",
                    value = settings.lrcLibBaseUrl,
                    accent = accent,
                    onChange = { store.updateLrcLibBaseUrl(it) },
                )

                SecretField(
                    label = "NetEase instance",
                    help = "Point at a self-hosted NetEase API if the public one is blocked for you.",
                    value = settings.neteaseBaseUrl,
                    accent = accent,
                    onChange = { store.updateNeteaseBaseUrl(it) },
                )

                SecretField(
                    label = "NetEase cookie",
                    help = "Optional. Raises the per-IP limits and unlocks some regional catalogues.",
                    value = settings.neteaseCookie.orEmpty(),
                    accent = accent,
                    onChange = { store.updateNeteaseCookie(it) },
                )
            }

            Section(
                title = "This song",
                subtitle = "Its source and timing, copy it, look it up again",
                open = openSection == "track",
                accent = accent,
                onToggle = { openSection = if (openSection == "track") null else "track" },
            ) {

                // Only offered when there is something to remove: importing the wrong file
                // otherwise leaves no way back, because a local file outranks every provider.
                var localRemoved by remember { mutableStateOf(false) }
                val hasLocal by produceState(initialValue = false, localRemoved) {
                    value = !localRemoved && container.lyrics.hasLocal()
                }
                if (hasLocal) {
                    Hint("This song's words are from a file you loaded. Forget it below to choose a source instead.")
                } else {
                    SourceRow(container = container, settings = settings, accent = accent)
                }
                TrackOffsetRow(container = container, settings = settings, accent = accent)
                ReadAsRow(container = container, settings = settings, accent = accent)

                ActionRow(
                    title = "Copy all the lyrics",
                    subtitle = "Puts the whole song on the clipboard",
                    accent = accent,
                    onClick = onCopyAll,
                )

                if (hasLocal) {
                    ActionRow(
                        title = "Forget the imported lyrics file",
                        subtitle = "Goes back to looking this track up online",
                        accent = accent,
                        onClick = {
                            scope.launch {
                                container.lyrics.removeLocal()
                                localRemoved = true
                            }
                        },
                    )
                }

                ActionRow(
                    title = "Look this track up again",
                    subtitle = "Drops it from the cache and asks every source afresh",
                    accent = accent,
                    onClick = { container.lyrics.retry() },
                )
            }

            Section(
                title = "Screensaver",
                subtitle = "The lyrics when the screen is idle",
                open = openSection == "dream",
                accent = accent,
                onToggle = { openSection = if (openSection == "dream") null else "dream" },
            ) {
                ActionRow(
                    title = "Start the screensaver now",
                    subtitle = "Also in the ⋯ menu. Any press ends it",
                    accent = accent,
                    onClick = onScreensaver,
                )
                ChipGroup(
                    label = "Start it when the app is left alone",
                    options = listOf(0 to "Never", 5 to "5 min", 10 to "10 min", 20 to "20 min", 30 to "30 min", 60 to "1 hour"),
                    selected = settings.screensaverAfterMinutes,
                    accent = accent,
                    onSelect = { store.setScreensaverAfterMinutes(it) },
                )
                Hint(
                    "For a screen that can burn in. The lyrics and the cover drift slowly, change sides with each song and are a little " +
                        "dimmer. Once nothing has played for a minute it is a dim clock that wanders.",
                )
                ActionRow(
                    title = "Choose the screensaver",
                    subtitle = "For outside the app: opens the system's list, where Melisma lyrics is one",
                    accent = accent,
                    onClick = {
                        // Some televisions keep the list to themselves, or have none.
                        val opened = runCatching {
                            context.startActivity(
                                android.content.Intent(android.provider.Settings.ACTION_DREAM_SETTINGS)
                                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }.isSuccess
                        if (!opened) {
                            android.widget.Toast.makeText(context, "This device does not let an app open its screensaver settings", android.widget.Toast.LENGTH_LONG).show()
                        }
                    },
                )
                Help(
                    "The system decides when it starts, and some players keep the screen on for themselves, which stops any " +
                        "screensaver. Fire TV and some other televisions only offer their own, but the two above work on any of them.",
                )
            }

            Section(
                title = "Battery",
                subtitle = "The screen, standing down, battery saver",
                open = openSection == "battery",
                accent = accent,
                onToggle = { openSection = if (openSection == "battery") null else "battery" },
            ) {
                // Everything that trades a little of the app for charge lives here, wherever the
                // thing it affects is configured. Splitting them across the sections they belong to
                // — the screen under View, the window's background under Popup — meant nobody could
                // see what the app was costing them, or find the three switches that change it.
                Hint("Every setting that trades something for battery, in one place.")

                ToggleRow(
                    title = "Keep the screen on while playing",
                    subtitle = "Only while something is playing — it times out normally otherwise",
                    checked = settings.keepScreenOn,
                    accent = accent,
                    onCheckedChange = { store.setKeepScreenOn(it) },
                )
                Help(
                    "The screen is the most expensive thing on a phone by a wide margin, so this " +
                        "is tied to playback rather than to the app being open. Pausing, or " +
                        "reaching the end of a track, lets it time out as usual — and a player you " +
                        "have switched off under Players to follow does not count as playing.",
                )

                ToggleRow(
                    title = "Hold the background still in the floating window",
                    subtitle = "Living stops on a frame instead of moving",
                    checked = settings.popupStillBackground,
                    accent = accent,
                    onCheckedChange = { store.setPopupStillBackground(it) },
                )
                Help(
                    "The window is what stays on screen over whatever else you are doing, " +
                        "sometimes for an hour, and the drifting background is the most expensive " +
                        "thing this app draws. Off keeps it moving in there too.",
                )
                Help(
                    "Two things need no setting because they cost nothing: the drift stops on its " +
                        "own whenever the music is paused, and so does a title too long to fit.",
                )

                Spacer(Modifier.height(6.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(10.dp))

                ChipGroup(
                    label = "Stop watching after",
                    options = BACKGROUND_TIMEOUTS,
                    selected = settings.backgroundTimeoutMinutes,
                    accent = accent,
                    perRow = 4,
                    onSelect = { store.setBackgroundTimeoutMinutes(it) },
                )
                Hint(
                    when (val minutes = settings.backgroundTimeoutMinutes) {
                        0 -> "Never stops. Watches for a track until you turn the permission off."
                        else -> "After $minutes minutes with nothing playing and the app off " +
                            "screen, it lets go and stops using power."
                    },
                )
                Help(
                    "Reading what is playing needs notification access, and an enabled " +
                        "notification listener is a bound service: Android keeps this app's " +
                        "process resident and hands it every notification on the device — a " +
                        "wake-up for each one, from every app, whether or not any music is " +
                        "playing. That is why closing the app from the recent-apps screen did not " +
                        "appear to close it, and why it could warm the phone hours " +
                        "later.\n\nWhen the timer runs out the app gives that binding back. " +
                        "Nothing then keeps the process alive, so the system reclaims it, and " +
                        "there is nothing left running to wake up.\n\nThe cost, plainly: while " +
                        "stopped it cannot notice a track starting, so lyrics will not be waiting " +
                        "for you. Opening the app starts it watching again immediately. Music " +
                        "already playing always keeps it awake, however long the " +
                        "timer.\n\n\"Playing\" means a player you follow. One switched off under " +
                        "Players to follow is not watched and does not hold this open — a video " +
                        "left running for an hour cannot keep the app awake.",
                )

                Spacer(Modifier.height(6.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(10.dp))

                val saving by container.saving.collectAsStateWithLifecycle()
                ToggleRow(
                    title = "Follow the system battery saver",
                    subtitle = if (saving.any) {
                        "Battery saver is on now, and these are in force"
                    } else {
                        "Ease off while the phone is in battery saver"
                    },
                    checked = settings.followBatterySaver,
                    accent = accent,
                    onCheckedChange = { store.setFollowBatterySaver(it) },
                )
                Help(
                    "Nothing here changes anything until the phone puts itself in battery saver — " +
                        "and then only what you have ticked. Android holds its own animations still " +
                        "in that mode for the same reason; an app meant to be left on screen has " +
                        "more to give back than most.",
                )

                // Each measure separately, because each one costs something different. Shown only
                // while they can do anything: three switches that are all no-ops explain nothing.
                AnimatedVisibility(visible = settings.followBatterySaver) {
                    Column(Modifier.fillMaxWidth()) {
                        ToggleRow(
                            title = "Hold the background still",
                            subtitle = "The drifting cover stops moving",
                            checked = settings.saverStillBackground,
                            accent = accent,
                            onCheckedChange = { store.setSaverStillBackground(it) },
                        )
                        Help(
                            "The biggest saving of the three by a distance, and the least missed: " +
                                "the moving background is redrawn thirty times a second, and a " +
                                "still one is drawn once.",
                        )
                        AnimatedVisibility(visible = settings.saverStillBackground) {
                            Column(Modifier.fillMaxWidth()) {
                                ToggleRow(
                                    title = "Freeze Living on a frame",
                                    subtitle = "Off shows the still cover art instead",
                                    checked = settings.saverFreezeLiving,
                                    accent = accent,
                                    onCheckedChange = { store.setSaverFreezeLiving(it) },
                                )
                                Help(
                                    "Either way it is drawn once, so this is only about the look. " +
                                        "Living (classic) always shows the cover, having no " +
                                        "still frame, and the floating window always freezes.",
                                )
                                AnimatedVisibility(visible = settings.canvasMode != CanvasMode.OFF) {
                                    Column(Modifier.fillMaxWidth()) {
                                        ToggleRow(
                                            title = "Show a Canvas as its still",
                                            subtitle = "Off shows the background style instead",
                                            checked = settings.saverStillCanvas,
                                            accent = accent,
                                            onCheckedChange = { store.setSaverStillCanvas(it) },
                                        )
                                        Help(
                                            "A still is drawn once, like the rest of the background, " +
                                                "and costs a few dozen kilobytes a track to fetch.",
                                        )
                                    }
                                }
                            }
                        }
                        ToggleRow(
                            title = "Let the screen time out",
                            subtitle = "Even while the music is playing",
                            checked = settings.saverReleaseScreen,
                            accent = accent,
                            onCheckedChange = { store.setSaverReleaseScreen(it) },
                        )
                        Help(
                            "Off by default, alone among these. The screen is by far the most " +
                                "expensive thing on a phone, so this saves the most — and it is " +
                                "also the one that stops the app doing its job, since the lyrics " +
                                "go dark in the middle of the song. Only worth it if you would " +
                                "rather have the battery.",
                        )
                        ToggleRow(
                            title = "Skip the early next-track lookup",
                            subtitle = "Fetch lyrics when the track starts instead",
                            checked = settings.saverSkipPrefetch,
                            accent = accent,
                            onCheckedChange = { store.setSaverSkipPrefetch(it) },
                        )
                        Help(
                            "Costs one request and a little parsing per track, and only does " +
                                "anything at all for a player that publishes its queue. The lyrics " +
                                "still arrive when the track does; they are just not already there.",
                        )
                    }
                }
            }

            Section(
                title = "Storage and backup",
                subtitle = "The lyrics cache, and your settings in a file",
                open = openSection == "storage",
                accent = accent,
                onToggle = { openSection = if (openSection == "storage") null else "storage" },
            ) {

                var cacheCleared by remember { mutableStateOf(false) }
                var cachePruned by remember { mutableStateOf(0) }
                val cacheSize by produceState(initialValue = -1L, cacheCleared, cachePruned) {
                    value = container.lyricsCacheSizeBytes()
                }
                ActionRow(
                    title = if (cacheCleared) "Cache cleared" else "Clear the lyrics cache",
                    subtitle = when {
                        cacheCleared -> "Forces a fresh lookup for every track"
                        cacheSize < 0 -> "Forces a fresh lookup for every track"
                        else -> "%.1f MB stored · forces a fresh lookup for every track"
                            .format(cacheSize / 1_048_576f)
                    },
                    accent = accent,
                    onClick = {
                        scope.launch {
                            container.lyrics.clearCache()
                            cacheCleared = true
                        }
                    },
                )

                ChipGroup(
                    label = "Keep lyrics for offline",
                    options = LyricsCache.LIMIT_CHOICES.map { bytes ->
                        bytes to if (bytes == 0L) "No limit" else "${bytes / (1024 * 1024)} MB"
                    },
                    selected = settings.lyricsLimitBytes,
                    accent = accent,
                    onSelect = { chosen ->
                        store.setLyricsLimitBytes(chosen)
                        // At once, not at the next lookup: someone choosing a smaller limit is
                        // asking for the space back now, and may play nothing new for days. The
                        // size above is re-read afterwards, or a cleanup that worked would still
                        // be showing the old figure.
                        scope.launch {
                            container.enforceLyricsLimit()
                            cachePruned++
                        }
                    },
                )
                Help(
                    "Lyrics already looked up are kept on this phone so a song still has its " +
                        "words with no connection. When the limit is reached the songs you have " +
                        "played least recently go first, so what you actually listen to stays. " +
                        "Words a source only lends — Spicy Lyrics' — are deleted on their own " +
                        "schedule whatever this says.",
                )

                Spacer(Modifier.height(6.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(10.dp))

                SettingsBackupRows(container = container, accent = accent)
            }

            Section(
                title = "Automatic backup",
                subtitle = if (settings.backupFolder == null) "Off" else "A copy a day, in a folder you chose",
                open = openSection == "autobackup",
                accent = accent,
                onToggle = { openSection = if (openSection == "autobackup") null else "autobackup" },
            ) {
                AutoBackupRows(container = container, accent = accent)
            }

            Section(
                title = "About",
                subtitle = "Version, updates, credits",
                open = openSection == "about",
                accent = accent,
                onToggle = { openSection = if (openSection == "about") null else "about" },
            ) {

                Row(
                    Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_brand),
                        contentDescription = null,
                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(11.dp)),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Melisma",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            "Version ${updater.currentVersion} " +
                                "(build ${updater.currentVersionCode})" +
                                if (!updater.canUpdateInPlace) " · debug" else "",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                        )
                    }
                }

                Text(
                    "Word-by-word lyrics for whatever your phone is playing. An unofficial port " +
                        "of Spicy Lyrics' renderer to Android, under the AGPL-3.0.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(bottom = 4.dp),
                )

                // ---- updates ------------------------------------------------
                // The Play build can neither look for an update nor install one: Play does that,
                // and the permissions these rows depend on are not in it. So it gets the listing
                // instead, and everything else here belongs to the build people download.
                if (!updater.selfUpdates) {
                    ActionRow(
                        title = "Melisma on Google Play",
                        subtitle = "Updates arrive through Play in this build",
                        accent = accent,
                        onClick = {
                            openUrl(
                                context,
                                "https://play.google.com/store/apps/details?id=${context.packageName}",
                            )
                        },
                    )
                } else {
                    ToggleRow(
                        title = "Check for updates automatically",
                        subtitle = "On launch, at most every few hours",
                        checked = settings.autoUpdateCheck,
                        accent = accent,
                        onCheckedChange = { store.setAutoUpdateCheck(it) },
                    )
                    Help(
                        "There is no app store here, so nothing else will ever mention that a fix " +
                            "exists. This asks GitHub what the newest release is — one small " +
                            "request, no account — and downloads nothing until you say so. " +
                            "Installing goes through Android's own confirmation screen, and " +
                            "Android refuses an APK that is not signed with the same key as the " +
                            "copy you already have.",
                    )
                    ToggleRow(
                        title = "Offer beta versions",
                        subtitle = "Pre-releases, before they are finished",
                        checked = settings.preReleases,
                        accent = accent,
                        onCheckedChange = { on ->
                            store.setPreReleases(on)
                            // What was found under the other answer may not be what is wanted now.
                            scope.launch { updater.check(automatic = false) }
                        },
                    )
                    Help(
                        "They come out sooner and break more often. Switched off again, the beta you have stays until " +
                            "the finished version is out, and that one is offered as usual.",
                    )

                    val updateState by updater.state.collectAsStateWithLifecycle()
                    ActionRow(
                        title = when (val state = updateState) {
                            is Updater.State.Checking -> "Checking…"
                            is Updater.State.Available -> "Update to ${state.release.versionName}"
                            is Updater.State.Downloading -> when {
                                state.fraction < 0f -> "Downloading…"
                                else -> "Downloading — ${(state.fraction * 100).toInt()}%"
                            }
                            is Updater.State.ReadyToInstall -> "Ready to install"
                            is Updater.State.UpToDate -> "You are up to date"
                            is Updater.State.Failed -> "Check for updates"
                            Updater.State.Idle -> "Check for updates"
                        },
                        subtitle = when (val state = updateState) {
                            is Updater.State.Available ->
                                "You have ${updater.currentVersion} · tap to download and install"
                            is Updater.State.ReadyToInstall ->
                                "Downloaded · tap to install"
                            is Updater.State.Failed -> state.message
                            is Updater.State.UpToDate -> "${updater.currentVersion} is the newest release"
                            else -> "Asks GitHub for the newest release"
                        },
                        accent = accent,
                        onClick = {
                            scope.launch {
                                when (val state = updateState) {
                                    is Updater.State.Available ->
                                        updater.install(state.release)

                                    // Already downloaded: hand it over again rather than starting a
                                    // fresh check, which is the useful answer after Android's install
                                    // screen was cancelled.
                                    is Updater.State.ReadyToInstall ->
                                        updater.install(state.release)

                                    is Updater.State.Downloading -> Unit
                                    else -> updater.check(automatic = false)
                                }
                            }
                        },
                    )

                    if (!updater.canUpdateInPlace) {
                        Hint(
                            "This is a debug build, which installs under a different name — a " +
                                "release cannot replace it, so updates are not offered.",
                        )
                    }

                    // Only for people who already run Shizuku; to everyone else this would be a
                    // row about an app they do not have.
                    if (updater.shizukuPresent) {
                        ToggleRow(
                            title = "Install updates through Shizuku",
                            subtitle = if (updater.shizukuGranted) {
                                "Permission granted"
                            } else {
                                "Needs permission from Shizuku"
                            },
                            checked = settings.shizukuUpdates,
                            accent = accent,
                            onCheckedChange = { wanted ->
                                store.setShizukuUpdates(wanted)
                                if (wanted && !updater.shizukuGranted) updater.askShizuku()
                            },
                        )
                        Help(
                            "An update still needs a tap without this: Play Protect asks about " +
                                "every APK it has not seen before. Shizuku holds an identity you " +
                                "granted it yourself, and an install made with that identity is " +
                                "not asked about — the same as installing from a computer. Shizuku " +
                                "has to be running; if it is not, the update goes through Android's " +
                                "installer as usual.",
                        )
                    }

                    (updateState as? Updater.State.Available)?.let { available ->
                        ActionRow(
                            title = "Skip ${available.release.versionName}",
                            subtitle = "Stops asking until a later release appears",
                            accent = accent,
                            onClick = { updater.skip(available.release) },
                        )
                    }
                }

                // ---- links --------------------------------------------------
                ActionRow(
                    title = "Source code and releases",
                    subtitle = UpdateChecker.REPOSITORY,
                    accent = accent,
                    onClick = { openUrl(context, UpdateChecker.RELEASES_URL) },
                )

                // Shown rather than only copied: on a television it has to be read off the screen.
                var closings by remember { mutableStateOf<String?>(null) }
                val clipboard = LocalClipboard.current
                ActionRow(
                    title = "Why the app last closed",
                    subtitle = "If it crashed or vanished. Kept here and sent nowhere",
                    accent = accent,
                    onClick = {
                        scope.launch {
                            closings = withContext(Dispatchers.IO) { CrashLog.report(context) }
                                ?: "Nothing to report: it has not closed by itself."
                        }
                    },
                )
                closings?.let { report ->
                    SelectionContainer {
                        Text(
                            report,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            lineHeight = 14.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                .padding(10.dp),
                        )
                    }
                    if (!television) {
                        ActionRow(
                            title = "Copy why it closed",
                            subtitle = "To paste into a report",
                            accent = accent,
                            onClick = {
                                scope.launch { clipboard.setClipEntry(ClipEntry(android.content.ClipData.newPlainText("Melisma", report))) }
                            },
                        )
                    }
                }

                ActionRow(
                    title = "Report a problem",
                    subtitle = "Issues on GitHub",
                    accent = accent,
                    onClick = {
                        openUrl(context, "https://github.com/${UpdateChecker.REPOSITORY}/issues")
                    },
                )

                ActionRow(
                    title = "Read the welcome guide again",
                    subtitle = "What is required, what is optional, and what each token adds",
                    accent = accent,
                    onClick = onShowWelcome,
                )

                ActionRow(
                    title = "Credits and licences",
                    subtitle = "Built on Spicy Lyrics, and who else made this possible",
                    accent = accent,
                    onClick = { showCredits = true },
                )

                if (songWriters.isNotEmpty()) {
                    Text(
                        text = "This track was written by ${songWriters.joinToString(", ")}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
            }

            Section(
                title = "Developer",
                subtitle = "For testing a server of your own",
                open = openSection == "developer",
                accent = accent,
                onToggle = { openSection = if (openSection == "developer") null else "developer" },
            ) {

                ToggleRow(
                    title = "Developer options",
                    subtitle = "For testing a lyrics server of your own",
                    checked = settings.developerMode,
                    accent = accent,
                    onCheckedChange = { store.setDeveloperMode(it) },
                )
                Help(
                    "Nothing here is needed to use the app, and with this off none of it is " +
                        "reachable — a server URL left in preferences stops being used the moment " +
                        "the switch goes off, rather than quietly answering.",
                )

                if (settings.developerMode) {
                    SecretField(
                        label = "Spotify web access token",
                        help = "Brings back Spotify's own lyrics, the artist image, the " +
                            "full-size cover and the tempo — for about an hour, then it " +
                            "expires and wants replacing.\n\nSpotify closed the endpoint that " +
                            "turned a cookie into a token, but not the endpoints that token " +
                            "opens: they answer \u201c401, bring a token\u201d rather than " +
                            "\u201cno\u201d. So bring the token. Open open.spotify.com signed " +
                            "in, developer tools, Network tab, play something, click any " +
                            "request to spclient.wg.spotify.com, and copy the Authorization " +
                            "header. Paste the whole thing — the \u201cBearer \u201d prefix is " +
                            "stripped for you.\n\nIt is here rather than above because " +
                            "something that lasts an hour is not a setting, it is an errand.",
                        value = settings.spotifyWebToken.orEmpty(),
                        accent = accent,
                        onChange = { store.updateSpotifyWebToken(it) },
                    )

                    if (!settings.spotifyWebToken.isNullOrBlank()) {
                        val spotify = container.providers.firstOrNull { it.id == "spotify" }
                        Hint(
                            spotify?.unavailableReason
                                ?: "Accepted — Spotify's lyrics, artist image, cover and tempo " +
                                    "are available until it expires.",
                        )
                    }

                    ToggleRow(
                        title = "Renew that token automatically",
                        subtitle = "Uses your sp_dc cookie in a hidden WebView. No server needed",
                        checked = settings.spotifyBrowserToken,
                        accent = accent,
                        onCheckedChange = { store.setSpotifyBrowserToken(it) },
                    )
                    val harvest by SpotifyWebToken.harvest.collectAsStateWithLifecycle()
                    Hint(
                        when {
                            !settings.spotifyBrowserToken ->
                                "Off, so the token above stays an errand — about one an hour."
                            settings.spDcCookie.isNullOrBlank() ->
                                "On, but there is no sp_dc cookie to use. Add one above."
                            harvest.running -> "Asking the player for a token…"
                            harvest.detail != null -> harvest.detail!!
                            else ->
                                "On. Renew now to check the cookie works, or wait for the next " +
                                    "time Spotify is asked."
                        },
                    )

                    if (settings.spotifyBrowserToken && !settings.spDcCookie.isNullOrBlank()) {
                        val scope = rememberCoroutineScope()
                        ActionRow(
                            title = if (harvest.running) "Renewing…" else "Renew now",
                            subtitle = "Loads the player and reads the token it is given",
                            accent = accent,
                            onClick = {
                                if (!harvest.running) {
                                    scope.launch { SpotifyWebToken.renewNow(container.settings) }
                                }
                            },
                        )

                        // Shown rather than hidden: the point of pressing the button is to find out
                        // whether it worked, and a masked field cannot tell you that.
                        harvest.token?.let { token ->
                            // Recomputed on a ticker rather than once: the sheet can sit open for
                            // longer than the token lives, and a number frozen at the moment it was
                            // drawn is the one thing a countdown must not be.
                            val expiresAt = harvest.expiresAt
                            val remaining by produceState(
                                expiresAt?.minus(System.currentTimeMillis()),
                                expiresAt,
                            ) {
                                while (expiresAt != null) {
                                    value = expiresAt - System.currentTimeMillis()
                                    delay(15_000)
                                }
                            }
                            val countdown = remaining?.let { left ->
                                when {
                                    left <= 0L -> "\n\nExpired — renew for another."
                                    left < 60_000L -> "\n\nExpires in under a minute."
                                    else -> "\n\nExpires in ${left / 60_000} min."
                                }
                            }
                            SecretField(
                                label = "The token it fetched",
                                help = "Read-only, and kept in memory rather than in the box above " +
                                    "— a token pasted there is treated as your choice and is never " +
                                    "replaced, which would stop the renewal that just produced " +
                                    "this one. Copy it if you want it elsewhere." +
                                    (countdown ?: ""),
                                value = token,
                                accent = accent,
                                onChange = {},
                                readOnly = true,
                            )
                        }
                    }
                    Help(
                        "Spotify closed the endpoint that traded a cookie for a token, so the " +
                            "only thing that still mints one is the player itself — and " +
                            "Android ships a Chromium to run it in. This loads open.spotify.com " +
                            "in a WebView with your cookie and reads the token the player is " +
                            "given. Nothing is drawn on screen, and the view is destroyed as soon " +
                            "as a token arrives.\n\nWhich is a different thing from reproducing " +
                            "the signature the player signs that request with. That would be " +
                            "defeating a check with a lifted secret, and this app does not do it. " +
                            "Here the player signs its own request, as itself, with your cookie — " +
                            "the token is one your own browser would have received.\n\nIt is " +
                            "behind these developer options because it is still automated access " +
                            "to a service whose terms discourage it. That is a call for whoever " +
                            "runs this build, not something to ship switched on.",
                    )

                    SecretField(
                        label = "Cache server URL",
                        help = "A server of your own that sits in front of the free sources and " +
                            "remembers what it fetched. Leave empty to not use one. Sent as " +
                            "GET {url}/v1/lyrics?title=&artist=&album=&durationMs=&spotifyId= — " +
                            "TTML, LRC, or JSON wrapping either is accepted.",
                        value = settings.cacheServerUrl.orEmpty(),
                        accent = accent,
                        onChange = { store.updateCacheServerUrl(it) },
                    )

                    SecretField(
                        label = "Cache server key",
                        help = "Only needed if the server is not on your own network. A server " +
                            "holding an Apple Music token should not answer strangers, so one " +
                            "reachable from further away will want a key — it prints one when it " +
                            "starts. Leave empty for a server on your Wi-Fi, which should let a " +
                            "lookup through without it.",
                        value = settings.cacheServerKey.orEmpty(),
                        accent = accent,
                        onChange = { store.updateCacheServerKey(it) },
                    )

                    ChipGroup(
                        label = "How to use it",
                        options = CacheServerMode.entries.map { it to it.label },
                        selected = settings.cacheServerMode,
                        accent = accent,
                        onSelect = { store.setCacheServerMode(it) },
                    )
                    Hint(
                        when (settings.cacheServerMode) {
                            CacheServerMode.PARALLEL ->
                                "Asked alongside every source you have enabled, and ranked among " +
                                    "them in Where lyrics come from. The best answer still wins, " +
                                    "so the app keeps working whatever the server does — and the " +
                                    "server sees every track you play."
                            CacheServerMode.ONLY ->
                                "The only source asked, whatever its ranking says — there is " +
                                    "nothing else to rank it against. Nothing falls back, so a " +
                                    "track with no lyrics means the server could not answer it."
                        },
                    )
                    Help(
                        "Two modes because they answer different questions. Alongside is for " +
                            "filling the cache while the server is still being written: real " +
                            "traffic reaches it, and a gap in it costs you nothing because the " +
                            "ordinary sources are answering too. Only is for testing the server " +
                            "itself — when nothing else can answer, what it is missing becomes " +
                            "visible. Your own imported files still win in either mode, and " +
                            "results are still cached on the phone, so use \u201cLook this track " +
                            "up again\u201d above when you want to force a fresh request.",
                    )

                    ToggleRow(
                        title = "Ask the server for artwork, tempo and Canvas",
                        subtitle = "Not just the words",
                        checked = settings.cacheServerExtras,
                        accent = accent,
                        onCheckedChange = { store.setCacheServerExtras(it) },
                    )
                    Help(
                        "The reason to want this: a Spotify token lasts an hour and an Apple one " +
                            "a few months, but a cover URL, an ISRC, a tempo and a Canvas " +
                            "address, once known, last far longer. Your server collects them " +
                            "for itself every time it looks a track up, so the tokens live on " +
                            "that one machine rather than on every phone — and this asks for " +
                            "what it has.\n\nNothing is sent from here but the track's title " +
                            "and artist. The phone has nothing to contribute and no credential " +
                            "to hand over; asking is all it does. Tempo comes from Spotify " +
                            "alone, so a server that holds it is the only way to have it " +
                            "without a live token of your own. A Canvas video is still " +
                            "downloaded from Spotify's own servers; only its address comes " +
                            "from yours.",
                    )
                    AnimatedVisibility(visible = settings.cacheServerExtras) {
                        Column(Modifier.fillMaxWidth()) {
                            ChipGroup(
                                label = "Where the extras come from",
                                options = ExtrasServerMode.entries.map { it to it.label },
                                selected = settings.cacheServerExtrasMode,
                                accent = accent,
                                onSelect = { store.setCacheServerExtrasMode(it) },
                            )
                            Hint(
                                when (settings.cacheServerExtrasMode) {
                                    ExtrasServerMode.FALLBACK ->
                                        "Asked when no token on this phone can answer — a live " +
                                            "token is about the track playing now, where the " +
                                            "server is a record of one that matched before."
                                    ExtrasServerMode.ONLY ->
                                        "Artwork, tempo and Canvas come from the server alone, " +
                                            "whatever tokens this phone holds. A track without " +
                                            "them means the server does not have them."
                                },
                            )
                            Help(
                                "Separate from How to use it above, which covers the lyrics " +
                                    "only. What the phone already remembers about a track is " +
                                    "still used, as its cached lyrics are.",
                            )
                        }
                    }

                    if (settings.cacheServerUrl.isNullOrBlank()) {
                        Hint("No URL set, so the cache server is not being asked.")
                    }

                    // ---- what each source actually said --------------------------
                    var probe by remember { mutableStateOf<List<LyricsRepository.SourceReport>?>(null) }
                    var probing by remember { mutableStateOf(false) }

                    ActionRow(
                        title = if (probing) "Asking every source…" else "Test the sources",
                        subtitle = "Asks each one about this track and reports what came back",
                        accent = accent,
                        onClick = {
                            if (!probing) {
                                scope.launch {
                                    probing = true
                                    probe = runCatching { container.lyrics.diagnose() }.getOrNull()
                                    probing = false
                                }
                            }
                        },
                    )
                    // Under its own button, so it cannot be mistaken for the server's.
                    probe?.forEach { report -> ProbeRow(report.name, report.outcome, working = false) }
                    Help(
                        "A source that is switched off, one that cannot reach its endpoint, and " +
                            "one that reached it and found nothing all look identical from the " +
                            "lyrics screen — which makes \u201conly some of them work\u201d " +
                            "impossible to act on. This asks each one directly, ignoring the " +
                            "cache, and prints what it said.",
                    )

                    // ---- and what the server says about its own ------------------
                    var serverProbe by remember { mutableStateOf<List<ServerSource>?>(null) }
                    var serverProbing by remember { mutableStateOf(false) }
                    var serverFailed by remember { mutableStateOf(false) }

                    ActionRow(
                        title = if (serverProbing) "Asking the server…" else "Test the server",
                        subtitle = "Asks your server which of its own sources and tokens work",
                        accent = accent,
                        onClick = {
                            if (!serverProbing) {
                                scope.launch {
                                    serverProbing = true
                                    serverFailed = false
                                    val result = runCatching {
                                        container.cacheServerStatus()
                                    }.getOrNull()
                                    serverProbe = result
                                    serverFailed = result == null
                                    serverProbing = false
                                }
                            }
                        },
                    )
                    if (serverFailed) {
                        Hint(
                            "No answer. Check the URL and, if the server is not on this network, " +
                                "the key.",
                        )
                    }
                    serverProbe?.forEach { source ->
                        ProbeRow(
                            source.name,
                            buildString {
                                append(if (source.ok) "✓ " else "· ")
                                append(source.detail.ifBlank { if (source.ok) "working" else "no" })
                                source.ms?.let { append(" (").append(it).append("ms)") }
                            },
                            working = source.ok,
                        )
                    }
                    Help(
                        "The test above cannot answer this one. Pointing the app at a server puts " +
                            "every source behind one hop, and \u201cthe server returned no " +
                            "lyrics\u201d covers a source switched off, a token that expired last " +
                            "week, and a track nobody has transcribed — which need telling apart. " +
                            "This asks the server to test each of its own sources and report back. " +
                            "No token comes back, only whether one works.",
                    )

                    // ---- what each player tells Android --------------------------
                    var sessionReport by remember { mutableStateOf<String?>(null) }
                    val clipboard = LocalClipboard.current

                    ActionRow(
                        title = "What players publish",
                        subtitle = "Everything each media session on the phone says about what it is playing",
                        accent = accent,
                        onClick = {
                            scope.launch { sessionReport = container.media.describeSessions() }
                        },
                    )
                    sessionReport?.let { report ->
                        SelectionContainer {
                            Text(
                                report,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                lineHeight = 13.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                    .padding(10.dp),
                            )
                        }
                        ActionRow(
                            title = "Copy the report",
                            subtitle = "Read it before posting it anywhere: a player can put anything in its session",
                            accent = accent,
                            onClick = {
                                scope.launch {
                                    clipboard.setClipEntry(
                                        ClipEntry(android.content.ClipData.newPlainText("Media sessions", report)),
                                    )
                                    Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                                }
                            },
                        )
                    }
                    Help(
                        "How exactly a track can be looked up depends on what its player publishes: " +
                            "Spotify names the track by its own id, most players give only a title " +
                            "and an artist. This lists every session on the phone with all of it, " +
                            "and says which one the lyrics follow and why the others are passed " +
                            "over. Nothing is sent anywhere.",
                    )
                }
            }
            }

            Spacer(Modifier.height(24.dp))
        }
        }
        }
    }

    LaunchedEffect(Unit) { sheetState.expand() }
}

/**
 * Attribution, in the app rather than only in the repository.
 *
 * This app is a port of somebody else's work, under a licence that asks to be
 * acknowledged; the people who read that acknowledgement are the people using it.
 */
@Composable
private fun CreditsPanel(accent: Color, onBack: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                AppIcons.Close,
                contentDescription = "Back to settings",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(17.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Text("Credits and licences", color = MaterialTheme.colorScheme.onSurface, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    }

    Credit(
        title = "Spicy Lyrics — Spikerko",
        body = "This app is a port of Spicy Lyrics: its look, its animation curves, its " +
            "lyric model and its TTML dialect. Spicy Lyrics is licensed AGPL-3.0, so " +
            "Melisma is too.",
        link = "github.com/Spikerko/spicy-lyrics",
        accent = accent,
    )
    Credit(
        title = "lrc.red",
        body = "Apple Music's lyrics by ISRC, free and without a token. Its terms ask that its " +
            "data be credited and linked wherever it is shown; the source line under the lyrics " +
            "is that credit.",
        link = "lrc.red",
        accent = accent,
    )
    Credit(
        title = "spr — Fraktality (MIT)",
        body = "The analytic spring that drives every scale, lift and glow in the renderer.",
        link = "github.com/Fraktality/spr",
        accent = accent,
    )
    Credit(
        title = "cubic-spline — Morgan Herlocker (MIT)",
        body = "The natural cubic spline the animation curves are evaluated with.",
        link = "github.com/morganherlocker/cubic-spline",
        accent = accent,
    )
    Credit(
        title = "Kawarp — Better Lyrics (MIT)",
        body = "The animated background: blur, noise warp and colour, as Spicy Lyrics runs it.",
        link = "github.com/better-lyrics/kawarp",
        accent = accent,
    )
    Credit(
        title = "Beautiful Lyrics — surfbryce",
        body = "Prior art and a reference point. No code from it is used — it carries no " +
            "licence grant, so it was read, not borrowed from.",
        link = "github.com/surfbryce/beautiful-lyrics",
        accent = accent,
    )
    Credit(
        title = "Kuromoji — Atilika (Apache-2.0)",
        body = "Japanese morphological analysis. The only reason kanji get the right reading.",
        link = "github.com/atilika/kuromoji",
        accent = accent,
    )
    Credit(
        title = "JMdict, KANJIDIC2 — Electronic Dictionary Research and Development Group (CC BY-SA 4.0)",
        body = "Japanese words and kanji Kuromoji does not have. The tables built from them are " +
            "CC BY-SA 4.0 too.",
        link = "edrdg.org/edrdg/licence.html",
        accent = accent,
    )
    Credit(
        title = "phrase-pinyin-data — mozillazg (MIT)",
        body = "Pinyin by the word, so Chinese characters are read the way the word says them.",
        link = "github.com/mozillazg/phrase-pinyin-data",
        accent = accent,
    )
    Credit(
        title = "rime-cantonese — CanCLID (CC BY 4.0), Unihan — Unicode, Inc. (Unicode License v3)",
        body = "Cantonese words and characters and their Jyutping. The tables built from them " +
            "select, merge and reformat both.",
        link = "github.com/rime/rime-cantonese",
        accent = accent,
    )
    Credit(
        title = "台華線頂對照典 — 鄭良偉, 楊允言 (CC BY-SA 4.0), iTaigi (CC0), Wiktionary (CC BY-SA 4.0)",
        body = "Taiwanese Hokkien words and their Tâi-lô, from the ChhoeTaigi database and " +
            "Wiktionary's editors via kaikki.org. The tables built from them are CC BY-SA 4.0 too. " +
            "OpenCC (Apache-2.0) folds Simplified characters to read them.",
        link = "github.com/ChhoeTaigi/ChhoeTaigiDatabase",
        accent = accent,
    )
    Credit(
        title = "臺灣台語常用詞辭典 — Ministry of Education, R.O.C. (CC BY-ND 3.0 TW)",
        body = "Downloaded only if you ask for it, under Language, from the Ministry's own site.",
        link = "sutian.moe.edu.tw",
        accent = accent,
    )
    Credit(
        title = "ML Kit — Google",
        body = "On-device translation, so the lyrics never leave the phone to be translated.",
        link = "developers.google.com/ml-kit",
        accent = accent,
    )
    Credit(
        title = "AMLL TTML Database — amll-dev and its contributors (CC0 1.0)",
        body = "The word-by-word lyrics this app shows without any account. Every file in it " +
            "was timed by hand and dedicated to the public domain; the contributor who made " +
            "the one you are reading is named under the last line.",
        link = "https://github.com/amll-dev/amll-ttml-db",
        accent = accent,
    )
    Credit(
        title = "OkHttp — Square (Apache-2.0), AndroidX and Kotlin (Apache-2.0)",
        body = "Networking, UI and language runtime.",
        link = null,
        accent = accent,
    )
    Credit(
        title = "Lyrics sources",
        body = "The AMLL TTML Database, lrc.red, LRCLIB, NetEase Cloud Music, Spicy Lyrics, " +
            "Spotify and Apple Music. None are affiliated with this app. Lyrics belong to their " +
            "writers and publishers; nothing is stored anywhere but this device's own cache.",
        link = null,
        accent = accent,
    )
}

@Composable
private fun Credit(title: String, body: String, link: String?, accent: Color) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text(
            body,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp,
            modifier = Modifier.padding(top = 2.dp),
        )
        if (link != null) {
            Text(
                link,
                color = accent,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

/**
 * Lay a reordered list of visible ids back over the full stored order.
 *
 * The rows on screen are a filtered view — a cache server with developer options off sits in the
 * stored order with no row of its own — so a visible position is not a stored one, and writing
 * the visible list back as-is would delete whatever it does not show. Instead each slot that held
 * a visible id takes the next id the user's new order calls for, and anything hidden stays exactly
 * where it was.
 *
 * Refuses anything that is not a rearrangement of the same ids, so a filtered list that has since
 * changed underneath cannot rewrite the order into something the user did not ask for.
 */
internal fun List<String>.withVisibleOrder(visible: List<String>): List<String> {
    val ids = visible.toSet()
    if (ids.size != visible.size) return this
    if (count { it in ids } != visible.size) return this
    val next = visible.iterator()
    return map { if (it in ids) next.next() else it }
}

/**
 * Open a link in whatever the user browses with.
 *
 * Wrapped rather than called directly: a device with no browser at all throws, and an About
 * screen is not worth crashing over.
 */
private fun openUrl(context: android.content.Context, url: String) {
    runCatching {
        context.startActivity(
            android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

// ---- building blocks ----------------------------------------------------------

/**
 * A collapsible group of settings.
 *
 * The header is always visible and says what is inside; the contents appear when it is
 * tapped. Only one is open at a time, so the sheet is never longer than one section plus a
 * short list of names.
 */
@Composable
private fun Section(
    title: String,
    subtitle: String,
    open: Boolean,
    accent: Color,
    onToggle: () -> Unit,
    content: @Composable () -> Unit,
) {
    val here = LocalSections.current
    if (title !in here) return
    // The only one on its page: the page's own heading is its heading, and there is nothing to fold it for.
    if (here.size == 1) {
        SettingsCard {
            Spacer(Modifier.height(8.dp))
            content()
            Spacer(Modifier.height(8.dp))
        }
        return
    }
    SettingsCard {
        Row(
            Modifier
                .toCardEdges()
                .fillMaxWidth()
                .searchTarget(title, accent, heading = true)
                .clickable(onClick = onToggle)
                .heightIn(min = 60.dp)
                .padding(horizontal = CARD_INSET, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    color = if (open) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    subtitle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                )
            }
            // A chevron drawn as a rotation of one vector, so open and closed cannot drift
            // apart the way two separate icons would.
            val rotation by animateFloatAsState(
                targetValue = if (open) -90f else 90f,
                label = "sectionChevron",
            )
            Icon(
                AppIcons.ChevronRight,
                contentDescription = if (open) "Collapse" else "Expand",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp).rotate(rotation),
            )
        }
        AnimatedVisibility(visible = open) {
            Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) { content() }
        }
    }
}


/** Where a setting is looked for by name, or by another word for it. */
@Composable
private fun SearchField(query: String, onChange: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 12.dp)
            .clip(CircleShape)
            .background(scheme.surfaceContainerHigh)
            .height(56.dp)
            .padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(AppIcons.Search, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(16.dp))
        Box(Modifier.weight(1f)) {
            BasicTextField(
                value = query,
                onValueChange = onChange,
                textStyle = TextStyle(color = scheme.onSurface, fontSize = 16.sp),
                cursorBrush = SolidColor(scheme.primary),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth(),
            )
            if (query.isEmpty()) Text("Search settings", color = scheme.onSurfaceVariant, fontSize = 16.sp)
        }
        if (query.isNotEmpty()) {
            IconButton({ onChange("") }) {
                Icon(AppIcons.Close, contentDescription = "Clear", tint = scheme.onSurfaceVariant)
            }
        }
    }
}

private val groupIcons = mapOf(
    "This song" to AppIcons.MusicNote,
    "Look" to AppIcons.Palette,
    "Language" to AppIcons.Translate,
    "Playback" to AppIcons.Timer,
    "Screens" to AppIcons.Screen,
    "Lyrics sources" to AppIcons.Library,
    "App" to AppIcons.Tune,
)

@Composable
private fun SearchResults(results: List<SettingEntry>, accent: Color, onPick: (SettingEntry) -> Unit) {
    if (results.isEmpty()) {
        Hint("Nothing by that name. Try another word for it.")
        return
    }
    SettingsCard {
        for (entry in results) {
            val group = SettingsSearch.groupOf(entry.section)
            val heading = SettingsSearch.sections[entry.section].orEmpty()
            val section = if (group.sections.size == 1) group.title else "${group.title} › $heading"
            ActionRow(
                title = entry.title,
                subtitle = when {
                    entry.isSection -> "In ${group.title}"
                    entry.needs != null -> "$section · shown with ${entry.needs}"
                    else -> section
                },
                accent = accent,
                onClick = { onPick(entry) },
            )
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 12.sp,
        modifier = Modifier.padding(bottom = 10.dp),
    )
}

@Composable
private fun Divider() {
    HorizontalDivider(
        modifier = Modifier.padding(vertical = 8.dp),
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
    )
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .toCardEdges()
            .fillMaxWidth()
            .searchTarget(title, accent)
            .toggleable(checked, role = Role.Switch, onValueChange = onCheckedChange)
            .heightIn(min = 56.dp)
            .padding(horizontal = CARD_INSET, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.width(16.dp))
        // The row is the switch, so a remote stops on it once.
        Switch(
            checked = checked,
            onCheckedChange = null,
        )
    }
}

@Composable
private fun SliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    display: String,
    accent: Color,
    onChange: (Float) -> Unit,
    /** When set, tapping the value types one in, for a slider too coarse to land on it. */
    typed: TypedEntry? = null,
) {
    Column(Modifier.fillMaxWidth().searchTarget(label, accent).padding(vertical = 6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, fontSize = 15.sp, modifier = Modifier.weight(1f))
            if (typed == null) {
                Text(display, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            } else {
                TypedValue(typed, display, accent)
            }
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier.leaveOnUpAndDown(),
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            ),
        )
    }
}

/**
 * Which language the playing song's Chinese is read in, for when the detector got it wrong.
 *
 * Only shown for a song with Chinese in it. The choice is kept on the phone, and told to the cache
 * server when there is one and the admin key is set — the one thing the app writes there.
 */
/**
 * Whether Android Auto will list this app, which is decided by how the APK was installed.
 *
 * Shown to everyone rather than hidden under Developer options: it is the first thing to look at
 * when the app is missing from the car, and the two people who have reported that could not see it.
 */
@Composable
private fun CarInstallRows(accent: Color) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboard.current
    val install = remember { CarInstallCheck.of(context) }

    Hint(
        when (install.verdict) {
            CarInstallCheck.Verdict.FROM_PLAY ->
                "This copy was installed as if from Play, so the car should list it. Install " +
                    "updates the same way \u2014 an ordinary sideload, or the in-app update, resets this."
            CarInstallCheck.Verdict.CLAIMED_BY_SHELL ->
                "This copy names Play as the installer but was started from a computer, which " +
                    "Android Auto does not accept. `adb install -i com.android.vending` sets only " +
                    "half of the record; this app used to suggest it, wrongly."
            CarInstallCheck.Verdict.SIDELOADED ->
                "This copy was installed from a file, so Android Auto will not list it however its " +
                    "Unknown sources setting is set."
            CarInstallCheck.Verdict.UNCLEAR -> if (install.initiatorKnown) {
                "This copy names Play as the installer, but not who began the install \u2014 the " +
                    "half Android Auto checks. It may well be listed; the car is the only way to tell."
            } else {
                "This copy names Play as the installer. Android 11 and up also records who began " +
                    "the install, which is the half Android Auto checks; this phone is older, so " +
                    "there is no way to tell from here."
            }
        },
    )
    for ((name, value) in install.lines()) {
        Text(
            "$name: $value",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(bottom = 4.dp),
        )
    }
    ActionRow(
        title = "Copy the Android Auto report",
        subtitle = "The install record above, for a bug report",
        accent = accent,
        onClick = {
            scope.launch {
                val report = install.lines().joinToString("\n") { (name, value) -> "$name: $value" }
                clipboard.setClipEntry(ClipEntry(android.content.ClipData.newPlainText("Android Auto", report)))
                Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
            }
        },
    )
}

/**
 * Download or remove the Ministry of Education's dictionary. Its licence lets it be copied only as it
 * is, so the phone fetches it from the Ministry rather than the app carrying it.
 */
@Composable
private fun HokkienDictionaryRows(dictionary: HokkienDictionary, accent: Color) {
    val status by dictionary.status.collectAsState()
    when (val current = status) {
        HokkienDictionary.Status.Absent, is HokkienDictionary.Status.Failed -> ActionRow(
            title = "Download the Ministry of Education's dictionary",
            subtitle = "4.5 MB from sutian.moe.edu.tw, read before the bundled tables",
            accent = accent,
            onClick = { dictionary.download() },
        )
        HokkienDictionary.Status.Loading -> Hint("Loading the Ministry of Education's dictionary…")
        is HokkienDictionary.Status.Downloading -> Hint(
            "Downloading the dictionary" + (current.fraction?.let { " — ${(it * 100).toInt()}%" } ?: "…"),
        )
        is HokkienDictionary.Status.Reading -> Hint("Reading the dictionary — ${(current.fraction * 100).toInt()}%")
        is HokkienDictionary.Status.Ready -> ActionRow(
            title = "Remove the Ministry of Education's dictionary",
            subtitle = "In use: ${"%,d".format(current.words)} words, ${"%,d".format(current.changed)} read differently or new",
            accent = accent,
            onClick = { dictionary.remove() },
        )
    }
    (status as? HokkienDictionary.Status.Failed)?.let { Hint("Could not add it: ${it.reason}.") }
    Help(
        "臺灣台語常用詞辭典, © Ministry of Education, R.O.C., CC BY-ND 3.0 TW. The reference " +
            "dictionary for Taiwanese. Its licence allows only unchanged copies, so it is not part of " +
            "the app: the phone downloads it from the Ministry and keeps only the words and their " +
            "readings. Where it and the bundled tables disagree about a word, it wins.",
    )
}

/**
 * An offset for this song alone, on top of the phone's own.
 *
 * The two correct different things: the setting under Timing is this phone and its headphones, and
 * is wrong by the same amount for every song, while lyrics timed against another master or a live
 * recording are out only there.
 */
@Composable
private fun TrackOffsetRow(container: AppContainer, settings: Settings, accent: Color) {
    val key = container.media.snapshot.collectAsState().value.track?.cacheKey ?: return
    val store = container.settings
    val offset = settings.trackOffsets[key] ?: 0

    // Keyed by track, so a half-typed number is discarded when the song changes rather than being
    // saved against whatever is playing by then.
    androidx.compose.runtime.key(key) {
    SliderRow(
        label = "Offset for this song",
        value = offset.toFloat(),
        range = SettingsStore.SYNC_OFFSET_RANGE.first.toFloat()..SettingsStore.SYNC_OFFSET_RANGE.last.toFloat(),
        display = if (offset == 0) "none" else "${offset}ms",
        accent = accent,
        onChange = { store.setTrackOffset(key, it.toInt()) },
        typed = TypedEntry(offset, "ms", SettingsStore.SYNC_OFFSET_RANGE) { store.setTrackOffset(key, it) },
    )
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StepButton("−50") { store.setTrackOffset(key, offset - 50) }
        StepButton("Reset") { store.setTrackOffset(key, 0) }
        StepButton("+50") { store.setTrackOffset(key, offset + 50) }
    }
    Hint(
        when {
            offset == 0 -> "This song follows the offset under Timing."
            offset > 0 -> "This song runs ${offset}ms earlier than the rest."
            else -> "This song runs ${-offset}ms later than the rest."
        },
    )
    Help(
        "For a song whose lyrics are out of step when everything else is fine \u2014 a live version, " +
            "a remaster, or a file timed against a different release. Added to the offset under " +
            "Timing rather than replacing it, so correcting your headphones once still holds. Kept " +
            "on this phone, per song.",
    )
    }
}

@Composable
private fun ReadAsRow(container: AppContainer, settings: Settings, accent: Color) {
    val scope = rememberCoroutineScope()
    val playing by container.media.snapshot.collectAsState()
    val lyricsState by container.lyrics.state.collectAsState()
    val serverSaid by container.serverCorrections.held.collectAsState()
    val track = playing.track ?: return
    val key = track.cacheKey
    val document = (lyricsState as? LyricsState.Loaded)?.document ?: return

    // What Auto means for this song: the server's tag if it has one, otherwise the detector.
    val auto by produceState<ChineseReading?>(null, document, key, settings.detectHokkien, serverSaid) {
        value = withContext(Dispatchers.Default) {
            val scripts = HanScripts.of(document.lines.map { it.text })
            // A Japanese song with a Chinese verse too: that verse is read as what is chosen here.
            if (!scripts.hasChinese) return@withContext null
            when (val told = container.lyrics.chineseReading(key, settings, container.lyrics.identityOf(track), ignoringChoice = true)) {
                ChineseReading.AUTO -> detectChineseReading(scripts.chineseLines)
                else -> told
            }
        }
    }
    val autoReading = auto ?: return
    var note by remember(key) { mutableStateOf<String?>(null) }
    val selected by produceState(ChineseReading.AUTO, key, settings) {
        value = container.lyrics.chosenReading(key, settings, container.lyrics.identityOf(track)) ?: ChineseReading.AUTO
    }
    val singsLiao by produceState(false, key, settings, serverSaid) { value = container.lyrics.singsLiao(track) }

    ChipGroup(
        label = "Read this song as",
        options = ChineseReading.entries.map { it to it.label },
        selected = selected,
        accent = accent,
        onSelect = { reading ->
            if (reading == selected) return@ChipGroup
            scope.launch { note = tagNote(container.lyrics.setChineseReading(track, reading), reading) }
        },
    )
    Hint(note ?: "Auto reads it as ${autoReading.label}.")
    Help(
        "For a song read in the wrong language. Hokkien lyrics written only in characters Mandarin " +
            "uses too cannot be told apart by their words, and most Cantonese songs are written in " +
            "standard Chinese, so say so here. For a song that mixes them, press Correct a reading in the ⋯ menu above the " +
            "lyrics, pick the ones in the other language, and choose what to read those as. Kept on this phone, and " +
            "told to your cache server when its admin key is set, so the server knows next time.",
    )

    val readAs = if (selected == ChineseReading.AUTO) autoReading else selected
    if (readAs == ChineseReading.MANDARIN && document.lines.any { '了' in it.text }) {
        ToggleRow(
            title = "Sing 了 as liǎo",
            subtitle = "Every particle 了 in this song, not only held ones",
            checked = singsLiao,
            accent = accent,
            onCheckedChange = { scope.launch { container.lyrics.setSingsLiao(track, it) } },
        )
        Help(
            "Singers often sing 了 as liǎo rather than le. Held notes already read that way; some " +
                "singers do it throughout, and nothing in the lyrics says so. Words like 了解 are " +
                "read as they always are. For one 了, or any other character, press Correct a reading, " +
                "pick the line, then Change a word in this line.",
        )
    }
}

/** The readings corrected on this phone, out to a file, and the server's, in. */
@Composable
private fun CorrectionRows(container: AppContainer, settings: Settings, accent: Color) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<String?>(null) }
    val said = remember(settings) { container.lyrics.correctionsToExport(settings) }

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = said.toJson(exportedAt = System.currentTimeMillis())
        scope.launch {
            val written = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) } != null }
                    .getOrDefault(false)
            }
            status = if (written) "Saved. Upload it on your server's page." else "Could not write there."
        }
    }

    ActionRow(
        title = "Export my corrections",
        subtitle = if (said.isEmpty) {
            "Nothing corrected yet"
        } else {
            val songs = if (said.songs.size == 1) "1 song" else "${said.songs.size} songs"
            if (said.everywhere.isEmpty()) songs else "$songs, and ${said.everywhere.size} for every song"
        },
        accent = accent,
        onClick = { if (!said.isEmpty) save.launchOrSay(context, "melisma-corrections-${today()}.json") },
    )
    Help(
        "Every song whose language, lines or readings you have changed, and when you changed each. " +
            "It names the songs and the characters, and has no lyrics in it. Upload it on your cache " +
            "server's page and your other phones get the same readings. Uploading it again is fine: " +
            "the server keeps the newest of each. To correct one, press Correct a reading in the ⋯ menu above the " +
            "lyrics, pick a line, then Change a word in this line.",
    )

    if (settings.cacheServerActive) {
        val held by container.serverCorrections.held.collectAsStateWithLifecycle()
        val songs = container.serverCorrections.current(held).songs.size
        ActionRow(
            title = "Get the server's corrections",
            subtitle = if (songs == 0) "None yet · asked for when you open the app" else "$songs songs · yours win where both have one",
            accent = accent,
            onClick = {
                scope.launch {
                    status = when (container.serverCorrections.refresh(force = true)) {
                        ServerCorrections.Outcome.UPDATED -> "Updated."
                        ServerCorrections.Outcome.UNCHANGED, ServerCorrections.Outcome.NOT_DUE -> "Nothing new."
                        ServerCorrections.Outcome.NONE -> "This server does not keep corrections. It may need updating."
                        ServerCorrections.Outcome.NO_SERVER -> "No server is set."
                        ServerCorrections.Outcome.WRONG_KEY -> "The server did not accept the key."
                        ServerCorrections.Outcome.FAILED -> "The server could not be reached, or its answer made no sense."
                    }
                }
            },
        )
    }
    status?.let { Hint(it) }
}

/** Which source's lyrics to show for the playing track, over the one the ranking picked. */
@Composable
private fun SourceRow(container: AppContainer, settings: Settings, accent: Color) {
    val playing by container.media.snapshot.collectAsState()
    val lyricsState by container.lyrics.state.collectAsState()
    val key = playing.track?.cacheKey ?: return
    val shown = (lyricsState as? LyricsState.Loaded)?.document
    val options by produceState(emptyList<LyricsRepository.SourceOption>(), key, shown) {
        value = container.lyrics.sourceOptions()
    }
    if (options.isEmpty()) return
    val chosen = settings.sourceChoices[key] ?: AUTOMATIC

    ChipGroup(
        label = "Lyrics from",
        options = listOf(AUTOMATIC to "Automatic") + options.map { option ->
            option.id to if (option.outcome == LyricsCache.Outcome.NONE) "${option.name} · none" else option.name
        },
        selected = chosen,
        accent = accent,
        perRow = 2,
        onSelect = { id -> if (id != chosen) container.lyrics.chooseSource(key, id.takeIf { it != AUTOMATIC }) },
    )
    val shownName = shown?.providerName
    val chosenOption = options.firstOrNull { it.id == chosen }
    Hint(
        when {
            shownName == null -> "Looking it up."
            chosen != AUTOMATIC && shown.providerId != chosen && chosenOption != null -> when (chosenOption.outcome) {
                LyricsCache.Outcome.NONE -> "${chosenOption.name} has nothing for this song, so the best answer is shown: $shownName."
                LyricsCache.Outcome.FAILED -> "${chosenOption.name} did not answer, so the best answer is shown: $shownName."
                else -> "${chosenOption.name} could not be asked, so the best answer is shown: $shownName."
            }
            else -> "Showing $shownName."
        },
    )
    Help(
        "The best timing wins and your order breaks ties, which is usually right. When a source " +
            "with simpler timing fits this recording better — a line-synced Spotify over a " +
            "word-synced match for a different cut — pick it here, and this song shows it from now " +
            "on whatever the others have. Kept on this phone.",
    )
}

private const val AUTOMATIC = ""

private fun tagNote(result: CacheServerProvider.LanguageTag?, reading: ChineseReading): String? {
    val told = if (reading == ChineseReading.AUTO) "The server decides for itself again." else "Told the server too."
    return when (result) {
        null, CacheServerProvider.LanguageTag.NO_SERVER -> null
        CacheServerProvider.LanguageTag.SAVED -> told
        CacheServerProvider.LanguageTag.NO_KEY -> "Kept on this phone. Set the server's admin key to tell the server too."
        CacheServerProvider.LanguageTag.WRONG_KEY -> "Kept on this phone. The server did not accept the key."
        CacheServerProvider.LanguageTag.NOT_ADMIN -> "Kept on this phone. Only the admin key can tag songs on the server."
        CacheServerProvider.LanguageTag.FAILED -> "Kept on this phone. The server could not be reached."
    }
}

/** A whole number that can be typed as well as slid to: its value, unit, allowed range, and where a new one goes. */
private class TypedEntry(val current: Int, val unit: String, val range: IntRange, val onEnter: (Int) -> Unit)

/**
 * The value of a [SliderRow], boxed like the other text fields to show it can be tapped, and a
 * number field once it is. Each valid number takes effect as it is typed; one outside the range
 * is not accepted.
 */
@Composable
private fun TypedValue(entry: TypedEntry, display: String, accent: Color) {
    var editing by remember { mutableStateOf(false) }
    val box = Modifier
        .clip(RoundedCornerShape(8.dp))
        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
    if (!editing) {
        Text(
            display,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            modifier = box.clickable { editing = true }.padding(horizontal = 8.dp, vertical = 3.dp),
        )
        return
    }

    val start = entry.current.toString()
    var text by remember { mutableStateOf(TextFieldValue(start, selection = TextRange(0, start.length))) }
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    fun accept(new: TextFieldValue) {
        val number = new.text.toIntOrNull()
        if (!new.text.matches(TYPED_NUMBER) || (number != null && number !in entry.range)) return
        text = new
        number?.let(entry.onEnter)
    }
    Row(box.padding(horizontal = 8.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        // Compose cannot ask for a signed number pad, and not every keyboard's has a minus key.
        if (entry.range.first < 0) {
            Text(
                "±",
                color = accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clickable {
                        val flipped = if (text.text.startsWith("-")) text.text.drop(1) else "-" + text.text
                        accept(TextFieldValue(flipped, selection = TextRange(flipped.length)))
                    }
                    .padding(end = 6.dp),
            )
        }
        BasicTextField(
            value = text,
            onValueChange = ::accept,
            textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp, textAlign = TextAlign.End),
            cursorBrush = SolidColor(accent),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            modifier = Modifier
                .width(48.dp)
                .focusRequester(focus)
                .onFocusChanged {
                    if (focused && !it.isFocused) editing = false
                    focused = it.isFocused
                },
        )
        Text(entry.unit, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}

/** An optional sign and digits, so a half-typed number such as "-" is allowed on the way. */
private val TYPED_NUMBER = Regex("-?\\d{0,6}")

/** One line of a test's results: what was asked, and what it said. */
@Composable
private fun ProbeRow(name: String, outcome: String, working: Boolean) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
        Text(
            name,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.width(112.dp),
        )
        Text(
            outcome,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (working) 0.7f else 0.55f),
            fontSize = 12.sp,
            modifier = Modifier.weight(1f),
        )
    }
}

/** A setting with more to choose from than fits on the page, chosen from a menu. */
@Composable
private fun <T> MenuRow(label: String, options: List<Pair<T, String>>, selected: T, accent: Color, onSelect: (T) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier
            .toCardEdges()
            .fillMaxWidth()
            .searchTarget(label, accent)
            .clickable { open = true }
            .heightIn(min = 56.dp)
            .padding(horizontal = CARD_INSET, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Box {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(options.firstOrNull { it.first == selected }?.second.orEmpty(), color = scheme.primary, fontSize = 15.sp)
                Icon(AppIcons.ChevronRight, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(22.dp).rotate(90f))
            }
            InsetMenu(open, onDismiss = { open = false }) {
                for ((value, name) in options) {
                    val chosen = value == selected
                    DropdownMenuItem(
                        text = { Text(name, color = if (chosen) scheme.primary else scheme.onSurface, fontSize = 15.sp) },
                        trailingIcon = if (chosen) {
                            { Icon(AppIcons.Check, contentDescription = "Chosen", tint = scheme.primary, modifier = Modifier.size(20.dp)) }
                        } else {
                            null
                        },
                        onClick = {
                            open = false
                            onSelect(value)
                        },
                    )
                }
            }
        }
    }
}

/** A labelled row of choices — the settings equivalent of a radio group. */
@Composable
private fun <T> ChipGroup(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    accent: Color,
    perRow: Int = 3,
    onSelect: (T) -> Unit,
) {
    Column(Modifier.fillMaxWidth().searchTarget(label, accent).padding(top = 8.dp, bottom = 4.dp)) {
        Text(
            label,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 15.sp,
            modifier = Modifier.padding(bottom = 6.dp),
        )
        // Two options were being squeezed into two thirds of the row and padded with a
        // spacer, which is what cut "Right / bottom" and "Only the cache server" in half.
        // A group narrower than a full row gets the whole row instead.
        val columns = minOf(perRow, options.size).coerceAtLeast(1)
        options.chunked(columns).forEach { row ->
            Row(
                Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(bottom = 4.dp).selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                row.forEach { (value, text) ->
                    ChoiceChip(
                        text = text,
                        selected = value == selected,
                        onClick = { onSelect(value) },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun ChoiceChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    // Round when chosen, square-shouldered when not, so which one is chosen does not rest on colour alone.
    val corner by animateDpAsState(if (selected) 20.dp else 10.dp, label = "choiceCorner")
    val fill by animateColorAsState(if (selected) scheme.primary else scheme.surfaceContainerHighest, label = "choiceFill")
    // The highlight a remote leaves is a white wash, which takes the dark words on a chosen one with it.
    val television = LocalTelevision.current
    val interaction = remember { MutableInteractionSource() }
    val outlined = television && remoteIsOn(interaction)
    Box(
        modifier
            .clip(RoundedCornerShape(corner))
            .background(fill)
            .then(if (outlined) Modifier.border(3.dp, Color.White, RoundedCornerShape(corner)) else Modifier)
            .selectable(
                selected,
                interactionSource = interaction,
                indication = if (television) null else LocalIndication.current,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .heightIn(min = 40.dp)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (selected) scheme.onPrimary else scheme.onSurface,
            fontSize = 12.sp,
            letterSpacing = 0.sp,
            fontWeight = FontWeight.Medium,
            // Two lines, wrapped and centred, rather than one silently cut off. A label
            // that does not fit should get taller, not shorter — a chip reading "From the"
            // says nothing about what it does.
            maxLines = 2,
            textAlign = TextAlign.Center,
            lineHeight = 15.sp,
        )
    }
}

@Composable
private fun StepButton(label: String, onClick: () -> Unit) {
    FilledTonalButton(onClick) { Text(label, fontSize = 13.sp) }
}

@Composable
private fun ProviderRow(
    title: String,
    subtitle: String,
    warn: Boolean,
    enabled: Boolean,
    /** True while this row is the one being dragged. */
    raised: Boolean,
    /** Attached to the grab handle; hold it to drag the row. */
    handle: Modifier,
    accent: Color,
    onToggle: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().searchTarget(title, accent).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left of the name rather than right of the switch: a handle is for the whole row, and
        // putting it where the row starts keeps every one of them on the same vertical line
        // however long the description underneath runs.
        Box(
            handle.size(38.dp).clip(CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                AppIcons.DragHandle,
                contentDescription = "Reorder $title",
                tint = Color.White.copy(alpha = if (raised) 0.9f else 0.35f),
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.width(4.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp)
            if (subtitle.isNotEmpty()) {
                Text(
                    subtitle,
                    color = if (warn && enabled) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    fontSize = 12.sp,
                )
            }
        }
        Spacer(Modifier.width(16.dp))
        Switch(
            checked = enabled,
            onCheckedChange = onToggle,
        )
    }
}

/**
 * Settings to a file and back again.
 *
 * What goes in the file is asked once saving one is pressed, because the interesting decision is only
 * ever one question: do the tokens come too? Settings go out as readable JSON, which is what makes a new phone a restore rather than
 * an evening of tapping. Credentials do not, unless asked for and given a passphrase — they are live
 * keys to somebody's own accounts, and the app keeps them out of Android's backup for that reason;
 * writing them into a plain file in Downloads for the convenience of one restore would undo it.
 *
 * The file is chosen through the system picker, so this needs no storage permission and the user
 * decides where it lands.
 */
@Composable
private fun SettingsBackupRows(container: AppContainer, accent: Color) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = container.settings

    var includeTokens by remember { mutableStateOf(false) }
    var includeLyrics by remember { mutableStateOf(false) }
    var protectTokens by remember { mutableStateOf(true) }
    var passphrase by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    /** Held only between picking a file and being told the passphrase for it. */
    var pending by remember { mutableStateOf<String?>(null) }
    var opening by remember { mutableStateOf("") }

    fun finish(message: String) {
        status = message
        busy = false
    }

    val save = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        // Read once, for the file and for what is said about it: the switches stay live while it is
        // written, and a file of bare tokens must not be reported as encrypted.
        val withTokens = includeTokens
        val withLyrics = includeLyrics
        val key = passphrase.takeIf { withTokens && protectTokens }
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val carried = if (withLyrics) container.exportableLyrics() else emptyMap()
                    val text = SettingsBackup.write(
                        settings = store.exportableSettings(),
                        credentials = if (withTokens) store.exportableCredentials() else emptyMap(),
                        passphrase = key,
                        lyrics = carried,
                        plainCredentials = withTokens && key == null,
                    )
                    context.contentResolver.openOutputStream(uri)?.use {
                        it.write(text.toByteArray())
                    } ?: error("could not write there")
                    text.length to carried.size
                }
            }
            finish(
                result.fold(
                    onSuccess = { (size, songs) ->
                        val tokens = when {
                            !withTokens -> ", no tokens"
                            key != null -> ", tokens encrypted"
                            else -> ", TOKENS IN THE CLEAR"
                        }
                        val words = if (withLyrics) ", $songs songs' lyrics" else ""
                        "Saved — ${size / 1024 + 1} KB$tokens$words."
                    },
                    onFailure = { "Could not save: ${it.message ?: "unknown error"}" },
                ),
            )
        }
    }

    fun applyRestore(text: String, key: String?) {
        busy = true
        scope.launch {
            val outcome = withContext(Dispatchers.IO) { SettingsBackup.read(text, key) }
            when (outcome) {
                is SettingsBackup.Restore.Ready -> {
                    pending = null
                    finish(container.restore(outcome))
                }
                SettingsBackup.Restore.NeedsPassphrase -> {
                    pending = text
                    finish("That file holds tokens. Type its passphrase, then Restore again.")
                }
                SettingsBackup.Restore.WrongPassphrase ->
                    finish("That passphrase does not open the tokens in that file.")
                SettingsBackup.Restore.NotABackup ->
                    finish("That is not a Melisma settings file.")
            }
        }
    }

    fun restoreFrom(source: () -> java.io.InputStream?) {
        busy = true
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching { source()?.use { it.readBytes().decodeToString() } }.getOrNull()
            }
            if (text == null) {
                finish("Could not read that file.")
            } else {
                applyRestore(text, opening.takeIf { it.isNotBlank() })
            }
        }
    }

    val open = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) restoreFrom { context.contentResolver.openInputStream(uri) }
    }

    val television = LocalTelevision.current
    var transferring by remember { mutableStateOf(false) }
    if (television) {
        ActionRow(
            title = "Receive from your phone",
            subtitle = "Scan a code with Melisma there, and its settings and tokens come here",
            accent = accent,
            onClick = { transferring = true },
        )
    } else {
        ActionRow(
            title = "Send to a TV",
            subtitle = "Your settings and tokens, to Melisma on a TV in the same home",
            accent = accent,
            onClick = { transferring = true },
        )
    }
    if (transferring) {
        if (television) ReceiveDialog(container) { transferring = false }
        else SendDialog(container) { transferring = false }
    }

    var choosing by remember { mutableStateOf(false) }
    ActionRow(
        title = "Back up settings to a file",
        subtitle = if (busy) "Working…" else "Choose what goes in it, and where it goes",
        accent = accent,
        onClick = { if (!busy) choosing = true },
    )
    if (choosing) {
        OptionsSheet("Back up settings", onDismiss = { choosing = false }) {
            SettingsCard {
                ToggleRow(
                    title = "Include the saved lyrics",
                    subtitle = "So a reinstall keeps what you have offline",
                    checked = includeLyrics,
                    accent = accent,
                    onCheckedChange = { includeLyrics = it },
                )
                Help(
                    "The words already on this phone travel with the file, so a new phone or a reinstall has " +
                        "them without looking every song up again. It makes the file much bigger — tens of " +
                        "kilobytes a song — so the songs you have played most recently go in first, up to " +
                        "25 MB of them. A file bigger than that could not be written or read back on a phone " +
                        "with an ordinary amount of memory.\n\nWords from Spicy Lyrics are never included: " +
                        "they are lent for twenty-eight days, not given, and a file in your Downloads folder " +
                        "would outlive that.",
                )

                ToggleRow(
                    title = "Include your tokens",
                    subtitle = "Encrypted under a passphrase you choose",
                    checked = includeTokens,
                    accent = accent,
                    onCheckedChange = { includeTokens = it },
                )
                Help(
                    "Off, the file holds settings only and is plain readable JSON — safe to keep anywhere, and " +
                        "it restores with no passphrase.\n\nOn, your Spotify, Apple, Spicy Lyrics and NetEase " +
                        "credentials go in as well, encrypted with AES-256 under a key stretched from your " +
                        "passphrase. They are otherwise deliberately kept out of Android's own backup, which is " +
                        "a promise this would break if it wrote them in the clear. Lose the passphrase and that " +
                        "half of the file is gone — there is no way back into it, by design.",
                )

                if (includeTokens) {
                    ToggleRow(
                        title = "Protect them with a passphrase",
                        subtitle = if (protectTokens) "Recommended" else "They will be readable by anything",
                        checked = protectTokens,
                        accent = accent,
                        onCheckedChange = { protectTokens = it },
                    )
                    if (!protectTokens) {
                        Hint(
                            "The file will hold your Spotify, Apple, Spicy Lyrics and NetEase credentials in " +
                                "plain text. Anything that can read the folder can use them — and a folder " +
                                "like Downloads is often synced or shared without thinking about it. Restoring " +
                                "needs nothing, which is the whole appeal; keep the file somewhere you would " +
                                "keep a password.",
                        )
                    }
                }

                if (includeTokens && protectTokens) {
                    SecretField(
                        label = "Passphrase",
                        help = "At least $MIN_PASSPHRASE characters. Restoring the tokens needs it, and nothing else opens them.",
                        value = passphrase,
                        accent = accent,
                        onChange = { passphrase = it },
                    )
                    Spacer(Modifier.height(12.dp))
                }
            }
            Button(
                onClick = {
                    choosing = false
                    status = null
                    save.launchOrSay(context, "melisma-settings-${today()}.json")
                },
                enabled = !includeTokens || !protectTokens || passphrase.length >= MIN_PASSPHRASE,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) {
                Text("Choose where to save it")
            }
        }
    }

    if (pending != null) {
        SecretField(
            label = "Passphrase",
            help = "The one that file was made with.",
            value = opening,
            accent = accent,
            onChange = { opening = it },
        )
    }
    ActionRow(
        title = if (pending != null) "Restore (with that passphrase)" else "Restore from a file",
        subtitle = "Anything the file does not mention is left as it is",
        accent = accent,
        onClick = {
            if (busy) return@ActionRow
            status = null
            val held = pending
            if (held != null) {
                applyRestore(held, opening.takeIf { it.isNotBlank() })
            } else {
                // Many providers hand JSON back as octet-stream, so a strict filter hides the very
                // file the user is looking for.
                open.launchOrSay(context, arrayOf("application/json", "text/plain", "*/*"))
            }
        },
    )

    // Android TV has no file picker, and Fire TV's cannot be steered past its first screen with a
    // remote, so a television also offers whatever has been put in the app's own folder.
    if (LocalTelevision.current) {
        // Looked for again and again: the file arrives from a computer, with this open.
        val sent by produceState(emptyList<java.io.File>()) {
            while (true) {
                value = withContext(Dispatchers.IO) { sentBackups(context.getExternalFilesDir(null)) }
                delay(2_000)
            }
        }
        for (file in sent) {
            ActionRow(
                title = file.name,
                subtitle = "Restore this one",
                accent = accent,
                onClick = {
                    if (busy) return@ActionRow
                    status = null
                    pending = null
                    restoreFrom { file.inputStream() }
                },
            )
        }
    }

    status?.let { Hint(it) }
}

/** What there is to decide before doing something, asked once it is asked for. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OptionsSheet(title: String, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        dragHandle = null,
    ) {
        SheetHandle()
        Column(
            Modifier
                .fillMaxWidth()
                .imePadding()
                .nestedScroll(SheetStaysPut)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                .navigationBarsPadding(),
        ) {
            Text(title, fontSize = 24.sp, modifier = Modifier.padding(bottom = 16.dp))
            content()
        }
    }
}

/**
 * The copy that takes itself, into a folder of the user's choosing.
 *
 * Separate from the rows above because nothing here is a one-off action: these are settings that
 * decide what happens the next time the app is opened and a day has passed.
 */
@Composable
private fun AutoBackupRows(container: AppContainer, accent: Color) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = container.settings
    val settings by store.settings.collectAsStateWithLifecycle()

    var status by remember { mutableStateOf<String?>(null) }
    var passphrase by remember { mutableStateOf("") }
    var remembered by remember { mutableStateOf(store.backupPassphraseRemembered) }

    /** Whether plain tokens were approved for the folder in use now, rather than some earlier one. */
    val plainHere = settings.backupPlainFolder != null &&
        settings.backupPlainFolder == settings.backupFolder

    val pick = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        status = if (container.chooseBackupFolder(uri)) {
            val rest = if (settings.backupLyrics || settings.backupTokens) {
                ""
            } else {
                " Lyrics and tokens are left out unless you switch them on below."
            }
            "A copy of your settings is being written there, and one a day from now on.$rest"
        } else {
            "That folder would not give lasting access, so nothing was changed. " +
                "Try one on this device rather than in a cloud app."
        }
    }

    ActionRow(
        title = if (settings.backupFolder == null) "Keep a daily copy in a folder" else "Change the folder",
        subtitle = when {
            settings.backupFolder == null -> "Off — nothing is written anywhere"
            settings.backupAtMs == 0L -> "Nothing written there yet"
            else -> "Last copy " + android.text.format.DateUtils.getRelativeTimeSpanString(
                settings.backupAtMs,
                System.currentTimeMillis(),
                android.text.format.DateUtils.MINUTE_IN_MILLIS,
            )
        },
        accent = accent,
        onClick = { pick.launchOrSay(context, null) },
    )
    Help(
        "A backup nobody remembers to take is not a backup. Pick a folder — one your phone already " +
            "syncs is ideal — and the app writes one there when it is opened and a day has gone by. " +
            "Not a scheduled job: a daily alarm would wake the phone for an app you are not using, " +
            "so a month without opening Melisma means a month-old copy.",
    )

    if (settings.backupLeftovers.isNotEmpty()) {
        Hint(
            "Could not delete " + settings.backupLeftovers.joinToString() + ", which was not meant to " +
                "be kept and may hold your tokens. Delete it yourself; the app also tries again each " +
                "time you open it.",
        )
        ActionRow(
            title = "I have deleted it",
            subtitle = "Stops the app trying, and this message",
            accent = accent,
            onClick = { store.forgetBackupLeftovers() },
        )
    }

    if (settings.backupFolder != null) {
        settings.backupFailure?.let {
            Hint("The last copy could not be written: $it. It is tried again each time you open the app.")
        }

        ToggleRow(
            title = "Include the saved lyrics in it",
            subtitle = "Bigger file, but a reinstall keeps what you have offline",
            checked = settings.backupLyrics,
            accent = accent,
            onCheckedChange = { store.setBackupLyrics(it) },
        )

        ToggleRow(
            title = "Include your tokens in it",
            subtitle = when {
                !settings.backupTokens -> "Off — they are left out"
                plainHere -> "In the clear"
                remembered -> "Encrypted with the passphrase you saved"
                else -> "Needs a saved passphrase, or they are left out"
            },
            checked = settings.backupTokens,
            accent = accent,
            onCheckedChange = { store.setBackupTokens(it) },
        )

        if (settings.backupTokens) {
            ToggleRow(
                title = "Protect them with a saved passphrase",
                subtitle = if (plainHere) {
                    "Off — readable by anything that can read the folder"
                } else {
                    "Recommended"
                },
                checked = !plainHere,
                accent = accent,
                onCheckedChange = { store.setBackupTokensPlain(!it) },
            )

            if (plainHere) {
                Hint(
                    "Every copy will hold your credentials in plain text, in a folder that may well " +
                        "be synced somewhere. Nothing is needed to restore one, which is the appeal; " +
                        "treat the folder as you would a file of passwords.",
                )
            } else {
                Help(
                    "The passphrase still protects the file and is still the only thing that opens " +
                        "it on another phone — this just saves a copy on this one, wrapped by a key " +
                        "in the phone's keystore, so a backup can be written while you are not " +
                        "there. It adds little: the tokens are already in this app's private " +
                        "storage, so whatever could read the saved passphrase could read them " +
                        "anyway.\n\nRemember it yourself as well. The phone's copy does not " +
                        "survive the uninstall you would be restoring from.",
                )
                SecretField(
                    label = "Passphrase for the daily copy",
                    help = "At least $MIN_PASSPHRASE characters. " +
                        if (remembered) "One is saved; this would replace it." else "Used for every automatic copy.",
                    value = passphrase,
                    accent = accent,
                    onChange = { passphrase = it },
                )
                ActionRow(
                    title = if (passphrase.length >= MIN_PASSPHRASE) "Save this passphrase" else "Saved passphrase",
                    subtitle = when {
                        passphrase.length >= MIN_PASSPHRASE -> "Kept on this phone, wrapped by its keystore"
                        remembered -> "One is saved — tap to forget it"
                        else -> "None saved, so the tokens are left out"
                    },
                    accent = accent,
                    onClick = {
                        when {
                            passphrase.length >= MIN_PASSPHRASE -> {
                                val saved = store.rememberBackupPassphrase(passphrase)
                                remembered = store.backupPassphraseRemembered
                                if (saved) passphrase = ""
                                status = when {
                                    saved -> "Saved. Automatic copies will encrypt the tokens with it."
                                    remembered -> "This phone would not keep it, so the one saved before is still used."
                                    else -> "This phone would not keep it. The tokens will be left out."
                                }
                            }
                            remembered -> {
                                store.forgetBackupPassphrase()
                                remembered = false
                                status = "Forgotten. The tokens will be left out of automatic copies."
                            }
                        }
                    },
                )
            }
        }

        ChipGroup(
            label = "Copies to keep",
            options = listOf(1, 3, 5, 10).map { it to it.toString() },
            selected = settings.backupKeep,
            accent = accent,
            onSelect = { store.setBackupKeep(it) },
        )
        Help(
            "Only copies this install wrote to this folder are counted or deleted. Ones from before " +
                "a reinstall, or from another phone, are left alone.",
        )

        ActionRow(
            title = "Write one now",
            subtitle = "Without waiting for the day to pass",
            accent = accent,
            onClick = {
                scope.launch {
                    status = when (val outcome = container.backUpIfDue(force = true)) {
                        is AutoBackup.Outcome.Wrote -> {
                            val removed = if (outcome.removed == 0) "" else ", ${outcome.removed} older deleted"
                            val tokens = when (outcome.tokens) {
                                AutoBackup.Tokens.NOT_ASKED_FOR -> ""
                                AutoBackup.Tokens.LEFT_OUT -> ", tokens left out"
                                AutoBackup.Tokens.ENCRYPTED -> ", tokens encrypted"
                                AutoBackup.Tokens.PLAIN -> ", TOKENS IN THE CLEAR"
                            }
                            "Wrote ${outcome.name}$removed$tokens."
                        }
                        is AutoBackup.Outcome.Failed -> "Could not: ${outcome.reason}."
                        AutoBackup.Outcome.NoFolder -> "Pick a folder first."
                        AutoBackup.Outcome.NotDue -> "Already written today."
                    }
                }
            },
        )

        ActionRow(
            title = "Stop keeping copies",
            subtitle = "The files already written are left where they are",
            accent = accent,
            onClick = {
                container.chooseBackupFolder(null)
                status = "Stopped. Nothing further will be written."
            },
        )
    }

    status?.let { Hint(it) }
}

/** Long enough that stretching the key is worth doing at all. */
private const val MIN_PASSPHRASE = 8

private fun today(): String {
    val now = java.util.Calendar.getInstance()
    return "%04d-%02d-%02d".format(
        now.get(java.util.Calendar.YEAR),
        now.get(java.util.Calendar.MONTH) + 1,
        now.get(java.util.Calendar.DAY_OF_MONTH),
    )
}

/** A single-line text field for a token, cookie or endpoint. */
@Composable
private fun SecretField(
    label: String,
    help: String,
    value: String,
    accent: Color,
    onChange: (String) -> Unit,
    /** For a value the app produced rather than one the user types. Still selectable, to copy. */
    readOnly: Boolean = false,
) {
    var text by remember(value) { mutableStateOf(value) }
    Column(Modifier.fillMaxWidth().searchTarget(label, accent).padding(top = 10.dp)) {
        Text(label, fontSize = 15.sp)
        Text(
            text = help,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            modifier = Modifier.padding(vertical = 6.dp),
        )
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .padding(horizontal = 12.dp, vertical = 12.dp),
        ) {
            BasicTextField(
                value = text,
                onValueChange = {
                    text = it.trim()
                    onChange(text)
                },
                textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp),
                cursorBrush = SolidColor(accent),
                singleLine = true,
                readOnly = readOnly,
                modifier = Modifier.fillMaxWidth(),
            )
            if (text.isEmpty()) {
                Text("Not set", color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f), fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun ActionRow(
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .toCardEdges()
            .fillMaxWidth()
            .searchTarget(title, accent)
            .clickable(onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = CARD_INSET, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = MaterialTheme.colorScheme.primary, fontSize = 15.sp)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        }
    }
}

/** Most televisions have no file picker, and launching one that is not there throws. */
private fun <I> ActivityResultLauncher<I>.launchOrSay(context: android.content.Context, input: I) {
    try {
        launch(input)
    } catch (_: android.content.ActivityNotFoundException) {
        Toast.makeText(context, "This device has no file picker", Toast.LENGTH_LONG).show()
    }
}
