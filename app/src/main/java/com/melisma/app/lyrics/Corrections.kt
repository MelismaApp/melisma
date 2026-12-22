package com.melisma.app.lyrics

import com.melisma.app.lyrics.romanize.HanFold
import com.melisma.app.lyrics.romanize.Kana
import com.melisma.app.settings.ChineseReading
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import kotlin.math.abs

/**
 * What the listener has said about how songs are read, each with when they said it.
 *
 * One record rather than a setting per kind, because it leaves the phone: it is exported, uploaded
 * to the cache server by hand, and comes back from it to every other phone. Two copies are combined
 * item by item with the newer winning, so the same file can be uploaded twice and an old one cannot
 * undo a newer choice. Taking a choice back is therefore kept as a choice, with a null value: an
 * item merely missing would be filled in again by the next copy that still had it.
 *
 * No lyrics in it. A line is its digest, and a reading names only the characters it is for.
 */
data class Corrections(
    val songs: List<SongCorrections> = emptyList(),
    /** Readings for every song. */
    val everywhere: List<ReadingFix> = emptyList(),
) {

    val isEmpty: Boolean get() = songs.isEmpty() && everywhere.isEmpty()

    /** Everything held about [song], under whichever of its names it was recorded. */
    fun forSong(song: SongIdentity): SongCorrections? =
        songs.filter { it.song.isSameSongAs(song) }.reduceOrNull(SongCorrections::mergedWith)

    fun mergedWith(other: Corrections): Corrections {
        val merged = songs.toMutableList()
        for (incoming in other.songs) {
            val at = merged.indexOfFirst { it.song.canHold(incoming.song) }
            if (at < 0) merged += incoming else merged[at] = merged[at].mergedWith(incoming)
        }
        return Corrections(merged, newest(everywhere + other.everywhere))
    }

    /** This with [change] made to [song]'s entry, which is begun if there is none. */
    fun withSong(song: SongIdentity, change: (SongCorrections) -> SongCorrections): Corrections {
        val at = songs.indexOfFirst { it.song.canHold(song) }
        if (at < 0) return copy(songs = songs + change(SongCorrections(song)))
        val known = songs[at].let { it.copy(song = it.song.filledFrom(song)) }
        return copy(songs = songs.toMutableList().also { it[at] = change(known) })
    }

    fun toJson(exportedAt: Long? = null): String = buildJsonObject {
        put("format", FORMAT)
        put("version", VERSION)
        exportedAt?.let { put("exportedAt", it) }
        put("songs", JsonArray(songs.map(SongCorrections::toJson)))
        put("everywhere", JsonArray(everywhere.map(ReadingFix::toJson)))
    }.toString()

    companion object {
        const val FORMAT = "melisma-corrections"
        const val VERSION = 1

        /** The newest of each item. On a tie the first stands. */
        internal fun newest(fixes: List<ReadingFix>): List<ReadingFix> {
            val out = LinkedHashMap<String, ReadingFix>()
            for (fix in fixes) if (out[fix.id].let { it == null || fix.at > it.at }) out[fix.id] = fix
            return out.values.toList()
        }

        /** Null when [text] is not one of these. An item that makes no sense is skipped by itself. */
        fun fromJson(text: String): Corrections? = runCatching {
            val root = Json.parseToJsonElement(text).jsonObject
            if (root.text("format") != FORMAT || (root.number("version") ?: 0) > VERSION) return null
            val songs = root.objects("songs").mapNotNull { runCatching { SongCorrections.fromJson(it) }.getOrNull() }
            val everywhere = root.objects("everywhere").mapNotNull { runCatching { ReadingFix.fromJson(it) }.getOrNull() }
            Corrections(songs = songs, everywhere = newest(everywhere)).let { read ->
                // Two entries for one song in a file made elsewhere are one song here.
                Corrections(everywhere = read.everywhere).mergedWith(read.copy(everywhere = emptyList()))
            }
        }.getOrNull()
    }
}

/** A value and when it was chosen; null is the choice to have none. */
data class Chosen<T : Any>(val value: T?, val at: Long)

private fun <T : Any> newer(a: Chosen<T>?, b: Chosen<T>?): Chosen<T>? =
    if (a == null || (b != null && b.at > a.at)) b else a

/** The ways a song is recognised, on this phone and on others: any that are known. */
data class SongIdentity(
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val durationMs: Long = 0,
    val spotifyId: String? = null,
    val isrc: String? = null,
) {
    fun isSameSongAs(other: SongIdentity): Boolean {
        // Either id says two are one song. Neither says they are two: a single and its album, or a
        // song put out again, have an id each and are sung the same.
        if (isrc != null && isrc == other.isrc) return true
        if (spotifyId != null && spotifyId == other.spotifyId) return true
        if (title.isBlank() || !title.trim().equals(other.title.trim(), ignoreCase = true)) return false
        if (!artist.trim().equals(other.artist.trim(), ignoreCase = true)) return false
        // Players disagree by a second or so about how long a song is; a live version does not.
        return durationMs <= 0 || other.durationMs <= 0 || abs(durationMs - other.durationMs) <= 3_000
    }

    /**
     * Whether one entry can stand for both without forgetting an id either is known by. A single and
     * its album stay two entries, each found by its own, and [Corrections.forSong] reads them as one.
     */
    fun canHold(other: SongIdentity): Boolean = isSameSongAs(other) &&
        (spotifyId == null || other.spotifyId == null || spotifyId == other.spotifyId) &&
        (isrc == null || other.isrc == null || isrc == other.isrc)

    fun filledFrom(other: SongIdentity) = SongIdentity(
        title = title.ifBlank { other.title },
        artist = artist.ifBlank { other.artist },
        album = album.ifBlank { other.album },
        durationMs = if (durationMs > 0) durationMs else other.durationMs,
        spotifyId = spotifyId ?: other.spotifyId,
        isrc = isrc ?: other.isrc,
    )

    companion object {
        /** An ISRC as everyone else writes it: some sources put hyphens in, and some small letters. */
        fun plainIsrc(isrc: String?): String? = isrc?.replace("-", "")?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }

        /** What a lyrics cache key says about its song: all there is for a choice made before this record. */
        fun ofKey(key: String): SongIdentity {
            if (key.startsWith("sp:")) return SongIdentity(spotifyId = key.removePrefix("sp:"))
            val parts = key.split('|')
            if (parts.size < 3) return SongIdentity(title = key)
            return SongIdentity(
                title = parts.dropLast(2).joinToString("|"),
                artist = parts[parts.size - 2],
                durationMs = (parts.last().toLongOrNull() ?: 0) * 2_000,
            )
        }
    }
}

data class SongCorrections(
    val song: SongIdentity,
    /** The language the whole song is read in; null inside is Auto. */
    val language: Chosen<ChineseReading>? = null,
    /** Lines read in another, by [com.melisma.app.lyrics.romanize.lineKey]. */
    val lines: Map<String, Chosen<ChineseReading>> = emptyMap(),
    val readings: List<ReadingFix> = emptyList(),
) {
    fun mergedWith(other: SongCorrections) = SongCorrections(
        song = song.filledFrom(other.song),
        language = newer(language, other.language),
        lines = (lines.keys + other.lines.keys).associateWith { newer(lines[it], other.lines[it])!! },
        readings = Corrections.newest(readings + other.readings),
    )

    fun toJson(): JsonObject = buildJsonObject {
        put("title", song.title)
        put("artist", song.artist)
        if (song.album.isNotBlank()) put("album", song.album)
        if (song.durationMs > 0) put("durationMs", song.durationMs)
        song.spotifyId?.let { put("spotifyId", it) }
        song.isrc?.let { put("isrc", it) }
        language?.let { chosen -> put("language", buildJsonObject { putChosen(chosen) }) }
        if (lines.isNotEmpty()) {
            put(
                "lines",
                JsonArray(
                    lines.map { (line, chosen) ->
                        buildJsonObject {
                            put("line", line)
                            putChosen(chosen)
                        }
                    },
                ),
            )
        }
        if (readings.isNotEmpty()) put("readings", JsonArray(readings.map(ReadingFix::toJson)))
    }

    private fun JsonObjectBuilder.putChosen(chosen: Chosen<ChineseReading>) {
        put("language", chosen.value?.tag?.let(::JsonPrimitive) ?: JsonNull)
        put("at", chosen.at)
    }

    companion object {
        fun fromJson(json: JsonObject): SongCorrections? {
            val song = SongIdentity(
                title = json.text("title").orEmpty(),
                artist = json.text("artist").orEmpty(),
                album = json.text("album").orEmpty(),
                durationMs = json.number("durationMs") ?: 0,
                spotifyId = json.text("spotifyId"),
                isrc = SongIdentity.plainIsrc(json.text("isrc")),
            )
            if (song.title.isBlank() && song.spotifyId == null && song.isrc == null) return null
            return SongCorrections(
                song = song,
                language = (json["language"] as? JsonObject)?.let(::chosen),
                lines = json.objects("lines").mapNotNull { line ->
                    val key = line.text("line") ?: return@mapNotNull null
                    chosen(line)?.let { key to it }
                }.toMap(),
                readings = Corrections.newest(json.objects("readings").mapNotNull(ReadingFix::fromJson)),
            )
        }

        private fun chosen(json: JsonObject): Chosen<ChineseReading>? {
            val at = json.number("at") ?: return null
            val tag = json.text("language")
            // A language this version does not know is not the same as none.
            val value = if (tag == null) null else languageOf(tag) ?: return null
            return Chosen(value, at)
        }
    }
}

/** The languages a reading can be corrected in. A Japanese one is no choice of [ChineseReading]: its song decides it. */
enum class SpokenLanguage(val tag: String) {
    MANDARIN("zh"),
    HOKKIEN("nan"),
    CANTONESE("yue"),
    JAPANESE("ja"),
}

/** What Chinese read as this is spoken as; Mandarin while nothing has said otherwise. */
val ChineseReading.spoken: SpokenLanguage
    get() = when (this) {
        ChineseReading.HOKKIEN -> SpokenLanguage.HOKKIEN
        ChineseReading.CANTONESE -> SpokenLanguage.CANTONESE
        ChineseReading.AUTO, ChineseReading.MANDARIN -> SpokenLanguage.MANDARIN
    }

/**
 * How some characters are said, in one place, one song or every song.
 *
 * [reading] is in the language's plain spelling whatever is shown — pinyin with tone marks, Tâi-lô,
 * or Jyutping — a syllable per character with spaces between. A Japanese one is hiragana for the
 * whole of [text], because a word's reading does not divide among its characters: 今日 is きょう.
 * Null takes the correction back.
 *
 * A single character for a whole song or for every song is only changed where the app would have
 * said [from]. 了 said *liǎo* rather than *le* leaves 了解 alone, and the other way about.
 */
data class ReadingFix(
    val language: SpokenLanguage,
    val text: String,
    val from: String?,
    val reading: String?,
    val at: Long,
    /** For one place: the line, and which of its letters and digits [text] begins at. */
    val line: String? = null,
    val position: Int? = null,
) {
    /** What makes two of these the same item, whichever phone each was made on. */
    val id: String
        get() = listOf(language.tag, folded, line ?: from.takeIf { text.length == 1 }, position).joinToString("|")

    /** Chinese comes in two scripts and is one word in both. Japanese has 後 and 后 as two. */
    val folded: String get() = if (language == SpokenLanguage.JAPANESE) text else HanFold.fold(text)

    fun toJson(): JsonObject = buildJsonObject {
        put("language", language.tag)
        put("text", text)
        from?.let { put("from", it) }
        put("reading", reading?.let(::JsonPrimitive) ?: JsonNull)
        line?.let { put("line", it) }
        position?.let { put("position", it) }
        put("at", at)
    }

    companion object {
        fun fromJson(json: JsonObject): ReadingFix? {
            val text = json.text("text")?.takeIf { it.length <= MAX_TEXT } ?: return null
            val given = json["reading"]
            val reading = if (given == null || given is JsonNull) null else json.text("reading") ?: return null
            // Checked here because this comes from other phones, and what is drawn trusts it.
            val tag = json.text("language")
            val language = SpokenLanguage.entries.firstOrNull { it.tag == tag } ?: return null
            if (reading != null && !fits(reading, text, language)) return null
            val line = json.text("line")
            val position = json["position"]?.jsonPrimitive?.intOrNull
            if ((line == null) != (position == null)) return null
            return ReadingFix(
                language = language,
                text = text,
                from = json.text("from"),
                reading = reading,
                at = json.number("at") ?: return null,
                line = line,
                position = position,
            )
        }

        private fun fits(reading: String, text: String, language: SpokenLanguage): Boolean {
            if (language == SpokenLanguage.JAPANESE) return Kana.isReading(reading)
            val syllables = reading.split(' ')
            return syllables.size == text.length && syllables.all(syllable::matches)
        }

        const val MAX_TEXT = 12

        /** Letters with whatever marks they carry, and a tone number for Jyutping. */
        private val syllable = Regex("[\\p{L}\\p{M}]{1,12}[0-9]?")
    }
}

/** The corrections that apply to one song, in the order they are tried: a place, the song, every song. */
data class SongRules(
    val lines: Map<String, ChineseReading> = emptyMap(),
    val fixes: List<ReadingFix> = emptyList(),
) {
    companion object {
        val NONE = SongRules()

        /** What was said on this [phone] stands over what the [server] sent for the same thing. */
        fun of(phone: Corrections, server: Corrections, song: SongIdentity): SongRules {
            val here = phone.forSong(song)
            val there = server.forSong(song)
            fun choose(ours: List<ReadingFix>?, theirs: List<ReadingFix>?) =
                (theirs.orEmpty().associateBy { it.id } + ours.orEmpty().associateBy { it.id }).values
                    .filter { it.reading != null }
                    // The longer of two first: 好了 says more than 了.
                    .sortedWith(compareBy({ it.line == null }, { -it.text.length }))
            return SongRules(
                lines = (there?.lines.orEmpty() + here?.lines.orEmpty())
                    .mapNotNull { (line, chosen) -> chosen.value?.let { line to it } }.toMap(),
                fixes = choose(here?.readings, there?.readings) + choose(phone.everywhere, server.everywhere),
            )
        }
    }
}

/** ISO 639, as the cache server speaks it. Null for Auto, which is no language. */
val ChineseReading.tag: String?
    get() = when (this) {
        ChineseReading.AUTO -> null
        ChineseReading.MANDARIN -> "zh"
        ChineseReading.HOKKIEN -> "nan"
        ChineseReading.CANTONESE -> "yue"
    }

private fun languageOf(tag: String): ChineseReading? = ChineseReading.entries.firstOrNull { it.tag == tag }

private fun JsonObject.text(key: String): String? =
    runCatching { get(key)?.jsonPrimitive?.contentOrNull }.getOrNull()?.takeIf { it.isNotBlank() }

private fun JsonObject.number(key: String): Long? = runCatching { get(key)?.jsonPrimitive?.longOrNull }.getOrNull()

private fun JsonObject.objects(key: String): List<JsonObject> =
    runCatching { get(key)?.jsonArray }.getOrNull().orEmpty().mapNotNull { it as? JsonObject }
