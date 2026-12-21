package com.melisma.app.lyrics

import android.content.Context
import com.melisma.app.lyrics.model.LyricsDocument
import com.melisma.app.lyrics.provider.SpicyLyricsProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * On-disk lyrics cache.
 *
 * Skipping back one track should not cost a network round trip, and — more to the
 * point — the providers here are community-run or undocumented, so the polite thing
 * is to ask each of them once per track and then leave them alone.
 *
 * "Nothing found" is cached too, with a shorter life: without it, a track with no
 * lyrics re-queries every provider every time it comes round on shuffle.
 */
class LyricsCache(
    context: Context,
    /**
     * How much disk the words may take before the least recently played are dropped. Read on each
     * prune rather than held, so changing the setting takes effect without restarting the app.
     *
     * Declared before [now] so that a trailing lambda still means the clock, which is what every
     * caller that passes one is after.
     */
    private val limitBytes: () -> Long = { DEFAULT_LIMIT_BYTES },
    /** The time, as epoch milliseconds. A parameter so a test can move it past a deadline. */
    private val now: () -> Long = System::currentTimeMillis,
) {

    @Serializable
    private data class Entry(
        val savedAtMs: Long,
        val document: LyricsDocument? = null,
        /**
         * What each source said, by provider id — see [Outcome].
         *
         * Kept because the cached document is only the *winner*, which says nothing about who else
         * was asked. Without this a track cached while a source was off, unconfigured or simply down
         * kept the poorer answer for the full thirty days, and nothing knew a better one had been
         * missed. Defaulted to empty so entries written by an older version still load.
         */
        val outcomes: Map<String, String> = emptyMap(),
        /**
         * When those outcomes were recorded, which is not when the document was saved.
         *
         * Separate so that re-asking a source does not extend the document's life: [savedAtMs] keeps
         * meaning "how old are these words", and the retry window is measured from here.
         */
        val outcomesAtMs: Long = 0L,
        /**
         * When the song was last played, written only into a backup.
         *
         * On disk the record is the file's own modified time, which costs nothing to keep and
         * nothing to read. A file in a backup has no such time to carry — a restore writes it
         * fresh — so [exportable] copies it in here and [restore] puts it back, and the recency
         * that decides what survives a prune is not thrown away by moving phones. Zero means a
         * backup written before this existed, or an entry on disk, where the file answers instead.
         */
        val playedAtMs: Long = 0L,
    )

    /**
     * How a source answered when it was last asked about a track.
     *
     * [NONE] is an answer and [FAILED] is not, which is the whole distinction: one is settled, the
     * other is worth trying again once whatever went wrong has had time to stop.
     */
    enum class Outcome { LYRICS, NONE, FAILED }

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /**
     * Where the words live: `filesDir`, not `cacheDir`.
     *
     * They used to be in `cacheDir`, which Android empties whenever it wants the space — so the
     * lyrics for a song on a plane could be gone by the time the plane took off, with nothing to
     * fetch them back. Offline is the point of keeping them at all, so they are kept somewhere
     * Android will not reclaim, and the cache bounds itself instead: see [prune].
     *
     * Neither backup rules file includes this directory, and both are include-lists, so nothing
     * here reaches Android's own cloud backup. That is deliberate — words a source caps must not
     * come back from a restore after their deadline.
     */
    private val directory: File = File(context.filesDir, "lyrics-cache")

    /** The old home, emptied into [directory] once. */
    private val previousDirectory: File = File(context.cacheDir, "lyrics-cache")

    @Volatile
    private var moved = false

    /**
     * Move anything the old location still holds, once per process.
     *
     * A rename per file, falling back to a copy across filesystems; whatever cannot be moved is
     * left where it is and simply ages out, because a failed migration must not lose the words it
     * was trying to save.
     */
    private fun migrate() {
        if (moved) return
        synchronized(LOCK) {
            if (moved) return
            if (!previousDirectory.isDirectory) {
                moved = true
                return
            }
            directory.mkdirs()
            previousDirectory.listFiles()?.forEach { file ->
                if (!file.name.endsWith(ENTRY)) {
                    file.delete()
                    return@forEach
                }
                val target = File(directory, file.name)
                // A copy already in the new home wins: it was written by this version.
                if (target.exists()) {
                    file.delete()
                    return@forEach
                }
                runCatching {
                    Files.move(file.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE)
                }.recoverCatching {
                    file.copyTo(target, overwrite = false)
                    file.delete()
                }
            }
            previousDirectory.delete()
            // Last, not first. Set before the pass, a lookup on another thread saw the flag, took
            // the fast path past this lock, and reported a miss for a song whose file had not been
            // moved yet — which offline means "no lyrics" for words that were on the disk all
            // along, with nothing to trigger a second look. Now such a lookup waits here instead.
            moved = true
        }
    }

    /**
     * @param played whether this lookup means the song is being listened to, which is what decides
     *   how long it survives when the cache fills. False for the next-track prefetch: a queued song
     *   that was skipped must not outlive one that was actually played.
     */
    suspend fun get(key: String, played: Boolean = true): Result? = withContext(Dispatchers.IO) {
        migrate()
        val file = fileFor(key)
        if (!file.exists()) return@withContext null
        locked { read(file, played) }
    }

    /** [get], with the lock held: what it decides to delete is still the file it read. */
    private fun read(file: File, played: Boolean = true): Result? {
        val entry = runCatching {
            json.decodeFromString<Entry>(file.readText())
        }.getOrNull() ?: run {
            file.delete()
            return null
        }

        // A remembered miss is dropped on sight rather than honoured. Written by an older
        // version, which cached "no lyrics" for two days; a track nobody had transcribed
        // then may well be in the community database now, and the only moment the user
        // cares is the moment they play it again.
        if (entry.document == null) {
            file.delete()
            return null
        }

        // Past its time. Words a source caps are gone, and that is the end of it. Anything else is
        // only old: still handed over, marked stale, so the caller can ask afresh when there is a
        // connection and keep showing these when there is not.
        val expired = now() > expiryOf(entry.savedAtMs, entry.document)
        if (expired && isCapped(entry.document)) {
            file.delete()
            return null
        }

        // Words from a source the app no longer has are never served, however they got here. The
        // one-time sweep in MelismaApp clears the disk; this is what makes a lookup that races it, or
        // an upgrade that would write the old answer back, come to nothing.
        if (entry.document.providerId in RETIRED_PROVIDERS) {
            file.delete()
            return null
        }

        // Played, so it is the last thing that should go when the cache fills. The file's own
        // modified time is the record — there is nothing to write, and [prune] reads it back.
        // [savedAtMs] lives inside the entry, so touching the file cannot extend anything's life.
        if (played) file.setLastModified(now())

        return Result.Hit(
            document = entry.document,
            savedAtMs = entry.savedAtMs,
            outcomes = entry.outcomes.mapNotNull { (id, name) ->
                runCatching { Outcome.valueOf(name) }.getOrNull()?.let { id to it }
            }.toMap(),
            outcomesAtMs = entry.outcomesAtMs,
            stale = expired,
        )
    }

    /**
     * Remember a document. Nulls are deliberately not stored.
     *
     * Caching a miss saves a lookup and costs a song: the sources grow, and a track that
     * had nothing last week is worth asking about again the next time it plays. Asking once
     * per play of an untranscribed song is a cost worth paying — and it is bounded, because
     * a track only resolves once while it is playing.
     */
    suspend fun put(
        key: String,
        document: LyricsDocument?,
        outcomes: Map<String, Outcome> = emptyMap(),
        /** Null keeps the age of whatever is already stored — for an upgrade, which is not a new find. */
        savedAtMs: Long? = null,
        /**
         * Whether this is a song being listened to. False for the next-track prefetch, whose
         * write is a guess: it is stored as never-played, so that at the limit it goes before
         * anything the user has actually heard — and is promoted the moment they do hear it.
         */
        played: Boolean = true,
    ) = withContext(Dispatchers.IO) {
        if (document == null) return@withContext
        migrate()
        val now = now()
        // Capped words whose time is already up are not written at all: a lookup that outlasted
        // the deadline, or an upgrade carrying an old age, must not put them back.
        if (isCapped(document) && now > expiryOf(savedAtMs ?: now, document)) return@withContext
        runCatching {
            directory.mkdirs()
            val target = fileFor(key)
            // Written beside the entry and moved into place, so a crash mid-write leaves the old
            // entry or the new one and never half of either.
            val pending = File(directory, "${target.name}.${System.nanoTime()}$PENDING")
            pending.writeText(
                json.encodeToString(
                    Entry(
                        savedAtMs = savedAtMs ?: now,
                        document = document,
                        outcomes = outcomes.mapValues { (_, outcome) -> outcome.name },
                        outcomesAtMs = now,
                    ),
                ),
            )
            try {
                locked {
                    // Checked again now the lock is held: waiting for it can outlast a deadline
                    // that was still ahead when the write began.
                    if (!isCapped(document) || now() <= expiryOf(savedAtMs ?: now, document)) {
                        // When this replaces an entry, what it was last played is the old file's,
                        // and a speculative write must not erase it: refreshing stale words for a
                        // song someone listens to is not a reason to make it first out.
                        val playedBefore = if (!played) target.takeIf { it.exists() }?.lastModified() ?: 0L else 0L
                        Files.move(pending.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
                        if (!played) {
                            // Nothing played it yet, so it ranks behind every song that has been —
                            // a fixed oldest rank rather than a date, which a song last played
                            // years ago would otherwise beat.
                            target.setLastModified(playedBefore.takeIf { it > 0L } ?: NEVER_PLAYED_AT)
                        }
                    }
                }
            } finally {
                // Moved into place, it is no longer here; anything else, it must not stay.
                pending.delete()
            }
            // A prefetch deliberately does not prune. Its entry is ranked below every played song,
            // so a prune here would either delete the words it just fetched — leaving the listener
            // with nothing when that track starts and the connection has since gone — or evict a
            // song they chose to make room for a guess. Neither is right; the cache sits an entry
            // or two over until the next real play or the daily sweep, which both prune.
            if (played) prune()
        }
        Unit
    }

    /** Forget what is held for [key]. Under the lock like every other deletion. */
    suspend fun remove(key: String) = withContext(Dispatchers.IO) {
        migrate()
        locked { fileFor(key).delete() }
        Unit
    }

    /**
     * Delete every entry whose source caps how long it may be kept and whose time is up, and
     * return how many went.
     *
     * [get] already refuses such an entry, but only for a track that is played again; one that
     * never is would sit on disk indefinitely. Spicy Lyrics' terms make that a breach rather than
     * untidiness — a contributor's withdrawal only takes effect when stale copies are gone — so
     * the cap is enforced here, each time the app starts, whether or not anything is looked up.
     *
     * Only capped words. An old answer from any other source is left where it is: it is what a
     * song played with no connection still has to show.
     */
    suspend fun sweep(): Int = withContext(Dispatchers.IO) {
        migrate()
        val now = now()
        var removed = 0
        directory.listFiles()?.forEach { file ->
            if (file.name.endsWith(PENDING)) {
                // A write in flight is left alone; one abandoned by a crash is cleared.
                if (now - file.lastModified() > ABANDONED_MS) file.delete()
                return@forEach
            }
            if (!file.name.endsWith(ENTRY)) return@forEach
            // Read and deleted under the lock a write takes to replace an entry, so the file
            // removed is the one that was judged and never a fresh answer saved in between.
            locked {
                if (!file.exists()) return@locked
                val entry = runCatching { json.decodeFromString<Entry>(file.readText()) }.getOrNull()
                val document = entry?.document
                // Unreadable, or a miss an older version stored: get() would delete it too.
                val gone = document == null || (isCapped(document) && now > expiryOf(entry.savedAtMs, document))
                if (gone && file.delete()) removed++
            }
        }
        // Expired words first, then the limit: an upgrade can move in a cache from the old
        // location, where the bound was five hundred entries rather than a number of bytes, and
        // nothing else would trim it for someone who only replays what they already have.
        prune()
        removed
    }

    private var sweptAtMs: Long? = null

    /** [sweep], at most once a day: for a caller that asks every time the app is opened. */
    suspend fun sweepIfDue(): Int {
        val due = synchronized(this) {
            val now = now()
            val last = sweptAtMs
            (last == null || now - last !in 0 until SWEEP_INTERVAL_MS).also { if (it) sweptAtMs = now }
        }
        return if (due) sweep() else 0
    }

    /** Runs [block] with the cache's lock held, across every instance in the process. */
    private inline fun <T> locked(block: () -> T): T = synchronized(LOCK, block)

    /**
     * Drop every cached document that came from [providerId], and return how many went.
     *
     * For a source that is no longer part of the app: its words must not keep being shown from the
     * cache for a month after the integration is gone. What other sources said about those tracks
     * is kept, so the next lookup asks only where it needs to. Null when the pass was incomplete.
     */
    suspend fun forget(providerId: String): Int? = withContext(Dispatchers.IO) {
        migrate()
        // No directory is an empty cache; one that cannot be listed is a pass that did not happen.
        if (!directory.exists()) return@withContext 0
        val files = directory.listFiles() ?: return@withContext null
        var removed = 0
        var complete = true
        files.filter { it.name.endsWith(ENTRY) }.forEach { file ->
            runCatching {
                locked {
                    if (!file.exists()) return@locked
                    val entry = runCatching { json.decodeFromString<Entry>(file.readText()) }.getOrNull()
                    when {
                        // Unreadable, so whose words it holds cannot be told: it goes, as it
                        // would on being read.
                        entry == null -> if (!file.delete()) complete = false
                        entry.document?.providerId == providerId -> if (file.delete()) removed++ else complete = false
                    }
                }
            }.onFailure { complete = false }
        }
        // Null when an entry could not be looked at or removed, so the caller knows to come back.
        removed.takeIf { complete }
    }

    suspend fun clear() = withContext(Dispatchers.IO) {
        migrate()
        directory.listFiles()?.forEach { it.delete() }
        Unit
    }

    suspend fun sizeBytes(): Long = withContext(Dispatchers.IO) {
        migrate()
        directory.listFiles()?.sumOf { it.length() } ?: 0L
    }

    /**
     * Keep the cache inside its limit by dropping the least recently played first.
     *
     * Least recently *played*, not oldest found: [read] touches a file every time its song comes
     * round, so a favourite kept for a year outlives a track played once last week. That is the
     * behaviour someone keeping lyrics for offline wants — the songs they actually play are the
     * ones that survive.
     *
     * A limit of zero means no limit, for anyone who would rather decide by hand.
     */
    private fun prune() = locked {
        val limit = limitBytes()
        if (limit <= 0L) return@locked
        val files = directory.listFiles()?.filter { it.name.endsWith(ENTRY) } ?: return@locked
        var total = files.sumOf { it.length() }
        if (total <= limit) return@locked
        for (file in files.sortedBy { it.lastModified() }) {
            if (total <= limit) break
            val size = file.length()
            if (file.delete()) total -= size
        }
    }

    /**
     * Bring the cache inside its limit now, rather than at the next write.
     *
     * For the moment the limit is lowered: until this ran, someone who moved from no limit to the
     * smallest one stayed over it for as long as they played nothing new, which is precisely when
     * they were trying to free the space.
     */
    suspend fun enforceLimit() = withContext(Dispatchers.IO) {
        migrate()
        prune()
    }

    /**
     * Every entry a backup may carry, by file name, as the JSON on disk.
     *
     * **Spicy Lyrics' words are left out, always.** Their terms lend them for twenty-eight days and
     * forbid redistribution; a file in the user's Downloads folder is neither bounded nor private,
     * and restoring one a year later would be keeping words whose time was up long ago. Anything
     * else a source gave with a deadline goes the same way, for the same reason.
     *
     * Bounded by [budgetBytes], most recently played first. A backup is built in memory, escaped
     * into a second string and then encoded to bytes, so a cache kept at a quarter of a gigabyte
     * would want several times that at once and fail on a modest phone — and the file would then
     * have to be parsed whole to be read back. Better to carry the songs most likely to be wanted
     * and say how many that was than to offer a backup that cannot be written or restored.
     */
    suspend fun exportable(budgetBytes: Long = EXPORT_BUDGET_BYTES): Map<String, String> =
        withContext(Dispatchers.IO) {
            migrate()
            val out = LinkedHashMap<String, String>()
            var total = 0L
            val files = directory.listFiles()?.filter { it.name.endsWith(ENTRY) }
                ?.sortedByDescending { it.lastModified() }
                .orEmpty()
            for (file in files) {
                locked {
                    val text = runCatching { file.readText() }.getOrNull() ?: return@locked
                    val entry = runCatching { json.decodeFromString<Entry>(text) }.getOrNull() ?: return@locked
                    val document = entry.document ?: return@locked
                    if (isCapped(document)) return@locked
                    if (document.providerId in RETIRED_PROVIDERS) return@locked
                    // Re-encoded so the backup carries when this was last played; on disk that
                    // is the file's modified time, and a restored file would not have it.
                    val carried = runCatching {
                        json.encodeToString(entry.copy(playedAtMs = file.lastModified()))
                    }.getOrNull() ?: return@locked
                    // Budgeted by what it will actually cost: UTF-8 bytes, not characters — a song
                    // in Japanese is three bytes a character — plus the escaping the outer JSON
                    // adds. Counting characters let a non-ASCII cache produce a file several times
                    // the size this promises.
                    val cost = encodedSize(carried)
                    if (total + cost > budgetBytes) return@locked
                    total += cost
                    out[file.name] = carried
                }
            }
            out
        }

    /**
     * Put back what [exportable] wrote, and return how many entries arrived.
     *
     * An entry already here is kept: it was found by this install and may be newer than the file's.
     * Anything unreadable, capped, or from a source since removed is dropped rather than written,
     * so a backup carried across a version that lost a provider cannot resurrect it.
     */
    suspend fun restore(entries: Map<String, String>): Int = withContext(Dispatchers.IO) {
        migrate()
        val arrived = ArrayList<File>()
        directory.mkdirs()
        for ((name, text) in entries) {
            // The name is ours to generate, so anything that is not a plain entry file is refused
            // rather than trusted: a backup is a file the user could have edited.
            if (!name.endsWith(ENTRY) || name.length != SHA1_HEX + ENTRY.length) continue
            if (!name.removeSuffix(ENTRY).all { it in '0'..'9' || it in 'a'..'f' }) continue
            val entry = runCatching { json.decodeFromString<Entry>(text) }.getOrNull() ?: continue
            val document = entry.document ?: continue
            if (isCapped(document) || document.providerId in RETIRED_PROVIDERS) continue
            locked {
                val target = File(directory, name)
                // An entry already here is kept — unless it cannot be read, in which case it is
                // no use to anybody and the backup's copy is strictly better.
                val occupied = target.exists() &&
                    runCatching { json.decodeFromString<Entry>(target.readText()).document }.getOrNull() != null
                if (!occupied && writeEntry(target, text)) {
                    // The time this song was last played, as the backup recorded it — so a
                    // favourite found a year ago and played yesterday keeps its place, and does not
                    // lose it to something found last week and never played again. Falling back to
                    // when the words were found, for a file written before that was carried.
                    // Never "now": every import would then look played-a-moment-ago and a prune
                    // straight after would drop what this phone has really been playing.
                    val played = entry.playedAtMs.takeIf { it > 0L } ?: entry.savedAtMs
                    target.setLastModified(played.coerceAtLeast(1L))
                    arrived += target
                }
            }
        }
        prune()
        // Counted after the prune, so a restore that overran the limit reports what is actually
        // there rather than what was briefly written.
        arrived.count { it.exists() }
    }

    /**
     * Write [text] as the entry at [target], through a file beside it.
     *
     * The same care [put] takes, for the same reason: a write cut off by a full disk or a process
     * that dies would otherwise leave a half-written entry under the final name, which [restore]
     * would then skip as "already here" on every retry — the song unavailable offline precisely
     * because an earlier attempt to save it failed.
     */
    private fun writeEntry(target: File, text: String): Boolean {
        val pending = File(directory, "${target.name}.${System.nanoTime()}$PENDING")
        return runCatching {
            pending.writeText(text)
            Files.move(pending.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            true
        }.getOrElse {
            pending.delete()
            false
        }
    }

    private fun fileFor(key: String): File = File(directory, "${sha1(key)}$ENTRY")

    private fun sha1(value: String): String =
        MessageDigest.getInstance("SHA-1")
            .digest(value.toByteArray())
            .joinToString("") { "%02x".format(it) }

    sealed interface Result {
        data class Hit(
            val document: LyricsDocument,
            /** When the words were found, so an upgrade can keep the age rather than reset it. */
            val savedAtMs: Long = 0L,
            /** What each source said when this was cached. Empty for an entry written before this. */
            val outcomes: Map<String, Outcome> = emptyMap(),
            val outcomesAtMs: Long = 0L,
            /**
             * True when the entry is past its thirty days: worth replacing when the sources can be
             * reached, and still the right thing to show when they cannot.
             */
            val stale: Boolean = false,
        ) : Result
    }

    companion object {
        /** Sources the app has removed. What they left in the cache is dropped on sight. */
        val RETIRED_PROVIDERS = setOf("musixmatch")

        private val POSITIVE_TTL_MS = TimeUnit.DAYS.toMillis(30)

        private const val ENTRY = ".json"

        /** Length of the hex digest [fileFor] names an entry with, which [restore] insists on. */
        private const val SHA1_HEX = 40

        /**
         * What a song nobody has played yet is dated: the oldest a file can be, so it is always
         * first out. A date behind the present would not do — a song last played three years ago
         * is still a song someone played.
         */
        private const val NEVER_PLAYED_AT = 1L

        /**
         * What [text] will cost in the backup: its UTF-8 bytes, plus the one byte JSON escaping
         * adds for each quote and backslash and the five for each control character.
         */
        internal fun encodedSize(text: String): Long {
            var extra = 0L
            for (character in text) {
                when {
                    character == '"' || character == '\\' -> extra += 1
                    character < ' ' -> extra += 5
                }
            }
            return text.toByteArray(Charsets.UTF_8).size + extra
        }

        /**
         * How much of the cache one backup may carry.
         *
         * Not the cache's own limit: this one is bounded by memory rather than disk, because the
         * file is held whole several times over on the way out and on the way back.
         */
        const val EXPORT_BUDGET_BYTES = 25L * 1024 * 1024
        private const val PENDING = ".pending"
        private val LOCK = Any()
        private val ABANDONED_MS = TimeUnit.MINUTES.toMillis(10)
        private val SWEEP_INTERVAL_MS = TimeUnit.DAYS.toMillis(1)

        /**
         * How long words from Spicy Lyrics are kept. Its terms say thirty days at the outside, and
         * the sweep that enforces it runs when the app starts, so the cap sits two days inside the
         * limit rather than on it.
         */
        private val SPICY_TTL_MS = TimeUnit.DAYS.toMillis(28)

        /**
         * Whether the words' source limits how long a copy may exist, as opposed to the cache
         * merely preferring a fresh one: Spicy Lyrics' words, or any a server sent with a deadline.
         */
        internal fun isCapped(document: LyricsDocument): Boolean =
            SpicyLyricsProvider.supplied(document) || document.expiresAtMs != null

        /**
         * When a document saved at [savedAtMs] is past its time: the cache's own thirty days, the
         * shorter life of Spicy Lyrics' words, or the moment the document itself names, whichever
         * is first.
         */
        internal fun expiryOf(savedAtMs: Long, document: LyricsDocument): Long {
            val life = if (SpicyLyricsProvider.supplied(document)) SPICY_TTL_MS else POSITIVE_TTL_MS
            return minOf(savedAtMs + life, document.expiresAtMs ?: Long.MAX_VALUE)
        }
        /**
         * The limits offered, in bytes, and the default.
         *
         * An entry is tens of kilobytes, so 50 MB is on the order of a thousand songs — more than
         * most people play, which is the point: the limit should bite for the person who listens
         * to everything, not for the person keeping an album for a flight.
         */
        val LIMIT_CHOICES = listOf(0L, 25L, 50L, 100L, 250L).map { it * 1024 * 1024 }
        val DEFAULT_LIMIT_BYTES = 50L * 1024 * 1024
    }
}
