package com.melisma.app.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TapSyncTest {

    private val starts = (0..20).map { it * 4_000 }

    @Test
    fun `earbuds that are late are found out in three taps, whoever's finger is a little off`() {
        val sync = TapSync(starts, was = 0)
        assertTrue(sync.tap(4_000L + 210))
        assertTrue(sync.tap(8_000L + 180))
        assertNull(sync.offset)
        assertTrue(sync.tap(12_000L + 300))
        assertEquals(-210, sync.offset)
    }

    @Test
    fun `one tap for the wrong line does not carry the rest`() {
        val sync = TapSync(starts, was = 0)
        for (ms in listOf(4_200L, 8_200L, 12_200L, 17_500L, 20_200L)) sync.tap(ms)
        assertEquals(-200, sync.offset)
    }

    @Test
    fun `it starts from the offset in use, and a tap near no line is not one`() {
        val sync = TapSync(starts, was = -2_500)
        // Heard at 4 s, with the player at 6.6: by the offset it has, that is this line and not the next.
        for (n in 1..3) assertTrue(sync.tap(n * 4_000L + 2_600))
        assertEquals(-2_600, sync.offset)

        assertFalse(TapSync(listOf(60_000), was = 0).tap(10_000))
        assertFalse(TapSync(emptyList(), was = 0).tap(10_000))
    }
}
