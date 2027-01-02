package com.melisma.app.lyrics.romanize

import android.icu.text.Transliterator
import com.atilika.kuromoji.ipadic.Token
import com.atilika.kuromoji.ipadic.Tokenizer
import com.melisma.app.lyrics.ReadingFix
import com.melisma.app.lyrics.SongRules
import com.melisma.app.lyrics.SpokenLanguage
import com.melisma.app.lyrics.model.LyricLine
import com.melisma.app.lyrics.model.LyricsDocument
import com.melisma.app.lyrics.model.Ruby
import com.melisma.app.lyrics.model.Syllable
import com.melisma.app.settings.CantoneseSpelling
import com.melisma.app.settings.ChineseReading
import com.melisma.app.settings.HokkienSpelling
import com.melisma.app.util.HanCanonical
import com.melisma.app.util.HanScripts
import com.melisma.app.util.Script
import com.melisma.app.util.containsNonLatinScript
import com.melisma.app.util.containsRomanizableScript
import com.melisma.app.util.detectScript
import com.melisma.app.util.scriptRuns
import com.melisma.app.util.needsRomanization
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** More ways to say a character than this are not worth reading through; the rest can be typed. */
private const val MAX_ALTERNATIVES = 8

/** A reading that is there and draws nothing: a zero-width space. */
internal const val SILENT = "\u200B"

/** What one kana is in Roman letters, with the consonant っ doubles. */
private val ONE_KANA = Regex("(?:(?:([kstpgdbzcj])\\1?|t?ch|s?sh|t?ts|[nhmrfywv]|(?:k?k|g|n|h|b|p?p|m|r)y)?[aiueo]|n)", RegexOption.IGNORE_CASE)

private val NOT_LETTERS = Regex("[^\\p{L}\\p{N}']+")

/**
 * Turns non-Latin lyrics into something you can actually sing.
 *
 * Two engines, picked by script:
 *
 * - **Japanese** goes through Kuromoji, because kanji have no fixed reading — 生 is
 *   *ki*, *sei*, *nama* or *i* depending on the word around it. Only a morphological
 *   analyser gets this right, and it is the single reason the app carries a
 *   dictionary. Notably, running kanji through a Han transliterator instead would
 *   produce Mandarin readings, which is wrong in a way that is hard to notice.
 * - **Everything else** (Hangul, Han, Cyrillic, Greek) uses the ICU transliterators
 *   built into Android, which are per-character and need no context.
 * - **Taiwanese Hokkien** is a third reading of Han, after Japanese and Mandarin, and like them is
 *   decided for the whole song: see [HokkienDetector] and [HokkienWords].
 * - **Cantonese** is a fourth, decided the same way: see [CantoneseDetector] and [CantoneseWords].
 *
 * A romanization the provider already shipped is never overwritten — a human-checked
 * `romalrc` beats anything generated here.
 */
class Romanizer(
    /** Somewhere to keep the Japanese dictionary unpacked; null holds it in memory. */
    private val files: File? = null,
) {

    private val tokenizerLock = Mutex()

    @Volatile
    private var tokenizer: Tokenizer? = null

    private val transliterators = HashMap<String, Transliterator?>()

    /** Drops tone marks and other diacritics, for people who find `nǐ hǎo` harder to read. */
    private val diacriticStripper: Transliterator? by lazy {
        runCatching {
            Transliterator.getInstance("NFD; [:Nonspacing Mark:] Remove; NFC")
        }.getOrNull()
    }

    /**
     * Fills in whichever annotations the reader asked for.
     *
     * One pass rather than two, because both come out of the same analysis: the romaji and
     * the kana gloss for 君 are two readings of one dictionary lookup. Furigana is
     * Japanese-only by definition, so [furigana] is ignored for every other script.
     */
    suspend fun annotate(
        document: LyricsDocument,
        romanize: Boolean,
        furigana: Boolean,
        stripDiacritics: Boolean = false,
        /** How to read Chinese; [ChineseReading.AUTO] asks [detectChineseReading]. */
        chinese: ChineseReading = ChineseReading.MANDARIN,
        hokkienSpelling: HokkienSpelling = HokkienSpelling.TAILO,
        cantoneseSpelling: CantoneseSpelling = CantoneseSpelling.JYUTPING,
        /** What the listener has said about this song's readings. */
        rules: SongRules = SongRules.NONE,
    ): LyricsDocument = withContext(Dispatchers.Default) {
        if (!romanize && !furigana) return@withContext document

        val corpus = document.lines.joinToString("\n") { it.text }

        // How to read a Han character: 燃 is moeru in a Japanese lyric and rán in a Chinese one. Taken
        // from the song and then asked of each line, because a song is allowed to change language.
        val scripts = HanScripts.of(document.lines.map { it.text })
        val hanScript = scripts.song
        @Suppress("NAME_SHADOWING")
        val document = withoutKanaByKana(document, scripts)
        val anyJapanese = document.lines.any { line -> line.text.any { it.isHanCharacter() || isKana(it) } && scripts.of(line.text) == Script.JAPANESE }

        val wantFurigana = furigana && anyJapanese
        val wantRomaji = romanize && containsRomanizableScript(corpus, hanScript)
        if (!wantRomaji && !wantFurigana) return@withContext document

        // A の in a Chinese line is read by it too.
        if (anyJapanese || wantRomaji && document.lines.any { line -> scriptRuns(line.text, scripts.of(line.text)).any { it.script == Script.JAPANESE } }) {
            prepareTokenizer()
        }

        // Hokkien and Cantonese are decided once, for the song, like Japanese above: most of their
        // lines could be Mandarin, and only the rest of the song can say which.
        val reading = when {
            !wantRomaji || !scripts.hasChinese -> ChineseReading.MANDARIN
            // Asked only of a song with Chinese in it: asking loads both languages' tables.
            chinese == ChineseReading.AUTO && corpus.any(HanFold::isHan) ->
                detectChineseReading(scripts.chineseLines)
            chinese == ChineseReading.AUTO -> ChineseReading.MANDARIN
            else -> chinese
        }

        val held = heldFor(document)

        var produced = false
        val lines = document.lines.map { line ->
            if (line.isInterlude || line.text.isBlank()) return@map line
            val lineScript = scripts.of(line.text)
            val marked = if (rules.lines.isEmpty() || !wantRomaji || lineScript != Script.CHINESE) {
                null
            } else {
                rules.lines[lineKey(line.text)]
            }
            // A Japanese line in a Hokkien song has no Hokkien in it.
            val lineReading = if (lineScript == Script.CHINESE) marked ?: reading else ChineseReading.MANDARIN
            val annotated = annotateLine(
                // What the source sent for it may be in the language the listener says it is not.
                if (marked == ChineseReading.MANDARIN) line.withoutRomanization() else line,
                lineScript,
                stripDiacritics,
                wantRomaji,
                hokkienSpelling.takeIf { lineReading == ChineseReading.HOKKIEN && HokkienWords.isAvailable },
                held,
                wantFurigana,
                cantoneseSpelling.takeIf { lineReading == ChineseReading.CANTONESE && CantoneseWords.isAvailable },
                fixes = if (wantRomaji || lineScript == Script.JAPANESE) rules.fixes else emptyList(),
            )
            if (annotated !== line) produced = true
            annotated
        }

        if (!produced) return@withContext document
        document.copy(
            lines = lines,
            hasRomanization = document.hasRomanization || wantRomaji,
            // Still the dominant script: a language tag names one language, and a translator asked
            // about a bilingual song has to be told something.
            language = document.language ?: scriptLanguage(detectScript(corpus).let { if (it == Script.JAPANESE) hanScript else it }),
        )
    }

    /**
     * [document] without the readings that are Japanese a kana at a time, "sa yo na ra", as NetEase's and
     * some of the community's are: they say nothing of where words are.
     */
    private fun withoutKanaByKana(document: LyricsDocument, scripts: HanScripts): LyricsDocument {
        fun pieces(line: LyricLine) = line.romanized.orEmpty().split(NOT_LETTERS).filter(String::isNotEmpty)
        fun inKana(pieces: List<String>) = pieces.count(ONE_KANA::matches) >= pieces.size * 0.85
        val japanese = document.lines.filter { it.text.any(::isKana) }.flatMap(::pieces)
        if (japanese.size < 12 || !inKana(japanese)) return document
        return document.copy(
            lines = document.lines.map {
                // One syllable is not in pieces, and "ni wo ta" in a Chinese verse is how it is meant to be.
                val pieces = pieces(it)
                if (pieces.size > 1 && scripts.of(it.text) == Script.JAPANESE && inKana(pieces)) it.copy(romanized = null) else it
            },
        )
    }

    private fun LyricLine.withoutRomanization() =
        copy(romanized = null, syllables = syllables.map { it.copy(romanized = null, romanizedStartsWord = null) })

    private fun scriptLanguage(script: Script): String? = when (script) {
        Script.JAPANESE -> "ja"
        Script.CHINESE -> "zh"
        Script.KOREAN -> "ko"
        Script.CYRILLIC -> "ru"
        Script.GREEK -> "el"
        else -> null
    }

    private fun annotateLine(
        line: LyricLine,
        hanScript: Script,
        stripDiacritics: Boolean,
        wantRomaji: Boolean,
        hokkien: HokkienSpelling? = null,
        held: Int = Int.MAX_VALUE,
        wantFurigana: Boolean = false,
        cantonese: CantoneseSpelling? = null,
        fixes: List<ReadingFix> = emptyList(),
    ): LyricLine {
        if (hanScript == Script.JAPANESE) {
            val words = if (fixes.isEmpty()) emptyList() else fixedWords(line.wholeText, fixes)
            val clear = line.withoutReadingsAt(words.flatMapTo(HashSet()) { it.start until it.end })
            return annotateLine(clear, hanScript, stripDiacritics, wantRomaji, hokkien, held, wantFurigana, cantonese, emptyMap(), words)
        }
        val spoken = when {
            hokkien != null -> SpokenLanguage.HOKKIEN
            cantonese != null -> SpokenLanguage.CANTONESE
            else -> SpokenLanguage.MANDARIN
        }
        val fixed = if (fixes.isEmpty()) emptyMap() else fixedReadings(line.wholeText, spoken, fixes)
        return annotateLine(line.withoutReadingsAt(fixed.keys), hanScript, stripDiacritics, wantRomaji, hokkien, held, wantFurigana, cantonese, fixed, emptyList())
    }

    /** The line as its syllables spell it, which is what a reading's index counts along. */
    private val LyricLine.wholeText: String
        get() = if (syllables.isEmpty()) text else syllables.joinToString("") { it.text }

    /** What the source sent for the characters being corrected goes, or it would be kept over the correction. */
    private fun LyricLine.withoutReadingsAt(indices: Set<Int>): LyricLine {
        if (indices.isEmpty()) return this
        var end = 0
        return copy(
            romanized = null,
            furigana = emptyList(),
            syllables = syllables.map { syllable ->
                val start = end
                end += syllable.text.length
                if (indices.none { it in start until end }) {
                    syllable
                } else {
                    syllable.copy(romanized = null, romanizedStartsWord = null, kana = null)
                }
            },
        )
    }

    /**
     * The syllables [fixes] put in place of the usual ones, by index into [text].
     *
     * Earlier ones in the list win a character two of them want.
     */
    private fun fixedReadings(text: String, language: SpokenLanguage, fixes: List<ReadingFix>): Map<Int, String> {
        val source = HanCanonical.of(text)
        val folded = HanFold.fold(source)
        val key by lazy { lineKey(text) }
        val usual by lazy { usualReadings(source, language) }
        val letters by lazy { source.indices.filter { source[it].isLetterOrDigit() } }
        val out = HashMap<Int, String>()

        for (fix in fixes) {
            if (fix.language != language) continue
            val syllables = fix.reading?.split(' ') ?: continue
            val wanted = fix.folded
            if (syllables.size != wanted.length) continue
            val starts = if (fix.line != null) {
                if (fix.line != key) continue
                listOfNotNull(fix.position?.let(letters::getOrNull)).filter { folded.startsWith(wanted, it) }
            } else {
                generateSequence(folded.indexOf(wanted)) { folded.indexOf(wanted, it + wanted.length) }
                    .takeWhile { it >= 0 }
                    .filter { wanted.length > 1 || fix.from == null || usual[it] == fix.from }
                    .toList()
            }
            for (start in starts) syllables.forEachIndexed { i, syllable -> out.putIfAbsent(start + i, syllable) }
        }
        return out
    }

    /** What each character of [text] is read as with nothing corrected, in the language's stored spelling. */
    private fun usualReadings(text: String, language: SpokenLanguage): Array<String?> = when (language) {
        SpokenLanguage.HOKKIEN -> HokkienWords.readings(text)?.let { all -> Array(all.size) { all[it]?.syllable } }
        SpokenLanguage.CANTONESE -> CantoneseWords.readings(text)
        else -> (PinyinWords.readings(text) ?: arrayOfNulls(text.length)).also { out ->
            for (i in out.indices) if (out[i] == null && text[i].isHanCharacter()) out[i] = PinyinWords.alone(text[i])
        }
    } ?: arrayOfNulls(text.length)

    /** The least of a line that can be said another way: a Chinese character, or a Japanese word. */
    class Piece(
        val text: String,
        /** Where in the line. */
        val index: Int,
        /** Which of the line's letters and digits it begins at: see [ReadingFix.position]. */
        val position: Int,
        /** With nothing corrected. */
        val usual: String?,
        /** As it is read now. */
        val now: String?,
        /** [now] in Roman letters, for Japanese: は is kept as は and said *wa*. */
        val romaji: String? = null,
    )

    /** Everything in [line], as it is on screen, that could be said another way, read as [language] with [fixes]. */
    suspend fun pieces(line: LyricLine, language: SpokenLanguage, fixes: List<ReadingFix>): List<Piece> {
        if (language == SpokenLanguage.JAPANESE) prepareTokenizer()
        return withContext(Dispatchers.Default) {
            val text = HanCanonical.of(line.wholeText)
            if (language == SpokenLanguage.JAPANESE) return@withContext japanesePieces(text, fixes)
            val usual = usualReadings(text, language)
            val fixed = fixedReadings(text, language, fixes)
            val held = if (language == SpokenLanguage.MANDARIN) heldLiao(line) else emptySet()
            text.indices.filter { text[it].isHanCharacter() }.map { i ->
                Piece(text[i].toString(), i, text.positionOf(i), usual[i], fixed[i] ?: if (i in held) "liǎo" else usual[i])
            }
        }
    }

    private fun japanesePieces(text: String, fixes: List<ReadingFix>): List<Piece> {
        val usual = wordsOf(text, emptyList()) ?: return emptyList()
        return wordsOf(text, fixedWords(text, fixes)).orEmpty()
            .filter { word -> word.surface.any { it.isHanCharacter() || isKana(it) } }
            .map { word ->
                Piece(
                    text = word.surface,
                    index = word.start,
                    position = text.positionOf(word.start),
                    usual = usual.filter { it.start >= word.start && it.end <= word.end }.joinToString("") { it.hiragana }.takeIf(Kana::isReading),
                    // A name the dictionary does not have comes back as it is written.
                    now = word.hiragana.takeIf(Kana::isReading),
                    romaji = word.romaji,
                )
            }
    }

    private fun String.positionOf(index: Int): Int = (0 until index).count { this[it].isLetterOrDigit() }

    /** The ways [text] is said in [language], likeliest first. */
    suspend fun alternatives(text: String, language: SpokenLanguage): List<String> = withContext(Dispatchers.Default) {
        when (language) {
            SpokenLanguage.HOKKIEN -> HokkienWords.alternatives(text.first())
            SpokenLanguage.CANTONESE -> CantoneseWords.alternatives(text.first())
            SpokenLanguage.MANDARIN -> (listOfNotNull(PinyinWords.alone(text.first())) + PinyinWords.alternatives(text.first())).distinct()
            SpokenLanguage.JAPANESE -> SungReadings.of(text)
        }.take(MAX_ALTERNATIVES)
    }

    /** Where in a line already read a held 了 was made *liǎo*; see [sungLiao]. */
    private fun heldLiao(line: LyricLine): Set<Int> {
        var end = 0
        return line.syllables.mapNotNull { syllable ->
            end += syllable.text.length
            val said = syllable.romanized?.trimEnd { !it.isLetter() }?.substringAfterLast(' ')
            (end - syllable.text.length + syllable.text.lastIndexOf('了')).takeIf {
                (said == "liǎo" || said == "liao") && syllable.text.trimEnd { c -> !c.isLetterOrDigit() }.endsWith('了')
            }
        }.toSet()
    }

    private fun annotateLine(
        line: LyricLine,
        hanScript: Script,
        stripDiacritics: Boolean,
        wantRomaji: Boolean,
        hokkien: HokkienSpelling?,
        held: Int,
        wantFurigana: Boolean,
        cantonese: CantoneseSpelling?,
        fixed: Map<Int, String>,
        words: List<FixedWord>,
    ): LyricLine {
        // What a provider ships for a Hokkien song is its own spelling, pinyin-like and without tones,
        // where there is one at all; Tâi-lô replaces it, so the whole song is spelled one way. The
        // same for a Cantonese one, which a provider as often ships in pinyin.
        val replacing = (hokkien != null || cantonese != null) && line.text.any { it.isHanCharacter() }

        if (line.syllables.isEmpty()) {
            // No syllables to carry kana, so the readings go against the text itself.
            var out = line
            if (wantFurigana && hanScript == Script.JAPANESE && line.furigana.isEmpty()) {
                rubyFor(line.text, words)?.let { out = out.copy(furigana = it) }
            }
            if (!wantRomaji || (!replacing && !line.romanized.isNullOrBlank())) return out
            val text = romanizeMixed(line.text, hanScript, stripDiacritics, hokkien, cantonese, fixed, words) ?: return out
            return out.copy(romanized = text)
        }

        // A line timed as one block has no syllables to put readings on either: one reading over
        // the whole line is no gloss. Its readings go against the text, like a plain line's.
        val oneBlock = wantFurigana && hanScript == Script.JAPANESE && line.furigana.isEmpty() && line.isOneBlock
        val furigana = if (oneBlock) rubyFor(line.text, words).orEmpty() else line.furigana

        val syllables = (if (hokkien != null && wantRomaji) {
            hokkienSyllables(line.syllables, stripDiacritics, hokkien, fixed)
        } else if (cantonese != null && wantRomaji) {
            cantoneseSyllables(line.syllables, stripDiacritics, cantonese, fixed)
        } else {
            annotateSyllables(line.syllables, hanScript, stripDiacritics, wantRomaji, held, fixed, words)
        })?.let { annotated -> if (furigana.isNotEmpty()) annotated.map { it.copy(kana = null) } else annotated }
            ?: return if (furigana.isNotEmpty()) line.copy(furigana = furigana) else line
        if (!wantRomaji) return line.copy(syllables = syllables, furigana = furigana)

        val joined = syllables.joinToString("") { syllable ->
            val part = syllable.romanized?.replace(SILENT, "") ?: syllable.text
            val startsWord = syllable.romanizedStartsWord
            // Where the words are is for the reading to say, but for English in the song, which has its own gaps.
            val ours = hokkien != null || cantonese != null ||
                syllable.text.any { it.isLetter() && Character.UnicodeScript.of(it.code) != Character.UnicodeScript.LATIN }
            val continues = if (ours && startsWord != null) !startsWord else syllable.partOfWord
            (if (continues) "" else " ") + part
        }
            // A syllable that is itself a space contributes one, and the join adds another either
            // side of it — so a line with a space between two words came out with three.
            .replace(Regex("\\s{2,}"), " ")
            .trim()

        return line.copy(
            syllables = syllables,
            romanized = if (replacing) joined else line.romanized ?: joined,
            furigana = furigana,
        )
    }

    /**
     * Tâi-lô for a line's timed syllables, read as one line so a word can span them.
     *
     * A syllable that continues a word carries the hyphen at its front and says it does not start a
     * word, so the renderer draws `guân` and `-lâi` side by side as *guân-lâi*. A syllable with no
     * Chinese in it — a Korean or English phrase in the song — is romanized as its own script is.
     */
    private fun hokkienSyllables(
        syllables: List<Syllable>,
        stripDiacritics: Boolean,
        spelling: HokkienSpelling,
        fixed: Map<Int, String>,
    ): List<Syllable>? {
        val lineText = syllables.joinToString("") { it.text }
        val lookup = HanCanonical.of(lineText)
        val byChar = HokkienWords.readings(lookup, fixed)
        val poj = spelling == HokkienSpelling.POJ

        var changed = false
        var offset = 0
        val out = syllables.map { syllable ->
            val start = offset
            val end = start + syllable.text.length
            offset = end
            if (syllable.text.none { it.isHanCharacter() } || byChar == null) {
                if (!syllable.romanized.isNullOrBlank() || syllable.text.any { it.isHanCharacter() }) return@map syllable
                val other = romanizeMixed(syllable.text, Script.CHINESE, stripDiacritics) ?: return@map syllable
                changed = true
                return@map syllable.copy(romanized = other)
            }

            val text = StringBuilder()
            var first: HokkienWords.Reading? = null
            var index = start
            while (index < end) {
                val width = Character.charCount(lookup.codePointAt(index))
                val reading = byChar[index]
                if (reading == null) {
                    text.append(lineText, index, index + width)
                } else {
                    if (first == null) first = reading
                    if (text.isNotEmpty()) text.append(reading.join.ifEmpty { " " })
                    text.append(HokkienWords.spell(reading.syllable, poj))
                }
                index += width
            }
            val lead = first ?: return@map syllable
            val spelled = text.toString().trim().let { if (stripDiacritics) HokkienWords.stripTones(it) else it }
            val continues = lead.join.isNotEmpty() && start > 0
            changed = true
            syllable.copy(
                romanized = if (continues) lead.join + spelled else spelled,
                romanizedStartsWord = !continues,
            )
        }
        return if (changed) out else null
    }

    /**
     * Jyutping or Yale for a line's timed syllables, read as one line so a word can span them.
     * A syllable with no Chinese in it is romanized as its own script is, as in [hokkienSyllables].
     *
     * Every syllable read here starts a word: Jyutping is written a syllable at a time, whatever
     * the source says about which characters it timed together.
     */
    private fun cantoneseSyllables(
        syllables: List<Syllable>,
        stripDiacritics: Boolean,
        spelling: CantoneseSpelling,
        fixed: Map<Int, String>,
    ): List<Syllable>? {
        val lineText = syllables.joinToString("") { it.text }
        val byChar = CantoneseWords.readings(HanCanonical.of(lineText), fixed)

        var changed = false
        var offset = 0
        val out = syllables.map { syllable ->
            val start = offset
            val end = start + syllable.text.length
            offset = end
            // By what has a reading rather than by what looks like Han: 𨋢 is two UTF-16 units,
            // neither of which is a Han character on its own.
            if (byChar == null || (start until end).none { byChar[it] != null }) {
                if (!syllable.romanized.isNullOrBlank() || syllable.text.any { it.isHanCharacter() }) return@map syllable
                val other = romanizeMixed(syllable.text, Script.CHINESE, stripDiacritics) ?: return@map syllable
                changed = true
                return@map syllable.copy(romanized = other)
            }

            val text = StringBuilder()
            // What sits between the readings, in whatever script it is: a Korean phrase timed
            // together with the Chinese is romanized as Korean.
            val other = StringBuilder()
            fun flush() {
                if (other.isEmpty()) return
                val piece = romanizeMixed(other.toString(), Script.CHINESE, stripDiacritics) ?: other.toString()
                if (text.isNotEmpty() && !text.last().isWhitespace() && piece.first().isLetterOrDigit()) text.append(' ')
                text.append(piece)
                other.clear()
            }
            var index = start
            while (index < end) {
                val width = Character.charCount(lineText.codePointAt(index))
                val reading = byChar[index]
                if (reading == null) {
                    other.append(lineText, index, index + width)
                } else {
                    flush()
                    if (text.isNotEmpty() && !text.last().isWhitespace()) text.append(' ')
                    text.append(CantoneseWords.spell(reading, spelling, stripDiacritics))
                }
                index += width
            }
            flush()
            changed = true
            syllable.copy(romanized = text.toString().trim(), romanizedStartsWord = true)
        }
        return if (changed) out else null
    }

    /**
     * Romanize a line's syllables while keeping the one-to-one mapping the renderer
     * needs — every syllable must come out with its own text, or the karaoke wipe has
     * nothing to fill.
     */
    private fun annotateSyllables(
        syllables: List<Syllable>,
        hanScript: Script,
        stripDiacritics: Boolean,
        wantRomaji: Boolean,
        held: Int = Int.MAX_VALUE,
        fixed: Map<Int, String> = emptyMap(),
        words: List<FixedWord> = emptyList(),
    ): List<Syllable>? {
        val lineText = syllables.joinToString("") { it.text }
        val japanese = hanScript == Script.JAPANESE &&
            scriptRuns(lineText, hanScript).any { it.script == Script.JAPANESE }

        if (!japanese) {
            if (!wantRomaji) return null

            // A Chinese reading is decided by the word, and a word spans syllables — 音 and 乐 arrive
            // separately and neither of them is 音乐 — so the line is read whole and each syllable
            // takes the readings for its own characters. Without this the word table could never
            // fire at all, which is the real reason a per-character reading was all there was.
            // Same length by construction, so a reading still lands on the character it came
            // from. What the provider sent is still what gets drawn.
            val lookupText = HanCanonical.of(lineText)
            val byWord = if (hanScript == Script.CHINESE) PinyinWords.readings(lookupText, fixed) else null
            // Korean too: what closes one syllable is read with what opens the next, so the line is
            // read whole and each syllable then takes its own piece. See [Hangul].
            //
            // Read from a line rebuilt with the word gaps the syllables remember rather than from
            // the text joined: a parser that trimmed the space between 옷 and 입어 would otherwise
            // have the first word's last consonant read with the second, as *o sibeo*.
            val korean = StringBuilder(lineText.length + 8)
            val koreanStarts = IntArray(syllables.size)
            for ((at, syllable) in syllables.withIndex()) {
                val gap = at > 0 && !syllable.partOfWord && korean.isNotEmpty() && !korean.last().isWhitespace()
                if (gap) korean.append(' ')
                koreanStarts[at] = korean.length
                korean.append(syllable.text)
            }
            val koreanText = korean.toString()
            val byHangul = if (syllables.any { !it.romanized.isNullOrBlank() }) {
                null
            } else {
                Hangul.readings(koreanText)
            }

            // Per-character scripts otherwise: each syllable converts independently, and by its own
            // script rather than the song's, so a Korean line inside a Japanese song reads as Korean.
            var changed = false
            var offset = 0
            val out = syllables.mapIndexed { at, syllable ->
                val start = offset
                offset += syllable.text.length
                if (!syllable.romanized.isNullOrBlank()) return@mapIndexed syllable
                val korean = byHangul?.let {
                    koreanSpan(
                        it, koreanStarts[at], syllable.text.length, koreanText, hanScript, stripDiacritics,
                        fixed.filterKeys { i -> i in start until offset }.mapKeys { (i, _) -> i - start },
                    )
                }
                val romanized = korean
                    ?: byWord
                    ?.let { spanReading(it, lookupText, start, syllable.text.length) }
                    // The table stores tone marks, and this path does not go through `romanizeText`,
                    // so "drop tone marks" has to be honoured here too or the setting would apply to
                    // some syllables of a line and not others.
                    ?.let { if (stripDiacritics) stripDiacritics(it) else it }
                    ?: romanizeMixed(syllable.text, hanScript, stripDiacritics)
                    ?: return@mapIndexed syllable
                changed = true
                // Where this syllable's reading came from the line's Korean, the lyric's own gaps
                // say where the words are, so the layout is told rather than left to space every
                // syllable. A syllable read some other way keeps whatever it arrived with.
                val startsWord = if (korean != null) !syllable.partOfWord else syllable.romanizedStartsWord
                syllable.copy(
                    // A 了 someone corrected is said as they said, held or not.
                    romanized = if (hanScript == Script.CHINESE && (start until offset).none { it in fixed }) sungLiao(syllable, romanized, held, stripDiacritics) else romanized,
                    romanizedStartsWord = startsWord,
                )
            }
            return if (changed) out else null
        }

        // Reconstruct the line exactly as written so the analyser sees real words,
        // and remember where each syllable sits inside it.
        val builder = StringBuilder()
        val ranges = ArrayList<IntRange>(syllables.size)
        for (syllable in syllables) {
            val start = builder.length
            builder.append(syllable.text)
            ranges += start until builder.length
        }
        val text = builder.toString()
        if (text.isBlank()) return null

        val spans = wordsOf(text, words) ?: return null

        var changed = false
        val out = syllables.mapIndexed { index, syllable ->
            val range = ranges[index]
            val kana = syllable.kana ?: kanaFor(range, spans, syllable.text)

            if (!wantRomaji || !syllable.romanized.isNullOrBlank()) {
                if (kana == syllable.kana) return@mapIndexed syllable
                changed = true
                return@mapIndexed syllable.copy(kana = kana)
            }

            val romanized = romajiFor(range, spans).trim().ifEmpty {
                // A word corrected to something shorter than its syllables leaves some with no sound
                // of their own. Nothing at all would have the characters drawn in its place.
                if (words.any { range.first >= it.start && range.last < it.end }) SILENT else ""
            }
            if (romanized.isEmpty()) {
                if (kana == syllable.kana) return@mapIndexed syllable
                changed = true
                return@mapIndexed syllable.copy(kana = kana)
            }
            changed = true
            syllable.copy(
                romanized = romanized,
                // A syllable that a token starts at is the start of a word; one that
                // merely continues a token, or begins an ending, is the middle of one.
                romanizedStartsWord = spans.any { it.start == range.first && !it.joined },
                kana = kana,
            )
        }
        if (!wantRomaji) return if (changed) out else null

        // Second pass, for the parts of a bilingual line the analyser had nothing to say about.
        // Kuromoji hands back the surface form of a word it does not know, so a Hangul syllable in a
        // Japanese song comes out of the pass above still written in Hangul — which is precisely the
        // half of "Chasing Lightning" that never got romanized. Anything still in another script gets
        // a second go with the engine for whatever script it is actually in.
        var fixed = false
        val patched = out.map { syllable ->
            if (!needsAnotherPass(syllable.romanized)) return@map syllable
            val romanized = romanizeMixed(syllable.text, hanScript, stripDiacritics)
                ?: return@map syllable
            fixed = true
            syllable.copy(
                romanized = romanized,
                // A foreign run inside a Japanese line is its own word, whatever the analyser made
                // of the characters around it.
                romanizedStartsWord = true,
            )
        }
        return when {
            fixed -> patched
            changed -> out
            else -> null
        }
    }

    private class TokenSpan(
        val start: Int,
        val end: Int,
        val surface: String,
        val romaji: String,
        /** Katakana reading, for furigana. Null when the surface is already kana. */
        val kana: String?,
        /**
         * For a corrected word, what goes over each of its characters when it is timed in pieces, and
         * nothing over its kana. A sung reading need not have the word's own kana in it.
         */
        val glosses: List<String>? = null,
        /** False for a word with kanji in it that nothing here can say. */
        val known: Boolean = true,
        val name: Boolean = false,
        /** What the analyser has it as; for a corrected word, what the end of it was. */
        val kind: WordEndings.Kind? = null,
        /** An ending of the word before it, and written with it. */
        val joined: Boolean = false,
    ) {
        fun joined() = TokenSpan(start, end, surface, romaji, kana, glosses, known, name, kind, joined = true)

        /** Where the romaji of each of its characters begins, when [glosses] and its own kana say. */
        private val cuts: List<Int>? = glosses?.let { over ->
            val said = surface.indices.map { i -> over[i].ifEmpty { Kana.toKatakana(surface.substring(i, i + 1)).takeIf(Romaji::isPureKana).orEmpty() } }
            if (said.joinToString("") != (kana ?: Kana.toKatakana(surface))) return@let null
            (0..said.size).map { i ->
                // From the end first: a ッ or a long vowel is only itself with what follows it, ik-kai and doo-myaku.
                val rest = Romaji.fromKana(said.drop(i).joinToString(""))
                if (romaji.endsWith(rest)) romaji.length - rest.length
                else Romaji.fromKana(said.take(i).joinToString("")).commonPrefixWith(romaji).length
            }.takeIf { at -> said.indices.all { at[it] < at[it + 1] || said[it].isEmpty() } }
        }

        /** Where the romaji of the character at [index] begins: by its share of the word when nothing says. */
        fun cut(index: Int): Int = cuts?.get(index)
            ?: (index.toFloat() / surface.length * romaji.length).toInt().coerceIn(0, romaji.length)

        /** How it is said, as a correction would spell it. */
        val hiragana: String get() = Kana.toHiragana(kana ?: surface)
    }

    /** A Japanese word someone corrected: where it is in the text, and its reading in hiragana. */
    class FixedWord(val start: Int, val end: Int, val reading: String)

    private fun Token.span(offset: Int = 0) = TokenSpan(
        start = offset + position,
        end = offset + position + surface.length,
        surface = surface,
        romaji = romaji(),
        kana = kanaReading(),
        known = listOf(pronunciation, reading).any { !it.isNullOrBlank() && it != "*" } || surface.none { it.isHanCharacter() || it == '々' },
        name = partOfSpeechLevel2 == "固有名詞",
        kind = WordEndings.Kind(partOfSpeechLevel1, partOfSpeechLevel2, baseForm?.takeIf { it != "*" } ?: surface, conjugationForm.orEmpty()),
    )

    /** The words of [text] as the analyser alone has them. */
    private fun analysed(text: String): List<TokenSpan>? =
        tokenizer?.let { tokenizer ->
            runCatching {
                val own = tokenizer.tokenize(text).map { it.span() }
                val modern = JapaneseWords.respelled(text, own.map { it.found() })
                if (modern == text) own else tokenizer.tokenize(modern).map { it.span().spelledAs(text) }
            }.getOrNull()
        }

    private fun TokenSpan.found() = JapaneseWords.Found(start, end, hiragana.takeIf { known }, name)

    /** The same word with the kana [text] has for it, which are not all as they are said. */
    private fun TokenSpan.spelledAs(text: String): TokenSpan {
        val written = text.substring(start, end)
        if (written == surface) return this
        return TokenSpan(start, end, written, romaji, kana?.let { if (written.last() != surface.last()) it.dropLast(1) + toKatakana(written.last()) else it }, known = known, name = name, kind = kind)
    }

    /**
     * The words of [text], with [fixed] ones in place of whatever the dictionary has there. Null when
     * there is no dictionary.
     */
    private fun wordsOf(text: String, fixed: List<FixedWord>): List<TokenSpan>? {
        val (words, corrected) = correctedWordsOf(text, fixed) ?: return null
        return words.mapIndexed { i, word ->
            val before = words.getOrNull(i - 1)?.takeIf { it.end == word.start && it.romaji.isNotEmpty() }
            // One that was corrected is a word and no ending: 街 had been one.
            val joins = before?.kind != null && word.kind != null && word.start !in corrected &&
                WordEndings.joins(before.kind, before.surface, word.kind, word.surface)
            if (joins) word.joined() else word
        }
    }

    /** The words, and where the corrected ones begin. */
    private fun correctedWordsOf(text: String, fixed: List<FixedWord>): Pair<List<TokenSpan>, Set<Int>>? {
        val tokenizer = this.tokenizer ?: return null
        val own = analysed(text) ?: return null
        val ours = JapaneseWords.of(text, own.map { it.found() })
            .filter { word -> fixed.none { it.start < word.end && it.end > word.start } }
            .map { FixedWord(it.start, it.end, it.reading) }
        val given = fixed + ours
        if (given.isEmpty()) return own to emptySet()

        val out = ArrayList<TokenSpan>(own.size)
        for (word in given) {
            val surface = text.substring(word.start, word.end)
            out += TokenSpan(
                start = word.start,
                end = word.end,
                surface = surface,
                romaji = Romaji.fromKana(word.reading),
                kana = Kana.toKatakana(word.reading).takeIf { it != surface },
                glosses = glosses(surface, Kana.toKatakana(word.reading)),
                // 今 had been taken for the start of a word, like 超.
                kind = own.lastOrNull { it.end == word.end }?.kind?.takeIf { it.part != "接頭詞" },
            )
        }
        for (span in own) {
            val over = given.filter { it.start < span.end && it.end > span.start }
            if (over.isEmpty()) {
                out += span
                continue
            }
            // What a corrected word leaves of one it cuts through is read by itself.
            var from = span.start
            for (word in over.sortedBy { it.start } + FixedWord(span.end, span.end, "")) {
                if (word.start > from) {
                    runCatching { tokenizer.tokenize(text.substring(from, word.start)) }.getOrNull()?.mapTo(out) { it.span(from) }
                }
                from = maxOf(from, word.end)
            }
        }
        return out.sortedBy { it.start } to given.mapTo(HashSet()) { it.start }
    }

    /**
     * [reading] divided among the kanji of [surface]. Where the word's own kana are in the reading they
     * say which part belongs to which: 思い出 as オモイデ is オモ and デ. Where they are not, as in 赤い空
     * sung ユウヤケ, the kanji share all of it.
     */
    private fun glosses(surface: String, reading: String): List<String> {
        val out = MutableList(surface.length) { "" }
        fun share(kana: String, among: List<Int>) {
            // Never between シ and its ャ.
            fun cut(i: Int): Int = (kana.length * i / among.size).let { if (kana.getOrNull(it)?.let { c -> c in "ャュョァィゥェォ" } == true) it + 1 else it }
            among.forEachIndexed { i, at -> out[at] = kana.substring(cut(i), cut(i + 1)) }
        }
        val runs = surface.indices.filterNot { isKana(surface[it]) }
            .fold(ArrayList<ArrayList<Int>>()) { all, i ->
                if (all.lastOrNull()?.last() == i - 1) all.last() += i else all += arrayListOf(i)
                all
            }
        if (runs.isEmpty()) return out
        val pattern = buildString {
            for (i in surface.indices) {
                if (isKana(surface[i])) append(Regex.escape(toKatakana(surface[i]).toString())) else if (runs.any { it.first() == i }) append("(.+?)")
            }
        }
        val match = Regex(pattern).matchEntire(reading)
        if (match == null) share(reading, runs.flatten()) else runs.forEachIndexed { i, run -> share(match.groupValues[i + 1], run) }
        return out
    }

    /**
     * The words [fixes] change in [text]. Earlier ones win where two overlap.
     *
     * For a song or for every song only where the dictionary too sees words begin and end there: 私
     * is not the 私 of 私立.
     */
    private fun fixedWords(text: String, fixes: List<ReadingFix>): List<FixedWord> {
        val ours = fixes.filter { it.language == SpokenLanguage.JAPANESE && it.reading != null }
        if (ours.isEmpty()) return emptyList()
        val source = HanCanonical.of(text)
        val key by lazy { lineKey(text) }
        // As the analyser has it and as it is read now, which joins some of its words: a correction for the
        // 本 of 一本 was made when they were two, and one for 一本 may be made since.
        val usual by lazy { listOf(analysed(source).orEmpty(), wordsOf(source, emptyList()).orEmpty()) }
        val out = ArrayList<FixedWord>()

        for (fix in ours) {
            val size = fix.text.length
            val starts = if (fix.line != null) {
                if (fix.line != key) continue
                source.indices.filter { source[it].isLetterOrDigit() }.getOrNull(fix.position ?: -1)
                    ?.takeIf { source.startsWith(fix.text, it) }.let(::listOfNotNull)
            } else {
                generateSequence(source.indexOf(fix.text)) { source.indexOf(fix.text, it + size) }
                    .takeWhile { it >= 0 }
                    .filter { start ->
                        usual.any { words ->
                            words.any { it.start == start } && words.any { it.end == start + size } &&
                                (size > 1 || fix.from == null || words.first { it.start == start }.hiragana == fix.from)
                        }
                    }
                    .toList()
            }
            for (start in starts) {
                if (out.none { it.start < start + size && it.end > start }) out += FixedWord(start, start + size, fix.reading!!)
            }
        }
        return out
    }

    /**
     * The romaji covering [range].
     *
     * A token usually lines up with a syllable, but not always: `食べて` may arrive as
     * three timed syllables inside one token whose reading (`tabete`) is only defined
     * for the whole thing. When that happens the reading is split across the syllables
     * in proportion to how many characters each covers, unless the word's own kana say
     * which sound is whose ([TokenSpan.cut]) — approximate per syllable, but
     * it never drops or duplicates a sound across the line, which is what would
     * actually look broken.
     */
    private fun romajiFor(range: IntRange, spans: List<TokenSpan>): String {
        val builder = StringBuilder()
        for (span in spans) {
            if (span.end <= range.first || span.start > range.last) continue
            val spanLength = span.end - span.start
            if (spanLength <= 0 || span.romaji.isEmpty()) continue

            val overlapStart = maxOf(range.first, span.start)
            val overlapEnd = minOf(range.last + 1, span.end)
            if (overlapStart >= overlapEnd) continue

            if (overlapStart == span.start && !span.joined && builder.isNotEmpty() && span.romaji[0].isLetter()) builder.append(' ')
            if (overlapStart == span.start && overlapEnd == span.end) {
                builder.append(span.romaji)
            } else {
                val from = span.cut(overlapStart - span.start)
                val to = span.cut(overlapEnd - span.start).coerceAtLeast(from)
                builder.append(span.romaji, from, to)
            }
        }
        return builder.toString()
    }

    /**
     * The kana gloss for [range], or null when it needs none.
     *
     * A syllable that is already kana is left alone — printing おも over 思 is useful,
     * printing う over う is noise. A kanji syllable that sits inside a longer token
     * takes a proportional slice of that token's reading, on the same basis as the
     * romaji: approximate per syllable, but never losing or repeating a sound.
     */
    /** A reading over each run of kanji in [text], or null when there is none to give. */
    private fun rubyFor(text: String, words: List<FixedWord>): List<Ruby>? {
        if (!text.any { it.isHanCharacter() }) return null
        val rubies = (wordsOf(text, words) ?: return null).mapNotNull { word ->
            if (!word.surface.any { it.isHanCharacter() }) return@mapNotNull null
            kanjiRuby(word.surface, word.kana ?: return@mapNotNull null, word.start)
        }
        return rubies.takeIf { it.isNotEmpty() }
    }

    /**
     * [reading] narrowed to the kanji of [surface]: a token's kana at either end is in the reading
     * too, and a gloss belongs over the characters that need one. 帰る with カエル gives カエ over
     * 帰. Kana inside the token stays with the kanji — 思い出 is read as one.
     */
    private fun kanjiRuby(surface: String, reading: String, position: Int): Ruby? {
        val spoken = reading.map { toKatakana(it) }
        var head = 0
        while (head < surface.length && head < spoken.size && isKana(surface[head]) &&
            toKatakana(surface[head]) == spoken[head]
        ) {
            head++
        }
        var tail = 0
        while (tail < surface.length - head && tail < spoken.size - head &&
            isKana(surface[surface.length - 1 - tail]) &&
            toKatakana(surface[surface.length - 1 - tail]) == spoken[spoken.size - 1 - tail]
        ) {
            tail++
        }
        val over = surface.substring(head, surface.length - tail)
        if (over.none { it.isHanCharacter() } || spoken.size - tail <= head) return null
        return Ruby(
            start = position + head,
            end = position + surface.length - tail,
            kana = reading.substring(head, reading.length - tail),
            wordStart = position,
            wordEnd = position + surface.length,
        )
    }

    private fun isKana(c: Char) = c in '\u3041'..'\u3096' || c in '\u30a1'..'\u30f6'

    private fun toKatakana(c: Char) = if (c in '\u3041'..'\u3096') c + 0x60 else c

    private fun kanaFor(range: IntRange, spans: List<TokenSpan>, surface: String): String? {
        if (!surface.any { it.isHanCharacter() }) return null

        val builder = StringBuilder()
        for (span in spans) {
            if (span.end <= range.first || span.start > range.last) continue
            val reading = span.kana ?: continue
            val spanLength = span.end - span.start
            if (spanLength <= 0 || reading.isEmpty()) continue

            val overlapStart = maxOf(range.first, span.start)
            val overlapEnd = minOf(range.last + 1, span.end)
            if (overlapStart >= overlapEnd) continue

            if (overlapStart == span.start && overlapEnd == span.end) {
                builder.append(reading)
            } else if (span.glosses != null) {
                for (i in overlapStart until overlapEnd) builder.append(span.glosses[i - span.start])
            } else {
                val from = ((overlapStart - span.start).toFloat() / spanLength *
                    reading.length).toInt().coerceIn(0, reading.length)
                val to = ((overlapEnd - span.start).toFloat() / spanLength *
                    reading.length).toInt().coerceIn(from, reading.length)
                builder.append(reading, from, to)
            }
        }
        return builder.toString().trim().takeIf { it.isNotEmpty() && it != surface }
    }

    private fun Char.isHanCharacter(): Boolean =
        this in '\u4e00'..'\u9fff' || this in '\u3400'..'\u4dbf' || this in '\uf900'..'\ufaff'

    /** Katakana reading straight from the dictionary, or null if there is nothing to add. */
    private fun Token.kanaReading(): String? =
        (reading ?: pronunciation)?.takeIf { it.isNotBlank() && it != "*" && it != surface }

    private fun Token.romaji(): String {
        val spelled = this.reading?.takeIf { it.isNotBlank() && it != "*" }
        val reading = pronunciation?.takeIf { it.isNotBlank() && it != "*" }?.let { said ->
            // As it is said, は as wa, but a long vowel as it is spelled: 今日 is kyou and 遠い is tooi.
            if (spelled?.length != said.length) said else String(CharArray(said.length) { if (said[it] == 'ー') spelled[it] else said[it] })
        } ?: spelled
        return when {
            // という is toiu, though it is said toyuu.
            reading.orEmpty().endsWith("ユウ") && this.reading.orEmpty().endsWith("イウ") -> Romaji.fromKana(this.reading)
            reading != null -> Romaji.fromKana(reading)
            Romaji.isPureKana(surface) -> Romaji.fromKana(surface)
            // Unknown word (often a foreign name in katakana already handled above, or
            // punctuation): leave it as it is rather than inventing a reading.
            else -> surface
        }
    }

    /**
     * Romanize text that may change script partway through.
     *
     * Each run goes to the engine for its own script and the pieces are joined back together, so
     * "불꽃처럼 燃えろ" comes back as Korean romanization followed by Japanese rather than half of one.
     * A Latin run passes through untouched — there is nothing to convert, and dropping it would lose
     * the English word in the middle of the line.
     */
    fun romanizeMixed(
        text: String,
        hanScript: Script,
        stripDiacritics: Boolean = false,
        hokkien: HokkienSpelling? = null,
        cantonese: CantoneseSpelling? = null,
        /** Syllables to use for some characters, by index. */
        fixed: Map<Int, String> = emptyMap(),
        /** Japanese words to read another way. */
        words: List<FixedWord> = emptyList(),
    ): String? {
        val runs = scriptRuns(text, hanScript)
        if (runs.isEmpty()) return null
        if (runs.size == 1) return romanizeText(text, runs.first().script, stripDiacritics, hokkien, cantonese, fixed, words)

        var converted = false
        val out = StringBuilder()
        for (run in runs) {
            val within = if (fixed.isEmpty()) fixed else {
                fixed.filterKeys { it - run.start in run.text.indices }.mapKeys { it.key - run.start }
            }
            val piece = romanizeText(run.text, run.script, stripDiacritics, hokkien, cantonese, within,
                words.filter { it.start >= run.start && it.end <= run.start + run.text.length }
                    .map { FixedWord(it.start - run.start, it.end - run.start, it.reading) },
            )
            if (piece != null) converted = true
            val text = piece ?: run.text
            if (text.isEmpty()) continue
            // A gap between two runs, unless one of them already brought its own: `moeroBULLETPROOF`
            // is not a reading of anything.
            if (out.isNotEmpty() && !out.last().isWhitespace() && !text.first().isWhitespace()) {
                out.append(' ')
            }
            out.append(text)
        }
        if (!converted) return null
        return out.toString().replace(Regex("\\s{2,}"), " ").trim().takeIf { it.isNotEmpty() }
    }

    fun romanizeText(
        text: String,
        script: Script,
        stripDiacritics: Boolean = false,
        /** Read Chinese as Taiwanese Hokkien, spelled this way, rather than as Mandarin. */
        hokkien: HokkienSpelling? = null,
        /** Read Chinese as Cantonese, spelled this way, rather than as Mandarin. */
        cantonese: CantoneseSpelling? = null,
        fixed: Map<Int, String> = emptyMap(),
        words: List<FixedWord> = emptyList(),
    ): String? {
        if (text.isBlank()) return null
        // A radical that depicts an ideograph is not that ideograph, and nothing has a reading for
        // one. Canonical for the engines only; the "did anything change" test below still compares
        // against what arrived, so a character that genuinely has no reading still reports none.
        val source = HanCanonical.of(text)
        val converted = when (script) {
            Script.JAPANESE -> wordsOf(source, words)
                ?.joinToString("") { word -> if (word.romaji.isEmpty()) "" else if (word.joined) word.romaji else " ${word.romaji}" }
                ?.trim()

            Script.CHINESE -> when {
                hokkien != null -> HokkienWords.romanize(source, poj = hokkien == HokkienSpelling.POJ, fixes = fixed)
                // Spelled without its tones here when asked: a tone that is a digit is not a mark
                // the stripper below would find.
                cantonese != null -> CantoneseWords.romanize(source, cantonese, stripDiacritics, fixed)
                else -> chinesePinyin(source, fixed)
            }
            // ICU behind it for text written as separate jamo rather than as syllables, which
            // [Hangul] does not compose and which used to get a reading.
            // Composed first: text written as separate jamo is the same Korean, and [Hangul]
            // reads syllables. Whatever is left in Hangul after that — a jamo standing alone, as in
            // ㅋㅋ — goes to ICU, which is the one thing it was good for.
            Script.KOREAN -> java.text.Normalizer.normalize(source, java.text.Normalizer.Form.NFC)
                .let { composed -> withIcuForJamo(Hangul.romanize(composed) ?: composed) }
            Script.CYRILLIC -> transliterate("Cyrillic-Latin", source)?.let { Cyrillic.popular(it) }
            Script.GREEK -> transliterate("Greek-Latin", source)
            Script.LATIN, Script.OTHER -> null
        } ?: return null

        val cleaned = converted.replace(Regex("\\s{2,}"), " ").trim()
        if (cleaned.isEmpty() || cleaned == text) return null
        return if (stripDiacritics) {
            when {
                script != Script.CHINESE -> diacriticStripper?.transliterate(cleaned) ?: cleaned
                hokkien != null -> HokkienWords.stripTones(cleaned)
                cantonese != null -> cleaned
                else -> diacriticStripper?.transliterate(cleaned) ?: cleaned
            }
        } else {
            cleaned
        }
    }

    /**
     * Pinyin for a stretch of Chinese, by word where the word matters.
     *
     * [PinyinWords] holds the 31,710 words that are not simply their characters one by one, and each
     * character's reading by itself for the rest. Those are ICU's, bundled: loading ICU's own rules
     * took a television seconds, on the first Chinese song of every run.
     */
    private fun chinesePinyin(text: String, fixed: Map<Int, String>): String? {
        val byWord = PinyinWords.readings(text, fixed) ?: arrayOfNulls(text.length)

        // By code point, not by char. An emoji or an Extension-B ideograph is a surrogate pair,
        // and stepping through UTF-16 units would read each half separately and push a separator
        // between them, turning one character into two broken ones.
        val out = StringBuilder(text.length * 4)
        var afterReading = false
        var index = 0
        while (index < text.length) {
            val codePoint = text.codePointAt(index)
            val width = Character.charCount(codePoint)
            val raw = text.substring(index, index + width)
            val reading = byWord[index]
                ?: if (width == 1) PinyinWords.alone(text[index]) else transliterate("Han-Latin", raw)?.takeIf { it != raw && Character.isIdeographic(codePoint) }
            // Apart from the word beside it, and from the comma before it, but not from a bracket or a
            // colon: (nǚ)： and not ( nǚ ) ：.
            val last = out.lastOrNull()
            val apart = when {
                last == null || last.isWhitespace() -> false
                reading != null -> last.isLetterOrDigit() || last in "，。、！？；：,!?;:)）】」』"
                else -> afterReading && Character.isLetterOrDigit(codePoint)
            }
            if (apart) out.append(' ')
            out.append(reading ?: raw)
            afterReading = reading != null
            index += width
        }
        return out.toString().takeIf { it.isNotEmpty() }
    }

    /**
     * The reading for one syllable's characters, taken from the line's word-level readings.
     *
     * Null when no word covered any of them, which leaves the syllable to the ordinary path — the
     * table only holds what ICU gets wrong, so "not covered" means "ICU was already right".
     */
    private fun stripDiacritics(text: String): String =
        diacriticStripper?.let { runCatching { it.transliterate(text) }.getOrNull() } ?: text

    /**
     * How long a syllable has to last to count as held: twice the song's typical syllable, and 700 ms
     * at the least. Measured on word-timed songs, a 了 sung in passing lasts 0.2 to 1 times the
     * typical syllable, and one held out 2.4 to 3.7 times.
     */
    private fun heldFor(document: LyricsDocument): Int {
        val lengths = document.lines.flatMap { line ->
            line.syllables.filter { it.text.isNotBlank() && !it.endInferred }.map { it.endMs - it.startMs }
        }.filter { it > 0 }.sorted()
        if (lengths.size < 20) return Int.MAX_VALUE
        return maxOf(2 * lengths[lengths.size / 2], 700)
    }

    /**
     * 了 held out is sung *liǎo*, not the particle's *le*: a held note needs a vowel to hold, and
     * singers give it one. Nothing in the text says so, only the timing, so only a syllable that
     * ends in 了 — punctuation aside — and lasts at least [held] changes, and only where it would
     * otherwise read *le*. A syllable whose end the source never gave is left alone: its length
     * includes whatever pause follows it.
     */
    private fun sungLiao(syllable: Syllable, romanized: String, held: Int, stripDiacritics: Boolean): String {
        if (syllable.endInferred || syllable.endMs - syllable.startMs < held) return romanized
        if (!syllable.text.trimEnd { !it.isLetterOrDigit() }.endsWith('了')) return romanized
        val spoken = romanized.trimEnd { !it.isLetter() }
        if (spoken.substringAfterLast(' ') != "le") return romanized
        return spoken.dropLast(2) + (if (stripDiacritics) "liao" else "liǎo") + romanized.substring(spoken.length)
    }

    /**
     * Hand ICU whatever is still written in Hangul: a jamo on its own, which [Hangul] reads as
     * nothing because it reads syllables. Null when there is nothing left to read.
     */
    private fun withIcuForJamo(text: String): String? {
        if (text.none { it.isHangulJamo() }) return text.takeIf { it.isNotEmpty() }
        val out = StringBuilder(text.length * 2)
        var index = 0
        while (index < text.length) {
            if (!text[index].isHangulJamo()) {
                out.append(text[index])
                index++
                continue
            }
            var end = index
            while (end < text.length && text[end].isHangulJamo()) end++
            val run = text.substring(index, end)
            out.append(transliterate("Hangul-Latin", run) ?: run)
            index = end
        }
        return out.toString().takeIf { it.isNotEmpty() && it != text }
    }

    /** A jamo written on its own, rather than composed into a syllable. */
    private fun Char.isHangulJamo(): Boolean =
        code in 0x1100..0x11FF || code in 0x3130..0x318F || code in 0xA960..0xA97F

    /**
     * One timed syllable's reading, from the line's Korean.
     *
     * The Korean comes from [Hangul.readings], which read the whole line, so a consonant that moved
     * across a syllable boundary is already where it belongs. Anything else in the same span is
     * romanized as its own script — 이好 keeps both the *chi* it was given and a reading for the
     * 好 — and punctuation is passed through. Null when there was no Korean in it at all, which
     * leaves the span to the ordinary path.
     */
    private fun koreanSpan(
        byChar: Array<String?>,
        start: Int,
        length: Int,
        text: String,
        hanScript: Script,
        stripDiacritics: Boolean,
        /** Corrected syllables, by index from [start]. */
        fixed: Map<Int, String>,
    ): String? {
        if (length <= 0 || start + length > byChar.size) return null
        var read = false
        val out = StringBuilder(length * 3)
        val other = StringBuilder()
        var otherAt = 0
        // Set once another script's run has been written, so the gap goes between the two scripts
        // and nowhere else: 같이 好 is *gachi hǎo*, and 같이 stays *gachi*.
        var crossed = false
        fun gap(piece: CharSequence) {
            if (out.isNotEmpty() && !out.last().isWhitespace() && piece.first().isLetterOrDigit()) {
                out.append(' ')
            }
        }
        fun flush() {
            if (other.isEmpty()) return
            // By the song's own reading of Han, so a Chinese character beside the Korean is read
            // as Chinese rather than left on the page.
            val within = if (fixed.isEmpty()) fixed else {
                fixed.filterKeys { it - otherAt in other.indices }.mapKeys { it.key - otherAt }
            }
            val piece = romanizeMixed(other.toString(), hanScript, stripDiacritics, fixed = within)
            if (piece == null) {
                // Latin needs no conversion, but it is still the other script: 같이LOVE is two words.
                gap(other)
                out.append(other)
                crossed = true
            } else {
                gap(piece)
                out.append(piece)
                crossed = true
            }
            other.clear()
        }
        for (index in start until start + length) {
            val piece = byChar[index]
            if (piece == null) {
                if (other.isEmpty()) otherAt = index - start
                other.append(text[index])
            } else {
                flush()
                read = true
                if (crossed) {
                    gap(piece)
                    crossed = false
                }
                out.append(piece)
            }
        }
        flush()
        return if (read) out.toString().takeIf { it.isNotBlank() } else null
    }

    private fun spanReading(
        byWord: Array<String?>,
        lineText: String,
        start: Int,
        length: Int,
    ): String? {
        if (length <= 0 || start + length > lineText.length) return null
        var covered = false
        val out = StringBuilder(length * 4)
        var index = start
        while (index < start + length) {
            val width = Character.charCount(lineText.codePointAt(index))
            if (byWord[index] != null) covered = true
            // A supplementary character has no per-character reading to fall back on, so the whole
            // syllable goes to the ordinary path rather than being read half a codepoint at a time.
            val reading = (byWord[index] ?: (if (width == 1) PinyinWords.alone(lineText[index]) else null))
                ?: return null
            if (out.isNotEmpty()) out.append(' ')
            out.append(reading)
            index += width
        }
        if (!covered) return null
        return out.toString().takeIf { it.isNotEmpty() }
    }

    private fun transliterate(id: String, text: String): String? {
        val instance = transliterators.getOrPut(id) {
            runCatching { Transliterator.getInstance(id) }.getOrNull()
        } ?: return null
        return runCatching { instance.transliterate(text) }.getOrNull()
    }

    /**
     * Open the Japanese dictionary, on the first Japanese track of the session and never on the main
     * thread: the first time of all it has to be unpacked.
     */
    suspend fun prepareTokenizer() {
        if (tokenizer != null) return
        tokenizerLock.withLock {
            if (tokenizer != null) return
            tokenizer = withContext(Dispatchers.IO) {
                JapaneseDictionary.tokenizer(files)
            }
        }
    }
}

/**
 * Whether a romanization still has work left in it.
 *
 * Blank means nothing was produced; anything still in a non-Latin script means an engine was handed
 * text it did not understand and gave it back unchanged, which is how a Japanese dictionary answers a
 * question about Hangul.
 */
internal fun needsAnotherPass(romanized: String?): Boolean =
    romanized.isNullOrBlank() || containsNonLatinScript(romanized)
