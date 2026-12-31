package com.melisma.app.media

import android.media.session.PlaybackState

/** An entry of a player's queue: the id it goes by there, and the song. */
internal data class QueueEntry(val id: Long, val track: TrackInfo)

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
    return queue.subList(at + 1, queue.size).filter { it.track.title.isNotEmpty() }.take(UP_NEXT_KEPT)
}

/** How to have a player play a song it has queued. */
internal sealed interface QueueJump {
    data class To(val id: Long) : QueueJump

    /** By pressing next [times] times, which is all that Spotify takes. */
    data class Skip(val times: Int) : QueueJump
}

/** The way to [track], one of the songs [queued] after the one playing; null when [actions] has none. */
internal fun jumpTo(track: TrackInfo, queued: List<QueueEntry>, actions: Long): QueueJump? {
    val at = queued.indexOfFirst { it.track == track }
    return when {
        at < 0 -> null
        actions and PlaybackState.ACTION_SKIP_TO_QUEUE_ITEM != 0L -> QueueJump.To(queued[at].id)
        actions and PlaybackState.ACTION_SKIP_TO_NEXT != 0L -> QueueJump.Skip(at + 1)
        else -> null
    }
}

internal const val UP_NEXT_KEPT = 4

private const val UNKNOWN_ID = -1L
