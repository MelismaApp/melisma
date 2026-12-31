package com.melisma.app.media

/** An entry of a player's queue: the id it goes by there, and the song. */
internal data class QueueEntry(val id: Long, val track: TrackInfo)

/**
 * The songs after the one playing, at most [UP_NEXT_KEPT].
 *
 * By the id the player says is playing; failing that by the name of the song, when only one entry has
 * it. Otherwise nothing, since a guess would show, and look up, the wrong song.
 */
internal fun upNext(queue: List<QueueEntry>, activeId: Long?, playing: TrackInfo?): List<TrackInfo> {
    var at = queue.indexOfFirst { it.id == activeId && activeId != UNKNOWN_ID }
    if (at < 0 && playing != null) {
        at = queue.indices.singleOrNull {
            val entry = queue[it].track
            entry.title == playing.title && (entry.artist == playing.artist || entry.artist.isEmpty())
        } ?: return emptyList()
    }
    if (at < 0) return emptyList()
    return queue.subList(at + 1, queue.size).asSequence().map { it.track }.filter { it.title.isNotEmpty() }.take(UP_NEXT_KEPT).toList()
}

internal const val UP_NEXT_KEPT = 4

private const val UNKNOWN_ID = -1L
