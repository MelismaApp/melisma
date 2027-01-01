package com.melisma.app.lyrics.parse

import com.melisma.app.lyrics.model.LineRole
import com.melisma.app.lyrics.model.LyricLine
import com.melisma.app.lyrics.model.Syllable
import com.melisma.app.util.isRtlText
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonPrimitive

/**
 * LRCLIB's `lyricsfile`, which is YAML and has the time of each word where somebody gave it:
 *
 * ```
 * lines:
 * - text: one two
 *   start_ms: 1000
 *   end_ms: 2400
 *   words:
 *   - text: 'one '
 *     start_ms: 1000
 * ```
 *
 * Only what LRCLIB writes is read, not YAML.
 */
object LyricsfileParser {

    private val FIELD = Regex("""^( *)(- )?([a-z_]+):(?: (.*))?$""")

    private class Timed(var text: String = "", var startMs: Int? = null, var endMs: Int? = null)
    private class Line(val own: Timed = Timed(), val words: MutableList<Timed> = ArrayList())

    /** The lines, or null when the file has no time for each word. */
    fun parse(raw: String): List<LyricLine>? {
        val lines = ArrayList<Line>()
        var inLines = false
        var current: Timed? = null
        // A long text goes on in the rows below it, further in.
        var open: StringBuilder? = null
        fun close() {
            open?.let { current?.text = scalar(it.toString()) }
            open = null
        }

        for (row in raw.lineSequence()) {
            val field = FIELD.matchEntire(row)
            if (field == null) {
                open?.append(' ')?.append(row.trim())
                continue
            }
            val (indent, dash, name, value) = field.destructured
            val depth = indent.length + dash.length
            if (depth == 0) {
                close()
                inLines = name == "lines"
                continue
            }
            if (!inLines) continue
            // Words in a folded text may end in a colon.
            if (open != null && dash.isEmpty() && name !in NAMES) {
                open!!.append(' ').append(row.trim())
                continue
            }
            close()
            if (dash.isNotEmpty()) {
                current = if (indent.isEmpty()) Line().also { lines += it }.own else Timed().also { lines.lastOrNull()?.words?.add(it) }
            }
            when (name) {
                "text" -> open = StringBuilder(value)
                "start_ms" -> current?.startMs = value.toIntOrNull()
                "end_ms" -> current?.endMs = value.toIntOrNull()
            }
        }
        close()

        return lines.mapNotNull(::line).sortedBy { it.startMs }.takeIf(::byWord)
    }

    private fun line(line: Line): LyricLine? {
        val start = line.own.startMs ?: return null
        val timed = line.words.filter { it.startMs != null }
        val syllables = ArrayList<Syllable>(timed.size)
        val text = StringBuilder()
        var afterSpace = true
        for ((i, word) in timed.withIndex()) {
            val said = word.text.trim()
            if (said.isNotEmpty()) {
                val partOfWord = !afterSpace && !word.text.first().isWhitespace()
                val until = word.endMs ?: timed.getOrNull(i + 1)?.startMs ?: line.own.endMs ?: word.startMs!!
                syllables += Syllable(said, word.startMs!!, maxOf(until, word.startMs!!), partOfWord, endInferred = word.endMs == null)
                if (!partOfWord && text.isNotEmpty()) text.append(' ')
                text.append(said)
            }
            afterSpace = said.isEmpty() || word.text.last().isWhitespace()
        }
        // Where only some of the words have a time, the line has all of them.
        fun tight(of: CharSequence) = of.filterNot(Char::isWhitespace).toString()
        val written = line.own.text.trim()
        if (written.isNotEmpty() && tight(written) != tight(text)) syllables.clear()
        val whole = if (syllables.isEmpty()) written else text.toString()
        if (whole.isEmpty()) return null
        return LyricLine(
            role = LineRole.LEAD,
            startMs = minOf(start, syllables.firstOrNull()?.startMs ?: start),
            endMs = maxOf(line.own.endMs ?: start, syllables.lastOrNull()?.endMs ?: start),
            text = whole,
            syllables = syllables,
            rtl = whole.isRtlText(),
        )
    }

    /**
     * Whether it is timed by the word and not only said to be: a Japanese phrase has no spaces, and
     * some files have all of one as a word.
     */
    private fun byWord(lines: List<LyricLine>): Boolean {
        val sung = lines.filter { line -> line.text.count { it.isLetterOrDigit() } > 4 }
        if (sung.isEmpty()) return false
        val timed = sung.count { line ->
            val letters = line.text.count { it.isLetterOrDigit() }
            val spaceless = line.text.count { it in '\u3040'..'\u9fff' } * 2 > letters
            if (spaceless) line.syllables.size * LONGEST_WORD >= letters else line.syllables.size * 2 > line.text.split(' ').size
        }
        return timed * 10 >= sung.size * 7
    }

    /** What a YAML value says: quoted either way, or as it is. */
    private fun scalar(value: String): String {
        val text = value.trim()
        return when {
            text.length > 1 && text.startsWith('\'') && text.endsWith('\'') -> text.substring(1, text.length - 1).replace("''", "'")
            text.length > 1 && text.startsWith('"') && text.endsWith('"') ->
                runCatching { Json.parseToJsonElement(text).jsonPrimitive.content }.getOrDefault(text.substring(1, text.length - 1))
            else -> text
        }
    }

    private val NAMES = setOf("text", "start_ms", "end_ms", "words")

    /** In characters, of Japanese or Chinese. */
    private const val LONGEST_WORD = 4
}
