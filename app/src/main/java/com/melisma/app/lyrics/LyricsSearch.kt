package com.melisma.app.lyrics

import com.melisma.app.lyrics.model.LyricLine
import com.melisma.app.lyrics.model.LyricsDocument
import com.melisma.app.lyrics.romanize.HanFold
import java.text.Normalizer

/** Finding a line of a song by some of its words, in any way it is on screen. */
object LyricsSearch {

    private val marks = Regex("\\p{Mn}+")

    /** Which of [document]'s lines have [query] in them: as written, as romanized or as translated. */
    fun find(document: LyricsDocument, query: String): List<Int> {
        val wanted = plain(query)
        if (wanted.isEmpty()) return emptyList()
        return document.lines.indices.filter { i ->
            val line = document.lines[i]
            !line.isInterlude && listOf(line.text, line.spoken(), line.translated.orEmpty()).any { wanted in plain(it) }
        }
    }

    private fun LyricLine.spoken(): String = romanized ?: syllables.joinToString("") { it.romanized.orEmpty() }

    /** Without what nobody types: accents, spaces, punctuation, and which of two ways a character is written. */
    private fun plain(text: String): String =
        HanFold.fold(marks.replace(Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD), ""))
            // By code point: a rarer character is two chars, and neither is a letter by itself.
            .codePoints().filter(Character::isLetterOrDigit)
            .collect(::StringBuilder, StringBuilder::appendCodePoint, StringBuilder::append).toString()
}
