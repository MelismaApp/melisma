package com.melisma.app.ui

import android.view.KeyEvent
import java.io.File

/** What a remote does to the lyrics while the controls are put away. */
enum class RemoteCommand {
    /** Bring the controls back, and give them the highlight. */
    SHOW_CONTROLS,
    PAGE_UP,
    PAGE_DOWN,
}

/**
 * The command for [keyCode], or null for a key that is not the app's to take.
 *
 * Left and right bring the controls back, on previous and next, rather than skipping themselves: a
 * remote is pressed by whoever picks it up, and losing the song is a poor answer to that. The
 * transport keys are left alone because Android already sends them to the player.
 */
fun remoteCommand(keyCode: Int): RemoteCommand? = when (keyCode) {
    KeyEvent.KEYCODE_DPAD_UP -> RemoteCommand.PAGE_UP
    KeyEvent.KEYCODE_DPAD_DOWN -> RemoteCommand.PAGE_DOWN
    KeyEvent.KEYCODE_DPAD_CENTER,
    KeyEvent.KEYCODE_ENTER,
    KeyEvent.KEYCODE_NUMPAD_ENTER,
    KeyEvent.KEYCODE_DPAD_LEFT,
    KeyEvent.KEYCODE_DPAD_RIGHT,
    KeyEvent.KEYCODE_MENU,
    -> RemoteCommand.SHOW_CONTROLS

    else -> null
}

/** What to type on a computer to grant notification access where the device has no screen for it. */
fun notificationAccessCommand(packageName: String): String =
    "adb shell cmd notification allow_listener " +
        "$packageName/com.melisma.app.media.MediaNotificationListener"

/** The backups put in [folder], newest first. */
fun sentBackups(folder: File?): List<File> =
    folder?.listFiles { file -> file.isFile && file.extension.equals("json", ignoreCase = true) }
        .orEmpty()
        .sortedByDescending { it.lastModified() }
