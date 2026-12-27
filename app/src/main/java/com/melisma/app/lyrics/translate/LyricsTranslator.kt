package com.melisma.app.lyrics.translate

import android.os.SystemClock
import android.util.Log
import com.melisma.app.lyrics.LyricsCache
import com.melisma.app.lyrics.model.LyricsDocument
import com.melisma.app.util.Script
import com.melisma.app.util.HanScripts
import com.melisma.app.util.detectScript
import com.melisma.app.util.languageTag
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * On-device translation via ML Kit.
 *
 * On-device rather than an API on purpose: the lyrics of whatever you are listening
 * to never leave the phone, it works on a plane, and there is no key to rotate. The
 * cost is a one-off ~30 MB model download per language pair, so nothing is fetched
 * until the user turns translation on.
 *
 * By default a translation the provider already supplied wins — a human translation of a
 * lyric beats machine translation of it, every time. The exception is when the user has
 * explicitly asked for on-device translation: the provider's may be in a language they do
 * not read, and honouring it would mean the setting appeared to do nothing.
 */
open class LyricsTranslator(
    /** Where finished translations are kept for the next play; null keeps none. */
    private val store: TranslationStore? = null,
    /**
     * How many lines are handed to the model at once. ML Kit runs them one after another, but a
     * television is slow to hand it the next: a 44-line song took 14 s one line at a time and 6 s with
     * four, and no quicker with sixteen. Each line past what it can use is one it still works through
     * after the song is skipped.
     */
    private val window: Int = 4,
    /**
     * The time before the first partial result; each wait after it is twice the last. Each one lays the
     * lyrics out again and restarts the line being sung, so a slow song gets a few, not a stream.
     */
    private val publishEveryMs: Long = 2_500,
) {

    sealed interface State {
        data object Idle : State
        data object DownloadingModel : State
        data object Translating : State
        data class Failed(val reason: String) : State
        data object Done : State
    }

    /** One language pair, loaded. */
    internal interface Engine {
        suspend fun prepare(requireWifi: Boolean)
        suspend fun translate(text: String): String?
        fun close()
    }

    private class MlKitEngine(source: String, target: String) : Engine {
        private val translator: Translator = Translation.getClient(
            TranslatorOptions.Builder()
                .setSourceLanguage(source)
                .setTargetLanguage(target)
                .build(),
        )

        override suspend fun prepare(requireWifi: Boolean) {
            val conditions = DownloadConditions.Builder()
                .apply { if (requireWifi) requireWifi() }
                .build()
            translator.downloadModelIfNeeded(conditions).awaitCompletion()
        }

        override suspend fun translate(text: String): String? = translator.translate(text).await()

        override fun close() = translator.close()
    }

    internal open fun engineFor(source: String, target: String): Engine = MlKitEngine(source, target)

    /** Forgets every stored translation. */
    open suspend fun clearStored() {
        store?.clear()
    }

    /**
     * Adds [LyricsDocument.lines] translations into [targetTag].
     *
     * Returns the document unchanged when there is nothing to do: no source language,
     * source already matches the target, or the model is unavailable offline.
     *
     * Each distinct line is translated once, in song order, so a chorus costs what a verse does. The
     * work is handed back as it goes: [onProgress] gets the document with the lines translated so far,
     * the first after [publishEveryMs] and then less and less often, and what is returned is the finished one.
     *
     * @param replaceProvided translate every line, including ones that arrived with a
     *   translation already. What "On this device" means: the target language is the
     *   user's choice, not the transcriber's.
     */
    open suspend fun translate(
        document: LyricsDocument,
        targetTag: String,
        requireWifi: Boolean,
        replaceProvided: Boolean = false,
        /** The language identified for this track, if it has already been worked out. */
        sourceTagOverride: String? = null,
        onState: (State) -> Unit = {},
        onProgress: suspend (LyricsDocument) -> Unit = {},
    ): LyricsDocument {
        val outstanding = document.lines.filter {
            !it.isInterlude && it.text.isNotBlank() &&
                (replaceProvided || it.translated.isNullOrBlank())
        }
        if (outstanding.isEmpty()) return document

        val sourceTag = sourceTagOverride ?: identify(document) ?: return document

        val source = TranslateLanguage.fromLanguageTag(sourceTag.take(2))
            ?: return document
        val target = TranslateLanguage.fromLanguageTag(targetTag.take(2))
            ?: return document
        if (source == target) return document

        val texts = outstanding.map { it.text }.distinct()
        // Words that a source lends for a limited time are not ours to keep a rendering of either.
        val key = store?.takeIf { !LyricsCache.isCapped(document) }
            ?.let { TranslationStore.keyOf(source, target, texts) }
        // Clearing the cache while this song is under way must not have it written back.
        val since = store?.generation ?: 0
        val made = arrayOfNulls<String>(texts.size)
        val settled = BooleanArray(texts.size)
        key?.let { store?.get(it, texts.size) }?.forEachIndexed { index, text ->
            if (text.isNotEmpty()) {
                made[index] = text
                settled[index] = true
            }
        }
        val position = HashMap<String, Int>(texts.size * 2).also { map ->
            texts.forEachIndexed { index, text -> map[text] = index }
        }

        /** The document with the first [count] distinct lines as translated as they are. */
        fun build(count: Int): LyricsDocument {
            val lines = document.lines.map { line ->
                val index = position[line.text]
                val wanted = !line.isInterlude && line.text.isNotBlank() &&
                    (replaceProvided || line.translated.isNullOrBlank())
                when {
                    !wanted || index == null -> line
                    index < count -> {
                        val result = made[index]
                        if (result.isNullOrBlank() || result == line.text) line else line.copy(translated = result)
                    }
                    // Not made yet: the provider's own is in a language nobody here asked for.
                    replaceProvided -> line.copy(translated = null)
                    else -> line
                }
            }
            return document.copy(lines = lines, hasTranslation = lines.any { !it.translated.isNullOrBlank() })
        }

        if (settled.any { !it }) {
            val engine = try {
                engineFor(source, target)
            } catch (e: Exception) {
                onState(State.Failed(e.message ?: "translation failed"))
                return document
            }
            try {
                val started = SystemClock.elapsedRealtime()
                onState(State.DownloadingModel)
                engine.prepare(requireWifi)
                val ready = SystemClock.elapsedRealtime()

                onState(State.Translating)
                withContext(Dispatchers.Default) {
                    val gate = Semaphore(window)
                    val done = Channel<Int>(Channel.UNLIMITED)
                    coroutineScope {
                        // Handed over in song order: waiting for a place before launching, not inside
                        // the launch, which would let whichever line got a thread first go first.
                        launch {
                            for (index in texts.indices) {
                                if (settled[index]) continue
                                gate.acquire()
                                launch {
                                    try {
                                        made[index] = try {
                                            engine.translate(texts[index])
                                        } catch (e: CancellationException) {
                                            throw e
                                        } catch (e: Exception) {
                                            null
                                        }
                                    } finally {
                                        gate.release()
                                    }
                                    done.send(index)
                                }
                            }
                        }
                        var shown = 0
                        var lastShown = ready
                        var wait = publishEveryMs
                        var waiting = settled.count { !it }
                        while (waiting > 0) {
                            settled[done.receive()] = true
                            waiting--
                            var prefix = 0
                            while (prefix < settled.size && settled[prefix]) prefix++
                            val now = SystemClock.elapsedRealtime()
                            if (waiting > 0 && prefix > shown && now - lastShown >= wait) {
                                shown = prefix
                                lastShown = now
                                wait *= 2
                                val partial = build(prefix)
                                key?.let { store?.put(it, made.map { text -> text.orEmpty() }, since) }
                                onProgress(partial)
                            }
                        }
                    }
                }
                Log.i(TAG, "${texts.size} distinct lines of ${outstanding.size}: model ${ready - started} ms, lines ${SystemClock.elapsedRealtime() - ready} ms")
                key?.let { store?.put(it, made.map { text -> text.orEmpty() }, since) }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                onState(State.Failed(e.message ?: "translation failed"))
                return document
            } finally {
                runCatching { engine.close() }
            }
        }

        onState(State.Done)
        val finished = build(texts.size)
        return if (finished.lines.none { !it.translated.isNullOrBlank() }) document else finished
    }

    /**
     * Work out what language a lyric is in.
     *
     * The script alone is not enough and never was: Spanish, French, German and English
     * share an alphabet, so `detectScript` returns `LATIN` for all of them and has no tag to
     * offer. That made every Latin-script track untranslatable — the largest group of songs
     * there is. So when the script cannot answer, ask ML Kit's identifier, which is a small
     * on-device model with nothing to download.
     *
     * Preference order: what the provider declared, then the script (decisive and free for
     * Japanese, Chinese, Korean, Cyrillic and Greek), then identification.
     */
    suspend fun identify(document: LyricsDocument): String? {
        document.language?.takeIf { it.isNotBlank() }?.let { return it }

        val corpus = document.lines
            .filterNot { it.isInterlude }
            .joinToString("\n") { it.text }
            .trim()
        if (corpus.isBlank()) return null

        val script = detectScript(corpus)
        // One kana does not make a Chinese song Japanese.
        (if (script == Script.JAPANESE) HanScripts.of(corpus.lines()).song else script).languageTag()?.let { return it }

        // ML Kit is not there to ask without Play services — or in a unit test — and an unknown
        // language is the honest answer then, not a failed lookup.
        val client = runCatching { LanguageIdentification.getClient() }.getOrNull() ?: return null
        return try {
            // A few lines is plenty, and keeps a long song from being pointlessly hashed.
            client.identifyLanguage(corpus.take(IDENTIFY_SAMPLE_CHARS)).await()
                ?.takeIf { it != UNDETERMINED }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            null
        } finally {
            runCatching { client.close() }
        }
    }

    companion object {
        private const val TAG = "LyricsTranslator"
        private const val UNDETERMINED = "und"
        private const val IDENTIFY_SAMPLE_CHARS = 800

        /**
         * Whether a track in [sourceTag] could be translated into [targetTag] here.
         *
         * The checks [translate] makes before it starts: a language ML Kit supports on both
         * sides, and not already the target. Exposed so the UI can decide whether a
         * translate button would do anything at all, rather than offering one that silently
         * does nothing for an English song being read in English.
         */
        fun canTranslate(sourceTag: String?, targetTag: String): Boolean {
            val source = TranslateLanguage.fromLanguageTag(
                sourceTag?.take(2) ?: return false,
            ) ?: return false
            val target = TranslateLanguage.fromLanguageTag(targetTag.take(2)) ?: return false
            return source != target
        }
    }
}

/** Bridges a Play-services [Task] into a coroutine without pulling in another artifact. */
private suspend fun <T> Task<T>.await(): T? = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { result -> continuation.resume(result) }
    addOnFailureListener { error -> continuation.resumeWithException(error) }
    addOnCanceledListener { continuation.cancel() }
}

/** Same, for a task whose only useful outcome is "it finished". */
private suspend fun Task<Void>.awaitCompletion(): Unit =
    suspendCancellableCoroutine { continuation ->
        addOnSuccessListener { continuation.resume(Unit) }
        addOnFailureListener { error -> continuation.resumeWithException(error) }
        addOnCanceledListener { continuation.cancel() }
    }
