package com.melisma.app.lyrics.translate

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest

/**
 * Finished translations kept on disk, so playing a song again does not translate it again.
 *
 * On a television the model takes seconds to wake and then half a minute to get through a song, so a
 * replay is worth remembering. What is kept is the translator's own output for lines of lyrics, so the
 * caller decides whose lyrics may be kept at all — words that a source lends for a limited time are
 * never offered here. It lives in `cacheDir`: nothing in it cannot be made again, Android may take the
 * space back, and backups do not reach it (the backup rules are include-lists and name neither
 * directory). [clear] is part of clearing the lyrics cache.
 *
 * One file per song and language pair, named by a digest of the lines and both languages — the words
 * themselves are never in a file name — holding a translation for each distinct line, in order, with an
 * empty string for one not made yet. Bounded to [limitBytes]; the least recently used go first.
 */
class TranslationStore(
    context: Context,
    private val limitBytes: Long = DEFAULT_LIMIT_BYTES,
) {
    private val directory = File(context.cacheDir, "translations")
    private val json = Json
    private val serializer = ListSerializer(String.serializer())

    /** What [key] holds, one per line it was made for, or null when there is nothing usable. */
    suspend fun get(key: String, lines: Int): List<String>? = withContext(Dispatchers.IO) {
        val file = File(directory, "$key$EXTENSION")
        runCatching {
            if (!file.isFile) return@runCatching null
            val stored = json.decodeFromString(serializer, file.readText())
            if (stored.size != lines) {
                // Cannot be this song's, whatever its name says.
                file.delete()
                return@runCatching null
            }
            file.setLastModified(System.currentTimeMillis())
            stored
        }.getOrNull()
    }

    /** Counts [clear]s. Work notes it when it starts, so that [put] can tell it has been cleared since. */
    @Volatile
    var generation = 0
        private set

    /** Keeps [translations], unless the store was cleared after [since]. */
    suspend fun put(key: String, translations: List<String>, since: Int = generation) = withContext(Dispatchers.IO) {
        synchronized(this@TranslationStore) {
            if (since == generation) write(key, translations)
        }
    }

    private fun write(key: String, translations: List<String>) {
        runCatching {
            directory.mkdirs()
            val target = File(directory, "$key$EXTENSION")
            val partial = File(directory, "$key$PENDING")
            partial.writeText(json.encodeToString(serializer, translations))
            if (!partial.renameTo(target)) partial.delete()
            prune()
        }
    }

    suspend fun clear() = withContext(Dispatchers.IO) {
        synchronized(this@TranslationStore) {
            generation++
            directory.listFiles()?.forEach { it.delete() }
        }
        Unit
    }

    /** Drops the least recently used until what is left is three quarters of the limit. */
    private fun prune() {
        val files = directory.listFiles()?.filter { it.name.endsWith(EXTENSION) }.orEmpty()
        var total = files.sumOf { it.length() }
        if (total <= limitBytes) return
        for (file in files.sortedBy { it.lastModified() }) {
            if (total <= limitBytes / 4 * 3) break
            total -= file.length()
            file.delete()
        }
    }

    companion object {
        private const val EXTENSION = ".json"
        private const val PENDING = ".pending"
        const val DEFAULT_LIMIT_BYTES = 4L * 1024 * 1024

        /** The name for translating [lines] from [source] into [target]. */
        fun keyOf(source: String, target: String, lines: List<String>): String {
            val digest = MessageDigest.getInstance("SHA-256")
            digest.update("$source\u0001$target\u0001${lines.size}".toByteArray())
            for (line in lines) {
                digest.update(0)
                digest.update(line.toByteArray())
            }
            return digest.digest().joinToString("") { "%02x".format(it) }.take(40)
        }
    }
}
