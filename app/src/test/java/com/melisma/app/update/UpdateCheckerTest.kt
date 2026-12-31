package com.melisma.app.update

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Version comparison, which decides whether the app offers to replace itself.
 *
 * Wrong in one direction and a fix never reaches anybody; wrong in the other and the app
 * nags about an update that does not exist. A string comparison gets `0.10.0` against
 * `0.9.0` backwards, which is the case that arrives quietly after nine releases.
 */
class UpdateCheckerTest {

    @Test
    fun `a later version is newer`() {
        assertTrue(UpdateChecker.isNewer("0.2.0", "0.1.0"))
        assertTrue(UpdateChecker.isNewer("1.0.0", "0.9.9"))
        assertTrue(UpdateChecker.isNewer("0.1.1", "0.1.0"))
    }

    @Test
    fun `double digits are compared as numbers`() {
        // The one a string comparison gets wrong.
        assertTrue(UpdateChecker.isNewer("0.10.0", "0.9.0"))
        assertFalse(UpdateChecker.isNewer("0.9.0", "0.10.0"))
        assertFalse(UpdateChecker.isNewer("2.0.0", "10.0.0"))
    }

    @Test
    fun `the same version is not newer`() {
        assertFalse(UpdateChecker.isNewer("0.1.0", "0.1.0"))
        // Trailing zeros are the same version, not a later one.
        assertFalse(UpdateChecker.isNewer("0.1", "0.1.0"))
        assertFalse(UpdateChecker.isNewer("0.1.0", "0.1"))
    }

    @Test
    fun `an earlier version is never offered`() {
        assertFalse(UpdateChecker.isNewer("0.1.0", "0.2.0"))
        assertFalse(UpdateChecker.isNewer("0.9.9", "1.0.0"))
    }

    @Test
    fun `a leading v is ignored`() {
        // Tags carry one; the app's own version does not.
        assertTrue(UpdateChecker.isNewer("v0.2.0", "0.1.0"))
        assertFalse(UpdateChecker.isNewer("v0.1.0", "0.1.0"))
    }

    @Test
    fun `a suffix is read as its release`() {
        assertTrue(UpdateChecker.isNewer("0.2.0-beta1", "0.1.0"))
        assertFalse(UpdateChecker.isNewer("0.1.0-beta1", "0.1.0"))
    }

    @Test
    fun `a beta gives way to the next beta and to the finished release, and not the other way`() {
        assertTrue(UpdateChecker.isNewer("2.21.0", "2.21.0-beta3"))
        assertFalse(UpdateChecker.isNewer("2.21.0-beta3", "2.21.0"))
        assertTrue(UpdateChecker.isNewer("2.21.0-beta10", "2.21.0-beta9"))
        assertFalse(UpdateChecker.isNewer("2.21.0-beta1", "2.21.0-beta1"))
        assertTrue(UpdateChecker.isNewer("2.21.0-rc1", "2.21.0-beta4"))
        assertTrue(UpdateChecker.isNewer("2.21.0", "2.20.2-beta1"))
        assertFalse(UpdateChecker.isNewer("2.20.1", "2.20.2-beta1"))
    }

    private fun published(tag: String, draft: Boolean = false, apk: Boolean = true) = Json.parseToJsonElement(
        """{"tag_name": "$tag", "draft": $draft, "prerelease": ${'-' in tag}, "body": "Notes", "html_url": "https://example.invalid/$tag",
            "assets": [${if (apk) """{"name": "melisma.apk", "size": 5, "browser_download_url": "https://example.invalid/$tag.apk"}""" else ""}]}""",
    ).jsonObject

    @Test
    fun `the newest of them is by version, whatever order they came out in`() {
        val page = listOf("v2.20.3", "v2.21.0-beta2", "v2.21.0-beta1", "v2.20.2").mapNotNull { UpdateChecker.read(published(it)) }
        assertEquals("2.21.0-beta2", UpdateChecker.newest(page)?.versionName)
        val finished = page + listOfNotNull(UpdateChecker.read(published("v2.21.0")))
        assertEquals("2.21.0", UpdateChecker.newest(finished)?.versionName)
        assertNull(UpdateChecker.newest(emptyList()))
    }

    @Test
    fun `one that is a draft, or has nothing to install yet, is not one`() {
        assertNull(UpdateChecker.read(published("v3.0.0", draft = true)))
        assertNull(UpdateChecker.read(published("v3.0.0", apk = false)))
        assertEquals("https://example.invalid/v3.0.0.apk", UpdateChecker.read(published("v3.0.0"))?.apkUrl)
    }

    @Test
    fun `an unreadable version is never newer`() {
        // Offering an update the user cannot make sense of is worse than staying quiet.
        assertFalse(UpdateChecker.isNewer("", "0.1.0"))
        assertFalse(UpdateChecker.isNewer("latest", "0.1.0"))
        assertFalse(UpdateChecker.isNewer("0.2.0", "nightly"))
    }
}
