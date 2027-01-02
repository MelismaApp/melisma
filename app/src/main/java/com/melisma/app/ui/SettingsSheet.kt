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
import com.melisma.app.ui.components.SheetHeader
import com.melisma.app.ui.components.takesDrags
import com.melisma.app.ui.components.leaveOnUpAndDown
import com.melisma.app.settings.TranslationSource
import com.melisma.app.settings.CacheServerMode
import com.melisma.app.settings.ExtrasServerMode
import com.melisma.app.lyrics.LyricsRepository
import com.melisma.app.lyrics.HokkienDictionary
import com.melisma.app.lyrics.LyricsState
import com.melisma.app.lyrics.provider.CacheServerProvider
import com.melisma.app.settings.CantoneseSpelling
import com.melisma.app.settings.ChineseReading
import com.melisma.app.settings.HokkienSpelling
import com.melisma.app.ui.components.remoteIsOn
import com.melisma.app.ui.components.toCardEdges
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
import com.melisma.app.media.UP_NEXT_KEPT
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
        "Your own server. First by default, since it answers without asking anyone else.",
        needs = "Needs a URL under Developer",
    ),
    "spicylyrics" to ProviderInfo(
        "Spicy Lyrics",
        "Hand-made community syncs, then Apple Music's and Spotify's lyrics. Credits whoever made each sync.",
        needs = "Needs your own free client key, from Melisma's page in the Spicy Lyrics catalog",
    ),
    "applemusic" to ProviderInfo(
        "Apple Music",
        "Word-by-word, with official romanizations and translations.",
        needs = "Needs a developer token and a music user token below",
    ),
    "lrcred" to ProviderInfo(
        "lrc.red",
        "Apple Music's word-by-word lyrics, romanizations and translations, with no account.",
    ),
    "amll" to ProviderInfo(
        "AMLL TTML Database",
        "Hand-timed, word-by-word, with readings and translations. Public domain, no account.",
    ),
    "spotify" to ProviderInfo(
        "Spotify",
        "The lyrics the Spotify app shows, matched to the exact track.",
        needs = "Unavailable — Spotify closed the endpoint this needed",
    ),
    "netease" to ProviderInfo(
        "NetEase Cloud Music",
        "Word-by-word, with hand-checked romanization and translation. Best for Japanese, Korean and Chinese.",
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
        sheetGesturesEnabled = sheetState.takesDrags,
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
                            row = (entry.within ?: entry.title).takeUnless { entry.isSection },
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
                subtitle = "Layout, controls, artwork",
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
                Hint("Changes the lyrics style and background together.")

                ChipGroup(
                    label = "Layout",
                    options = ViewMode.entries.map { it to it.label },
                    selected = settings.viewMode,
                    accent = accent,
                    onSelect = { store.setViewMode(it) },
                )
                Hint("Cinema shows the album art beside the lyrics, or above them when upright.")

                if (settings.viewMode == ViewMode.CINEMA) {
                    ChipGroup(
                        label = "Artwork side",
                        options = MediaPanelSide.entries.map { it to it.label },
                        selected = settings.mediaPanelSide,
                        accent = accent,
                        onSelect = { store.setMediaPanelSide(it) },
                    )
                }

                ChipGroup(
                    label = "Controls position",
                    options = ControlsPosition.entries.map {
                        it to if (it == ControlsPosition.TOP) "Top" else "Bottom"
                    },
                    selected = settings.controlsPosition,
                    accent = accent,
                    onSelect = { store.setControlsPosition(it) },
                )

                var choosingButtons by remember { mutableStateOf(false) }
                ActionRow(
                    title = "Customize bar buttons",
                    subtitle = "Choose what shows above the lyrics",
                    accent = accent,
                    onClick = { choosingButtons = true },
                )
                if (choosingButtons) {
                    BarButtonsSheet(settings.barButtons, television, store::setBarButton) { choosingButtons = false }
                }

                ToggleRow(
                    title = "Show next song",
                    subtitle = "Near the end of a song, or when you tap its title",
                    checked = settings.showUpNext,
                    accent = accent,
                    onCheckedChange = { store.setShowUpNext(it) },
                )
                Help("Only for players that share their queue with Android, such as Spotify.")

                if (!television) {
                    ToggleRow(
                        title = "Volume slider",
                        subtitle = "Changes this device's volume",
                        checked = settings.showVolumeSlider,
                        accent = accent,
                        onCheckedChange = { store.setShowVolumeSlider(it) },
                    )
                    Help(
                        "The same volume as the hardware keys, not the player's own.",
                    )
                }

                ChipGroup(
                    label = "Find higher-quality covers",
                    options = ArtworkSource.entries.map { it to it.label },
                    selected = settings.artworkSource,
                    accent = accent,
                    onSelect = { store.setArtworkSource(it) },
                )
                Help(
                    "Players often share only a small cover. iTunes is fast, up to 1000 px. The Cover Art Archive is slower but has releases Apple does not. Used only when the player's cover is too small and the match is a good one.",
                )

                ToggleRow(
                    title = "Artist image and full-size cover",
                    subtitle = "From Spotify with a token, otherwise Apple Music",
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
                    subtitle = "Smaller text and spacing, for split screen",
                    checked = settings.compactMode,
                    accent = accent,
                    onCheckedChange = { store.setCompactMode(it) },
                )
                Help(
                    "The floating window uses this by itself.",
                )
            }

            Section(
                title = "Popup lyrics",
                subtitle = "Lyrics in a floating window",
                open = openSection == "popup",
                accent = accent,
                onToggle = { openSection = if (openSection == "popup") null else "popup" },
            ) {

                ToggleRow(
                    title = "Popup lyrics",
                    subtitle = "Keep the lyrics on screen over other apps",
                    checked = settings.popupLyricsEnabled,
                    accent = accent,
                    onCheckedChange = { store.setPopupLyricsEnabled(it) },
                )

                if (settings.popupLyricsEnabled) {
                    ToggleRow(
                        title = "Open automatically",
                        subtitle = "When you leave the app",
                        checked = settings.popupAutoEnter,
                        accent = accent,
                        onCheckedChange = { store.setPopupAutoEnter(it) },
                    )
                    ChipGroup(
                        label = "Shape",
                        options = PopupShape.entries.map { it to it.label },
                        selected = settings.popupShape,
                        accent = accent,
                        onSelect = { store.setPopupShape(it) },
                    )
                    ToggleRow(
                        title = "Show the cover",
                        subtitle = "Only in Cinema view",
                        checked = settings.popupShowArtwork,
                        accent = accent,
                        onCheckedChange = { store.setPopupShowArtwork(it) },
                    )
                    Help(
                        "Its background stays still to save battery. Change that under Battery.",
                    )
                }
            }

            Section(
                title = "Android Auto",
                subtitle = "Lyrics on your car screen",
                open = openSection == "car",
                accent = accent,
                onToggle = { openSection = if (openSection == "car") null else "car" },
            ) {
                Hint("The car uses your look, text and timing settings, plus its own text size and sync offset. Its buttons switch romanization and translation, and shift the lyrics for the car only.")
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
                Hint("Relative to Text size under Lyrics display.")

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
                    "Added to the offset under Timing. Go negative if the highlight reaches a word before you hear it. The buttons on the car screen change this too.\n\nEach car keeps its own offset. Cars that do not give Android Auto a make and model share one.",
                )

                ToggleRow(
                    title = "Plain text in the car",
                    subtitle = "Two lines instead of moving lyrics",
                    checked = settings.carSimpleScreen,
                    accent = accent,
                    onCheckedChange = { store.setCarSimpleScreen(it) },
                )
                Help(
                    "For less movement while driving. Cars that cannot show the moving lyrics always get this.",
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
                    subtitle = "Blur the lines not being sung",
                    checked = settings.lineBlur,
                    accent = accent,
                    onCheckedChange = { store.setLineBlur(it) },
                )
                Help(
                    "Turn this off if the text looks wrong on your device.",
                )

                ToggleRow(
                    title = "Simple mode",
                    subtitle = "Less contrast, no letter-by-letter effects",
                    checked = settings.simpleMode,
                    accent = accent,
                    onCheckedChange = { store.setSimpleMode(it) },
                )
                Help(
                    "Calmer, and uses less battery.",
                )

                ToggleRow(
                    title = "Minimal mode",
                    subtitle = "Sung lines disappear instead of dimming",
                    checked = settings.minimalMode,
                    accent = accent,
                    onCheckedChange = { store.setMinimalMode(it) },
                )
                Help(
                    "Good for following along, less so for reading ahead or back.",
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
                    "Calculate is always exact, but only as smooth as the player's reporting. Animate is smoother, but can drift briefly after a seek.",
                )
                }

                if (!television) {
                    ToggleRow(
                        title = "Highlight on hold",
                        subtitle = "Holding a line also copies it",
                        checked = settings.lineTapHighlight,
                        accent = accent,
                        onCheckedChange = { store.setLineTapHighlight(it) },
                    )
                }

                ToggleRow(
                    title = "Duet indent",
                    subtitle = "Give each singer their own side",
                    checked = settings.duetLinePadding,
                    accent = accent,
                    onCheckedChange = { store.setDuetLinePadding(it) },
                )
                Help(
                    "Only for songs whose lyrics mark two voices.",
                )

                ToggleRow(
                    title = "Show credits",
                    subtitle = "Songwriters and source after the last line",
                    checked = settings.showCredits,
                    accent = accent,
                    onCheckedChange = { store.setShowCredits(it) },
                )
            }

            Section(
                title = "Background",
                subtitle = "What shows behind the lyrics",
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
                    Hint("The artist background needs a Spotify token. Without one, the cover is used.")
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
                    "0 is nearly sharp. 67 leaves only the colours.",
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
                    Hint("Needs a Spotify token. Without one, the style above shows.")
                }
                AnimatedVisibility(visible = settings.canvasMode != CanvasMode.OFF) {
                    Column(Modifier.fillMaxWidth()) {
                        ToggleRow(
                            title = "Still image on Data Saver",
                            subtitle = "Off skips Canvas on mobile data",
                            checked = settings.dataSaverStillCanvas,
                            accent = accent,
                            onCheckedChange = { store.setDataSaverStillCanvas(it) },
                        )
                        Help(
                            "A few dozen kilobytes a song instead of a few megabytes.",
                        )
                    }
                }
                Help(
                    "The looping video Spotify shows behind some songs. Songs without one show the style above, and nothing downloads while the app is off screen. Needs a Spotify token, or a cache server that has the Canvas. Blurred needs Android 12 or later.\n\nIn landscape, Full takes the cover's place in Cinema view, or sits in the middle of the lyrics view.\n\nIn the car only Blurred plays, so there is no video to watch while driving.",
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
                    "Go negative if the highlight reaches a word before you hear it, positive if it comes after. Bluetooth is usually 150 to 250 ms behind.\n\nTap the number to type an exact offset, or use Sync by tapping in the ⋯ menu.\n\nThe seek bar's times are not shifted.",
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
                        title = "Tap a line to play from it",
                        subtitle = "Needs a player that allows seeking",
                        checked = settings.tapLineToSeek,
                        accent = accent,
                        onCheckedChange = { store.setTapLineToSeek(it) },
                    )
                    Help(
                        "Only for lyrics with timings. Holding a line still copies it.",
                    )
                }

                SliderRow(
                    label = "Resume auto-scroll after",
                    value = settings.autoScrollResumeMs / 1000f,
                    range = 0.5f..6f,
                    display = "%.1fs".format(settings.autoScrollResumeMs / 1000f),
                    accent = accent,
                    onChange = { store.setAutoScrollResumeMs((it * 1000).toInt()) },
                )
            }

            Section(
                title = "Players to follow",
                subtitle = "Which apps count as music",
                open = openSection == "players",
                accent = accent,
                onToggle = { openSection = if (openSection == "players") null else "players" },
            ) {

                Hint("Videos, podcasts and browser tabs can look like music. Turn an app off to ignore it.")
                Help(
                    "An app turned off here also cannot keep the screen on, the background moving or Melisma running.",
                )

                val players = settings.seenPlayers.entries.sortedBy { it.value.lowercase() }
                if (players.isEmpty()) {
                    Hint("Play something and its app appears here.")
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
                        title = "Clear this list",
                        subtitle = "Apps come back when they next play",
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
                    "Replaces the lyrics with Latin letters, timed the same way. Japanese is read with a dictionary, because kanji have no fixed reading.",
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
                        title = "Show original characters",
                        subtitle = "Small, under the romanization",
                        checked = settings.showOriginalUnderRomanization,
                        accent = accent,
                        onCheckedChange = { store.setShowOriginalUnderRomanization(it) },
                    )
                    Help(
                        "Useful when a reading is wrong or could be several words. Adds a row to each line.",
                    )

                    ToggleRow(
                        title = "Recognise Hokkien and Cantonese",
                        subtitle = "Off reads every Chinese song as Mandarin",
                        checked = settings.detectHokkien,
                        accent = accent,
                        onCheckedChange = { store.setDetectHokkien(it) },
                    )
                    Hint("Wrong language for one song? Set it under This song → Read this song as.")
                    ChipGroup(
                        label = "Spell Hokkien in",
                        options = HokkienSpelling.entries.map { it to it.label },
                        selected = settings.hokkienSpelling,
                        accent = accent,
                        onSelect = { store.setHokkienSpelling(it) },
                    )
                    Help(
                        "Tâi-lô is the Ministry of Education's system, POJ the older church romanization. Hokkien is recognised by its words, so a song written only in characters Mandarin shares can be missed. Set those under This song.",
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
                        "Jyutping writes tones as numbers, Yale as marks. Only songs written in spoken Cantonese are recognised. Most are written in standard Chinese, so set those under This song.",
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
                        "Shows only while romanization is off."
                    } else {
                        "Small kana above the kanji. Japanese only."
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
                            "The translation that came with the lyrics, in whatever language that is."
                        TranslationSource.DEVICE ->
                            "Machine translation into the language you pick below. Downloads a model the first time."
                    },
                )
                Help(
                    "From the source is written by a person and needs no download, but you cannot choose the language. On this device uses ML Kit to translate into the language you pick, unless the source already has one in it. The lyrics never leave the phone.",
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
                        subtitle = "About 30 MB per language",
                        checked = settings.translationWifiOnly,
                        accent = accent,
                        onCheckedChange = { store.setTranslationWifiOnly(it) },
                    )
                    Help(
                        "Translating itself works offline.",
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
                Hint("All enabled sources are searched at once. Word-by-word lyrics win, and this order breaks ties. Hold and drag to reorder.")
                ToggleRow(
                    title = "Match the exact recording",
                    subtitle = "Uses MusicBrainz and Deezer",
                    checked = settings.identifyTracks,
                    accent = accent,
                    onCheckedChange = { store.setIdentifyTracks(it) },
                )
                Help(
                    "Finds the recording's ISRC so that sources can match it exactly. Each song is asked about once. Only the title, artist, length and Deezer id leave the phone.",
                )
                Help(
                    "Results are kept for up to 30 days, so each source is asked once per song.",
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
                    subtitle = "When the player shares its queue",
                    checked = settings.prefetchNextTrack,
                    accent = accent,
                    onCheckedChange = { store.setPrefetchNextTrack(it) },
                )
                if (settings.prefetchNextTrack) {
                    ToggleRow(
                        title = "Look up more of the queue",
                        subtitle = "The next $UP_NEXT_KEPT songs, not just one",
                        checked = settings.prefetchQueue,
                        accent = accent,
                        onCheckedChange = { store.setPrefetchQueue(it) },
                    )
                }
                Help(
                    "Lyrics are ready when the song changes, and stay available offline. Does nothing for players that do not share their queue.",
                )
            }

            Section(
                title = "Tokens and endpoints",
                subtitle = "Optional, stored on this device",
                open = openSection == "tokens",
                accent = accent,
                onToggle = { openSection = if (openSection == "tokens") null else "tokens" },
            ) {
                Hint("Sources without a token are skipped.")
                Help(
                    "These are your own credentials. They stay in this app's private storage and are sent only to the service they belong to.",
                )

                SecretField(
                    label = "Spotify sp_dc cookie",
                    help = "Lets Melisma renew your Spotify token by itself. Turn that on under Developer.",
                    value = settings.spDcCookie.orEmpty(),
                    accent = accent,
                    onChange = { store.updateSpDcCookie(it) },
                )

                SecretField(
                    label = "Apple Music developer token",
                    help = "Adds artist images and full-size covers. Lasts for months.\n\nOn music.apple.com, open developer tools → Network and copy the Authorization header from any request to amp-api.music.apple.com.\n\nWord-by-word lyrics also need the user token below.",
                    value = settings.appleDeveloperToken.orEmpty(),
                    accent = accent,
                    onChange = { store.updateAppleDeveloperToken(it) },
                )

                SecretField(
                    label = "Apple Music user token",
                    help = "The `media-user-token` cookie from music.apple.com, signed in. Needs a subscription.",
                    value = settings.appleMusicUserToken.orEmpty(),
                    accent = accent,
                    onChange = { store.updateAppleMusicUserToken(it) },
                )

                SecretField(
                    label = "Apple Music storefront",
                    help = "Two-letter country code, such as us, gb or jp.",
                    value = settings.appleStorefront,
                    accent = accent,
                    onChange = { store.updateAppleStorefront(it) },
                )

                SecretField(
                    label = "Spicy Lyrics client key",
                    help = "Open Melisma's page in the Spicy Lyrics catalog and press Add Melisma to my account. No developer account is needed. Paste the client key (sl_pk_). Never paste the secret key (sl_sk_); it is refused, because it must never be in an app.",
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
                    help = "The default is run by volunteers. If you use it heavily, run your own copy of amll-ttml-api.",
                    value = settings.amllBaseUrl,
                    accent = accent,
                    onChange = { store.updateAmllBaseUrl(it) },
                )

                SecretField(
                    label = "LRCLIB instance",
                    help = "Use your own mirror.",
                    value = settings.lrcLibBaseUrl,
                    accent = accent,
                    onChange = { store.updateLrcLibBaseUrl(it) },
                )

                SecretField(
                    label = "NetEase instance",
                    help = "Use your own NetEase API if the public one is blocked for you.",
                    value = settings.neteaseBaseUrl,
                    accent = accent,
                    onChange = { store.updateNeteaseBaseUrl(it) },
                )

                SecretField(
                    label = "NetEase cookie",
                    help = "Raises rate limits and unlocks some regional songs.",
                    value = settings.neteaseCookie.orEmpty(),
                    accent = accent,
                    onChange = { store.updateNeteaseCookie(it) },
                )
            }

            Section(
                title = "This song",
                subtitle = "Source, timing and language",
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
                    Hint("Using lyrics from a file. Remove them below to choose a source.")
                } else {
                    SourceRow(container = container, settings = settings, accent = accent)
                }
                TrackOffsetRow(container = container, settings = settings, accent = accent)
                ReadAsRow(container = container, settings = settings, accent = accent)

                ActionRow(
                    title = "Copy all the lyrics",
                    subtitle = "Copies the whole song",
                    accent = accent,
                    onClick = onCopyAll,
                )

                if (hasLocal) {
                    ActionRow(
                        title = "Remove the imported lyrics",
                        subtitle = "Go back to online lyrics",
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
                    subtitle = "Search every source again",
                    accent = accent,
                    onClick = { container.lyrics.retry() },
                )
            }

            Section(
                title = "Screensaver",
                subtitle = "Helps prevent burn-in",
                open = openSection == "dream",
                accent = accent,
                onToggle = { openSection = if (openSection == "dream") null else "dream" },
            ) {
                ActionRow(
                    title = "Start screensaver",
                    subtitle = "Press anything but volume to exit",
                    accent = accent,
                    onClick = onScreensaver,
                )
                ChipGroup(
                    label = "Start automatically after",
                    options = listOf(0 to "Never", 5 to "5 min", 10 to "10 min", 20 to "20 min", 30 to "30 min", 60 to "1 hour"),
                    selected = settings.screensaverAfterMinutes,
                    accent = accent,
                    onSelect = { store.setScreensaverAfterMinutes(it) },
                )
                Hint("Helps prevent burn-in. The lyrics and cover move slowly and swap sides with each song. Shows a clock when nothing is playing.")
                ActionRow(
                    title = "Use as system screensaver",
                    subtitle = "Pick Melisma lyrics in the system list",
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
                    "The system decides when it starts, and some players stop any screensaver. Fire TV and some other TVs only offer their own; the two settings above work on any of them.",
                )
            }

            Section(
                title = "Battery",
                subtitle = "Screen, background and battery saver",
                open = openSection == "battery",
                accent = accent,
                onToggle = { openSection = if (openSection == "battery") null else "battery" },
            ) {
                // Everything that trades a little of the app for charge lives here, wherever the
                // thing it affects is configured. Splitting them across the sections they belong to
                // — the screen under View, the window's background under Popup — meant nobody could
                // see what the app was costing them, or find the three switches that change it.

                ToggleRow(
                    title = "Keep the screen on while playing",
                    subtitle = "It turns off as usual when paused",
                    checked = settings.keepScreenOn,
                    accent = accent,
                    onCheckedChange = { store.setKeepScreenOn(it) },
                )
                Help(
                    "Apps turned off under Players to follow do not count as playing.",
                )

                ToggleRow(
                    title = "Still background in the floating window",
                    subtitle = "Uses less battery",
                    checked = settings.popupStillBackground,
                    accent = accent,
                    onCheckedChange = { store.setPopupStillBackground(it) },
                )
                Help(
                    "The moving background is the most expensive thing this app draws.",
                )

                Spacer(Modifier.height(6.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(10.dp))

                ChipGroup(
                    label = "Stop in the background after",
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
                    "Notification access keeps the app running and wakes it for every notification on the phone. When this timer runs out the app lets go, so Android can close it.\n\nIt cannot notice a new song until you open it again. Music that is already playing keeps it awake, unless its app is turned off under Players to follow.",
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
                    "These apply only while the phone's battery saver is on.",
                )

                // Each measure separately, because each one costs something different. Shown only
                // while they can do anything: three switches that are all no-ops explain nothing.
                AnimatedVisibility(visible = settings.followBatterySaver) {
                    Column(Modifier.fillMaxWidth()) {
                        ToggleRow(
                            title = "Still background",
                            subtitle = "Stops the moving cover",
                            checked = settings.saverStillBackground,
                            accent = accent,
                            onCheckedChange = { store.setSaverStillBackground(it) },
                        )
                        Help(
                            "The biggest saving here after the screen.",
                        )
                        AnimatedVisibility(visible = settings.saverStillBackground) {
                            Column(Modifier.fillMaxWidth()) {
                                ToggleRow(
                                    title = "Freeze the Living background",
                                    subtitle = "Off shows the cover instead",
                                    checked = settings.saverFreezeLiving,
                                    accent = accent,
                                    onCheckedChange = { store.setSaverFreezeLiving(it) },
                                )
                                Help(
                                    "Both use the same battery. Living (classic) always shows the cover, and the floating window always freezes.",
                                )
                                AnimatedVisibility(visible = settings.canvasMode != CanvasMode.OFF) {
                                    Column(Modifier.fillMaxWidth()) {
                                        ToggleRow(
                                            title = "Show Canvas as a still image",
                                            subtitle = "Off shows the background style",
                                            checked = settings.saverStillCanvas,
                                            accent = accent,
                                            onCheckedChange = { store.setSaverStillCanvas(it) },
                                        )
                                        Help(
                                            "A few dozen kilobytes a song.",
                                        )
                                    }
                                }
                            }
                        }
                        ToggleRow(
                            title = "Let the screen time out",
                            subtitle = "Even while music plays",
                            checked = settings.saverReleaseScreen,
                            accent = accent,
                            onCheckedChange = { store.setSaverReleaseScreen(it) },
                        )
                        Help(
                            "Saves the most, but the lyrics go dark in the middle of a song.",
                        )
                        ToggleRow(
                            title = "Don't look up the next track early",
                            subtitle = "Wait until it starts",
                            checked = settings.saverSkipPrefetch,
                            accent = accent,
                            onCheckedChange = { store.setSaverSkipPrefetch(it) },
                        )
                        Help(
                            "Saves one request a song. The lyrics may appear a moment after it starts.",
                        )
                    }
                }
            }

            Section(
                title = "Storage and backup",
                subtitle = "Saved lyrics, backup and restore",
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
                    title = if (cacheCleared) "Saved lyrics cleared" else "Clear saved lyrics",
                    subtitle = when {
                        cacheCleared -> "Songs are looked up again when they play"
                        cacheSize < 0 -> "Songs are looked up again when they play"
                        else -> "%.1f MB. Songs are looked up again when they play"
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
                    "Saved lyrics work offline. When the limit is reached, the songs played least recently go first. Spicy Lyrics' words are deleted on their own schedule, whatever you set here.",
                )

                Spacer(Modifier.height(6.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(10.dp))

                SettingsBackupRows(container = container, accent = accent)
            }

            Section(
                title = "Automatic backup",
                subtitle = if (settings.backupFolder == null) "Off" else "On, once a day",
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
                        subtitle = "Every few hours, when you open the app",
                        checked = settings.autoUpdateCheck,
                        accent = accent,
                        onCheckedChange = { store.setAutoUpdateCheck(it) },
                    )
                    Help(
                        "Asks GitHub for the newest version and downloads nothing until you say so. Android confirms each install and refuses one signed by anyone else.",
                    )
                    ToggleRow(
                        title = "Offer beta versions",
                        subtitle = "Get new features early, with more bugs",
                        checked = settings.preReleases,
                        accent = accent,
                        onCheckedChange = { on ->
                            store.setPreReleases(on)
                            // What was found under the other answer may not be what is wanted now.
                            scope.launch { updater.check(automatic = false) }
                        },
                    )
                    Help(
                        "If you turn this off, the beta you have stays until the finished version is out.",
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
                        Hint("Debug builds cannot be updated from here.")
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
                            "Without this, Play Protect asks about each update. Shizuku installs it without asking, the way a computer would. If Shizuku is not running, updates go through Android's installer.",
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
                    subtitle = "Kept on this device only",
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
                            subtitle = "For a bug report",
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
                    title = "Welcome guide",
                    subtitle = "Setup, sources and tokens",
                    accent = accent,
                    onClick = onShowWelcome,
                )

                ActionRow(
                    title = "Credits and licences",
                    subtitle = "Built on Spicy Lyrics",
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
                subtitle = "Sources, tokens and your own server",
                open = openSection == "developer",
                accent = accent,
                onToggle = { openSection = if (openSection == "developer") null else "developer" },
            ) {

                ToggleRow(
                    title = "Developer options",
                    subtitle = "Show advanced tools",
                    checked = settings.developerMode,
                    accent = accent,
                    onCheckedChange = { store.setDeveloperMode(it) },
                )
                Help(
                    "Nothing here is needed to use the app. While this is off, none of it is used, including a server address you saved.",
                )

                if (settings.developerMode) {
                    SecretField(
                        label = "Spotify web access token",
                        help = "Adds Spotify's lyrics, artist images, full-size covers and tempo. Lasts about an hour.\n\nSign in at open.spotify.com, open developer tools → Network and play something. Click any request to spclient.wg.spotify.com, copy its Authorization header and paste all of it here.",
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
                        title = "Renew the Spotify token automatically",
                        subtitle = "Uses your sp_dc cookie",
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
                                label = "Current Spotify token",
                                help = "Read-only. Copy it if you need it elsewhere." +
                                    (countdown ?: ""),
                                value = token,
                                accent = accent,
                                onChange = {},
                                readOnly = true,
                            )
                        }
                    }
                    Help(
                        "Opens Spotify's web player in a hidden browser with your cookie, and reads the token it is given. The browser closes as soon as it has one.\n\nThis is automated access, which Spotify's terms discourage, so it is off until you turn it on.",
                    )

                    SecretField(
                        label = "Cache server URL",
                        help = "Your own server, which remembers the lyrics it has fetched. Leave empty for none. Called as GET {url}/v1/lyrics?title=&artist=&album=&durationMs=&spotifyId= and answers with TTML, LRC, or JSON holding either.",
                        value = settings.cacheServerUrl.orEmpty(),
                        accent = accent,
                        onChange = { store.updateCacheServerUrl(it) },
                    )

                    SecretField(
                        label = "Cache server key",
                        help = "Only needed if the server can be reached from outside your network. It prints a key when it starts.",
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
                                "Asked with your other sources, and ranked in Where lyrics come from. The server sees every song you play."
                            CacheServerMode.ONLY ->
                                "The only source asked. A song it does not have shows no lyrics."
                        },
                    )
                    Help(
                        "Alongside fills the server's cache while other sources cover its gaps. Only shows what it is missing. Imported files win in both. Use Look this track up again to ask it afresh.",
                    )

                    ToggleRow(
                        title = "Get artwork, tempo and Canvas from the server",
                        subtitle = "As well as lyrics",
                        checked = settings.cacheServerExtras,
                        accent = accent,
                        onCheckedChange = { store.setCacheServerExtras(it) },
                    )
                    Help(
                        "Your server keeps the covers, tempo and Canvas addresses it has found, so this phone needs no token for them. Only the title and artist are sent. Canvas videos still download from Spotify.",
                    )
                    AnimatedVisibility(visible = settings.cacheServerExtras) {
                        Column(Modifier.fillMaxWidth()) {
                            ChipGroup(
                                label = "Artwork and Canvas source",
                                options = ExtrasServerMode.entries.map { it to it.label },
                                selected = settings.cacheServerExtrasMode,
                                accent = accent,
                                onSelect = { store.setCacheServerExtrasMode(it) },
                            )
                            Hint(
                                when (settings.cacheServerExtrasMode) {
                                    ExtrasServerMode.FALLBACK ->
                                        "Asked only when no token on this phone can answer."
                                    ExtrasServerMode.ONLY ->
                                        "Always the server, whatever tokens this phone has. Songs it has nothing for go without."
                                },
                            )
                            Help(
                                "Covers artwork, tempo and Canvas only. How to use it, above, covers the lyrics.",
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
                        "Asks each source directly, ignoring saved lyrics, and shows what it said.",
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
                        "Asks the server to test each of its own sources. It reports whether each token works, never the token.",
                    )

                    // ---- what each player tells Android --------------------------
                    var sessionReport by remember { mutableStateOf<String?>(null) }
                    val clipboard = LocalClipboard.current

                    ActionRow(
                        title = "What players publish",
                        subtitle = "What each music app shares with Android",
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
                            subtitle = "Check it before you share it",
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
                        "Lists every player on the phone, what it shares, and which one the lyrics follow and why. Nothing is sent anywhere.",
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
        Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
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
                textStyle = TextStyle(color = scheme.onSurface, fontSize = 15.sp),
                cursorBrush = SolidColor(scheme.primary),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth(),
            )
            if (query.isEmpty()) Text("Search settings", color = scheme.onSurfaceVariant, fontSize = 15.sp)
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
        Hint("No settings found.")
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
        subtitle = "For a bug report",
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
            subtitle = "4.5 MB. Improves Hokkien readings",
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
        "For a live version, a remaster, or lyrics timed to another release. Added to the offset under Timing. Kept on this phone, for this song only.",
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
        value = container.lyrics.autoReading(track, document, settings)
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
        "For a song read in the wrong language, such as Hokkien or Cantonese read as Mandarin. If it mixes languages, use Correct a reading in the ⋯ menu instead. Kept on this phone, and sent to your cache server if its admin key is set.",
    )

    val readAs = if (selected == ChineseReading.AUTO) autoReading else selected
    if (readAs == ChineseReading.MANDARIN && document.lines.any { '了' in it.text }) {
        ToggleRow(
            title = "Sing 了 as liǎo",
            subtitle = "Applies to every 了 in this song",
            checked = singsLiao,
            accent = accent,
            onCheckedChange = { scope.launch { container.lyrics.setSingsLiao(track, it) } },
        )
        Help(
            "Held notes already read as liǎo. Words like 了解 do not change. For a single 了, use Correct a reading in the ⋯ menu.",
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
        "Lists every song whose language, lines or readings you changed. It has song names and the characters changed, but no lyrics. Upload it on your cache server's page to give your other phones the same readings.",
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
        "The best timing wins, and your order breaks ties. If another source fits this recording better, pick it here. Kept on this phone, for this song only.",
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
            subtitle = "Scan a code with Melisma on your phone",
            accent = accent,
            onClick = { transferring = true },
        )
    } else {
        ActionRow(
            title = "Send to a TV",
            subtitle = "Copy settings and tokens over your home network",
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
        subtitle = if (busy) "Working…" else "Choose what to include and where to save it",
        accent = accent,
        onClick = { if (!busy) choosing = true },
    )
    if (choosing) {
        OptionsSheet("Back up settings", onDismiss = { choosing = false }) {
            SettingsCard {
                ToggleRow(
                    title = "Include saved lyrics",
                    subtitle = "Keeps offline lyrics after a reinstall",
                    checked = includeLyrics,
                    accent = accent,
                    onCheckedChange = { includeLyrics = it },
                )
                Help(
                    "Up to 25 MB, most recently played first. Makes the file much bigger.\n\nSpicy Lyrics' words are never included, because they may be kept only for a limited time.",
                )

                ToggleRow(
                    title = "Include tokens",
                    subtitle = "Encrypted with a passphrase",
                    checked = includeTokens,
                    accent = accent,
                    onCheckedChange = { includeTokens = it },
                )
                Help(
                    "Off, the file has settings only and restores without a passphrase.\n\nOn, it also has your Spotify, Apple, Spicy Lyrics and NetEase tokens, encrypted with your passphrase. If you lose the passphrase, they cannot be recovered.",
                )

                if (includeTokens) {
                    ToggleRow(
                        title = "Protect with a passphrase",
                        subtitle = if (protectTokens) "Recommended" else "Anyone with the file can read them",
                        checked = protectTokens,
                        accent = accent,
                        onCheckedChange = { protectTokens = it },
                    )
                    if (!protectTokens) {
                        Hint("Your tokens will be saved as plain text. Anyone who can open the file can use them.")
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
        title = if (pending != null) "Restore with this passphrase" else "Restore from a file",
        subtitle = "Settings not in the file stay as they are",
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
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetGesturesEnabled = sheetState.takesDrags,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        dragHandle = null,
    ) {
        SheetHandle()
        SheetHeader(title)
        Column(
            Modifier
                .fillMaxWidth()
                .imePadding()
                .nestedScroll(SheetStaysPut)
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                .navigationBarsPadding(),
        ) {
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
            "Saving a backup there now, and once a day from now on.$rest"
        } else {
            "Melisma cannot keep access to that folder, so nothing was changed. Try one on this device instead of in a cloud app."
        }
    }

    ActionRow(
        title = if (settings.backupFolder == null) "Back up daily to a folder" else "Change the folder",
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
        "Pick a folder, ideally one your phone already syncs. A backup is saved when you open the app and a day has passed, so if you do not open it, none is made.",
    )

    if (settings.backupLeftovers.isNotEmpty()) {
        Hint(
            "Could not delete " + settings.backupLeftovers.joinToString() + ", which was not meant to " +
                "be kept and may hold your tokens. Delete it yourself; the app also tries again each " +
                "time you open it.",
        )
        ActionRow(
            title = "I deleted it",
            subtitle = "Hide this message",
            accent = accent,
            onClick = { store.forgetBackupLeftovers() },
        )
    }

    if (settings.backupFolder != null) {
        settings.backupFailure?.let {
            Hint("The last copy could not be written: $it. It is tried again each time you open the app.")
        }

        ToggleRow(
            title = "Include lyrics in the daily backup",
            subtitle = "Makes a bigger file",
            checked = settings.backupLyrics,
            accent = accent,
            onCheckedChange = { store.setBackupLyrics(it) },
        )

        ToggleRow(
            title = "Include tokens in the daily backup",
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
                title = "Protect the daily backup",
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
                Hint("Your tokens will be saved as plain text. Anyone who can open the folder can use them.")
            } else {
                Help(
                    "Your passphrase is saved on this phone, locked by its keystore, so backups can be made without asking.\n\nRemember it yourself too. The saved one is lost if you uninstall the app.",
                )
                SecretField(
                    label = "Daily backup passphrase",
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
            label = "Backups to keep",
            options = listOf(1, 3, 5, 10).map { it to it.toString() },
            selected = settings.backupKeep,
            accent = accent,
            onSelect = { store.setBackupKeep(it) },
        )
        Help(
            "Backups from before a reinstall, or from another phone, are never deleted.",
        )

        ActionRow(
            title = "Back up now",
            subtitle = "Without waiting for tomorrow",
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
            title = "Turn off daily backup",
            subtitle = "Existing backups are kept",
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
