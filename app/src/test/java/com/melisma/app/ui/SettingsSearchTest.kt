package com.melisma.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** A setting is found by its name, by another word for it, and despite a slip of the finger. */
class SettingsSearchTest {

    private fun titles(query: String) = SettingsSearch.search(query).map { it.title }

    @Test
    fun `a setting is found by its own name, from the start of a word`() {
        assertEquals("Sync offset", titles("sync offset").first())
        assertEquals("Sync offset", titles("offs").first())
        assertEquals("Furigana", titles("furi").first())
        assertEquals("Furigana", titles("FURIGANA").first())
    }

    @Test
    fun `and by the words people use for it instead`() {
        assertEquals("Sync offset", titles("delay").first())
        assertEquals("Sync offset", titles("lyrics are late").first())
        assertEquals("Furigana", titles("kana").first())
        assertEquals("Popup lyrics", titles("pip").first())
        assertEquals("Text size", titles("zoom").first())
        assertEquals("Follow the system battery saver", titles("low power").first())
        assertTrue("Keep the screen on while playing" in titles("sleep"))
    }

    @Test
    fun `one slip of the finger is forgiven`() {
        assertEquals("Sync offset", titles("ofset").first())
        assertEquals("Furigana", titles("furigna").first())
        assertEquals("Romanization", titles("romanisation").first())
        // A short word is taken as typed: "kana" is not a slip for "kanji" or "karaoke".
        assertEquals(listOf("Furigana"), titles("kana"))
    }

    @Test
    fun `the entry with more of the words comes first, and the rest are still offered`() {
        val found = titles("text size")
        assertEquals("Text size", found.first())
        assertTrue("Text animation" in found)

        val apple = titles("apple music token")
        assertEquals(setOf("Apple Music developer token", "Apple Music user token"), apple.take(2).toSet())
    }

    @Test
    fun `a title's accents and symbols do not have to be typed`() {
        assertEquals("Sing 了 as liǎo", titles("liao").first())
        assertEquals("Spotify sp_dc cookie", titles("sp dc").first())
        assertEquals("lrc.red", titles("lrc red").first())
    }

    @Test
    fun `Cantonese finds both where it is spelled and where a song is told to be it`() {
        val found = titles("cantonese")
        assertTrue(found.toString(), "Spell Cantonese in" in found && "Read this song as" in found)
    }

    @Test
    fun `a section is found too, and says it is one`() {
        val car = SettingsSearch.search("driving").first()
        assertEquals("Android Auto", car.title)
        assertTrue(car.isSection)
        assertEquals("Players to follow", titles("podcast").first())
    }

    @Test
    fun `every section is on one page, and choosing a song's source is found by what people call it`() {
        val placed = SettingsSearch.groups.flatMap { it.sections }
        assertEquals(SettingsSearch.sections.keys, placed.toSet())
        assertEquals("on two pages", placed.size, placed.toSet().size)
        for (query in listOf("lyrics from", "choose source", "this song source", "pick provider")) {
            assertTrue(query, "Lyrics from" in titles(query).take(3))
        }
        assertTrue("Offset for this song" in titles("this song offset").take(2))
    }

    @Test
    fun `words that name no setting find nothing, and filler is ignored`() {
        assertTrue(titles("").isEmpty())
        assertTrue(titles("   ").isEmpty())
        assertTrue(titles("zzzzzz").isEmpty())
        assertTrue(titles("how do i turn off the").isEmpty())
        assertEquals("Depth blur", titles("how do i turn off the blur").first())
        // A single letter is only ever a whole word.
        assertTrue(titles("s").isEmpty())
    }

    @Test
    fun `no more than asked for come back`() {
        assertEquals(3, SettingsSearch.search("source", limit = 3).size)
    }

    /**
     * The index is a list beside the sheet, so the sheet's source is read to keep the two in step:
     * every row the sheet draws can be found, and everything that can be found is still a row.
     */
    @Test
    fun `the index and the sheet name the same rows and sections`() {
        val source = File("src/main/java/com/melisma/app/ui/SettingsSheet.kt").readText()
        val indexed = SettingsSearch.entries.filterNot { it.isSection }.map { it.title }.toSet()

        val rows = Regex("""\b(?:ToggleRow|SliderRow|ChipGroup|MenuRow|ActionRow|SecretField)\(\s*(?:title|label) = "([^"]+)"""")
            .findAll(source).map { it.groupValues[1] }.filterNot { '$' in it }.toSet()
        assertTrue(rows.size > 60)
        assertEquals("rows the search cannot find", emptySet<String>(), rows - indexed)

        // Rows whose title is worked out as they are drawn, and the sources, are quoted somewhere.
        val gone = indexed.filterNot { "\"$it\"" in source }
        assertEquals("entries that are no longer rows", emptyList<String>(), gone)

        val headings = Regex("""\bSection\(\s*title = "([^"]+)"""").findAll(source).map { it.groupValues[1] }.toSet()
        assertEquals(headings, SettingsSearch.sections.values.toSet())
        val keys = Regex("""openSection == "([a-z]+)"""").findAll(source).map { it.groupValues[1] }.toSet()
        assertEquals(keys, SettingsSearch.sections.keys)

        // What is on a sheet of its own is reached by the row that opens it.
        val onSheets = Regex("""\bOptionsSheet\("[^\n]*\n.*?\n        }\n""", RegexOption.DOT_MATCHES_ALL).findAll(source)
            .flatMap { sheet -> rows.filter { "= \"$it\"" in sheet.value } }.toSet()
        assertTrue("Include saved lyrics" in onSheets)
        for (entry in SettingsSearch.entries) {
            assertEquals(entry.title, entry.title in onSheets, entry.within != null)
            if (entry.within != null) assertTrue(entry.title, SettingsSearch.entries.any { it.title == entry.within && it.section == entry.section && it.within == null })
        }

        assertTrue(SettingsSearch.entries.all { it.section in SettingsSearch.sections })
        val sections = SettingsSearch.entries.filter { it.isSection }
        assertTrue(sections.all { it.title == SettingsSearch.sections[it.section] })
        assertEquals("two entries with one name", emptyList<String>(), indexed.groupBy { it }.filter { it.value.size > 1 }.keys.toList())
    }
}
