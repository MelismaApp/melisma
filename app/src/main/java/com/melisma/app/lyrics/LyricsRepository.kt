package com.melisma.app.lyrics

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import com.melisma.app.lyrics.model.LineRole
import com.melisma.app.lyrics.model.LyricLine
import com.melisma.app.lyrics.model.LyricsDocument
import com.melisma.app.lyrics.model.LyricsKind
import com.melisma.app.lyrics.provider.CacheServerProvider
import com.melisma.app.lyrics.provider.LocalLyricsStore
import com.melisma.app.lyrics.provider.LyricsProvider
import com.melisma.app.lyrics.provider.LyricsRequest
import com.melisma.app.lyrics.romanize.HokkienWords
import com.melisma.app.lyrics.romanize.detectChineseReading
import com.melisma.app.lyrics.romanize.Romanizer
import com.melisma.app.lyrics.romanize.lineKey
import com.melisma.app.lyrics.translate.LyricsTranslator
import com.melisma.app.media.TrackInfo
import com.melisma.app.util.HanScripts
import com.melisma.app.util.Script
import com.melisma.app.util.containsRomanizableScript
import com.melisma.app.util.needsRomanization
import com.melisma.app.settings.CacheServerMode
import com.melisma.app.settings.ChineseReading
import com.melisma.app.settings.Settings
import com.melisma.app.settings.SettingsStore
import com.melisma.app.settings.TranslationSource
import com.melisma.app.lyrics.identity.TrackIdentifier
import com.melisma.app.media.IsrcStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.withIndex
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.plus
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Collections
import java.util.concurrent.TimeUnit

sealed interface LyricsState {
    data object Idle : LyricsState
    data object Loading : LyricsState
    data object NotFound : LyricsState
    data object Offline : LyricsState
    data class Failed(val message: String) : LyricsState

    data class Loaded(
        val document: LyricsDocument,
        /** True when a romanization exists and could be shown. */
        val romanizationAvailable: Boolean,
        /** True when a translation is on screen, or would be if it were switched on. */
        val translationAvailable: Boolean,

        /**
         * True when a translation could be had at all — supplied with the lyrics, or
         * within reach of the on-device translator. False for an English song being read
         * in English, where the button would only ever do nothing.
         */
        val translationPossible: Boolean,
        val translating: Boolean = false,
    ) : LyricsState
}

/**
 * Owns the answer to "what are the words to this, and when".
 *
 * Fetching is deliberately split from presenting: [fetchBase] asks the providers once
 * per track and caches the result, while romanization and translation are derived on
 * top and recomputed when the relevant setting changes. Turning romaji on and off
 * therefore never re-hits the network.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LyricsRepository(
    private val context: Context,
    private val settingsStore: SettingsStore,
    private val cache: LyricsCache,
    private val romanizer: Romanizer,
    private val translator: LyricsTranslator,
    private val localStore: LocalLyricsStore,
    private val isrcStore: IsrcStore,
    private val spokenLanguages: SpokenLanguageStore,
    private val providers: List<LyricsProvider>,
    private val scope: CoroutineScope,
    private val identifier: TrackIdentifier = TrackIdentifier(),
    private val serverCorrections: ServerCorrections? = null,
) {

    private sealed interface Base {
        data object Idle : Base
        data object Loading : Base
        data object NotFound : Base
        data object Offline : Base
        data class Failed(val message: String) : Base
        data class Ready(val key: String, val document: LyricsDocument) : Base {
            /**
             * What this document's derivations are memoised under: the track *from this source*.
             * The track alone was not enough once a source can be chosen — a derivation computed
             * for one source's words was being handed to another's under the same key.
             */
            val derivation: String get() = "$key|${document.providerId}"
        }
    }

    private val base = MutableStateFlow<Base>(Base.Idle)

    // Synchronised, because present() runs on the scope's dispatcher while the calls that clear
    // these come from whoever holds the repository: a concurrent write on a plain HashMap can hang
    // the next read, which is a lyrics screen that never settles.

    /** Memoised derivations, so toggling romanization is instant after the first time. */
    private val derived: MutableMap<String, LyricsDocument> = Collections.synchronizedMap(HashMap())

    /** Whether each track could be romanized, asked once of the document as fetched. */
    private val romanizable: MutableMap<String, Boolean> = Collections.synchronizedMap(HashMap())

    /** The language each track turned out to be in. Null is an answer: unknown. */
    private val languages: MutableMap<String, String?> = Collections.synchronizedMap(HashMap())

    private var fetchJob: Job? = null
    private var currentRequest: LyricsRequest? = null
    private var currentTrack: TrackInfo? = null

    /** Tracks already re-asked this run. See [upgradeAfter]. */
    private val upgraded = HashSet<String>()

    private var prefetchJob: Job? = null

    private val prefetchLock = Any()

    /** What to look up early, and which of it is being looked up. Under [prefetchLock]. */
    private var prefetchQueue: List<LyricsRequest> = emptyList()
    private var prefetching: String? = null

    /**
     * Songs looked up early that none of these sources had, and when, so that each song played does not
     * ask for them again. For an hour: a token can be added to a source already on.
     */
    private val nobodyHad = java.util.concurrent.ConcurrentHashMap<String, Pair<List<String>, Long>>()

    /** Changes when the playing song is identified, which can be all that ties a correction to it. */
    private val identified = MutableStateFlow(0)
    val identifications: StateFlow<Int> = identified.asStateFlow()

    /** What the readings are redone for besides the settings; only that it changed matters. */
    private val readingSources = combine(HokkienWords.revision, serverCorrections?.held ?: flowOf(null), identified) { dictionary, server, identity ->
        Triple(dictionary, server, identity)
    }

    val state: StateFlow<LyricsState> =
        combine(base, settingsStore.settings, readingSources) { base, settings, _ ->
            base to settings
        }.withIndex().transformLatest { (index, inputs) ->
            val (base, settings) = inputs
            when (base) {
                Base.Idle -> emit(index to LyricsState.Idle)
                Base.Loading -> emit(index to LyricsState.Loading)
                Base.NotFound -> emit(index to LyricsState.NotFound)
                Base.Offline -> emit(index to LyricsState.Offline)
                is Base.Failed -> emit(index to LyricsState.Failed(base.message))
                is Base.Ready -> present(base, settings) { emit(index to it) }
            }
        }
            // transformLatest cancels a derivation when its inputs change, but a derivation that never
            // suspends finishes anyway and its result can land after the newer one. Each result
            // carries its inputs' index, and one older than the last published is dropped — or
            // choosing a source and then changing back could leave the first choice on screen.
            .scan(-1 to LyricsState.Idle as LyricsState) { latest, next -> if (next.first >= latest.first) next else latest }
            .map { it.second }
            .distinctUntilChanged()
            // Not on the threads the readings are worked out on. A television has two of those at most,
            // and with both busy the words could wait seconds for one to say they are ready.
            .stateIn(scope + Dispatchers.IO, SharingStarted.Eagerly, LyricsState.Idle)

    // ---- track lifecycle ----------------------------------------------------

    private fun TrackInfo.toRequest(isrc: String? = null): LyricsRequest {
        val track = this
        return LyricsRequest(
            title = title,
            artist = artist,
            album = album,
            durationMs = durationMs,
            spotifyTrackId = spotifyTrackId,
            isrc = isrc,
            // Only while identification is on: the id goes to the cache server too, and switching
            // identification off has to mean nobody is asked to resolve it.
            playerId = playerId?.toString()?.takeIf { settingsStore.current.identifyTracks },
        ).apply {
            // Several sources hand one over without being asked, and two of them need no token to
            // do it — so this is how a phone with nothing configured still ends up matching exactly.
            onIsrc = { learned -> noteIsrc(track, learned) }
            // Under what a cache server says, which may be what somebody told it.
            // Mandarin is left to the detector: it only says otherwise when the words leave no doubt, and
            // a Hokkien song is sometimes filed as Mandarin.
            onSungIn = { said -> if (said != "zh" && spokenLanguages.get(track.cacheKey) == null) spokenLanguages.put(track.cacheKey, said) }
            translateTo = settingsStore.current.translationTarget
        }
    }

    /**
     * Tell the repository a track's ISRC, learned from somewhere that knows.
     *
     * If it arrives while that track's lookup is still the current one, the lookup is redone with
     * it: an ISRC turns AMLL and Apple from a title search into an exact match, and the sources
     * that had to guess may well have guessed wrong. On a replay it is simply used from the start.
     */
    fun noteIsrc(track: TrackInfo, isrc: String) {
        val request = currentRequest ?: return
        if (request.cacheIdentity() != track.cacheKey) return
        if (!request.isrc.isNullOrBlank()) return

        scope.launch {
            // Written down first and unconditionally. Even when re-asking now is not worth it, the
            // next play of this track starts from an exact identity — which is most of the value.
            isrcStore.put(track.cacheKey, isrc)
            identified.update { it + 1 }
            // Only worth redoing if the answer we have is not already the best kind. Word-by-word
            // is as good as it gets, so an ISRC that arrives alongside one — which is the usual
            // case, since AMLL and Apple are the sources that volunteer it — is simply banked. A
            // miss is worth redoing: an exact lookup can find what a title search did not.
            val worthRedoing = when (val current = base.value) {
                is Base.Ready -> current.document.kind != LyricsKind.SYLLABLE
                Base.NotFound -> true
                else -> false
            }
            if (!worthRedoing) return@launch

            // And only while this is still the track playing: the lookup takes time, and by now the
            // listener may have moved on.
            if (currentRequest?.cacheIdentity() != track.cacheKey) return@launch
            // `freshen`, because the answer already on screen was cached under a key that does not
            // include the ISRC — so re-asking would be served the same fuzzy result straight back
            // out of the cache, and the ISRC would change nothing for thirty days.
            trackGeneration++
            setTrack(track, forceIsrc = isrc, freshen = true)
        }
    }

    fun setTrack(track: TrackInfo?) {
        // Claimed synchronously, before anything suspends. Reading the stored ISRC involves a file,
        // so two tracks arriving in quick succession could otherwise finish out of order and leave
        // the app showing the earlier one's lyrics — the reader wins the race and the listener
        // loses.
        val generation = ++trackGeneration

        scope.launch {
            // The ISRC, if this track has been played before with something that knew it. Read
            // first because it changes which sources can answer exactly rather than approximately.
            var isrc = track?.let { isrcStore.get(it.cacheKey) }
            if (generation != trackGeneration) return@launch

            // The same track, now with the id the player left out of its first metadata. Not a new
            // lookup — the one running is this track's — but the id can still name the recording,
            // and noteIsrc re-asks if that improves on the answer.
            val current = currentRequest
            if (track != null && isrc == null && current != null && current.isrc == null &&
                current.playerId == null && track.playerId != null &&
                current.cacheIdentity() == track.cacheKey && settingsStore.current.identifyTracks
            ) {
                identifier.isrcFor(track.toRequest())?.let { noteIsrc(track, it) }
                return@launch
            }
            // Or, when the player named the track, from the catalogue that knows that name. Asked
            // before the sources rather than alongside them, so the first answer is already the
            // exact one; bounded, so a slow catalogue cannot hold the lyrics up for long.
            if (isrc == null && track != null && track.playerId != null &&
                settingsStore.current.identifyTracks
            ) {
                isrc = withTimeoutOrNull(IDENTIFY_TIMEOUT_MS) { identifier.isrcFor(track.toRequest()) }
                if (generation != trackGeneration) return@launch
                isrc?.let { isrcStore.put(track.cacheKey, it) }
            }
            setTrack(track, forceIsrc = isrc)
        }
    }

    /** Counts track changes, so a slow read cannot install a track that has been superseded. */
    private var trackGeneration = 0

    private fun setTrack(track: TrackInfo?, forceIsrc: String?, freshen: Boolean = false) {
        val request = track?.takeIf { !it.isEmpty }?.toRequest(forceIsrc)

        // The identity ignores the ISRC, so learning one does not make this look like a new track.
        if (request?.cacheIdentity() == currentRequest?.cacheIdentity() &&
            request?.isrc == currentRequest?.isrc
        ) {
            return
        }

        fetchJob?.cancel()
        currentRequest = request
        currentTrack = track
        derived.clear()
        romanizable.clear()
        languages.clear()

        if (request == null || !request.isUsable) {
            base.value = Base.Idle
            return
        }

        base.value = Base.Loading
        fetchJob = scope.launch { fetchBase(request, freshen = freshen) }
        // One being looked up early waits for this one, as it would have if it had not begun.
        synchronized(prefetchLock) { if (prefetching != null) startPrefetching() }

        // Nothing named the recording, so look it up by name alongside the sources rather than
        // ahead of them: a search is a guess of the same kind the sources make, not worth holding
        // the words up for, and an ISRC it finds improves this play through noteIsrc and every
        // later one through the store.
        identifyJob?.cancel()
        if (request.isrc == null && request.spotifyTrackId == null && track != null &&
            settingsStore.current.identifyTracks
        ) {
            identifyJob = scope.launch {
                identifier.searchIsrc(request)?.let { noteIsrc(track, it) }
            }
        }
    }

    private var identifyJob: Job? = null

    /**
     * Look up the songs [queued] now, soonest first, so each is already saved when it starts.
     *
     * Worth doing because the cache is what makes this app work offline and what keeps it
     * from hammering volunteer-run endpoints: one query per track, ideally before you ever
     * need it. It is best-effort in every direction — no state is published, failures are
     * silent, they go one at a time, and each waits for the track actually on screen to finish
     * resolving first so it never competes with it for bandwidth.
     *
     * In place of the queue before. A song being looked up that is still in this one is finished; one
     * that is not is given up, so an empty queue stops it.
     */
    fun prefetch(queued: List<TrackInfo>) {
        val wanted = if (!settingsStore.current.prefetchNextTrack) {
            emptyList()
        } else {
            queued.filter { !it.isEmpty && it.isPrefetchable }
                .map { it.toRequest() }
                .filter { it.isUsable }
                .distinctBy { it.cacheIdentity() }
        }
        synchronized(prefetchLock) {
            prefetchQueue = wanted
            if (wanted.any { it.cacheIdentity() == prefetching }) return
            startPrefetching()
        }
    }

    /** Begins [prefetchQueue] from its start, in place of what was being looked up. Under [prefetchLock]. */
    private fun startPrefetching() {
        prefetchJob?.cancel()
        prefetching = null
        if (prefetchQueue.isEmpty()) return
        prefetchJob = scope.launch {
            val done = HashSet<String>()
            while (true) {
                val next = synchronized(prefetchLock) {
                    ensureActive()
                    prefetchQueue.firstOrNull { it.cacheIdentity() !in done }.also { prefetching = it?.cacheIdentity() }
                } ?: break
                done += next.cacheIdentity()
                // The track on screen comes first, always.
                fetchJob?.join()
                prefetch(next)
            }
        }
    }

    private suspend fun prefetch(request: LyricsRequest) {
        val key = request.cacheIdentity()
        if (currentRequest?.cacheIdentity() == key) return
        val sources = providersFor(settingsStore.current, providers, localStore.id).map { it.id }
        nobodyHad[key]?.let { (asked, at) -> if (asked == sources && SystemClock.elapsedRealtime() - at < NOBODY_HAD_MS) return }
        // Not "played": a queued song that gets skipped must not outlive one that was heard.
        val held = cache.get(key, played = false) as? LyricsCache.Result.Hit
        if ((held != null && !held.stale) || !isOnline()) return
        if (localStore.fetch(request) != null) return

        val answer = query(request)
        if (answer is Query.Answered && answer.document == null && !answer.provisional) {
            nobodyHad.values.removeIf { (_, at) -> SystemClock.elapsedRealtime() - at >= NOBODY_HAD_MS }
            nobodyHad[key] = sources to SystemClock.elapsedRealtime()
        }
        // Only a hit is worth keeping. A miss here may say more about the thin
        // metadata a queue entry carries than about the track, and caching it would
        // mean the real lookup never happens.
        if (answer is Query.Answered && answer.document != null) {
            // A guess, not a play: stored behind everything the listener has actually heard.
            cache.put(key, answer.document, played = false)
            Log.d(TAG, "prefetched ${request.title}")
        }
    }

    fun retry() {
        val request = currentRequest ?: return
        fetchJob?.cancel()
        derived.clear()
        romanizable.clear()
        languages.clear()
        base.value = Base.Loading
        fetchJob = scope.launch {
            cache.remove(request.cacheIdentity())
            // Fresh, so a source chosen for this track is asked again too rather than served from
            // its own cache.
            fetchBase(request, freshen = true)
            // Said out loud, because this was a button with no visible effect. Dropping the cached
            // answer and asking again usually produces the same words from the same source, so the
            // screen is identical and the only honest report is a sentence naming what answered. It
            // is also the answer to "why does this track keep coming from the same source".
            announce()
        }
    }

    private val _announcements = MutableSharedFlow<String>(extraBufferCapacity = 4)

    /**
     * One-line reports of something the user asked for, for the UI to show and forget.
     *
     * Only ever emitted for a deliberate action. An automatic lookup on every track change would be a
     * notification about the app working normally, which is noise.
     */
    val announcements: SharedFlow<String> = _announcements.asSharedFlow()

    private suspend fun announce() {
        val message = when (val state = base.value) {
            is Base.Ready -> "Lyrics from ${state.document.providerName}"
            Base.NotFound -> "Nobody has lyrics for this track"
            Base.Offline -> "No connection — nothing to ask"
            is Base.Failed -> state.message
            Base.Idle, Base.Loading -> return
        }
        _announcements.emit(message)
    }

    /** Adopts a user-supplied `.lrc`/`.ttml` for the current track. */
    suspend fun importLocal(uri: Uri): Boolean {
        val request = currentRequest ?: return false
        val document = localStore.import(uri, request) ?: return false
        cache.remove(request.cacheIdentity())
        derived.clear()
        romanizable.clear()
        languages.clear()
        base.value = Base.Ready(request.cacheIdentity(), document)
        return true
    }

    suspend fun removeLocal(): Boolean {
        val request = currentRequest ?: return false
        if (!localStore.remove(request)) return false
        retry()
        return true
    }

    suspend fun hasLocal(): Boolean =
        currentRequest?.let { localStore.has(it) } ?: false

    /** One source's answer for one track, in words, for the developer diagnostic. */
    data class SourceReport(val id: String, val name: String, val outcome: String)

    /**
     * Ask every source about the track on screen and report what each one said.
     *
     * "Only LRCLIB works" is impossible to act on: a source that is skipped, one that
     * cannot reach its endpoint, and one that reached it and found nothing all look exactly
     * the same from the lyrics screen. This distinguishes them, per source, in one pass —
     * bypassing the cache, because the point is what happens on the wire right now.
     */
    suspend fun diagnose(): List<SourceReport> {
        val request = currentRequest ?: return listOf(
            SourceReport("none", "No track", "Nothing is playing, so there is nothing to ask about"),
        )
        val settings = settingsStore.current

        return providers.map { provider ->
            val enabled = provider.id == localStore.id ||
                provider.id in settings.enabledProviders ||
                (provider.id == "cacheserver" && settings.cacheServerActive)

            when {
                !enabled -> SourceReport(provider.id, provider.displayName, "Off in settings")
                !provider.isConfigured -> SourceReport(
                    provider.id,
                    provider.displayName,
                    provider.unavailableReason ?: "Skipped — needs a token",
                )

                else -> {
                    val started = System.currentTimeMillis()
                    val outcome = try {
                        val finished = withTimeoutOrNull(PROVIDER_TIMEOUT_MS) {
                            Finished(provider.fetch(request))
                        }
                        val took = System.currentTimeMillis() - started
                        val document = finished?.document
                        when {
                            finished == null -> "Timed out after ${PROVIDER_TIMEOUT_MS / 1000}s"
                            document == null ->
                                // The reason, when the source has one. "No match" alone conflates
                                // "asked and it has nothing" with "never got as far as asking".
                                provider.noMatchReason
                                    ?.let { "$it (${took}ms)" }
                                    ?: "No match (${took}ms)"
                            else -> "${document.lines.size} lines, " +
                                "${document.kind.name.lowercase()}-synced (${took}ms)"
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        "${e.javaClass.simpleName}: ${e.message?.take(120) ?: "no detail"}"
                    }
                    SourceReport(provider.id, provider.displayName, outcome)
                }
            }
        }
    }

    suspend fun clearCache() {
        cache.clear()
        translator.clearStored()
        derived.clear()
        romanizable.clear()
        languages.clear()
    }

    // ---- fetching -----------------------------------------------------------

    /**
     * @param freshen skip the stored answer and ask the sources again, keeping whatever comes back.
     *   For when the question has improved rather than the answer having aged: an ISRC learned since
     *   last time makes an exact lookup possible where only a guess was before.
     */
    private suspend fun fetchBase(request: LyricsRequest, freshen: Boolean = false) {
        val key = request.cacheIdentity()

        // The source the listener chose for this track comes before the ranking — but not before
        // a file they imported, which outranks every source. One that had nothing is recorded as
        // having been asked, so the ranking below neither asks it again nor forgets what it said.
        var missing: Pair<String, LyricsCache.Outcome>? = null
        chosenProvider(key)?.let { provider ->
            if (localStore.fetch(request) != null) return@let
            when (val chosen = fetchChosen(request, key, provider, freshen)) {
                Chosen.SHOWN -> return
                is Chosen.Missing -> missing = provider.id to chosen.outcome
                null -> Unit
            }
        }

        // An answer past its thirty days: asked for afresh below when there is a connection, and
        // what is shown when there is not, or when asking comes back with nothing.
        var old: LyricsDocument? = null
        when (val cached = cache.get(key)) {
            is LyricsCache.Result.Hit -> if (cached.stale) {
                // Held on to whether or not this lookup is a forced one: the retry that follows a
                // late ISRC skips the cache, and must not lose the fallback by doing so.
                old = cached.document
            } else if (!freshen) {
                missing?.let { (id, outcome) ->
                    if (cached.outcomes[id] != outcome) {
                        cache.put(key, cached.document, cached.outcomes + (id to outcome), savedAtMs = cached.savedAtMs)
                    }
                }
                base.value = Base.Ready(key, cached.document)
                // Answered from the cache, then quietly improved for next time if anyone was
                // never asked. Deliberately after the answer is on screen and never awaited.
                upgradeAfter(request, key, cached)
                return
            }

            null -> Unit
        }

        // A local file always wins, and answers without touching the network.
        localStore.fetch(request)?.let { document ->
            base.value = Base.Ready(key, document)
            return
        }

        if (!isOnline()) {
            base.value = old?.let { Base.Ready(key, it) } ?: Base.Offline
            return
        }

        when (val answer = query(request, alreadyAsked = missing)) {
            is Query.Broke -> base.value = old?.let { Base.Ready(key, it) } ?: Base.Failed(answer.message)
            is Query.Answered -> {
                // A miss is only worth remembering when it is a real answer. If a source
                // timed out or returned a 503, we do not know that this track has no
                // lyrics — and writing "none" into the cache would keep it blank for two
                // days because an endpoint hiccuped once.
                if (answer.document != null || !answer.provisional) {
                    cache.put(key, answer.document, answer.outcomes)
                }
                base.value = (answer.document ?: old)
                    ?.let { Base.Ready(key, it) }
                    ?: Base.NotFound
                if (request.isrc == null && answer.document?.kind != LyricsKind.SYLLABLE) {
                    retryWithLateIsrc(request, key)
                }
            }
        }
    }

    /**
     * Asks again with an ISRC that arrived while the sources were running.
     *
     * [noteIsrc] leaves a lookup in progress alone and only banks the ISRC — the server sends it in
     * a header on its answer, so that is the usual moment — and this is where the banked one is
     * spent: once, and only when the answer it would improve on is not already word-by-word.
     */
    private suspend fun retryWithLateIsrc(request: LyricsRequest, key: String) {
        val track = currentTrack?.takeIf { it.cacheKey == key } ?: return
        val late = isrcStore.get(key) ?: return
        if (currentRequest !== request) return
        trackGeneration++
        setTrack(track, forceIsrc = late, freshen = true)
    }

    private fun chosenProvider(key: String): LyricsProvider? {
        val settings = settingsStore.current
        val id = settings.sourceChoices[key] ?: return null
        return providersFor(settings, providers, localStore.id).firstOrNull { it.id == id }
    }

    /** What became of asking the source chosen for a track. */
    private sealed interface Chosen {
        data object SHOWN : Chosen

        /** It was asked and the words are not coming from it: nothing held, or no answer. */
        data class Missing(val outcome: LyricsCache.Outcome) : Chosen
    }

    /**
     * Shows the chosen source's lyrics for a track, if it has any.
     *
     * Cached under its own key, so the ranking's answer stays cached beside it and going back to
     * Automatic costs nothing. [Chosen.Missing] when the source has nothing or did not answer, and
     * null offline: the ordinary lookup then runs, and the toast names what it showed instead.
     */
    private suspend fun fetchChosen(
        request: LyricsRequest,
        key: String,
        provider: LyricsProvider,
        freshen: Boolean,
    ): Chosen? {
        val chosenKey = "$key|from=${provider.id}"
        val held = if (freshen) null else cache.get(chosenKey) as? LyricsCache.Result.Hit
        // A stale answer is asked for again when the source can be reached, and shown when it cannot.
        if (held != null && (!held.stale || !isOnline())) {
            base.value = Base.Ready(key, held.document)
            return Chosen.SHOWN
        }
        if (!isOnline()) return null
        var failed = false
        val finished = withTimeoutOrNull(PROVIDER_TIMEOUT_MS) {
            Finished(
                runCatching { provider.fetch(request) }
                    .onFailure { error ->
                        if (error is kotlinx.coroutines.CancellationException) throw error
                        failed = true
                    }
                    .getOrNull(),
            )
        }
        val document = finished?.document?.let { TimingSanity.honestKind(it, request.durationMs) }
        if (document == null) {
            // A settled "nothing" outdates whatever this source answered before; a timeout does not.
            if (finished != null && !failed) {
                cache.remove(chosenKey)
            } else if (held != null) {
                base.value = Base.Ready(key, held.document)
                return Chosen.SHOWN
            }
            return Chosen.Missing(if (finished == null || failed) LyricsCache.Outcome.FAILED else LyricsCache.Outcome.NONE)
        }
        cache.put(chosenKey, document, mapOf(provider.id to LyricsCache.Outcome.LYRICS))
        base.value = Base.Ready(key, document)
        // The chosen source is asked exactly too, once an ISRC banked during this lookup allows it.
        if (request.isrc == null && document.kind != LyricsKind.SYLLABLE) retryWithLateIsrc(request, key)
        return Chosen.SHOWN
    }

    /**
     * Show [providerId]'s lyrics for the track under [trackKey] from now on, or the ranking's with
     * null.
     *
     * Remembered against the track, so the next play starts from the choice. Redone now only if
     * that track is the one being looked up — the row names the track on screen, and a track that
     * is still being identified must not have the choice made for the previous one. Spoken out
     * loud like [retry], because a source with nothing for this track leaves the screen as it was.
     */
    fun chooseSource(trackKey: String, providerId: String?) {
        settingsStore.setSourceChoice(trackKey, providerId)
        val request = currentRequest?.takeIf { it.cacheIdentity() == trackKey } ?: return
        fetchJob?.cancel()
        derived.clear()
        romanizable.clear()
        languages.clear()
        base.value = Base.Loading
        fetchJob = scope.launch {
            fetchBase(request)
            announce()
        }
    }

    /** Where [providerId]'s credit leads, for a source that asks to be linked. */
    fun sourceLink(providerId: String): String? = providers.firstOrNull { it.id == providerId }?.link

    /** Where [document]'s footer leads: its own link when it carries one, else its provider's. */
    fun sourceLink(document: LyricsDocument): String? = document.sourceUrl ?: sourceLink(document.providerId)

    /** Whether [providerId]'s terms want its credit shown whatever the settings say. */
    fun creditRequired(providerId: String): Boolean =
        providers.firstOrNull { it.id == providerId }?.creditRequired == true

    /** The same, for the words themselves: a document relayed by a cache server says so itself. */
    fun creditRequired(document: LyricsDocument): Boolean =
        document.creditRequired || creditRequired(document.providerId)

    /** A source the listener may choose for the playing track, and what it is known to have. */
    data class SourceOption(val id: String, val name: String, val outcome: LyricsCache.Outcome?)

    /** The sources in play for the current track, with what each said when the ranking last asked. */
    suspend fun sourceOptions(): List<SourceOption> {
        val request = currentRequest ?: return emptyList()
        val outcomes = (cache.get(request.cacheIdentity()) as? LyricsCache.Result.Hit)?.outcomes.orEmpty()
        return providersFor(settingsStore.current, providers, localStore.id)
            .map { SourceOption(it.id, it.displayName, outcomes[it.id]) }
    }

    /**
     * Sources worth asking again about a track that is already cached.
     *
     * Only two cases, and the rest are left alone on purpose:
     *
     * - **Never asked.** No outcome recorded — the source was off, had no token, or did not exist in
     *   the version that cached this. It has never had its chance.
     * - **Did not answer.** A timeout, a transport error, a 5xx. Whatever went wrong may be over, and
     *   after [RETRY_FAILED_MS] it is worth finding out.
     *
     * A source that answered "nothing for this track" is *not* re-asked. That is a real answer, and
     * asking it again every play would spend a request per source per song on a result that will not
     * have changed. The thirty-day expiry already covers a catalogue that grows.
     */
    private fun staleProviders(
        settings: Settings,
        cached: LyricsCache.Result.Hit,
    ): List<LyricsProvider> = staleProviders(
        candidates = providersFor(settings, providers, localStore.id),
        outcomes = cached.outcomes,
        outcomesAgeMs = System.currentTimeMillis() - cached.outcomesAtMs,
    )

    /**
     * Re-asks the sources a cached track never heard from, and keeps a better answer.
     *
     * Detached and never awaited: the words are already on screen, and none of this may make a lookup
     * slower. The improvement shows on the next play — or immediately, if the track is still the one
     * playing when the answer lands.
     */
    private fun upgradeAfter(request: LyricsRequest, key: String, cached: LyricsCache.Result.Hit) {
        if (!upgraded.add(key)) return
        // A memo, not a record: it only has to stop the same track being re-asked once per play.
        if (upgraded.size > 500) upgraded.clear()

        scope.launch {
            val settings = settingsStore.current
            val stale = staleProviders(settings, cached)
            if (stale.isEmpty() || !isOnline()) return@launch

            // Null only when the lookup itself broke, in which case nothing was learned and the
            // outcomes must stay as they were.
            val result = queryOnly(request, stale) ?: return@launch
            val outcomes = cached.outcomes + result.outcomes
            val better = result.document

            // Strictly better only. An equal answer is churn: it would rewrite the cache and could
            // swap the words on screen for no gain the reader can see.
            // Both judged against the same yardstick, which has to include the answer already held:
            // otherwise a fragment looks complete simply because it arrived alone.
            //
            // Judged by the same comparison that picks a winner from a fresh lookup, the user's order
            // included. `qualityScore` cannot see that order, so a source the user had just moved to
            // the top returned an equally good answer, lost by a hair of completeness, and was
            // recorded as asked — which meant it was never offered again for the life of the cache
            // entry, and moving it up had no effect at all. The cached answer is listed first so a
            // genuine tie keeps it, which is what leaves the no-churn rule intact.
            val bestLines = maxOf(lineCount(cached.document), better?.let { lineCount(it) } ?: 0)
            val preferred = better?.let {
                pickBest(
                    listOf(
                        cached.document.providerId to cached.document,
                        it.providerId to it,
                    ),
                    settings.providerOrder,
                    bestLines,
                )
            }
            if (better == null || preferred !== better) {
                // The document is unchanged, but these sources have now been asked — and recording
                // that is the whole point, or every play would ask them again.
                cache.put(key, cached.document, outcomes, cached.savedAtMs)
                return@launch
            }

            Log.i(TAG, "upgraded $key to ${better.providerId}")
            cache.put(key, better, outcomes, cached.savedAtMs)

            // Only if the reader is still looking at this track. Replacing the lyrics under someone
            // who has moved on would be worse than leaving the cache to do its job next time.
            if (currentRequest?.cacheIdentity() == key) {
                derived.keys.removeAll { it.startsWith(key) }
                base.value = Base.Ready(key, better)
            }
        }
    }

    /**
     * The best answer from a named subset of the sources, and what each of them said.
     *
     * [document] is null when none of them had anything — which is not a failure, and the outcomes
     * are the valuable part of that answer.
     */
    private data class Upgrade(
        val document: LyricsDocument?,
        val outcomes: Map<String, LyricsCache.Outcome>,
    )

    private suspend fun queryOnly(
        request: LyricsRequest,
        subset: List<LyricsProvider>,
    ): Upgrade? {
        val results = try {
            coroutineScope {
                subset.map { provider ->
                    async {
                        var failed = false
                        val finished = withTimeoutOrNull(PROVIDER_TIMEOUT_MS) {
                            Finished(
                                runCatching { provider.fetch(request) }
                                    .onFailure { error ->
                                        if (error is kotlinx.coroutines.CancellationException) throw error
                                        failed = true
                                        Log.w(TAG, "${provider.id} failed during upgrade: ${error.message}")
                                    }
                                    .getOrNull(),
                            )
                        }
                        Answer(provider.id, finished?.document, failed || finished == null)
                    }
                }.awaitAll()
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "upgrade lookup failed: ${e.message}")
            return null
        }

        return Upgrade(
            // The same two corrections a fresh lookup gets, for the same reasons: an answer that
            // outruns the track is demoted before it can win anything, and when two of these sources
            // both answer it is the user's order that separates them rather than a hair of
            // completeness. Skipping either here meant an upgrade could quietly install a document a
            // fresh lookup would have rejected.
            document = results
                .mapNotNull { answer ->
                    answer.document?.let {
                        answer.id to TimingSanity.honestKind(it, request.durationMs)
                    }
                }
                .let { found ->
                    val bestLines = found.maxOfOrNull { (_, document) -> lineCount(document) } ?: 0
                    pickBest(found, settingsStore.current.providerOrder, bestLines)
                },
            outcomes = results.associate { answer ->
                answer.id to when {
                    answer.failed -> LyricsCache.Outcome.FAILED
                    answer.document != null -> LyricsCache.Outcome.LYRICS
                    else -> LyricsCache.Outcome.NONE
                }
            },
        )
    }

    /** One provider's contribution to a lookup. */
    private data class Answer(
        val id: String,
        val document: LyricsDocument?,
        /** True when it did not answer, as opposed to answering that it has nothing. */
        val failed: Boolean,
    )

    /** Proof that a provider's own code ran to completion, whatever it returned. */
    private class Finished(val document: LyricsDocument?)

    private sealed interface Query {
        /**
         * The providers were asked and this is what they had, null included.
         *
         * @param provisional true when a null result cannot be trusted as "this track has
         *   no lyrics": a source did not answer at all — a timeout, a transport error, a
         *   429 or a 5xx — or there was no source enabled to ask. Either way the answer
         *   must not be cached, or enabling a provider (or an endpoint recovering) would
         *   change nothing for two days.
         */
        data class Answered(
            val document: LyricsDocument?,
            val provisional: Boolean = false,
            /**
             * What each source said, by provider id.
             *
             * Cached alongside the winning document, because the document alone cannot say who else
             * was asked — and that is exactly what decides whether a later lookup has anyone left
             * worth asking.
             */
            val outcomes: Map<String, LyricsCache.Outcome> = emptyMap(),
        ) : Query

        /** The lookup itself failed, which is not the same as the track having no lyrics. */
        data class Broke(val message: String) : Query
    }

    /**
     * Asks every configured provider at once and keeps the best answer.
     *
     * Touches no state, so it serves both the track on screen and the one queued behind
     * it.
     */
    private suspend fun query(
        request: LyricsRequest,
        /** A source asked just before, with what it said: not asked again, still recorded. */
        alreadyAsked: Pair<String, LyricsCache.Outcome>? = null,
    ): Query {
        val settings = settingsStore.current
        val enabled = providersFor(settings, providers, localStore.id).filterNot { it.id == alreadyAsked?.first }

        // Nothing was asked, so nothing was learned — least of all that this track has no
        // lyrics.
        if (enabled.isEmpty()) return Query.Answered(null, provisional = true)

        val results = try {
            coroutineScope {
                enabled.map { provider ->
                    async {
                        val asked = SystemClock.elapsedRealtime()
                        var failed = false
                        // Wrapped so that "the provider finished and had nothing" can be
                        // told apart from "the provider ran out of time" — withTimeoutOrNull
                        // returns null for both, and only one of them is a real answer.
                        val finished = withTimeoutOrNull(PROVIDER_TIMEOUT_MS) {
                            Finished(
                                runCatching { provider.fetch(request) }
                                    .onFailure { error ->
                                        if (error is kotlinx.coroutines.CancellationException) {
                                            throw error
                                        }
                                        failed = true
                                        Log.w(TAG, "${provider.id} failed: ${error.message}")
                                    }
                                    .getOrNull(),
                            )
                        }
                        if (finished == null) Log.w(TAG, "${provider.id} timed out")
                        Log.i(TAG, "${provider.id} took ${SystemClock.elapsedRealtime() - asked} ms, ${finished?.document?.kind}")
                        Answer(provider.id, finished?.document, failed || finished == null)
                    }
                }.awaitAll()
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            return Query.Broke(e.message ?: "Lookup failed")
        }

        // Correct each answer's claimed kind before anything is ranked or cached: a document whose
        // timings run past the end of the track is describing a different recording.
        val answers = results.mapNotNull { (id, document) ->
            document?.let { id to TimingSanity.honestKind(it, request.durationMs) }
        }
        // The fullest answer anybody found, which is the yardstick for the rest: a fragment can only
        // be recognised as one by comparison with something whole.
        val bestLines = answers.maxOfOrNull { (_, document) -> lineCount(document) } ?: 0

        return Query.Answered(
            provisional = results.any { it.failed } || alreadyAsked?.second == LyricsCache.Outcome.FAILED,
            outcomes = results.associate { answer ->
                answer.id to when {
                    answer.failed -> LyricsCache.Outcome.FAILED
                    answer.document != null -> LyricsCache.Outcome.LYRICS
                    else -> LyricsCache.Outcome.NONE
                }
            } + listOfNotNull(alreadyAsked),
            document = pickBest(answers, settings.providerOrder, bestLines),
        )
    }


    // ---- presentation -------------------------------------------------------

    /**
     * Shows [ready], and then what is worked out from it.
     *
     * The words are never kept waiting for their readings or a translation: on a television either
     * takes long enough to miss a verse. Anything quick is waited for, so a phone shows a song once,
     * finished, rather than bare and then again.
     */
    private suspend fun present(ready: Base.Ready, settings: Settings, show: suspend (LyricsState) -> Unit) = coroutineScope {
        // One somebody wrote, in the language asked for, is better than the phone's.
        val translate = settings.translationSource == TranslationSource.DEVICE && !ready.document.isTranslatedTo(settings.translationTarget)

        val readings = async(Dispatchers.Default) { annotated(ready, settings) }
        val language = async(Dispatchers.Default) { sourceLanguage(ready) }
        val annotated = withTimeoutOrNull(PATIENCE_MS) { language.await(); readings.await() } ?: run {
            val known = languages[ready.derivation]
            show(loaded(ready, ready.document.untranslatedIf(translate), known, translating = translate))
            readings.await()
        }
        val (annotation, document) = annotated
        if (!translate) {
            // The language only says whether to offer a translation, and asking for it can be slow.
            if (!language.isCompleted) show(loaded(ready, document, languages[ready.derivation]))
            show(loaded(ready, document, language.await()))
            return@coroutineScope
        }

        // Only the on-device source derives anything. "From the source" is a display
        // decision about text the document already carries, so it costs nothing here —
        // no model, no download, no work on a track that has no translation anyway.
        // Keyed on the annotation too: the translation is added to a copy of the annotated
        // document, so a cached one carries whatever readings it was made with.
        // What is translated so far goes up as it is made, but only once the words are up without one:
        // a partial result must not land before the bare words, nor after the finished ones.
        val showing = Mutex()
        var wordsUp = false
        val translation = async {
            deriveTranslated(annotation ?: ready.derivation, document, settings, language.await()) { partial ->
                showing.withLock { if (wordsUp) show(loaded(ready, partial, language.await(), translating = true)) }
            }
        }
        val translated = withTimeoutOrNull(PATIENCE_MS) { translation.await() } ?: run {
            showing.withLock {
                show(loaded(ready, document.untranslatedIf(true), languages[ready.derivation], translating = true))
                wordsUp = true
            }
            translation.await()
        }
        show(loaded(ready, translated, language.await()))
    }

    /** Without the source's translation when another is on its way: it may be in a language nobody here reads. */
    /** Whether it came with a translation to [target], of most of its lines. */
    private fun LyricsDocument.isTranslatedTo(target: String): Boolean {
        if (!hasTranslation || translationLanguage?.substringBefore('-')?.equals(target.substringBefore('-'), ignoreCase = true) != true) return false
        val sung = lines.filter { !it.isInterlude && it.role == LineRole.LEAD && it.text.isNotBlank() }
        return sung.count { !it.translated.isNullOrBlank() } * 2 > sung.size
    }

    private fun LyricsDocument.untranslatedIf(replacing: Boolean): LyricsDocument =
        if (!replacing || !hasTranslation) this
        else copy(lines = lines.map { it.copy(translated = null) }, hasTranslation = false)

    /** [ready] with the readings asked for, and what they are kept under when there are any. */
    private suspend fun annotated(ready: Base.Ready, settings: Settings): Pair<String?, LyricsDocument> {
        val song = identityOf(ready.key)
        val chinese = chineseReading(ready.key, settings, song)
        val rules = rulesFor(ready.key, song, settings)
        val annotation = annotationKey(ready, settings, chinese, rules)
        if (annotation == null) return null to ready.document
        return annotation to deriveAnnotated(annotation, ready.document, settings, chinese, rules)
    }

    private fun loaded(
        ready: Base.Ready,
        document: LyricsDocument,
        /** The song's language, or null when unknown or not worked out yet. */
        language: String?,
        translating: Boolean = false,
    ) = LyricsState.Loaded(
            document = document,
            // Asked of the document as fetched, not as displayed. Deriving it from the
            // rendered document made the toggle a one-way door: turning romanization off
            // removed the romanization, which removed the reason to show the button that
            // turns it back on.
            romanizationAvailable = romanizationPossible(ready),
            translationAvailable = document.hasTranslation,
            translationPossible = translating || document.hasTranslation ||
                LyricsTranslator.canTranslate(language, settingsStore.current.translationTarget),
            translating = translating,
        )

    /**
     * What language this track is in, worked out once and remembered.
     *
     * Most providers declare nothing, and for Latin-script lyrics the script cannot say —
     * so this may involve running the on-device identifier. Doing it here rather than inside
     * the translator means the answer is shared between deciding whether to offer
     * translation and actually doing it.
     */
    private suspend fun sourceLanguage(ready: Base.Ready): String? {
        if (languages.containsKey(ready.derivation)) return languages[ready.derivation]
        val tag = translator.identify(ready.document)
        languages[ready.derivation] = tag
        return tag
    }

    /**
     * Whether this track could be romanized at all — which is not the same question as
     * whether it currently is.
     *
     * True when the lyrics already ship a romanization, or when they are written in a
     * script that has one. Computed from the fetched document and memoised per track, so
     * flipping the setting cannot change the answer.
     */
    private fun romanizationPossible(ready: Base.Ready): Boolean =
        romanizable.getOrPut(ready.derivation) {
            val document = ready.document
            document.hasRomanization ||
                document.lines.any { it.romanized != null } ||
                document.lines.any { line -> line.syllables.any { it.romanized != null } } ||
                // Any part of it, not the dominant script: a mostly-English song with a Korean
                // chorus has a romanization worth offering, and asking which script *won* would
                // hide the button for exactly the songs that need it most.
                containsRomanizableScript(
                    document.lines.joinToString("\n") { it.text },
                    hanScriptFor(document),
                )
        }

    /**
     * How to read a Han character in this document: the same rule the romanizer applies, and it has to
     * be the same one or the button could appear for a song the romanizer then declines to touch.
     */
    private fun hanScriptFor(document: LyricsDocument): Script =
        HanScripts.of(document.lines.map { it.text }).song

    /** Everything the readings of [ready] depend on, or null when none are shown. */
    private fun annotationKey(ready: Base.Ready, settings: Settings, chinese: ChineseReading, rules: SongRules): String? {
        val furigana = settings.furigana != com.melisma.app.settings.FuriganaMode.OFF
        if (!settings.showRomanization && !furigana) return null
        return "${ready.derivation}|ann|${settings.showRomanization}|${settings.furigana}|" +
            settings.romanizationStripsDiacritics + "|$chinese|" +
            "${settings.hokkienSpelling}|${settings.cantoneseSpelling}|${HokkienWords.revision.value}|" +
            rules
    }

    private suspend fun deriveAnnotated(
        cacheKey: String,
        document: LyricsDocument,
        settings: Settings,
        chinese: ChineseReading,
        rules: SongRules,
    ): LyricsDocument {
        derived[cacheKey]?.let { return it }
        val started = SystemClock.elapsedRealtime()
        val result = romanizer.annotate(
            document = document,
            romanize = settings.showRomanization,
            furigana = settings.furigana != com.melisma.app.settings.FuriganaMode.OFF,
            stripDiacritics = settings.romanizationStripsDiacritics,
            chinese = chinese,
            hokkienSpelling = settings.hokkienSpelling,
            cantoneseSpelling = settings.cantoneseSpelling,
            rules = rules,
        )
        Log.i(TAG, "readings took ${SystemClock.elapsedRealtime() - started} ms")
        derived[cacheKey] = result
        return result
    }

    /** Everything known about which song [key] is, for finding what was said about it on another player or phone. */
    private suspend fun identityOf(key: String): SongIdentity {
        val track = currentTrack?.takeIf { it.cacheKey == key } ?: return SongIdentity.ofKey(key)
        return identityOf(track)
    }

    suspend fun identityOf(track: TrackInfo) = SongIdentity(
        title = track.title,
        artist = track.artist,
        album = track.album,
        durationMs = track.durationMs,
        spotifyId = track.spotifyTrackId,
        isrc = SongIdentity.plainIsrc(
            isrcStore.get(track.cacheKey) ?: currentRequest?.takeIf { it.cacheIdentity() == track.cacheKey }?.isrc,
        ),
    )

    /**
     * How the track with [key] reads its Chinese: as told on this phone, else as the cache server
     * says, else [ChineseReading.AUTO] for the detector to decide — or Mandarin, with detection off.
     *
     * [ignoringChoice] leaves out what was said on this phone, for saying what Auto would come to.
     */
    fun chineseReading(
        key: String,
        settings: Settings = settingsStore.current,
        song: SongIdentity = SongIdentity.ofKey(key),
        ignoringChoice: Boolean = false,
    ): ChineseReading {
        if (!ignoringChoice) chosenReading(key, settings, song)?.let { return it }
        return serverCorrections?.current()?.forSong(song)?.language?.value
            ?: when (spokenLanguages.get(key)) {
                "nan" -> ChineseReading.HOKKIEN
                "yue" -> ChineseReading.CANTONESE
                "zh" -> ChineseReading.MANDARIN
                else -> null
            }
            ?: if (settings.detectHokkien) ChineseReading.AUTO else ChineseReading.MANDARIN
    }

    /**
     * What Auto comes to for [document]'s Chinese: what the server or a source said, otherwise the
     * detector. Null for a song with no Chinese in it.
     */
    suspend fun autoReading(track: TrackInfo, document: LyricsDocument, settings: Settings = settingsStore.current): ChineseReading? =
        withContext(Dispatchers.Default) {
            val scripts = HanScripts.of(document.lines.map { it.text })
            // A Japanese song with a Chinese verse too: that verse is read as what is chosen for the song.
            if (!scripts.hasChinese) return@withContext null
            when (val told = chineseReading(track.cacheKey, settings, identityOf(track), ignoringChoice = true)) {
                ChineseReading.AUTO -> detectChineseReading(scripts.chineseLines)
                else -> told
            }
        }

    /** What [document]'s Chinese is read as now, or null for a song with none. */
    suspend fun readAs(track: TrackInfo, document: LyricsDocument, settings: Settings = settingsStore.current): ChineseReading? {
        val auto = autoReading(track, document, settings) ?: return null
        return chosenReading(track.cacheKey, settings, identityOf(track))?.takeIf { it != ChineseReading.AUTO } ?: auto
    }

    /** The language chosen on this phone for a whole song, or null when it is on Auto. */
    fun chosenReading(
        key: String,
        settings: Settings = settingsStore.current,
        song: SongIdentity = SongIdentity.ofKey(key),
    ): ChineseReading? = settings.corrections.forSong(song)?.language.let { said ->
        if (said != null) said.value else settings.chineseReadings[key]
    }

    private fun rulesFor(key: String, song: SongIdentity, settings: Settings): SongRules {
        // Switched on before corrections were kept: the same thing said on this phone the old way.
        val before = key in settings.liaoTracks && settings.corrections.forSong(song)?.readings.orEmpty().none { it.id == SINGS_LIAO.id }
        val here = if (before) {
            settings.corrections.withSong(song) { it.copy(readings = it.readings + SINGS_LIAO) }
        } else {
            settings.corrections
        }
        return SongRules.of(here, serverCorrections?.current() ?: Corrections(), song)
    }

    /** What applies to [track], for showing and choosing how its lines are said. */
    suspend fun rulesFor(track: TrackInfo, settings: Settings = settingsStore.current): SongRules =
        rulesFor(track.cacheKey, identityOf(track), settings)

    /** Whether every particle 了 in [track] is sung *liǎo*. */
    suspend fun singsLiao(track: TrackInfo): Boolean = rulesFor(track).fixes.any { it.id == SINGS_LIAO.id }

    suspend fun setSingsLiao(track: TrackInfo, value: Boolean) =
        setReadings(track, everySong = false, SINGS_LIAO.copy(reading = SINGS_LIAO.reading.takeIf { value }))

    /** [line] of [track], a character or a word at a time, as it is read now. */
    suspend fun readingsOf(track: TrackInfo, line: LyricLine): LineReadings {
        val song = identityOf(track)
        val settings = settingsStore.current
        val rules = rulesFor(track.cacheKey, song, settings)
        val document = (base.value as? Base.Ready)?.takeIf { it.key == track.cacheKey }?.document
        val scripts = HanScripts.of(document?.lines.orEmpty().map { it.text })
        if (document != null && scripts.of(line.text) == Script.JAPANESE) {
            val pieces = romanizer.pieces(line, SpokenLanguage.JAPANESE, rules.fixes)
            return LineReadings(SpokenLanguage.JAPANESE, pieces, settings.corrections, song)
        }
        val whole = chineseReading(track.cacheKey, settings, song).let { said ->
            if (said != ChineseReading.AUTO) return@let said
            withContext(Dispatchers.Default) { detectChineseReading(scripts.chineseLines) }
        }
        val language = (rules.lines[lineKey(line.text)] ?: whole).spoken
        return LineReadings(language, romanizer.pieces(line, language, rules.fixes), settings.corrections, song)
    }

    suspend fun alternatives(text: String, language: SpokenLanguage): List<String> = romanizer.alternatives(text, language)

    /**
     * Say how some characters are read: in one place or throughout [track], or with [everySong] in
     * all of them. A null reading takes back what was said. When is filled in here.
     */
    suspend fun setReadings(track: TrackInfo, everySong: Boolean, fix: ReadingFix) {
        val song = identityOf(track)
        settingsStore.correct { known ->
            fun List<ReadingFix>.with(said: ReadingFix): List<ReadingFix> {
                val before = firstOrNull { it.id == said.id }?.at ?: 0
                return filterNot { it.id == said.id } + said.copy(at = after(before))
            }
            if (everySong) {
                known.copy(everywhere = known.everywhere.with(fix))
            } else {
                known.withSong(song) { it.copy(readings = it.readings.with(fix)) }
            }
        }
    }

    /**
     * Read these [lines] of [track] as [reading], wherever in the song they come;
     * [ChineseReading.AUTO] has them follow the song again.
     */
    suspend fun setLineReading(track: TrackInfo, lines: Collection<String>, reading: ChineseReading) {
        val song = identityOf(track)
        val keys = lines.mapTo(LinkedHashSet(), ::lineKey)
        settingsStore.correct { known ->
            known.withSong(song) { said ->
                said.copy(
                    lines = said.lines + keys.associateWith {
                        Chosen(reading.takeIf { it != ChineseReading.AUTO }, after(said.lines[it]?.at ?: 0))
                    },
                )
            }
        }
    }

    /** What these [lines] are marked as, or null when they are not all marked alike. */
    fun lineReading(lines: Collection<String>, rules: SongRules): ChineseReading? =
        lines.map { rules.lines[lineKey(it)] ?: ChineseReading.AUTO }.distinct().singleOrNull()

    /** Now, or just after [before] when the clock has been set back: the later choice has to be the newer. */
    private fun after(before: Long): Long = maxOf(System.currentTimeMillis(), before + 1)

    /**
     * Read [track] as [reading] from now on, and tell the cache server so.
     *
     * [ChineseReading.AUTO] also forgets the language the server gave, so the detector decides
     * again. That has to happen before the setting changes: the change is what redoes the
     * readings, and nothing redoes them when the server's answer is forgotten afterwards.
     *
     * Returns what became of telling the server, or null when there was no server to tell.
     */
    suspend fun setChineseReading(track: TrackInfo, reading: ChineseReading): CacheServerProvider.LanguageTag? {
        val key = track.cacheKey
        if (reading == ChineseReading.AUTO) withContext(Dispatchers.IO) { spokenLanguages.remove(key) }
        val song = identityOf(track)
        settingsStore.correct(replaces = key) { known ->
            known.withSong(song) {
                it.copy(language = Chosen(reading.takeIf { it != ChineseReading.AUTO }, after(it.language?.at ?: 0)))
            }
        }
        return tagLanguage(key, reading)
    }

    /**
     * Everything said on this phone, for the file that is uploaded to the server.
     *
     * What was chosen before the time was kept is given the oldest there is, so anything the
     * server already holds about the same song stands over it.
     */
    fun correctionsToExport(settings: Settings = settingsStore.current): Corrections {
        var before = Corrections()
        for ((key, reading) in settings.chineseReadings) {
            before = before.withSong(SongIdentity.ofKey(key)) { it.copy(language = Chosen(reading, 0)) }
        }
        for (key in settings.liaoTracks) {
            before = before.withSong(SongIdentity.ofKey(key)) { it.copy(readings = it.readings + SINGS_LIAO) }
        }
        return settings.corrections.mergedWith(before)
    }

    /**
     * Tell the cache server which language the playing track is in, when there is one to tell.
     *
     * Null when there is no playing track matching [key], or no cache server in use: one left
     * configured with Developer options off is not told anything, as it is not asked anything.
     */
    private suspend fun tagLanguage(key: String, reading: ChineseReading): CacheServerProvider.LanguageTag? {
        if (!settingsStore.current.cacheServerActive) return null
        val request = currentRequest?.takeIf { it.cacheIdentity() == key } ?: return null
        val server = providers.filterIsInstance<CacheServerProvider>().firstOrNull() ?: return null
        val language = when (reading) {
            ChineseReading.HOKKIEN -> "nan"
            ChineseReading.CANTONESE -> "yue"
            ChineseReading.MANDARIN -> "zh"
            ChineseReading.AUTO -> null
        }
        val result = server.putLanguage(request, language)
        if (result == CacheServerProvider.LanguageTag.SAVED && language != null) spokenLanguages.put(key, language)
        return result
    }

    private suspend fun deriveTranslated(
        key: String,
        document: LyricsDocument,
        settings: Settings,
        sourceTag: String?,
        onProgress: suspend (LyricsDocument) -> Unit,
    ): LyricsDocument {
        val cacheKey = "$key|tr|${settings.translationTarget}"
        derived[cacheKey]?.let { return it }

        val started = SystemClock.elapsedRealtime()
        val result = translator.translate(
            document = document,
            targetTag = settings.translationTarget,
            requireWifi = settings.translationWifiOnly,
            // The user picked this language; a Chinese translation shipped with a
            // Japanese song does not satisfy a request for English.
            replaceProvided = true,
            sourceTagOverride = sourceTag,
            onProgress = onProgress,
        )
        Log.i(TAG, "translation took ${SystemClock.elapsedRealtime() - started} ms")
        derived[cacheKey] = result
        return result
    }

    private fun isOnline(): Boolean {
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return true
        val capabilities = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    internal companion object {
        /** Every particle 了 in a song as *liǎo*, which many singers do throughout. */
        val SINGS_LIAO = ReadingFix(SpokenLanguage.MANDARIN, text = "了", from = "le", reading = "liǎo", at = 0)

        private const val NOBODY_HAD_MS = 3_600_000L
        const val TAG = "LyricsRepository"
        const val PROVIDER_TIMEOUT_MS = 12_000L

        /** How long the words wait for their readings, and then a translation, before going up without. */
        const val PATIENCE_MS = 400L

        /** How long a catalogue may take to name the recording before the sources are asked anyway. */
        const val IDENTIFY_TIMEOUT_MS = 3_000L

        /**
         * How long to leave a source alone after it failed to answer.
         *
         * Six hours. Long enough that a service having a bad day is not asked once per play, short
         * enough that a token fixed this morning is used this afternoon.
         */
        val RETRY_FAILED_MS = TimeUnit.HOURS.toMillis(6)

        /**
         * How many of a document's own lines must carry syllables for it to count as word-timed.
         *
         * `kind` is set from *any* word timing at all, so without this three timed lines out of forty
         * made a whole document syllable-tier and it beat a complete line-synced answer outright.
         */
        const val MIN_SYLLABLE_COVERAGE = 0.5f

        /**
         * How much of the fullest answer a document must have before its timings are trusted.
         *
         * The same 0.6 the server'''s merge uses to decide whether a candidate may be the timing
         * spine, against the same failure: a tenth of the words with perfect timings is a truncated
         * transcription or the wrong recording, not a better answer.
         */
        const val MIN_COMPLETENESS = 0.6f
    }
}

/**
 * Which providers to ask for a track, in the order the user put them in.
 *
 * Three rules, in order:
 *
 * 1. Local files never appear. They are answered before anything is asked at all, and a
 *    file the user imported outranks every network source by definition.
 * 2. A provider missing its token is dropped rather than queried, so leaving one enabled
 *    while you go and find the token costs nothing.
 * 3. A cache server takes its place in the order like any other source, so it can be ranked and
 *    switched off from the same list — it used to be prepended unconditionally, which made its
 *    priority a hidden special case nobody could see or change. It still only counts when the
 *    developer options are on and a URL is set, and [CacheServerMode.ONLY] still overrides
 *    everything, because "ask only the server" is a different question from "ask it first".
 *
 * Free of the repository's state so it can be tested directly: which sources a given
 * settings object will actually hit is exactly the sort of thing that is easy to get
 * subtly wrong and impossible to notice.
 */
/**
 * Which answer to show, out of everything the sources came back with.
 *
 * Four questions, in this order, and the order of them is the whole design:
 *
 * 1. **What kind of timings does it have?** Word-by-word beats line-by-line beats none. This is the
 *    difference between karaoke and a teleprompter, and no preference outranks it.
 * 2. **Is it most of the song, or a scrap of it?** A source with a tenth of the words another one
 *    found is truncated or is the wrong recording. That is a broken answer rather than a matter of
 *    taste, so it loses however highly it is ranked.
 * 3. **Where did the user put it?** Earlier in *Where lyrics come from* wins. Twenty lines against
 *    twenty-one is what a preference is *for*.
 * 4. **How complete exactly, and does it bring its own romanization?** Only as a last resort, between
 *    sources the user never expressed an opinion about.
 *
 * Reported as "a source at the bottom of the list still wins — is the list reversed?" It was
 * not reversed. It was barely consulted: the score used to be one number combining the tier with
 * completeness and extras, so the user's order only broke an *exact* tie between two totals, and the
 * fourteen points of completeness and extras almost always broke it first. A source at the bottom of
 * the list won every time it happened to have a few more lines than the others.
 *
 * Worse than useless, in fact: the fullest answer *sets* the yardstick the others are measured
 * against, so a source returning mangled, duplicated lines inflated the line count, then won the
 * completeness it had just defined. Ranking it last did nothing.
 *
 * Completeness still matters where it should. A document with word timings for barely any of its lines
 * — or a tenth of the words another source found — is demoted a whole tier by [effectiveKind], so the
 * fragment protection is intact and lives where preferences cannot reach it.
 */
internal fun pickBest(
    answers: List<Pair<String, LyricsDocument>>,
    order: List<String>,
    bestLines: Int,
): LyricsDocument? = answers
    .maxWithOrNull(
        compareBy(
            { (_, document) -> qualityTier(document, bestLines) },
            { (_, document) -> completenessBand(document, bestLines) },
            // Earlier in the user's order wins. A provider not in that order at all — one added by an
            // update before the migration has run — sorts first rather than last, because an unknown
            // id is not a statement of preference and silently ranking it bottom would be.
            { (id, _) -> order.indexOf(id).let { if (it < 0) 1 else -it } },
            { (_, document) -> qualityDetail(document, bestLines) },
        ),
    )?.second

/**
 * Whether a document is most of the song, or a scrap of it.
 *
 * Two bands rather than a score, because that is the shape of the question a preference must not be
 * allowed to answer: 20 lines against 21 is noise the user's ranking should settle, and 4 lines
 * against 40 is a different song. The threshold is the one [effectiveKind] already uses for the same
 * judgement a tier higher up, so there is one idea of "enough of the song" rather than two.
 */
internal fun completenessBand(document: LyricsDocument, bestLines: Int): Int = when {
    bestLines <= 0 -> 1
    document.vocalLines.size.toFloat() / bestLines >= LyricsRepository.MIN_COMPLETENESS -> 1
    else -> 0
}

/** The tier a document lands in: the one thing no preference may overrule. */
internal fun qualityTier(document: LyricsDocument, bestLines: Int = 0): Int =
    when (effectiveKind(document, bestLines)) {
        LyricsKind.SYLLABLE -> 100
        LyricsKind.LINE -> 50
        LyricsKind.STATIC -> 10
    }

/**
 * How good a document is *within* its tier: how much of the song it has, and whether it brought its
 * own romanization or translation rather than leaving us to generate one.
 */
internal fun qualityDetail(document: LyricsDocument, bestLines: Int = 0): Int {
    val completeness = if (bestLines <= 0) {
        9
    } else {
        (9f * document.vocalLines.size / bestLines).toInt().coerceIn(0, 9)
    }
    val extras = (if (document.hasRomanization) 3 else 0) +
        (if (document.hasTranslation) 2 else 0)
    return completeness + extras
}

/**
 * Tier and detail as one number.
 *
 * Kept for the tests that pin what a tier is worth against what completeness is worth, and for
 * nothing else. Every decision between two answers now goes through [pickBest], because every one of
 * them is a decision between *sources* — and this number cannot see the user's order, which is how
 * the upgrade path came to ignore it.
 */
internal fun qualityScore(document: LyricsDocument, bestLines: Int = 0): Int =
    qualityTier(document, bestLines) + qualityDetail(document, bestLines)

/**
 * The tier a document really belongs in, which is not always the one it claims.
 *
 * Two ways a document called word-timed is not word-timed *for this song*, and both used to beat
 * a complete line-synced answer outright, because the tier was read straight off `kind` and
 * nothing looked at how much of the song was covered:
 *
 * - **Barely any of its own lines carry syllables.** `kind` is set from *any* word timing at all —
 *   see `TtmlParser` — so three word-timed lines out of forty made the whole document
 *   syllable-tier. It is a line-timed document with a few timed lines in it, and scoring it as
 *   the best thing available is how a full transcription lost to a fragment. A line holding all
 *   its words in one fragment does not count as carrying syllables, because the highlight lands
 *   on the whole line at once — see [TimingSanity.hasWordTimings], which is how one source's
 *   entire Chinese and Japanese catalogue used to claim this tier.
 * - **It has far fewer lines than another source found.** A tenth of the words with perfect
 *   timings is a truncated transcription or the wrong recording, not a better answer.
 *
 * Either way it drops to the line tier, where completeness decides — so a genuine word-timed
 * document still beats every line-timed one, which is the property worth keeping. The 0.6
 * threshold is the one the server's merge uses to decide whether a candidate may be the timing
 * spine, for the same reason and against the same failure.
 */
internal fun effectiveKind(document: LyricsDocument, bestLines: Int): LyricsKind {
    val vocal = document.vocalLines
    if (vocal.isEmpty()) return LyricsKind.STATIC

    // A third way, and the one that was visible as "the lyrics never move": every line landing on
    // the same timestamp is not line timing. Checked before the kind is trusted at all, so it
    // applies to a line-timed claim as well as a word-timed one.
    if (!TimingSanity.hasUsableTimings(document)) return LyricsKind.STATIC

    if (document.kind != LyricsKind.SYLLABLE) return document.kind

    val timed = vocal.count { TimingSanity.hasWordTimings(it) }
    if (timed.toFloat() / vocal.size < LyricsRepository.MIN_SYLLABLE_COVERAGE) return LyricsKind.LINE

    if (bestLines > 0 && vocal.size.toFloat() / bestLines < LyricsRepository.MIN_COMPLETENESS) {
        return LyricsKind.LINE
    }
    return LyricsKind.SYLLABLE
}

/** How much of the song a document has words for, ignoring the interludes we generate. */
internal fun lineCount(document: LyricsDocument): Int = document.vocalLines.size

/**
 * Which of [candidates] never got to answer about a track that is already cached.
 *
 * A top-level function so the rule can be tested without a repository, a context and six providers:
 * it is a decision about a map, and the consequence of getting it wrong is either a stale answer kept
 * for a month or a request per source on every play.
 *
 * @param outcomes what each source said last time, by provider id. Empty for an entry cached before
 *   outcomes were recorded — in which case every source counts as never asked, which is right: there
 *   is no evidence any of them were.
 * @param outcomesAgeMs how long ago those outcomes were recorded.
 */
internal fun staleProviders(
    candidates: List<LyricsProvider>,
    outcomes: Map<String, LyricsCache.Outcome>,
    outcomesAgeMs: Long,
    retryFailedMs: Long = LyricsRepository.RETRY_FAILED_MS,
): List<LyricsProvider> = candidates.filter { provider ->
    when (outcomes[provider.id]) {
        // Never asked: off, unconfigured, or not present in the version that cached this.
        null -> true
        // Did not answer. Whatever went wrong may be over by now.
        LyricsCache.Outcome.FAILED -> outcomesAgeMs > retryFailedMs
        // Answered — with lyrics, or with a settled "nothing for this track". Neither is worth
        // re-asking: one already contributed, and the other will say the same thing.
        else -> false
    }
}

internal fun providersFor(
    settings: Settings,
    providers: List<LyricsProvider>,
    localProviderId: String,
): List<LyricsProvider> {
    val cacheServer = providers
        .firstOrNull { it.id == CACHE_SERVER_ID }
        ?.takeIf { settings.cacheServerActive && it.isConfigured }

    if (cacheServer != null && settings.cacheServerMode == CacheServerMode.ONLY) {
        return listOf(cacheServer)
    }

    return settings.providerOrder
        .filter { it in settings.enabledProviders && it != localProviderId }
        // The cache server is ranked in the list like everything else, but it still only counts
        // when the developer options are on and a URL is set — otherwise it is a row explaining
        // something the user has not set up, not a source.
        .filter { it != CACHE_SERVER_ID || cacheServer != null }
        .mapNotNull { id -> providers.firstOrNull { it.id == id } }
        .filter { it.isConfigured }
}

private const val CACHE_SERVER_ID = "cacheserver"
