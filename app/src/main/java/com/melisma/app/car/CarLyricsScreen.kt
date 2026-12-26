package com.melisma.app.car

import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarIcon
import androidx.car.app.model.MessageTemplate
import androidx.car.app.model.Pane
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.car.app.versioning.CarAppApiLevels
import androidx.car.app.navigation.model.MapController
import androidx.car.app.navigation.model.MapWithContentTemplate
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.melisma.app.AppContainer
import com.melisma.app.MelismaApp
import com.melisma.app.R
import com.melisma.app.lyrics.LyricsState
import com.melisma.app.media.Transport
import com.melisma.app.settings.TranslationSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The words, on a car screen.
 *
 * Everything about *which* words is decided by [CarGlance]; this only turns the answer into rows and
 * decides when to ask the host to redraw. Two rows, and the second one says "Next" out loud rather
 * than relying on colour or position to make the difference — a template's colour spans are the
 * host's to honour or ignore, and a driver working out which of two identical-looking lines is the
 * current one is a driver reading rather than glancing.
 *
 * **Why this polls.** Nothing emits when a playhead advances — a media session publishes a position
 * and a timestamp, and everything after that is arithmetic. So the screen recomputes on a slow tick
 * and asks the host to redraw only when the *rendered content* has actually changed, which for a
 * song is once a line: a few times a minute. That matters because template updates are throttled by
 * the host, and an app that invalidates on a timer rather than on a change gets throttled for
 * nothing.
 */
class CarLyricsScreen(
    carContext: CarContext,
    private val surface: CarSurfaceState,
) : Screen(carContext) {

    private val container: AppContainer
        get() = (carContext.applicationContext as MelismaApp).container

    /** What the host is currently showing, so a redraw can be skipped when nothing has changed. */
    private var shown: Content? = null

    /** What could be done with the last song's words, kept while the next one's are looked up. */
    private var offered = WordChoices()

    /** Until when the romanization and translation buttons stand in for the one that opens them. */
    private var choicesOpenUntil = 0L

    private data class Content(
        val glance: CarGlance,
        val title: String,
        val artist: String,
        val transport: Transport,
        val playing: Boolean,
        /**
         * Whether the app is drawing itself on the car's surface.
         *
         * Part of the compared value rather than read at draw time, so a surface arriving a second
         * after the screen opens swaps the template instead of leaving the fallback up until the next
         * line changes.
         */
        val onSurface: Boolean,
        /** Whether there are words under the card, which is then kept short. */
        val shortCard: Boolean,
        val wordButtons: List<CarWords>,
        val romanized: Boolean,
        val translated: Boolean,
    )

    private data class WordChoices(val romanization: Boolean = false, val translation: Boolean = false)

    init {
        lifecycleScope.launch {
            // STARTED rather than CREATED: a screen with another pushed over it is not visible, and
            // recomputing lyrics nobody can see is exactly the kind of work this app tries not to do.
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                var lastRedrawAt = 0L
                while (true) {
                    val next = compose()
                    val now = System.currentTimeMillis()
                    if (next != shown && now - lastRedrawAt >= MIN_REDRAW_GAP_MS) {
                        lastRedrawAt = now
                        invalidate()
                    }
                    delay(TICK_MS)
                }
            }
        }
    }

    override fun onGetTemplate(): Template {
        // Composed fresh rather than read from the field the tick loop wrote: the host asks for a
        // template at moments of its own choosing, and answering with whatever was true a second ago
        // would put a stale line on the screen.
        val content = compose()
        shown = content
        return content.toTemplate()
    }

    private fun compose(): Content {
        val snapshot = container.media.snapshot.value
        val settings = container.settings.current
        val playback = snapshot.playback
        val lyrics = container.lyrics.state.value
        // Not taken away between songs: a button that comes and goes is one to look for.
        if (lyrics is LyricsState.Loaded) {
            offered = WordChoices(lyrics.romanizationAvailable, lyrics.translationPossible)
        } else if (lyrics != LyricsState.Loading) {
            offered = WordChoices()
        }
        val hasWords = lyrics is LyricsState.Loaded || lyrics == LyricsState.Loading

        return Content(
            glance = CarGlance.of(
                state = lyrics,
                hasTrack = snapshot.hasTrack,
                permissionGranted = container.media.permissionGranted.value,
                // The sum the car's surface uses, so the two car screens agree.
                positionMs = playback.currentMs() + settings.carOffsetFor(snapshot.track?.cacheKey),
                settings = settings,
            ),
            title = snapshot.track?.title?.takeIf { it.isNotBlank() }
                ?: carContext.getString(R.string.app_name),
            artist = snapshot.track?.artist?.takeIf { it.isNotBlank() }.orEmpty(),
            transport = snapshot.transport,
            playing = playback.isPlaying,
            // The phone's own switch wins: somebody who asked for the plain screen gets it even where
            // the full one would work.
            onSurface = surface.usable.value &&
                !settings.carSimpleScreen &&
                // MapWithContentTemplate is @RequiresCarApi(7) while this app admits hosts from
                // level 1, and a surface arrives from level 5 — so there is a real window where the
                // app can be drawing happily and still have no template able to carry it. Asking the
                // host what it understands is the difference between the fallback and a rejection.
                carContext.carAppApiLevel >= CarAppApiLevels.LEVEL_7,
            shortCard = surface.layout.value.underCard,
            wordButtons = if (!hasWords) {
                emptyList()
            } else {
                carWordsFor(offered.romanization, offered.translation, System.currentTimeMillis() < choicesOpenUntil)
            },
            romanized = settings.showRomanization,
            translated = carTranslating(settings.translationSource, supplied()),
        )
    }

    // ---- turning an answer into a template ---------------------------------

    private fun Content.toTemplate(): Template {
        // With a surface, the app is already drawing the lyrics itself and the template's job is only
        // the chrome around them: what is playing, and the controls. Without one — an older host, or
        // one that declines a surface — the same screen falls back to two lines of text, which is a
        // complete answer rather than a degraded one.
        if (onSurface) return onSurfaceTemplate()
        return fallback()
    }

    private fun Content.onSurfaceTemplate(): Template {
        val pane = Pane.Builder()
            .addRow(
                Row.Builder()
                    .setTitle(if (shortCard) cardLine(title, CARD_TITLE_CELLS) else title)
                    .apply {
                        if (artist.isNotEmpty()) addText(if (shortCard) cardLine(artist, CARD_ARTIST_CELLS) else artist)
                    }
                    .build(),
            )

        val content = PaneTemplate.Builder(pane.build())
            .apply {
                // A header is a third of the card, and there are words under it.
                if (!shortCard) {
                    setTitle(carContext.getString(R.string.app_name))
                    setHeaderAction(Action.BACK)
                }
            }
            .build()

        val template = MapWithContentTemplate.Builder()
            .setContentTemplate(content)

        transportStrip()?.let { template.setActionStrip(it) }
        wordsStrip()?.let { template.setMapController(MapController.Builder().setMapActionStrip(it).build()) }
        return template.build()
    }

    private fun Content.fallback(): Template = when (glance) {
        is CarGlance.Now -> lyrics(glance)
        CarGlance.Looking -> PaneTemplate.Builder(Pane.Builder().setLoading(true).build())
            .setTitle(title)
            .setHeaderAction(Action.BACK)
            .build()

        CarGlance.Silent -> message(R.string.car_silent, R.string.car_silent_body)
        CarGlance.None -> message(R.string.car_none, R.string.car_none_body)
        CarGlance.Untimed -> message(R.string.car_untimed, R.string.car_untimed_body)
        CarGlance.Offline -> message(R.string.car_offline, R.string.car_offline_body)
        CarGlance.NoPermission -> message(R.string.car_permission, R.string.car_permission_body)
        is CarGlance.Failed -> MessageTemplate.Builder(glance.message)
            .setTitle(carContext.getString(R.string.car_failed))
            .setHeaderAction(Action.BACK)
            .build()
    }


    private fun Content.lyrics(glance: CarGlance.Now): Template {
        val pane = Pane.Builder()

        val current = Row.Builder()
            .setTitle(
                glance.line?.takeIf { it.isNotBlank() }
                    ?: carContext.getString(R.string.car_instrumental),
            )
        glance.beneath?.let { current.addText(it) }
        pane.addRow(current.build())

        glance.next?.takeIf { it.isNotBlank() }?.let { next ->
            pane.addRow(
                Row.Builder()
                    .setTitle(carContext.getString(R.string.car_next, next))
                    .build(),
            )
        }

        val template = PaneTemplate.Builder(pane.build())
            .setTitle(title)
            .setHeaderAction(Action.BACK)

        transportStrip(PANE_BUTTONS)?.let { template.setActionStrip(it) }
        return template.build()
    }

    /**
     * The transport row, or nothing at all.
     *
     * Null rather than an empty strip, and that is not tidiness: `ActionStrip.Builder.build()` throws
     * "Action strip must contain at least one action", and a session advertising only `ACTION_SEEK_TO`
     * has `transport.any` true while earning no buttons at all — which would have taken down both car
     * templates for that one player.
     */
    private fun Content.transportStrip(most: Int = Int.MAX_VALUE): ActionStrip? {
        val wanted = carTransportFor(transport, most)
        if (wanted.isEmpty()) return null

        val strip = ActionStrip.Builder()
        for (button in wanted) {
            strip.addAction(
                when (button) {
                    CarTransport.PREVIOUS -> action(R.drawable.ic_car_previous, null) {
                        container.media.skipPrevious()
                    }

                    CarTransport.PLAY_PAUSE -> action(
                        if (playing) R.drawable.ic_car_pause else R.drawable.ic_car_play,
                        if (playing) R.string.car_pause else R.string.car_play,
                    ) { container.media.togglePlayPause() }

                    CarTransport.NEXT -> action(R.drawable.ic_car_next, null) {
                        container.media.skipNext()
                    }
                },
            )
        }
        return strip.build()
    }

    /**
     * The buttons for the words, where a map would have its zoom: apart from the transport row, which
     * has no room for more beside a map. Icons only, which is all that strip accepts.
     */
    private fun Content.wordsStrip(): ActionStrip? {
        if (wordButtons.isEmpty()) return null
        val strip = ActionStrip.Builder()
        for (button in wordButtons) {
            strip.addAction(
                when (button) {
                    CarWords.CHOICES -> action(R.drawable.ic_car_words, null) { keepChoicesOpen() }

                    CarWords.ROMANIZATION -> action(
                        if (romanized) R.drawable.ic_car_romanize else R.drawable.ic_car_romanize_off,
                        null,
                    ) {
                        // As it is now, not as the button was drawn: a second press can beat the redraw.
                        val on = !container.settings.current.showRomanization
                        container.settings.setShowRomanization(on)
                        keepChoicesOpen()
                        toast(if (on) R.string.car_romanization_on else R.string.car_romanization_off)
                    }

                    CarWords.TRANSLATION -> action(
                        if (translated) R.drawable.ic_car_translate else R.drawable.ic_car_translate_off,
                        null,
                    ) {
                        val supplied = supplied()
                        val settings = container.settings
                        // On, for songs that come with one, which this does not: the press asks for one.
                        if (!carTranslating(settings.current.translationSource, supplied)) {
                            settings.setTranslationSource(TranslationSource.OFF)
                        }
                        val now = settings.toggleTranslation(supplied)
                        keepChoicesOpen()
                        toast(
                            when {
                                now == TranslationSource.OFF -> R.string.car_translation_off
                                // The wait for a language's first download would otherwise look like nothing,
                                // and by default it waits for Wi-Fi, which a car seldom has.
                                now == TranslationSource.DEVICE && !supplied ->
                                    if (settings.current.translationWifiOnly) R.string.car_translation_wifi
                                    else R.string.car_translation_on_device
                                else -> R.string.car_translation_on
                            },
                        )
                    }

                    CarWords.DONE -> action(R.drawable.ic_car_close, null) { choicesOpenUntil = 0L }
                    CarWords.EARLIER -> action(R.drawable.ic_car_earlier, null) { shift(SHIFT_MS) }
                    CarWords.LATER -> action(R.drawable.ic_car_later, null) { shift(-SHIFT_MS) }
                },
            )
        }
        return strip.build()
    }

    /** Whether the song on screen came with a translation. */
    private fun supplied(): Boolean =
        (container.lyrics.state.value as? LyricsState.Loaded)?.translationAvailable == true

    /** Long enough to press both, after which the strip goes back to what it was by itself. */
    private fun keepChoicesOpen() {
        choicesOpenUntil = System.currentTimeMillis() + CHOICES_OPEN_MS
    }

    /** Moves the words against the music, for the car alone. Positive is earlier. */
    private fun shift(byMs: Int) {
        container.settings.setCarSyncOffset(container.settings.current.carSyncOffsetMs + byMs)
        val ms = container.settings.current.carSyncOffsetMs
        val seconds = kotlin.math.abs(ms) / 1000f
        when {
            ms > 0 -> toast(R.string.car_words_earlier, seconds)
            ms < 0 -> toast(R.string.car_words_later, seconds)
            else -> toast(R.string.car_words_in_step)
        }
    }

    private fun toast(message: Int, vararg values: Any) =
        CarToast.makeText(carContext, carContext.getString(message, *values), CarToast.LENGTH_SHORT).show()

    /**
     * One button, with a title only where the templates allow one.
     *
     * This started out as icon *and* title on all three, for the screen reader — `Action` has no
     * content description of its own, so a title is the only label there is. The library says no:
     * `PaneTemplate.setActionStrip` validates against `ACTIONS_CONSTRAINTS_SIMPLE`, which permits
     * exactly **one** action with a custom title and throws on the second. So the one title goes to
     * play/pause, the button whose meaning changes and the one most worth announcing, and the skips
     * are icon-only. How many there may be differs too; see [PANE_BUTTONS].
     */
    private fun action(icon: Int, label: Int?, onClick: () -> Unit): Action =
        Action.Builder()
            .setIcon(CarIcon.Builder(IconCompat.createWithResource(carContext, icon)).build())
            .apply { label?.let { setTitle(carContext.getString(it)) } }
            .setOnClickListener {
                onClick()
                // The player answers by publishing a new state, which the next tick picks up — but
                // a button that looks unchanged for half a second reads as one that did not work.
                invalidate()
            }
            .build()

    private fun message(title: Int, body: Int): Template =
        MessageTemplate.Builder(carContext.getString(body))
            .setTitle(carContext.getString(title))
            .setHeaderAction(Action.BACK)
            .build()

    private companion object {

        /**
         * How often the playhead is re-examined. Half a second is imperceptible against a lyric line
         * that lasts three, and it is a comparison of two small values rather than any drawing.
         */
        const val TICK_MS = 500L

        /** One press of a shift button: about the least difference that can be heard. */
        const val SHIFT_MS = 100

        const val CHOICES_OPEN_MS = 8_000L

        /** What fits on a line of the card: the artist is set smaller than the title. */
        const val CARD_TITLE_CELLS = 24
        const val CARD_ARTIST_CELLS = 30

        /**
         * A floor between redraws, whatever the words do.
         *
         * The host throttles template updates and will drop or penalise an app that pushes them too
         * fast. A line every three seconds is nowhere near that, but a fast verse can put two lines
         * inside a second, and the fix is to let the second one wait for the next tick.
         */
        const val MIN_REDRAW_GAP_MS = 1_000L
    }
}

/** A transport button, named before it becomes an `Action` the host can validate. */
internal enum class CarTransport { PREVIOUS, PLAY_PAUSE, NEXT }

/**
 * Which transport buttons a session has earned, in the order they belong on screen.
 *
 * Separated out because the two mistakes it prevents are both invisible until a particular player is
 * playing: a session offering only a seek would otherwise produce an empty action strip, which
 * throws, and the count decides whether a title can be afforded at all.
 */
internal fun carTransportFor(transport: Transport, most: Int = Int.MAX_VALUE): List<CarTransport> = buildList {
    if (transport.skipPrevious) add(CarTransport.PREVIOUS)
    if (transport.playPause) add(CarTransport.PLAY_PAUSE)
    if (transport.skipNext) add(CarTransport.NEXT)
}.takeLast(most)

/**
 * How many buttons `PaneTemplate` takes in its action strip. One more throws, and takes the app with
 * it. Going back is the one let go.
 */
internal const val PANE_BUTTONS = 2

/**
 * Whether a translation is on for this song, which "from the source" is not when the source has none.
 * The button would say on with nothing to show for it, and take two presses to do anything.
 */
internal fun carTranslating(source: TranslationSource, supplied: Boolean): Boolean = when (source) {
    TranslationSource.OFF -> false
    TranslationSource.PROVIDER -> supplied
    TranslationSource.DEVICE -> true
}

/** A button for the words, named before it becomes an `Action`, as [CarTransport] is. */
internal enum class CarWords { CHOICES, ROMANIZATION, TRANSLATION, DONE, EARLIER, LATER }

/**
 * The buttons for the words, four at most, which is what the host's strip takes.
 *
 * Romanization and translation share a button that [open]s into the two, since both beside the shift
 * buttons is more than a glance takes in. A song with only one of them gets that one directly.
 */
internal fun carWordsFor(romanization: Boolean, translation: Boolean, open: Boolean): List<CarWords> = when {
    romanization && translation && open -> listOf(CarWords.ROMANIZATION, CarWords.TRANSLATION, CarWords.DONE)
    romanization && translation -> listOf(CarWords.CHOICES, CarWords.EARLIER, CarWords.LATER)
    romanization -> listOf(CarWords.ROMANIZATION, CarWords.EARLIER, CarWords.LATER)
    translation -> listOf(CarWords.TRANSLATION, CarWords.EARLIER, CarWords.LATER)
    else -> listOf(CarWords.EARLIER, CarWords.LATER)
}

/**
 * [text] cut to [cells] columns, where an East Asian character takes two.
 *
 * The host wraps what is too long for its card and offers no way to ask it not to, and every line it
 * adds covers a line of lyrics.
 */
internal fun cardLine(text: String, cells: Int): String {
    fun width(char: Char) = if (char.code >= 0x1100) 2 else 1
    if (text.sumOf(::width) <= cells) return text
    var used = 1 // the ellipsis
    val kept = text.takeWhile { char ->
        used += width(char)
        used <= cells
    }
    return kept.trimEnd { it.isWhitespace() || it.isHighSurrogate() } + "…"
}
