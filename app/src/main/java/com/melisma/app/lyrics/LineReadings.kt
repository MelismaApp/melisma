package com.melisma.app.lyrics

import com.melisma.app.lyrics.romanize.Romanizer

/** What one line is made of and how each piece of it is said, for changing that. */
class LineReadings(
    val language: SpokenLanguage,
    val pieces: List<Romanizer.Piece>,
    private val said: Corrections,
    private val song: SongIdentity,
) {
    /** Whether nothing comes between the piece at [index] and the next, so the two could be a word. */
    fun adjoins(index: Int): Boolean =
        pieces.getOrNull(index + 1)?.let { next -> next.index == pieces[index].index + pieces[index].text.length } == true

    /** The correction that says [reading] for [word], in the line with key [line], or in all songs, or in this one. */
    fun fix(word: List<Romanizer.Piece>, reading: String?, line: String?): ReadingFix {
        val usual = word.map { it.usual }
        return ReadingFix(
            language = language,
            text = word.joinToString("") { it.text },
            from = if (null in usual) null else usual.joinToString(if (language == SpokenLanguage.JAPANESE) "" else " "),
            reading = reading,
            at = 0,
            line = line,
            position = line?.let { word.first().position },
        )
    }

    /** Whether this phone has said something for exactly what [fix] is for, to take back. */
    fun isCorrected(fix: ReadingFix, everySong: Boolean): Boolean {
        val known = if (everySong) said.everywhere else said.forSong(song)?.readings.orEmpty()
        return known.any { it.id == fix.id && it.reading != null }
    }
}
