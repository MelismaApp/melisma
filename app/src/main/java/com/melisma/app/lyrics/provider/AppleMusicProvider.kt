package com.melisma.app.lyrics.provider

import com.melisma.app.lyrics.model.LyricsDocument
import com.melisma.app.lyrics.parse.TtmlParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * Apple Music — the best lyrics data that exists, when you have access to it.
 *
 * Its `syllable-lyrics` endpoint returns the same TTML that drives Apple's own karaoke
 * view: per-syllable timings, duet agents, background vocals, and — the part nothing
 * else offers officially — hand-made romanizations and translations attached to the
 * lines they belong to. That TTML goes straight into [TtmlParser], which was written for
 * this dialect.
 *
 * It needs two things the user has to supply, because Apple issues them to its own web
 * player rather than to third parties:
 *
 * - a **developer token** (a JWT), and
 * - a **music user token**, which requires an active subscription.
 *
 * Without both, the provider stays dormant.
 */
class AppleMusicProvider(private val credentials: ProviderCredentials) : LyricsProvider {

    override val id = "applemusic"
    override val displayName = "Apple Music"
    override val canBeWordSynced = true

    override val isConfigured: Boolean
        get() = !credentials.appleDeveloperToken.isNullOrBlank() &&
            !credentials.appleMusicUserToken.isNullOrBlank()

    override suspend fun fetch(request: LyricsRequest): LyricsDocument? =
        withContext(Dispatchers.IO) {
            if (!isConfigured) return@withContext null
            val song = search(request) ?: return@withContext null
            spoken(song.attributes)?.let { request.onSungIn?.invoke(it) }
            if (song.attributes?.get("hasLyrics")?.jsonPrimitive?.booleanOrNull == false) return@withContext null

            // Syllable first — it is the whole reason to come here. The line-level
            // endpoint is the fallback for tracks Apple has not timed by word.
            listOf("syllable-lyrics", "lyrics").firstNotNullOfOrNull { kind ->
                ttml(song.id, kind, request.translateTo).firstNotNullOfOrNull { TtmlParser.parse(it, displayName, id, request.translateTo) }
            }
        }

    /** A song of the catalogue, with what it says about it. */
    private class Song(val id: String, val attributes: JsonObject?)

    private suspend fun search(request: LyricsRequest): Song? {
        val storefront = credentials.appleStorefront.ifBlank { "us" }

        // An ISRC names the recording itself, so Apple can be asked for exactly it rather than
        // for something with a similar title. No scoring needed, and no wrong-song risk.
        request.isrc?.takeIf { it.isNotBlank() }?.let { isrc ->
            val url = "$API_BASE/v1/catalog/$storefront/songs" +
                "?filter[isrc]=${Http.encode(isrc)}&limit=1"
            Http.get(url, headers()) { body ->
                runCatching {
                    Json.parseToJsonElement(body).jsonObject["data"]?.jsonArray
                        ?.firstOrNull()?.jsonObject
                        ?.let { song -> song["id"]?.jsonPrimitive?.contentOrNull?.let { Song(it, song["attributes"]?.jsonObject) } }
                }.getOrNull()
            }?.let { return it }
        }

        val queries = buildList {
            if (request.artist.isNotBlank()) add("${request.title} ${request.primaryArtist}")
            if (request.cleanTitle != request.title) {
                add("${request.cleanTitle} ${request.primaryArtist}".trim())
            }
            add(request.title)
        }.distinct()

        for (query in queries) {
            val url = "$API_BASE/v1/catalog/$storefront/search" +
                "?term=${Http.encode(query)}&types=songs&limit=10"

            val songs = Http.get(url, headers()) { body ->
                runCatching {
                    Json.parseToJsonElement(body).jsonObject["results"]
                        ?.jsonObject?.get("songs")
                        ?.jsonObject?.get("data")?.jsonArray
                }.getOrNull()
            } ?: continue

            var best: Song? = null
            var bestScore = 0f
            var bestIsrc: String? = null
            for (element in songs) {
                val song = runCatching { element.jsonObject }.getOrNull() ?: continue
                val songId = song["id"]?.jsonPrimitive?.contentOrNull ?: continue
                val attributes = song["attributes"]?.jsonObject ?: continue
                val name = attributes["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val artist = attributes["artistName"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val duration = attributes["durationInMillis"]?.jsonPrimitive?.longOrNull
                    ?: (attributes["durationInMillis"]?.jsonPrimitive?.intOrNull?.toLong() ?: 0L)

                val score = Matching.score(request, name, artist, duration)
                if (score > bestScore) {
                    bestScore = score
                    best = Song(songId, attributes)
                    bestIsrc = attributes["isrc"]?.jsonPrimitive?.contentOrNull
                }
            }
            if (best != null && bestScore >= Matching.MATCH_THRESHOLD) {
                // Reported before returning, and whether or not the lyrics turn out to exist: the
                // identity is worth keeping either way, and this was the request that had it.
                bestIsrc?.takeIf { it.isNotBlank() }?.let { request.onIsrc?.invoke(it) }
                return best
            }
        }
        return null
    }

    private suspend fun ttml(songId: String, relationship: String, translateTo: String): List<String> {
        val storefront = credentials.appleStorefront.ifBlank { "us" }
        // Without these it leaves the romanization and the translation out. A language it has no
        // translation to is as good as none.
        val url = "$API_BASE/v1/catalog/$storefront/songs/$songId/$relationship?extend=ttmlLocalizations&l%5Bscript%5D=en-Latn" +
            "&l%5Blyrics%5D=${Http.encode(translateTo)}"
        return Http.get(url, headers()) { body ->
            ttmlsOf(body)
        }.orEmpty()
    }

    private fun headers(): Map<String, String> = mapOf(
        "Authorization" to "Bearer ${bearerValue(credentials.appleDeveloperToken).orEmpty()}",
        "Media-User-Token" to credentials.appleMusicUserToken.orEmpty(),
        "Origin" to "https://music.apple.com",
        "Referer" to "https://music.apple.com/",
        "User-Agent" to SpotifyWebToken.WEB_USER_AGENT,
        "Accept" to "application/json",
    )

    internal companion object {
        /** What a song is sung in, from where its recording was made for: `zh-Hant-HK` is Cantonese. */
        fun spoken(attributes: JsonObject?): String? {
            val locale = attributes?.get("audioLocale")?.jsonPrimitive?.contentOrNull ?: return null
            return when {
                locale == "nan" || locale.startsWith("nan-") -> "nan"
                locale == "yue" || locale.startsWith("yue-") || locale.startsWith("zh-") && (locale.endsWith("-HK") || locale.endsWith("-MO")) -> "yue"
                locale == "zh" || locale.startsWith("zh-") || locale.startsWith("cmn") -> "zh"
                else -> null
            }
        }

        private const val API_BASE = "https://amp-api.music.apple.com"

        /**
         * The lyrics files in an answer, the one with the romanization first. Asked for with its romanization it comes as `ttmlLocalizations`,
         * by itself or under a language, and `ttml`, where there is one too, is the file without.
         */
        fun ttmlsOf(body: String): List<String> = runCatching {
            val attributes = Json.parseToJsonElement(body).jsonObject["data"]?.jsonArray
                ?.firstOrNull()?.jsonObject?.get("attributes")?.jsonObject
            val files = files(attributes?.get("ttmlLocalizations")) + files(attributes?.get("ttml"))
            files.sortedByDescending { "<transliteration" in it }
        }.getOrDefault(emptyList())

        private fun files(element: JsonElement?): List<String> = when (element) {
            is JsonPrimitive -> listOfNotNull(element.contentOrNull?.takeIf { "<tt" in it })
            is JsonObject -> element.values.flatMap(::files)
            is JsonArray -> element.flatMap(::files)
            null -> emptyList()
        }
    }
}
