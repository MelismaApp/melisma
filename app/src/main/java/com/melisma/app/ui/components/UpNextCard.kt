package com.melisma.app.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.melisma.app.media.ArtworkDecoding
import com.melisma.app.media.PlaybackPosition
import com.melisma.app.media.QueueEntry
import com.melisma.app.media.TrackInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Whether a song at [positionMs] is close enough to its end to say what comes after it. */
internal fun nearlyOver(positionMs: Long, durationMs: Long): Boolean =
    durationMs >= LEAD_MS * 3 && durationMs - positionMs in 0..LEAD_MS

private const val LEAD_MS = 20_000L

/** Pixels between two reports of a finger that is swiping rather than resting. */
private const val DRAGGED = 4f

/**
 * What plays next: one line over the end of a song, or all the player has said while [asked] for.
 *
 * Laid over the lyrics rather than beside them, so they do not move for it.
 */
@Composable
fun UpNextCard(
    upNext: List<QueueEntry>,
    playback: PlaybackPosition,
    asked: Boolean,
    /** Plays one of them; null when the player cannot be told to. */
    onPlay: ((QueueEntry) -> Unit)?,
    /** Show all of them, or only the next. */
    onMore: () -> Unit,
    onLess: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val positionMs = rememberPlayheadMs(playback)
    val ending by remember(playback) { derivedStateOf { playback.isPlaying && nearlyOver(positionMs.value, playback.durationMs) } }
    val more by rememberUpdatedState(onMore)
    val less by rememberUpdatedState(onLess)
    val songs = if (asked) upNext else upNext.take(1)
    // What it said, kept while it fades: the next song's own queue arrives as it goes.
    var shown by remember { mutableStateOf(songs) }
    val visible = songs.isNotEmpty() && (asked || ending)
    if (visible) shown = songs

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { it / 3 },
        exit = fadeOut() + slideOutVertically { it / 3 },
        modifier = modifier,
    ) {
        Column(
            Modifier
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .widthIn(max = 420.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                // Between the songs too, or a tap lands on whatever in the lyrics is underneath.
                .pointerInput(Unit) { detectTapGestures {} }
                .pointerInput(Unit) {
                    detectVerticalDragGestures { _, by ->
                        if (by < -DRAGGED) more() else if (by > DRAGGED) less()
                    }
                }
                .padding(bottom = 8.dp),
        ) {
            Row(
                Modifier
                    .then(if (upNext.size > 1) Modifier.clickable { if (asked) onLess() else onMore() } else Modifier)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Up next",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
                if (upNext.size > 1) {
                    Icon(
                        AppIcons.ChevronRight,
                        contentDescription = if (asked) "Show only the next" else "Show more of the queue",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp).size(18.dp).rotate(if (asked) 90f else -90f),
                    )
                }
            }
            for (entry in shown) Song(entry.track, onPlay?.let { play -> { play(entry) } })
        }
    }
}

@Composable
private fun Song(song: TrackInfo, onPlay: (() -> Unit)?) {
    val context = LocalContext.current
    val cover by produceState<Bitmap?>(null, song.artworkUri) {
        // The row may have been another song's.
        value = null
        val uri = song.artworkUri ?: return@produceState
        value = withContext(Dispatchers.IO) {
            runCatching {
                // Either way it is the player's own address for it, as with the cover of what is playing.
                val stream = if (uri.startsWith("http")) java.net.URL(uri).openStream() else context.contentResolver.openInputStream(android.net.Uri.parse(uri))
                stream?.use { ArtworkDecoding.decode(it, maxEdge = 128) }
            }.getOrNull()
        }
    }
    Row(
        Modifier
            .then(if (onPlay == null) Modifier else Modifier.clickable(onClickLabel = "Play") { onPlay() })
            .padding(horizontal = 14.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(34.dp).clip(RoundedCornerShape(6.dp)).background(Color.White.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center,
        ) {
            val picture = cover
            if (picture != null) {
                Image(picture.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(34.dp))
            } else {
                Icon(AppIcons.MusicNote, contentDescription = null, tint = Color.White.copy(alpha = 0.5f), modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(song.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (song.artist.isNotEmpty()) {
                Text(song.artist, color = Color.White.copy(alpha = 0.62f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
