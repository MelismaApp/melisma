package com.melisma.app.lyrics

import com.melisma.app.lyrics.romanize.Romanizer
import com.melisma.app.settings.ChineseReading

/** The Chinese in one line and how each character of it is said, for changing that. */
class LineReadings(
    val language: ChineseReading,
    val characters: List<Romanizer.CharacterReading>,
    private val said: Corrections,
    private val song: SongIdentity,
) {
    /** Whether nothing comes between the character at [index] and the next, so the two could be a word. */
    fun adjoins(index: Int): Boolean =
        characters.getOrNull(index + 1)?.let { it.index == characters[index].index + 1 } == true

    /** Whether this phone has a correction for exactly these characters, reaching this far, to take back. */
    fun isCorrected(
        text: String,
        word: List<Romanizer.CharacterReading>,
        everySong: Boolean,
        here: Boolean,
        line: String,
    ): Boolean {
        val wanted = ReadingFix(
            language = language,
            text = text,
            from = word.singleOrNull()?.usual,
            reading = null,
            at = 0,
            line = line.takeIf { here },
            position = word.first().position.takeIf { here },
        ).id
        val known = if (everySong) said.everywhere else said.forSong(song)?.readings.orEmpty()
        return known.any { it.id == wanted && it.reading != null }
    }
}
