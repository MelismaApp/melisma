package com.melisma.app.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A source that joins the defaults after an install has its own list of enabled sources is offered
 * once — switched on for that install — and then left to the user like every other.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NewDefaultSourceTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    // Cleared first: preferences outlive a test here, and what one test offered must not count for the next.
    private val prefs = context.getSharedPreferences("melisma", Context.MODE_PRIVATE).also { it.edit().clear().commit() }

    @Test
    fun `an install from before the source existed gets it switched on, and keeps its own choices`() {
        // Written by a version without lrc.red, with NetEase deliberately switched off.
        prefs.edit().putStringSet(SettingsStore.KEY_PROVIDERS_ON, setOf("local", "cacheserver", "spotify", "amll", "lrclib")).commit()

        val enabled = SettingsStore(context).current.enabledProviders
        assertTrue(enabled.toString(), "lrcred" in enabled)
        assertFalse(enabled.toString(), "netease" in enabled)
    }

    @Test
    fun `offered once - switching it off afterwards sticks`() {
        prefs.edit().putStringSet(SettingsStore.KEY_PROVIDERS_ON, setOf("local", "amll")).commit()
        val store = SettingsStore(context)
        assertTrue("lrcred" in store.current.enabledProviders)

        store.setProviderEnabled("lrcred", false)
        assertFalse("lrcred" in SettingsStore(context).current.enabledProviders)
    }

    @Test
    fun `a fresh install simply has the defaults`() {
        val enabled = SettingsStore(context).current.enabledProviders
        assertTrue("lrcred" in enabled)
        assertTrue(prefs.getStringSet(SettingsStore.KEY_PROVIDERS_OFFERED, null) == Settings.DEFAULT_ENABLED_PROVIDERS)
    }

    @Test
    fun `a backup from before the source existed gets it on restore, a newer one keeps its choice`() {
        val store = SettingsStore(context)

        // Older backup: its own list, nothing about what it had been offered.
        store.restore(mapOf(SettingsStore.KEY_PROVIDERS_ON to setOf("local", "amll", "lrclib")), emptyMap())
        assertTrue(store.current.enabledProviders.toString(), "lrcred" in store.current.enabledProviders)
        assertTrue("amll" in store.current.enabledProviders)

        // Newer backup: lrc.red was offered and switched off on purpose.
        store.restore(
            mapOf(
                SettingsStore.KEY_PROVIDERS_ON to setOf("local", "amll"),
                SettingsStore.KEY_PROVIDERS_OFFERED to Settings.DEFAULT_ENABLED_PROVIDERS,
            ),
            emptyMap(),
        )
        assertFalse("lrcred" in store.current.enabledProviders)
    }

    @Test
    fun `in an order saved before it existed, it goes just above the source it precedes by default`() {
        // Ranked by hand before lrc.red or Spicy Lyrics existed, with NetEase moved up.
        prefs.edit().putString(SettingsStore.KEY_PROVIDER_ORDER, "local,cacheserver,netease,applemusic,spotify,amll,lrclib").commit()

        assertEquals(
            listOf("local", "cacheserver", "netease", "applemusic", "spicylyrics", "lrcred", "spotify", "amll", "lrclib"),
            SettingsStore(context).current.providerOrder,
        )
    }

    @Test
    fun `it is placed by lrc red, wherever Apple Music was left`() {
        // Apple Music left at the bottom, as by someone who never set it up.
        prefs.edit().putString(SettingsStore.KEY_PROVIDER_ORDER, "local,cacheserver,netease,lrcred,spotify,amll,lrclib,applemusic").commit()

        assertEquals(
            listOf("local", "cacheserver", "netease", "spicylyrics", "lrcred", "spotify", "amll", "lrclib", "applemusic"),
            SettingsStore(context).current.providerOrder,
        )
    }

    @Test
    fun `an order that already ranks it is left as the user has it`() {
        val ranked = "lrclib,spicylyrics,local,cacheserver,applemusic,lrcred,spotify,amll,netease"
        prefs.edit().putString(SettingsStore.KEY_PROVIDER_ORDER, ranked).commit()

        assertEquals(ranked.split(','), SettingsStore(context).current.providerOrder)
    }

    @Test
    fun `with nothing it precedes in the order it goes last, and the cache server first`() {
        prefs.edit().putString(SettingsStore.KEY_PROVIDER_ORDER, "local,amll").commit()

        val order = SettingsStore(context).current.providerOrder
        assertEquals("cacheserver", order.first())
        assertEquals("lrclib", order.last())
    }

    @Test
    fun `by default it sits between Apple Music and lrc red`() {
        val order = Settings.DEFAULT_PROVIDER_ORDER
        assertEquals(listOf("applemusic", "spicylyrics", "lrcred", "spotify"), order.subList(order.indexOf("applemusic"), order.indexOf("spotify") + 1))
    }
}
