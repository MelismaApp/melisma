package com.melisma.app.car

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

/**
 * What Android Auto sees when it decides whether to list this app, which happens before any code of
 * ours runs.
 *
 * Google's own testing guide says a Car App Library app must be installed "from a trusted source
 * such as Google Play", and that the **Unknown sources** developer setting — the one every guide
 * points at, including this app's own until now — "doesn't apply to apps built using the Android
 * for Cars App Library". So an APK from a releases page is refused however that switch is set, and
 * Android Auto logs `CAR.VALIDATOR: Package DENIED; failed all other checks`.
 *
 * What it accepts is an install whose record says it came from Play. Android keeps two names for
 * that: the *installer of record*, which anyone can ask for, and the *initiating package*, which is
 * whoever actually started the install and which an ordinary app cannot choose. `adb install -i
 * com.android.vending` sets only the first and leaves the shell as the second, which is why it does
 * not work and why this app no longer suggests it.
 *
 * This reads the record so it can be shown rather than guessed at. It is a report, not a promise:
 * Android Auto's checks are its own, partly server-side, and can change in any release.
 */
internal class CarInstallCheck(
    /** The package recorded as having installed this app. */
    val installer: String?,
    /** Who began the install, where Android keeps it — API 30 and up. */
    val initiator: String?,
    /** Android Auto's version name, or null when it is not on the device. */
    val autoVersion: String?,
    /** False below API 30, and where the record could not be read, so [initiator] says nothing. */
    val initiatorKnown: Boolean = true,
) {

    enum class Verdict {
        /** The record says Play, through Play or the system installer: what the car asks for. */
        FROM_PLAY,

        /** Play as the installer but the shell as the initiator — the `adb install -i` case. */
        CLAIMED_BY_SHELL,

        /** An ordinary sideload. Android Auto will not list the app. */
        SIDELOADED,

        /**
         * Play as the installer, and who began it is not something this phone will say: too old to
         * record it, or recorded as nobody, or some package this app has no opinion about. Not
         * called broken — it may well work, and saying otherwise sends someone chasing a fix.
         */
        UNCLEAR,
    }

    val verdict: Verdict = when {
        installer != PLAY -> Verdict.SIDELOADED
        initiator in STARTED_BY_PLAY -> Verdict.FROM_PLAY
        initiator in SHELLS -> Verdict.CLAIMED_BY_SHELL
        else -> Verdict.UNCLEAR
    }

    /** Whether the car screen is worth expecting at all. */
    val mayAppear: Boolean get() = verdict == Verdict.FROM_PLAY || verdict == Verdict.UNCLEAR

    /** The record itself, for a bug report. Names as Android gives them, so they can be checked. */
    fun lines(): List<Pair<String, String>> = listOf(
        "Installed by" to (installer ?: "not recorded"),
        "Install started by" to when {
            !initiatorKnown -> "not readable on this Android version"
            else -> initiator ?: "not recorded"
        },
        "Android Auto" to (autoVersion ?: "not installed"),
    )

    companion object {
        private const val PLAY = "com.android.vending"

        /**
         * Initiators whose installs Android Auto is reported to accept: Play itself, and the system
         * package installer, which is what an installer app opens when it hands an APK to Android.
         */
        private val STARTED_BY_PLAY = setOf(
            PLAY,
            "com.google.android.packageinstaller",
            "com.android.packageinstaller",
        )

        /** An install begun from a computer, which is what `adb install -i` leaves behind. */
        private val SHELLS = setOf("com.android.shell", "com.android.adbd")

        const val ANDROID_AUTO = "com.google.android.projection.gearhead"

        fun of(context: Context): CarInstallCheck {
            val packages = context.packageManager
            val self = context.packageName
            // Both names come out of the same call, and both are API 30, so they are read together
            // inside the one version check rather than off a source object that outlives it.
            val source = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                runCatching {
                    packages.getInstallSourceInfo(self).let { it.installingPackageName to it.initiatingPackageName }
                }.getOrNull()
            } else {
                null
            }
            @Suppress("DEPRECATION")
            val installer = source?.first
                ?: runCatching { packages.getInstallerPackageName(self) }.getOrNull()
            return CarInstallCheck(
                installer = installer,
                initiator = source?.second,
                autoVersion = runCatching {
                    @Suppress("DEPRECATION")
                    packages.getPackageInfo(ANDROID_AUTO, 0).versionName
                }.getOrNull(),
                initiatorKnown = source != null,
            )
        }
    }
}
