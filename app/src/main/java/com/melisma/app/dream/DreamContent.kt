package com.melisma.app.dream

import android.graphics.Bitmap
import android.text.format.DateFormat
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.melisma.app.AppContainer
import com.melisma.app.lyrics.LyricsState
import com.melisma.app.lyrics.model.LyricsDocument
import com.melisma.app.media.PlayerSnapshot
import com.melisma.app.settings.BackgroundStyle
import com.melisma.app.settings.Settings
import com.melisma.app.ui.background.ArtworkColors
import com.melisma.app.ui.background.DynamicBackground
import com.melisma.app.ui.lyrics.LyricsView
import kotlinx.coroutines.delay
import java.util.Date
import kotlin.math.roundToInt
import kotlin.math.sin

/** How long a pause may last before the clock takes over. A song changing has a moment of silence in it. */
private const val QUIET_MS = 60_000L

private const val STEP_MS = 1_000L

/** How long one song may keep to one side, in seconds. */
private const val TURN_S = 900L

/** How far ahead the drift is planned at a time, in seconds. It has no end. */
private const val GLIDE_S = 600f

/**
 * Where something that must not sit still is at [seconds], from -1 to 1 each way.
 *
 * Two slow waves that do not fit into each other, so the path takes hours to come round again and no
 * edge spends long over the same part of the screen.
 */
internal fun wander(seconds: Float): Pair<Float, Float> = sin(seconds / 97f) to sin(seconds / 61f + 1f)

/** Whether the cover is on the other side, [songs] songs in and this one having played for [seconds]. */
internal fun otherSide(songs: Long, seconds: Long): Boolean = (songs + seconds / TURN_S) % 2 == 0L

/** The screensaver: the song while one plays, and the clock once it has been quiet a while, which [onClock] hears of. */
@Composable
internal fun DreamContent(container: AppContainer, onClock: (Boolean) -> Unit = {}) {
    val settings by container.settings.settings.collectAsStateWithLifecycle()
    val snapshot by container.media.snapshot.collectAsStateWithLifecycle()
    val lyricsState by container.lyrics.state.collectAsStateWithLifecycle()
    val extras by container.extras.collectAsStateWithLifecycle()
    val searched by container.searchedArtwork.collectAsStateWithLifecycle()

    val playing = snapshot.hasTrack && snapshot.playback.isPlaying
    var song by remember { mutableStateOf(playing) }
    LaunchedEffect(playing) {
        if (!playing) delay(QUIET_MS)
        song = playing
    }
    LaunchedEffect(song) { onClock(!song) }
    // The last cover, for the clock's colours too.
    val now = extras.cover ?: searched ?: snapshot.artwork
    var artwork by remember { mutableStateOf(now) }
    LaunchedEffect(now) { if (now != null) artwork = now }
    val colors = remember(artwork) { ArtworkColors.from(artwork) }

    var seconds by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(STEP_MS)
            seconds++
        }
    }

    // With each song the cover and the words change places, and in the middle of one that goes on and on.
    var turns by remember { mutableLongStateOf(0L) }
    var turnedAt by remember { mutableLongStateOf(0L) }
    val playingNow = snapshot.track?.cacheKey
    LaunchedEffect(playingNow) {
        turns++
        turnedAt = seconds
    }

    val dim by animateFloatAsState(if (song) 0.2f else 0.72f, tween(2_000), label = "dim")
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        DynamicBackground(
            artwork = artwork,
            colors = colors,
            // A plain or still background would be the same picture for hours.
            style = settings.backgroundStyle.takeIf { it in MOVING } ?: BackgroundStyle.FLOW,
            playing = true,
            tempoBpm = extras.tempo,
            frameIntervalNanos = if (song) 33_000_000L else 200_000_000L,
        )
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim)))
        if (song) {
            // Read where things are drawn and nowhere else, so that they glide: moved a pixel or two once
            // a second they were seen to jump, and all of this was composed again each time.
            val time = remember { Animatable(0f) }
            LaunchedEffect(Unit) {
                while (true) time.animateTo(time.value + GLIDE_S, tween((GLIDE_S * 1_000).roundToInt(), easing = LinearEasing))
            }
            val document = (lyricsState as? LyricsState.Loaded)?.document?.takeIf { it.isSynced }
            Song(
                snapshot, artwork, document, settings, container,
                drift = { wander(time.value) },
                wordsDrift = { wander(time.value * 1.3f + 500f) },
                otherSide = otherSide(turns, seconds - turnedAt),
            )
        } else {
            Clock(seconds, wander(seconds.toFloat()))
        }
    }
}

private val MOVING = setOf(BackgroundStyle.ANIMATED, BackgroundStyle.LIVING_CLASSIC, BackgroundStyle.AUTO, BackgroundStyle.FLOW)

@Composable
private fun Song(
    snapshot: PlayerSnapshot,
    artwork: Bitmap?,
    document: LyricsDocument?,
    settings: Settings,
    container: AppContainer,
    drift: () -> Pair<Float, Float>,
    /** Where the words are, on a path of their own. The line being sung is the brightest thing on the screen and always as far down the page. */
    wordsDrift: () -> Pair<Float, Float>,
    otherSide: Boolean,
) {
    val track = snapshot.track ?: return
    val playback = snapshot.playback
    val offset = settings.offsetFor(track.cacheKey)
    val position = remember(playback, offset) { { playback.currentMs() + offset } }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth > maxHeight
        val cover = if (wide) minOf(maxWidth * 0.26f, maxHeight * 0.46f) else maxWidth * 0.3f
        // No further than there is room for on a phone held sideways, with the names under the cover.
        val coverReach = minOf(36.dp, maxHeight * 0.06f)
        val away = Modifier.graphicsLayer {
            val (x, y) = drift()
            translationX = x * 24.dp.toPx()
            translationY = y * coverReach.toPx()
        }
        val reach = maxHeight * 0.12f
        val words: @Composable (Modifier) -> Unit = { modifier ->
            if (document != null) {
                LyricsView(
                    document = document,
                    settings = settings.copy(freeRead = false),
                    positionMsProvider = position,
                    onSeek = {},
                    creditRequired = container.lyrics.creditRequired(document),
                    modifier = modifier.graphicsLayer {
                        val (x, y) = wordsDrift()
                        translationX = x * 20.dp.toPx()
                        // Upright the cover is right above, so they only go down from there.
                        translationY = (if (wide) y else (y + 1f) * 0.75f) * reach.toPx()
                    },
                )
            }
        }
        if (document == null) {
            Column(Modifier.align(Alignment.Center).then(away), horizontalAlignment = Alignment.CenterHorizontally) {
                Cover(artwork, cover * 1.3f)
                Spacer(Modifier.height(20.dp))
                Names(track.title, track.artist, Alignment.CenterHorizontally)
            }
        } else if (wide) {
            Row(Modifier.fillMaxSize().padding(horizontal = 56.dp, vertical = 40.dp), verticalAlignment = Alignment.CenterVertically) {
                val card: @Composable () -> Unit = {
                    Column(Modifier.width(cover).then(away)) {
                        Cover(artwork, cover)
                        Spacer(Modifier.height(18.dp))
                        Names(track.title, track.artist, Alignment.Start)
                    }
                }
                if (!otherSide) {
                    card()
                    Spacer(Modifier.width(72.dp))
                }
                words(Modifier.weight(1f).fillMaxHeight())
                if (otherSide) {
                    Spacer(Modifier.width(72.dp))
                    card()
                }
            }
        } else {
            Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 56.dp)) {
                Row(away, verticalAlignment = Alignment.CenterVertically) {
                    Cover(artwork, cover)
                    Spacer(Modifier.width(16.dp))
                    Names(track.title, track.artist, Alignment.Start)
                }
                Spacer(Modifier.height(40.dp))
                words(Modifier.weight(1f).fillMaxWidth())
            }
        }
    }
}

@Composable
private fun Cover(artwork: Bitmap?, side: androidx.compose.ui.unit.Dp) {
    if (artwork == null) return
    Image(
        bitmap = artwork.asImageBitmap(),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(side).clip(RoundedCornerShape(16.dp)),
    )
}

@Composable
private fun Names(title: String, artist: String, side: Alignment.Horizontal) {
    Column(horizontalAlignment = side) {
        Text(title, color = Color.White.copy(alpha = 0.92f), fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(artist, color = Color.White.copy(alpha = 0.6f), fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Clock(seconds: Long, drift: Pair<Float, Float>) {
    val context = LocalContext.current
    // Read again with every step, which is what [seconds] is for.
    val now = remember(seconds) { Date() }
    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        val size = with(LocalDensity.current) { minOf(76.sp.toDp(), maxWidth * 0.16f).toSp() }
        Column(
            Modifier
                // By a share of the room there is around it, which upright is not much.
                .align(BiasAlignment(drift.first * 0.65f, drift.second * 0.55f))
                .graphicsLayer { alpha = 0.62f },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(DateFormat.getTimeFormat(context).format(now), color = Color.White, fontSize = size, fontWeight = FontWeight.Light, maxLines = 1, softWrap = false)
            Text(
                DateFormat.format(DateFormat.getBestDateTimePattern(LocalConfiguration.current.locales[0], "EEEEdMMMM"), now).toString(),
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 18.sp,
            )
        }
    }
}
