package com.melisma.app.car

import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarIcon
import androidx.car.app.navigation.model.MapController
import androidx.core.graphics.drawable.IconCompat
import androidx.test.core.app.ApplicationProvider
import com.melisma.app.R
import com.melisma.app.settings.TranslationSource
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The car's buttons for the words, and what is written on its card. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CarWordsTest {

    @Test
    fun `romanization and translation share a button that opens into the two`() {
        assertEquals(
            listOf(CarWords.CHOICES, CarWords.EARLIER, CarWords.LATER),
            carWordsFor(romanization = true, translation = true, open = false),
        )
        assertEquals(
            listOf(CarWords.ROMANIZATION, CarWords.TRANSLATION, CarWords.DONE),
            carWordsFor(romanization = true, translation = true, open = true),
        )
    }

    @Test
    fun `a song with only one of them gets it without opening anything`() {
        for (open in listOf(false, true)) {
            assertEquals(
                listOf(CarWords.TRANSLATION, CarWords.EARLIER, CarWords.LATER),
                carWordsFor(romanization = false, translation = true, open = open),
            )
            assertEquals(
                listOf(CarWords.ROMANIZATION, CarWords.EARLIER, CarWords.LATER),
                carWordsFor(romanization = true, translation = false, open = open),
            )
            assertEquals(
                listOf(CarWords.EARLIER, CarWords.LATER),
                carWordsFor(romanization = false, translation = false, open = open),
            )
        }
    }

    @Test
    fun `every set of buttons is one the host's strip accepts`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val icon = CarIcon.Builder(IconCompat.createWithResource(context, R.drawable.ic_car_words)).build()
        for (romanization in listOf(false, true)) for (translation in listOf(false, true)) for (open in listOf(false, true)) {
            val strip = ActionStrip.Builder()
            repeat(carWordsFor(romanization, translation, open).size) {
                strip.addAction(Action.Builder().setIcon(icon).setOnClickListener { }.build())
            }
            // Throws for an empty strip, and for more than it has places.
            MapController.Builder().setMapActionStrip(strip.build()).build()
        }
    }

    @Test
    fun `a name too long for a line of the card is cut to fit`() {
        assertEquals("Placeholder", cardLine("Placeholder", 11))
        assertEquals("Placehold…", cardLine("Placeholder", 10))
        // Not left with a space before the ellipsis.
        assertEquals("One…", cardLine("One two", 5))
        // Two columns each.
        assertEquals("測試測試", cardLine("測試測試", 8))
        assertEquals("測試測…", cardLine("測試測試", 7))
        // A character outside the basic plane is kept whole or not at all.
        assertEquals("a…", cardLine("a𠢕bc", 4))
    }

    @Test
    fun `a translation from a source that has none is not on`() {
        assertEquals(false, carTranslating(TranslationSource.PROVIDER, supplied = false))
        assertEquals(true, carTranslating(TranslationSource.PROVIDER, supplied = true))
        assertEquals(true, carTranslating(TranslationSource.DEVICE, supplied = false))
        assertEquals(false, carTranslating(TranslationSource.OFF, supplied = true))
    }
}
