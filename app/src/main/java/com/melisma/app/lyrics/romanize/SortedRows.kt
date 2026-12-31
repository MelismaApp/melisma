package com.melisma.app.lyrics.romanize

/**
 * A table of words read where it lies: [text] is a row to a word, the word and then a tab and what it
 * maps to, in order of the words by their UTF-16 units. A row without a tab maps to nothing, "".
 *
 * Put in a map, a table of a hundred thousand words was hundreds of thousands of objects made before
 * the first line of a song could be read, which on a television was most of the wait. A song asks for a
 * few thousand words, and finding each takes seventeen steps.
 */
internal class SortedRows(private val text: String) : AbstractMap<String, String>() {

    override fun isEmpty(): Boolean = text.isEmpty()

    override fun containsKey(key: String): Boolean = find(key) >= 0

    override fun get(key: String): String? {
        val start = find(key)
        if (start < 0) return null
        val from = start + key.length
        return if (from < text.length && text[from] == '\t') text.substring(from + 1, endOf(from)) else ""
    }

    /** Where the row for [key] starts, or -1. */
    private fun find(key: String): Int {
        if (key.isEmpty()) return -1
        var low = 0
        var high = text.length
        while (low < high) {
            val start = text.lastIndexOf('\n', (low + high) / 2 - 1).let { if (it < low) low else it + 1 }
            val order = compare(start, key)
            when {
                order == 0 -> return start
                order < 0 -> low = endOf(start) + 1
                else -> high = start
            }
        }
        return -1
    }

    /** How the word at [start] stands to [key]. */
    private fun compare(start: Int, key: String): Int {
        for (i in key.indices) {
            val at = start + i
            // A tab or the row's end sorts before anything a word is written with.
            val char = if (at < text.length) text[at] else '\n'
            if (char != key[i]) return char.compareTo(key[i])
        }
        val after = start + key.length
        return if (after >= text.length || text[after] == '\t' || text[after] == '\n') 0 else 1
    }

    private fun endOf(from: Int): Int = text.indexOf('\n', from).let { if (it < 0) text.length else it }

    /** Every row, for the few things that have to look through them all. */
    override val entries: Set<Map.Entry<String, String>> = object : AbstractSet<Map.Entry<String, String>>() {
        override val size: Int by lazy { text.count { it == '\n' } + if (text.isEmpty() || text.endsWith('\n')) 0 else 1 }

        override fun iterator() = iterator {
            var start = 0
            while (start < text.length) {
                val end = endOf(start)
                val tab = text.indexOf('\t', start).let { if (it < 0 || it > end) end else it }
                yield(java.util.AbstractMap.SimpleImmutableEntry(text.substring(start, tab), if (tab < end) text.substring(tab + 1, end) else ""))
                start = end + 1
            }
        }
    }

    companion object {
        /** The table at [resource], or an empty one when it is not there. */
        fun of(owner: Class<*>, resource: String): SortedRows = SortedRows(tableText(owner, resource).orEmpty())
    }
}
