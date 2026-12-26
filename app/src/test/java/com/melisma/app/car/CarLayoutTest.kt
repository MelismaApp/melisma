package com.melisma.app.car

import android.graphics.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Where the words go on a car's screen, with the whole of it and beside a map. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CarLayoutTest {

    @Test
    fun `with the whole screen the words go beside the card`() {
        val layout = carLayoutFor(Rect(420, 16, 1184, 704), 1200, 720, density = 1f)

        assertFalse(layout.underCard)
        assertEquals(CarLayout(start = 420f, top = 16f, end = 16f, bottom = 16f), layout)
    }

    @Test
    fun `beside a map they go under it, across the full width`() {
        val layout = carLayoutFor(Rect(420, 16, 754, 704), 770, 700, density = 1f)

        assertTrue(layout.underCard)
        assertEquals(layout.start, layout.end, 0f)
        assertTrue("wider than the strip beside the card", 770 - layout.start - layout.end > 754 - 420)
        assertTrue("clear of the card", layout.top > 100)
    }

    @Test
    fun `it is the size to the eye that counts, not the pixels`() {
        // Twice the pixels at twice the density is the same screen.
        assertTrue(carLayoutFor(Rect(720, 32, 1508, 1408), 1540, 1400, density = 2f).underCard)
        assertFalse(carLayoutFor(Rect(720, 32, 1508, 1408), 1540, 1400, density = 1f).underCard)
    }

    @Test
    fun `on a large shared screen the words are not kept to the smaller side`() {
        // Wide enough to read, and still less than half of what there is.
        val layout = carLayoutFor(Rect(699, 16, 1176, 1040), 1192, 1056, density = 1f)
        assertTrue(layout.underCard)
        // The host's buttons are down the left here, over whatever is drawn there.
        assertEquals(96f, layout.start)
    }

    @Test
    fun `a screen too short to have room under the card keeps them beside it`() {
        assertFalse(carLayoutFor(Rect(420, 16, 754, 344), 770, 360, density = 1f).underCard)
    }

    @Test
    fun `nothing is assumed until the host has said what is clear`() {
        assertEquals(CarLayout(), carLayoutFor(Rect(), 770, 700, density = 1f))
        assertEquals(CarLayout(), carLayoutFor(Rect(0, 0, 10, 10), 0, 0, density = 1f))
    }

    @Test
    fun `the size and the clear part count in either order`() {
        val state = CarSurfaceState()
        state.onVisibleArea(Rect(420, 16, 754, 704))
        state.onSize(770, 700, 1f)
        assertTrue(state.layout.value.underCard)

        // The map closed: the same surface, wider.
        state.onSize(1200, 700, 1f)
        state.onVisibleArea(Rect(420, 16, 1184, 684))
        assertFalse(state.layout.value.underCard)
    }

    @Test
    fun `the full screen is offered until a surface cannot be drawn on`() {
        val state = CarSurfaceState()
        assertFalse(state.usable.value)

        state.onDrawing()
        assertTrue(state.usable.value)

        state.onRefused()
        assertFalse(state.usable.value)
    }

    @Test
    fun `a car is known by what it says of itself`() {
        assertEquals("Toyota Corolla 2021", carNameOf("Toyota", " Corolla ", 2021))
        assertEquals("Corolla", carNameOf("", "Corolla", 0))
        assertEquals(null, carNameOf(null, " ", 2021))
        // Kept one to a line, name and offset apart by a tab.
        assertEquals("A B", carNameOf(null, "A\tB", null))
    }

    @Test
    fun `what the host keeps above and below stays clear under the card`() {
        val layout = carLayoutFor(Rect(420, 170, 754, 610), 770, 700, density = 1f)
        assertTrue(layout.underCard)
        assertEquals(170f, layout.top)
        assertEquals(90f, layout.bottom)
        // And counts against the room there is.
        assertFalse(carLayoutFor(Rect(420, 170, 754, 380), 770, 500, density = 1f).underCard)
    }

    @Test
    fun `the words are larger than the phone's, and stop where three lines would not fit`() {
        assertEquals(50f, carTypeSize(ownPx = 40f, heightPx = 548f, density = 1f, phone = 1f, car = 1.25f), 0.001f)
        // The smallest screens start from more than a phone would, being no nearer.
        assertEquals(30f, carTypeSize(ownPx = 21f, heightPx = 300f, density = 1f, phone = 1f, car = 1.25f), 0.001f)
        // The same to the eye at twice the pixels.
        assertEquals(60f, carTypeSize(ownPx = 42f, heightPx = 600f, density = 2f, phone = 1f, car = 1.25f), 0.001f)
        // Whatever the page worked out for itself, compact or not.
        for (own in listOf(21f, 26f, 40f)) for (height in listOf(200f, 400f, 900f)) {
            val type = carTypeSize(own, height, density = 1f, phone = 1.6f, car = 1.6f)
            assertTrue("$own in $height: $type", type * 8.3f <= height + 0.01f)
        }
    }
}
