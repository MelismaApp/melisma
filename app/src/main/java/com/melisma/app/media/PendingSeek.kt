package com.melisma.app.media

/** A seek asked of the player and not yet seen in what it reports. */
internal data class PendingSeek(
    val session: Any,
    /** The song it was in: the next one starts near nothing too, and is not an old report of this. */
    val track: String?,
    /** Where the song was when it was asked. */
    val fromMs: Long,
    val toMs: Long,
    val atElapsedRealtime: Long,
) {
    fun isOver(nowElapsed: Long): Boolean = nowElapsed - atElapsedRealtime >= PATIENCE_MS

    /**
     * Whether [reported] still counts from before the seek: a report already on its way when it was
     * asked, or one about something else, a new cover, that carries the old position along. Taken as
     * it is, it pulls the lyrics back to the line just left.
     */
    fun predates(reported: PlaybackPosition, nowElapsed: Long): Boolean {
        if (isOver(nowElapsed)) return false
        val at = reported.currentMs(nowElapsed)
        val since = nowElapsed - atElapsedRealtime
        fun near(start: Long) = at in start - NEAR_MS..start + since + NEAR_MS
        return near(fromMs) && !near(toMs)
    }

    companion object {
        /** After this the player's word is taken whatever it says: it may have refused. */
        const val PATIENCE_MS = 2_000L
        private const val NEAR_MS = 700L
    }
}
