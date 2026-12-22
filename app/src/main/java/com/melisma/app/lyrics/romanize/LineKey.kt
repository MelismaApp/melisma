package com.melisma.app.lyrics.romanize

import java.security.MessageDigest

/**
 * What a line is remembered by when the listener says which language it is in.
 *
 * Its words rather than its place, so a chorus marked once is marked everywhere it comes back, and
 * another source's copy of the song, with its lines numbered differently, keeps the marks. Folded
 * to Simplified and without spaces or punctuation, which are what sources differ in.
 *
 * A digest and not the words themselves: this is kept in the settings, which go into a backup, and
 * lyrics do not belong there.
 */
internal fun lineKey(text: String): String {
    val words = HanFold.fold(text).filter(Char::isLetterOrDigit).lowercase()
    val digest = MessageDigest.getInstance("SHA-256").digest(words.toByteArray(Charsets.UTF_8))
    return digest.take(8).joinToString("") { "%02x".format(it) }
}
