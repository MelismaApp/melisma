package com.melisma.app.lyrics.parse

import android.util.Xml
import com.melisma.app.lyrics.model.LineRole
import com.melisma.app.lyrics.model.LyricLine
import com.melisma.app.lyrics.model.LyricsDocument
import com.melisma.app.lyrics.model.LyricsKind
import com.melisma.app.lyrics.model.Syllable
import com.melisma.app.lyrics.model.withInterludes
import com.melisma.app.util.isRtlText
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader

/**
 * TTML parser for the Apple Music / Spicy Lyrics dialect — the only widely used
 * format that carries true per-syllable timings, duet agents, background vocals,
 * official romanizations and official translations in one file.
 *
 * Everything it does not recognise is skipped rather than treated as an error, so a
 * file with extra vendor metadata still loads.
 */
object TtmlParser {

    private const val ROLE_BACKGROUND = "x-bg"

    /**
     * Untimed sibling spans carrying a line's romanization and translation.
     *
     * The community TTML corpus puts them at the end of the `<p>`, like this:
     *
     * ```
     * <span begin="…" end="…">僕</span><span begin="…" end="…">を</span>
     * <span ttm:role="x-translation" xml:lang="zh-CN">…</span>
     * <span ttm:role="x-roman">bo ku wo</span>
     * ```
     *
     * They have no `begin`, so without recognising them they would be read as syllables at
     * time zero and the romaji would be spliced into the sung line.
     */
    /** HTML entity names that turn up in hand-written TTML, which XML itself does not define. */
    private val HTML_ENTITIES = mapOf(
        "&nbsp;" to "\u00a0",
        "&ndash;" to "\u2013",
        "&mdash;" to "\u2014",
        "&hellip;" to "\u2026",
        "&lsquo;" to "\u2018",
        "&rsquo;" to "\u2019",
        "&ldquo;" to "\u201c",
        "&rdquo;" to "\u201d",
    )

    /**
     * Write out the HTML entities as the characters they mean.
     *
     * XML defines five entities and an unknown one is a fatal error, so a hand-written file with
     * `&nbsp;` in it lost the whole song rather than one space. Done to the text rather than through
     * `defineEntityReplacementText`, which Android's parser refuses while it is processing DOCTYPEs.
     * `&amp;nbsp;` is left alone: the `&` there belongs to `&amp;`, so the name is not preceded by one.
     */
    private fun withHtmlEntities(xml: String): String {
        if ('&' !in xml) return xml
        // Inside CDATA an entity spelling is literal text, so those stretches are copied across
        // untouched rather than rewritten.
        val out = StringBuilder(xml.length)
        var at = 0
        while (at < xml.length) {
            val open = xml.indexOf(CDATA_OPEN, at)
            val until = if (open < 0) xml.length else open
            out.append(rewriteEntities(xml.substring(at, until)))
            if (open < 0) break
            val close = xml.indexOf(CDATA_CLOSE, open)
            val end = if (close < 0) xml.length else close + CDATA_CLOSE.length
            out.append(xml, open, end)
            at = end
        }
        return out.toString()
    }

    private fun rewriteEntities(text: String): String {
        if ('&' !in text) return text
        var out = text
        for ((entity, replacement) in HTML_ENTITIES) {
            if (entity in out) out = out.replace(entity, replacement)
        }
        return out
    }

    /** What a trailing syllable is given when nothing in the line says how long anything lasts. */
    private const val DEFAULT_SYLLABLE_MS = 500

    private const val CDATA_OPEN = "<![CDATA["
    private const val CDATA_CLOSE = "]]>"

    private const val ROLE_ROMANIZATION = "x-roman"
    private const val ROLE_TRANSLATION = "x-translation"

    fun parse(
        xml: String,
        providerName: String,
        providerId: String,
        /** The translation to take, when the file has one in more than one language. */
        translateTo: String? = null,
    ): LyricsDocument? = runCatching { parseOrThrow(xml, providerName, providerId, translateTo) }.getOrNull()

    private fun parseOrThrow(
        xml: String,
        providerName: String,
        providerId: String,
        translateTo: String?,
    ): LyricsDocument? {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(withHtmlEntities(xml)))

        var wordTiming = false
        var noTiming = false
        val agentTypes = LinkedHashMap<String, String>()
        val songWriters = ArrayList<String>()
        // itunes:key -> alternate text, for whole-line entries.
        val transliterationByKey = HashMap<String, String>()
        // By language, when the file has more than one.
        val translations = LinkedHashMap<String, MutableMap<String, String>>()
        var sungIn: String? = null
        // itunes:key of a span -> alternate text, for per-syllable entries.
        val transliterationBySpanKey = HashMap<String, Reading>()
        val lines = ArrayList<RawLine>()
        var language: String? = null

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                when (parser.localName()) {
                    "tt" -> {
                        val timing = parser.attr("itunes:timing")
                        wordTiming = timing?.equals("Word", ignoreCase = true) == true
                        // Apple serves unsynced lyrics as this same TTML and says so here. Taking
                        // its word for it matters because the lines then all parse to 0ms, and a
                        // document claiming line timing it does not have outranks a source that
                        // admits it has none.
                        noTiming = timing?.equals("None", ignoreCase = true) == true
                        language = parser.attr("xml:lang") ?: parser.attr("lang")
                    }

                    "agent" -> {
                        val id = parser.attr("xml:id") ?: parser.attr("id")
                        val type = parser.attr("type") ?: "person"
                        if (id != null) agentTypes[id] = type
                    }

                    "songwriter" -> parser.nextTextSafe()?.trim()?.takeIf { it.isNotEmpty() }
                        ?.let { songWriters += it }

                    "transliteration" -> {
                        val lang = parser.attr("xml:lang").orEmpty()
                        // Which of the two it reads Chinese as is what the song is sung in.
                        when (lang) {
                            "zh-Latn-jyutping" -> sungIn = "yue"
                            "zh-Latn-pinyin" -> sungIn = "zh"
                        }
                        // Apple's pinyin has no tones, and its Korean is spelled and not said, so those two
                        // are better read here. lrc.red's files are Apple's.
                        val ours = providerId in setOf("applemusic", "lrcred") &&
                            (lang.startsWith("ko") || lang.startsWith("zh") && "jyutping" !in lang)
                        readAlternateBlock(
                            parser,
                            "transliteration",
                            if (ours) HashMap() else transliterationByKey,
                            if (ours) HashMap() else transliterationBySpanKey,
                        )
                    }

                    "translation" -> readAlternateBlock(
                        parser,
                        "translation",
                        translations.getOrPut(parser.attr("xml:lang").orEmpty()) { HashMap() },
                        HashMap(),
                    )

                    "p" -> lines += readParagraph(parser, agentTypes)
                }
            }
            event = parser.next()
        }

        if (lines.isEmpty()) return null

        val wanted = translateTo?.substringBefore('-')
        val (translationLang, translationByKey) = translations.entries.firstOrNull { it.key.substringBefore('-').equals(wanted, ignoreCase = true) }?.toPair()
            ?: translations.entries.firstOrNull()?.toPair()
            ?: (null to emptyMap<String, String>())
        val primaryAgent = agentTypes.keys.firstOrNull()
        val withAlternates: List<LyricLine> = lines.map { line ->
            val key = line.ttmlKey
            var out = line
            transliterationByKey[key]?.let { out = out.copy(romanized = it) }
            translationByKey[key]?.let { out = out.copy(translated = it) }
            if (transliterationBySpanKey.isNotEmpty() && out.syllables.isNotEmpty()) {
                val times = HashMap<String, Int>()
                val syllables = out.syllables.mapIndexed { index, syllable ->
                    val timed = nth(times, "$key@${syllable.startMs}-${syllable.endMs}")
                    val reading = transliterationBySpanKey["$key.${index + 1}"]
                        // Apple repeats the words that are in Latin letters already.
                        ?: transliterationBySpanKey[timed]?.takeIf { it.text != syllable.text }
                    reading?.let { syllable.copy(romanized = it.text, romanizedStartsWord = it.startsWord) }
                        ?: syllable
                }
                out = out.copy(syllables = syllables)
            }
            out.model(primaryAgent)
        }

        val hasSyllables = withAlternates.any { it.syllables.isNotEmpty() }
        return LyricsDocument(
            kind = when {
                wordTiming || hasSyllables -> LyricsKind.SYLLABLE
                noTiming -> LyricsKind.STATIC
                else -> LyricsKind.LINE
            },
            lines = withAlternates.withInterludes(),
            providerName = providerName,
            providerId = providerId,
            songWriters = songWriters.distinct(),
            language = language,
            sungIn = sungIn,
            translationLanguage = (translationLang ?: lines.firstNotNullOfOrNull { it.translatedTo })?.takeIf { it.isNotBlank() },
            hasRomanization = withAlternates.any {
                it.romanized != null || it.syllables.any { s -> s.romanized != null }
            },
            hasTranslation = withAlternates.any { it.translated != null },
        )
    }

    /** [key], told apart from the same one before it: two syllables may have the same times. */
    private fun nth(seen: MutableMap<String, Int>, key: String): String {
        val n = seen.merge(key, 1, Int::plus)
        return if (n == 1) key else "$key#$n"
    }

    /** What one syllable is read as, and whether that begins a word, when the file says. */
    private class Reading(val text: String, val startsWord: Boolean?)

    /** A line plus the TTML bookkeeping we need before it becomes a [LyricLine]. */
    private class RawLine(
        val role: LineRole,
        val startMs: Int,
        val endMs: Int,
        val text: String,
        val syllables: List<Syllable>,
        val agent: String?,
        val ttmlKey: String,
        val romanized: String? = null,
        val translated: String? = null,
        val translatedTo: String? = null,
    ) {
        fun copy(
            romanized: String? = this.romanized,
            translated: String? = this.translated,
            syllables: List<Syllable> = this.syllables,
        ) = RawLine(role, startMs, endMs, text, syllables, agent, ttmlKey, romanized, translated, translatedTo)

        fun model(primaryAgent: String?): LyricLine = LyricLine(
            role = role,
            startMs = startMs,
            endMs = endMs,
            text = text,
            syllables = syllables,
            oppositeAligned = agent != null && primaryAgent != null && agent != primaryAgent,
            rtl = text.isRtlText(),
            romanized = romanized,
            translated = translated,
        )
    }

    private fun readParagraph(
        parser: XmlPullParser,
        agentTypes: Map<String, String>,
    ): List<RawLine> {
        val begin = parseTime(parser.attr("begin"))
        val end = parseTime(parser.attr("end"))
        val key = parser.attr("itunes:key") ?: parser.attr("key") ?: ""
        val agent = parser.attr("ttm:agent") ?: parser.attr("agent")

        val lead = ArrayList<Syllable>()
        val background = ArrayList<Syllable>()
        val leadText = StringBuilder()
        val backgroundText = StringBuilder()
        var pendingSpaceLead = true
        var pendingSpaceBackground = true
        var romanization: String? = null
        var translation: String? = null
        var translatedTo: String? = null
        var backgroundNeedsLineWindow = false
        var depth = 1

        // The plain-text body, used when the paragraph has no timed spans at all.
        val flatText = StringBuilder()

        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> {
                    depth++
                    if (parser.localName() == "span") {
                        val role = parser.attr("ttm:role") ?: parser.attr("role")
                        if (role == ROLE_BACKGROUND) {
                            // This group's own window, so a line with two of them does not have
                            // the gap between them filled in as if it were singing.
                            val groupStart = parseTime(parser.attr("begin"))
                            val groupEnd = parseTime(parser.attr("end"))
                            val nested = readSpanGroup(parser)
                            depth--
                            val group = ArrayList<Syllable>(nested.size)
                            for (span in nested) {
                                val partOfWord = !pendingSpaceBackground && !span.leadingSpace
                                group += Syllable(
                                    text = span.text,
                                    startMs = span.startMs,
                                    endMs = span.endMs,
                                    partOfWord = partOfWord,
                                )
                                if (!partOfWord && backgroundText.isNotEmpty()) {
                                    backgroundText.append(' ')
                                }
                                backgroundText.append(span.text)
                                pendingSpaceBackground = span.trailingSpace
                            }
                            if (groupEnd == null) backgroundNeedsLineWindow = true
                            background += fillTimes(group, groupStart, groupEnd)
                        } else if (role == ROLE_ROMANIZATION || role == ROLE_TRANSLATION) {
                            val lang = parser.attr("xml:lang")
                            val text = readSpanGroup(parser)
                                .joinToString(" ") { it.text }
                                .replace(Regex("\\s+"), " ")
                                .trim()
                            depth--
                            if (text.isNotEmpty()) {
                                if (role == ROLE_ROMANIZATION) {
                                    romanization = romanization ?: text
                                } else {
                                    if (translation == null) {
                                        translation = text
                                        translatedTo = lang
                                    }
                                }
                            }
                        } else {
                            val spans = readSpanGroup(parser)
                            depth--
                            for (span in spans) {
                                val partOfWord = !pendingSpaceLead && !span.leadingSpace
                                lead += Syllable(
                                    text = span.text,
                                    startMs = span.startMs,
                                    endMs = span.endMs,
                                    partOfWord = partOfWord,
                                )
                                if (!partOfWord && leadText.isNotEmpty()) leadText.append(' ')
                                leadText.append(span.text)
                                pendingSpaceLead = span.trailingSpace
                            }
                        }
                    }
                }

                XmlPullParser.TEXT -> {
                    val text = parser.text ?: ""
                    flatText.append(text)
                    if (text.isNotEmpty() && text.isBlank()) pendingSpaceLead = true
                }

                XmlPullParser.END_TAG -> depth--

                XmlPullParser.END_DOCUMENT -> depth = 0
            }
        }

        // A span may arrive with no end, or an end before its begin. Left as the file wrote it, the
        // syllable had no length and its word never filled.
        val leadTimed = fillTimes(lead, begin, end)
        // Timed group by group above. The line's own window is used only for a group that gave
        // none: running it over groups that did would fill the silence between them.
        val backgroundTimed =
            if (backgroundNeedsLineWindow) fillTimes(background, begin, end) else background

        val out = ArrayList<RawLine>(2)
        val flat = if (lead.isNotEmpty()) "" else flatText.toString().replace(Regex("\\s+"), " ").trim()
        // A line written only as its romanization shows it as its text, whichever view is on;
        // keeping it as the romanization too would draw it twice under "show original".
        val romanOnly = lead.isEmpty() && flat.isEmpty() && !romanization.isNullOrEmpty()
        val resolvedLeadText = when {
            lead.isNotEmpty() -> leadText.toString()
            romanOnly -> romanization.orEmpty()
            else -> flat
        }
        if (resolvedLeadText.isNotEmpty() || leadTimed.isNotEmpty()) {
            out += RawLine(
                role = LineRole.LEAD,
                startMs = begin ?: leadTimed.firstOrNull()?.startMs ?: 0,
                endMs = end ?: leadTimed.lastOrNull()?.endMs ?: 0,
                text = resolvedLeadText,
                syllables = leadTimed,
                agent = agent,
                ttmlKey = key,
                romanized = romanization.takeUnless { romanOnly },
                translated = translation,
                translatedTo = translatedTo,
            )
        }
        if (backgroundTimed.isNotEmpty()) {
            out += RawLine(
                role = LineRole.BACKGROUND,
                startMs = backgroundTimed.first().startMs,
                endMs = backgroundTimed.last().endMs,
                text = backgroundText.toString(),
                syllables = backgroundTimed,
                agent = agent,
                ttmlKey = "$key.bg",
            )
        }
        return out
    }

    /**
     * Give every syllable a start and an end that run forwards.
     *
     * A syllable with no usable end runs until the next one starts, or to the line's end; a run of
     * them shares that gap evenly, so the fill still moves across the words rather than jumping.
     * [Syllable.endInferred] marks the ones timed here, which is what keeps them out of the
     * measurement of a held note.
     */
    private fun fillTimes(syllables: List<Syllable>, lineStart: Int?, lineEnd: Int?): List<Syllable> {
        // Only a syllable that ends no later than it begins is repaired. Spans that overlap are
        // left exactly as the file wrote them: that is a legal thing for a file to say.
        fun usable(syllable: Syllable) = syllable.endMs > syllable.startMs
        if (syllables.all { usable(it) }) return syllables
        // A line with no timing anywhere — no window of its own, not one timed syllable, and every
        // span claiming the same instant — is left as it came. Inventing times there would make an
        // untimed file look word-synced. Spans that at least say when they begin are timing, and
        // are repaired below.
        val sameInstant = syllables.all { it.startMs == syllables.first().startMs }
        if (lineEnd == null && sameInstant && syllables.none { usable(it) }) return syllables

        // Where the line runs out. With no end written anywhere, a trailing syllable is given the
        // length the timed ones in this line average, so the fill still moves across it.
        val lengths = syllables.filter { usable(it) }.map { it.endMs - it.startMs }
        val furthest = syllables.maxOf { maxOf(it.startMs, it.endMs) }
        val last = lineEnd ?: (furthest + (lengths.average().takeUnless { it.isNaN() }?.toInt() ?: DEFAULT_SYLLABLE_MS))

        val out = syllables.toMutableList()
        var sung = lineStart ?: syllables.first().startMs
        var index = 0
        while (index < out.size) {
            if (usable(out[index])) {
                sung = maxOf(sung, out[index].endMs)
                index++
                continue
            }
            // Its own begin where it has one, else wherever the singing had reached. A begin of 0
            // is indistinguishable from none here, which costs nothing: the only time the two
            // differ is a span claiming to begin at 0 after something that ran past it, and taking
            // the later of the two is what that should do anyway.
            val from = out[index].startMs.takeIf { it > 0 } ?: sung
            // This syllable and any after it that neither say when they begin nor when they end,
            // sharing the gap before the next syllable that does.
            var next = index + 1
            while (next < out.size && !usable(out[next]) && out[next].startMs <= from) next++
            val until = maxOf(if (next < out.size) out[next].startMs else last, from)
            val count = next - index
            val step = (until - from) / count
            for (offset in 0 until count) {
                val at = from + step * offset
                out[index + offset] = out[index + offset].copy(
                    startMs = at,
                    endMs = if (offset == count - 1) until else at + step,
                    endInferred = true,
                )
            }
            sung = maxOf(sung, until)
            index = next
        }
        return out
    }

    private class TimedSpan(
        val text: String,
        val startMs: Int,
        val endMs: Int,
        val leadingSpace: Boolean,
        val trailingSpace: Boolean,
    )

    /**
     * Read one `<span>` (and any spans nested inside it) into flat timed pieces.
     *
     * Apple nests spans two deep for background vocals and for emphasised words, and
     * leans on the literal whitespace between them to mark word boundaries — so the
     * raw text either side of each span is what tells us whether two syllables belong
     * to the same word.
     */
    private fun readSpanGroup(parser: XmlPullParser): List<TimedSpan> {
        val begin = parseTime(parser.attr("begin"))
        val end = parseTime(parser.attr("end"))
        val out = ArrayList<TimedSpan>(4)
        val own = StringBuilder()
        var depth = 1
        var sawNested = false
        var leadingSpace = true

        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> {
                    if (parser.localName() == "span") {
                        sawNested = true
                        val nested = readSpanGroup(parser)
                        for ((index, span) in nested.withIndex()) {
                            out += if (index == 0) {
                                TimedSpan(
                                    span.text,
                                    span.startMs,
                                    span.endMs,
                                    leadingSpace || span.leadingSpace,
                                    span.trailingSpace,
                                )
                            } else {
                                span
                            }
                        }
                        leadingSpace = nested.lastOrNull()?.trailingSpace ?: leadingSpace
                    } else {
                        depth++
                    }
                }

                XmlPullParser.TEXT -> {
                    val text = parser.text ?: ""
                    if (sawNested) {
                        if (text.isNotBlank()) {
                            // Text sitting between nested spans: keep it as an untimed
                            // piece pinned to the parent's window.
                            out += TimedSpan(
                                text.trim(),
                                out.lastOrNull()?.endMs ?: begin ?: 0,
                                out.lastOrNull()?.endMs ?: end ?: 0,
                                leadingSpace || text.first().isWhitespace(),
                                text.last().isWhitespace(),
                            )
                            leadingSpace = text.last().isWhitespace()
                        } else if (text.isNotEmpty()) {
                            leadingSpace = true
                        }
                    } else {
                        own.append(text)
                    }
                }

                XmlPullParser.END_TAG -> depth--

                XmlPullParser.END_DOCUMENT -> depth = 0
            }
        }

        if (!sawNested) {
            val raw = own.toString()
            val trimmed = raw.trim()
            if (trimmed.isNotEmpty()) {
                out += TimedSpan(
                    text = trimmed,
                    startMs = begin ?: 0,
                    endMs = end ?: begin ?: 0,
                    leadingSpace = raw.firstOrNull()?.isWhitespace() ?: false,
                    trailingSpace = raw.lastOrNull()?.isWhitespace() ?: false,
                )
            }
        }
        return out
    }

    /**
     * Read an `<transliteration>` / `<translation>` block: `<text for="L1">` entries,
     * optionally with `<span for="L1.1">` children for per-syllable alternates. Apple's have the times of
     * the syllables they are for instead, and go in [bySpanKey] as `L1@27395-27549`.
     *
     * Text inside an `x-bg` span belongs to the backing vocal, keyed `L1.bg` like its line; left in,
     * it was appended to the lead's romanization and the backing vocal had none.
     */
    private fun readAlternateBlock(
        parser: XmlPullParser,
        endTag: String,
        byLineKey: MutableMap<String, String>,
        bySpanKey: MutableMap<String, Reading>,
    ) {
        var depth = 1
        var currentKey: String? = null
        val buffer = StringBuilder()
        val backgroundBuffer = StringBuilder()
        var spanKey: String? = null
        val spanBuffer = StringBuilder()
        // One entry per open span: whether it, or a span around it, is a backing vocal.
        val inBackground = ArrayList<Boolean>()
        // Spaces say where words begin, in a text that has any.
        val readings = ArrayList<Pair<String, Reading>>()
        val times = HashMap<String, Int>()
        var spaced = false
        // For the lead and for the backing vocal, which may be in the middle of one of its words.
        val afterSpace = booleanArrayOf(true, true)
        fun voice() = if (inBackground.lastOrNull() == true) 1 else 0

        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> {
                    depth++
                    when (parser.localName()) {
                        "text" -> {
                            currentKey = parser.attr("for") ?: parser.attr("itunes:key")
                            buffer.setLength(0)
                            backgroundBuffer.setLength(0)
                            inBackground.clear()
                            readings.clear()
                            times.clear()
                            spaced = false
                            afterSpace.fill(true)
                        }

                        "span" -> {
                            val role = parser.attr("ttm:role") ?: parser.attr("role")
                            inBackground += (inBackground.lastOrNull() ?: false) || role == ROLE_BACKGROUND
                            spanKey = parser.attr("for") ?: parser.attr("itunes:key") ?: parseTime(parser.attr("begin"))?.let {
                                nth(times, "$currentKey${if (inBackground.last()) ".bg" else ""}@$it-${parseTime(parser.attr("end"))}")
                            }
                            spanBuffer.setLength(0)
                        }
                    }
                }

                XmlPullParser.TEXT -> {
                    val text = parser.text ?: ""
                    if (inBackground.lastOrNull() == true) backgroundBuffer.append(text) else buffer.append(text)
                    if (spanKey != null) {
                        spanBuffer.append(text)
                    } else if (text.any(Char::isWhitespace)) {
                        afterSpace[voice()] = true
                        spaced = true
                    }
                }

                XmlPullParser.END_TAG -> {
                    when (parser.localName()) {
                        "span" -> {
                            val key = spanKey
                            val value = spanBuffer.toString().trim()
                            if (key != null && value.isNotEmpty()) {
                                readings += key to Reading(value, afterSpace[voice()] || spanBuffer.first().isWhitespace())
                                afterSpace[voice()] = spanBuffer.last().isWhitespace()
                                spaced = spaced || afterSpace[voice()] || "@" in key
                            }
                            spanKey = null
                            inBackground.removeLastOrNull()
                        }

                        "text" -> {
                            val key = currentKey
                            val value = buffer.toString().replace(Regex("\\s+"), " ").trim()
                            if (key != null && value.isNotEmpty()) byLineKey[key] = value
                            val background = backgroundBuffer.toString().replace(Regex("\\s+"), " ").trim()
                            if (key != null && background.isNotEmpty()) byLineKey["$key.bg"] = background
                            for ((span, reading) in readings) bySpanKey[span] = if (spaced) reading else Reading(reading.text, null)
                            currentKey = null
                        }

                        endTag -> depth = 0
                    }
                    if (depth > 0) depth--
                }

                XmlPullParser.END_DOCUMENT -> depth = 0
            }
        }
    }

    // ---- small helpers ------------------------------------------------------

    private fun XmlPullParser.localName(): String {
        val raw = name ?: return ""
        val colon = raw.indexOf(':')
        return if (colon >= 0) raw.substring(colon + 1) else raw
    }

    /** Attribute lookup that tolerates the prefix being absent or different. */
    private fun XmlPullParser.attr(qualified: String): String? {
        getAttributeValue(null, qualified)?.let { return it }
        val bare = qualified.substringAfter(':')
        for (i in 0 until attributeCount) {
            val attrName = getAttributeName(i) ?: continue
            if (attrName == qualified) return getAttributeValue(i)
            if (attrName.substringAfter(':') == bare) return getAttributeValue(i)
        }
        return null
    }

    private fun XmlPullParser.nextTextSafe(): String? =
        runCatching { nextText() }.getOrNull()

    /** `hh:mm:ss.mmm`, `mm:ss.mmm`, `12.5s`, `500ms` — all of them turn up. */
    fun parseTime(raw: String?): Int? {
        val value = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null

        if (value.endsWith("ms")) {
            return value.dropLast(2).toFloatOrNull()?.toInt()
        }
        if (value.endsWith("s")) {
            return value.dropLast(1).toFloatOrNull()?.let { (it * 1000f).toInt() }
        }

        val parts = value.split(':')
        return when (parts.size) {
            1 -> parts[0].toFloatOrNull()?.let { (it * 1000f).toInt() }
            2 -> {
                val minutes = parts[0].toIntOrNull() ?: return null
                val seconds = parts[1].toFloatOrNull() ?: return null
                (minutes * 60_000 + (seconds * 1000f).toInt())
            }

            3 -> {
                val hours = parts[0].toIntOrNull() ?: return null
                val minutes = parts[1].toIntOrNull() ?: return null
                val seconds = parts[2].toFloatOrNull() ?: return null
                hours * 3_600_000 + minutes * 60_000 + (seconds * 1000f).toInt()
            }

            else -> null
        }
    }
}
