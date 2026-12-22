package com.melisma.app.lyrics.romanize

import org.junit.Assert.assertEquals
import org.junit.Test

/** Rows come out of a table as a line-by-line reader would give them, which is what the loaders were written against. */
class TableTextTest {

    private fun rows(resource: String): List<Pair<String, String?>> {
        val out = ArrayList<Pair<String, String?>>()
        eachTableRow(TableTextTest::class.java, resource) { text, start, tab, end ->
            out += if (tab < 0) text.substring(start, end) to null else text.substring(start, tab) to text.substring(tab + 1, end)
        }
        return out
    }

    @Test
    fun `a row is split at its first tab, and an empty or last row is still a row`() {
        assertEquals(
            listOf("a" to "b", "no tab" to null, "" to null, "x" to "", "" to "y", "last" to "one"),
            rows("/tabletext/rows.txt"),
        )
    }

    @Test
    fun `a carriage return is not part of the row`() {
        assertEquals(listOf("a" to "b", "no tab" to null), rows("/tabletext/crlf.txt"))
    }

    @Test
    fun `text is read as UTF-8`() {
        assertEquals(listOf("後來" to "hou"), rows("/tabletext/han.txt"))
    }

    @Test
    fun `a table that is not there has no rows`() {
        assertEquals(emptyList<Pair<String, String?>>(), rows("/tabletext/missing.txt"))
    }
}
