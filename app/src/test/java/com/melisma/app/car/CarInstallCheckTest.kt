package com.melisma.app.car

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What the install record has to say for Android Auto to list the app.
 *
 * Raised by issues #2 and #5: Android Auto refuses a Car App Library app that was not installed as
 * if from Play, whatever its Unknown sources setting says, and the half of the record that decides
 * it is the one an `adb install -i` cannot set.
 */
class CarInstallCheckTest {

    private fun check(installer: String?, initiator: String?, known: Boolean = true) =
        CarInstallCheck(installer = installer, initiator = initiator, autoVersion = "18.1", initiatorKnown = known)

    @Test
    fun `Play through the system installer is what the car accepts`() {
        val play = check("com.android.vending", "com.google.android.packageinstaller")
        assertEquals(CarInstallCheck.Verdict.FROM_PLAY, play.verdict)
        assertTrue(play.mayAppear)
        // Play installing its own download, and the older name for the system installer.
        assertEquals(CarInstallCheck.Verdict.FROM_PLAY, check("com.android.vending", "com.android.vending").verdict)
        assertEquals(CarInstallCheck.Verdict.FROM_PLAY, check("com.android.vending", "com.android.packageinstaller").verdict)
    }

    @Test
    fun `adb install -i claims Play but cannot say it began there`() {
        val shell = check("com.android.vending", "com.android.shell")
        assertEquals(CarInstallCheck.Verdict.CLAIMED_BY_SHELL, shell.verdict)
        assertFalse(shell.mayAppear)
    }

    @Test
    fun `an ordinary sideload is refused, whoever handed the file over`() {
        for (installer in listOf(null, "com.melisma.app", "com.android.shell", "com.google.android.packageinstaller")) {
            val sideload = check(installer, "com.google.android.packageinstaller")
            assertEquals(installer, CarInstallCheck.Verdict.SIDELOADED, sideload.verdict)
            assertFalse(sideload.mayAppear)
        }
    }

    @Test
    fun `a record that does not say who began it is not called broken`() {
        // Below Android 11, or a record Android kept without an initiator, or an installer this app
        // has no opinion about: unclear rather than refused, since it may well work.
        for (unclear in listOf(check("com.android.vending", null, known = false), check("com.android.vending", null), check("com.android.vending", "com.example.installer"))) {
            assertEquals(CarInstallCheck.Verdict.UNCLEAR, unclear.verdict)
            assertTrue(unclear.mayAppear)
        }
        // A sideload is still a sideload there, which the installer alone settles.
        assertEquals(CarInstallCheck.Verdict.SIDELOADED, check("com.melisma.app", null, known = false).verdict)
    }

    @Test
    fun `the report names both halves and Android Auto's version, missing ones included`() {
        val lines = check("com.android.vending", "com.android.shell").lines()
        assertEquals(
            listOf(
                "Installed by" to "com.android.vending",
                "Install started by" to "com.android.shell",
                "Android Auto" to "18.1",
            ),
            lines,
        )

        val nothing = CarInstallCheck(installer = null, initiator = null, autoVersion = null)
        assertEquals(
            listOf(
                "Installed by" to "not recorded",
                "Install started by" to "not recorded",
                "Android Auto" to "not installed",
            ),
            nothing.lines(),
        )
        assertEquals(
            "not readable on this Android version",
            CarInstallCheck(null, null, null, initiatorKnown = false).lines()[1].second,
        )
    }
}
