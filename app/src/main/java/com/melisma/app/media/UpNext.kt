package com.melisma.app.media

import android.media.session.PlaybackState
import com.melisma.app.settings.Settings

/** An entry of a player's queue: the id it goes by there, the song, and how many presses of next away it is. */
data class QueueEntry(val id: Long, val track: TrackInfo, val ahead: Int = 0) {
    /** Whether a player that takes [transport] can be sent here, by a jump or by a few presses of next. */
    fun reachable(transport: Transport): Boolean = transport.skipToQueued || transport.skipNext && ahead <= MOST_PRESSES
}

/**
 * The songs after the one playing, at most [UP_NEXT_KEPT].
 *
 * By the id the player says is playing; failing that by the name of the song, when only one entry has
 * it. Otherwise nothing, since a guess would show, and look up, the wrong song.
 */
internal fun upNext(queue: List<QueueEntry>, activeId: Long?, playing: TrackInfo?): List<QueueEntry> {
    var at = queue.indexOfFirst { it.id == activeId && activeId != UNKNOWN_ID }
    if (at < 0 && playing != null) {
        at = queue.indices.singleOrNull {
            val entry = queue[it].track
            entry.title == playing.title && (entry.artist == playing.artist || entry.artist.isEmpty())
        } ?: return emptyList()
    }
    if (at < 0) return emptyList()
    return queue.subList(at + 1, queue.size)
        // Counted before the ones with no name are left out: next stops at those too.
        .mapIndexed { i, entry -> entry.copy(ahead = i + 1) }
        .filter { it.track.title.isNotEmpty() }
        .take(UP_NEXT_KEPT)
}

/** The songs of [queued] to look up before they play. */
internal fun lookUpEarly(queued: List<QueueEntry>, settings: Settings): List<TrackInfo> = when {
    !settings.prefetchNextTrack -> emptyList()
    settings.prefetchQueue -> queued.map { it.track }
    else -> queued.take(1).map { it.track }
}

/** How to have a player play a song it has queued. */
internal sealed interface QueueJump {
    data class To(val id: Long) : QueueJump

    /** By pressing next [times] times, which is all that Spotify takes. */
    data class Skip(val times: Int) : QueueJump
}

/**
 * The way to [entry], one of the songs [queued] after the one playing; null when [actions] has none.
 *
 * By its id as well as its song, which can be queued twice. The queue may have moved on since it was shown.
 */
internal fun jumpTo(entry: QueueEntry, queued: List<QueueEntry>, actions: Long): QueueJump? {
    val found = queued.firstOrNull { it == entry } ?: queued.firstOrNull { it.id == entry.id && it.track == entry.track }
    return when {
        found == null -> null
        actions and PlaybackState.ACTION_SKIP_TO_QUEUE_ITEM != 0L -> QueueJump.To(found.id)
        actions and PlaybackState.ACTION_SKIP_TO_NEXT != 0L && found.ahead <= MOST_PRESSES -> QueueJump.Skip(found.ahead)
        else -> null
    }
}

internal const val UP_NEXT_KEPT = 4

/** Entries with no name are not shown but are skipped through, and there could be any number of them. */
internal const val MOST_PRESSES = 8

private const val UNKNOWN_ID = -1L
