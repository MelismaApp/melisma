package com.melisma.app.lyrics.romanize

/**
 * The rows of a bundled table, with the tab that splits each one found along the way.
 *
 * The tables are read whole and cut where they stand, rather than line by line through a reader:
 * that made a string for every line before the loaders made two more of it, and on a television
 * with one slow core the garbage was most of what loading them cost. [each] gets the text and where
 * the row starts, its tab (-1 when it has none) and where it ends; a loader takes only the pieces it
 * keeps. A resource that is missing or unreadable has no rows.
 */
internal inline fun eachTableRow(owner: Class<*>, resource: String, each: (text: String, start: Int, tab: Int, end: Int) -> Unit) {
    val text = tableText(owner, resource) ?: return
    val length = text.length
    var start = 0
    // Both searches are the runtime's own, which is several times quicker than a loop of ours before
    // the code has been compiled — and every table is read once, cold. The next tab is looked for
    // again only once the row has gone past it, so a row without one does not cost a search of the rest.
    var nextTab = -2
    while (start < length) {
        var at = text.indexOf('\n', start)
        val next = if (at < 0) length.also { at = it } else at + 1
        if (nextTab != -1 && nextTab < start) nextTab = text.indexOf('\t', start)
        val tab = if (nextTab in start until at) nextTab else -1
        if (at > start && text[at - 1] == '\r') at--
        each(text, start, if (tab < at) tab else -1, at)
        start = next
    }
}

/** The whole of the table at [resource], or null when it is not there. */
internal fun tableText(owner: Class<*>, resource: String): String? =
    runCatching { owner.getResourceAsStream(resource)?.use { String(it.readBytes(), Charsets.UTF_8) } }.getOrNull()
