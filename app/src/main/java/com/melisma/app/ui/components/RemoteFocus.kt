package com.melisma.app.ui.components

import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import com.melisma.app.util.isTelevision

/**
 * Up and down leave the slider this is on, and only left and right move it.
 *
 * Material's slider takes all four, so a remote that lands on one cannot get off it again, and
 * trying to skips through the song. Televisions only: with a keyboard, all four are expected.
 */
@Composable
fun Modifier.leaveOnUpAndDown(): Modifier {
    val context = LocalContext.current
    if (!remember(context) { context.isTelevision() }) return this
    val focus = LocalFocusManager.current
    return onPreviewKeyEvent { event ->
        val direction = when (event.key) {
            Key.DirectionUp -> FocusDirection.Up
            Key.DirectionDown -> FocusDirection.Down
            else -> return@onPreviewKeyEvent false
        }
        if (event.type == KeyEventType.KeyDown) focus.moveFocus(direction)
        true
    }
}

/** Whether a remote has landed on what [interaction] belongs to. Never true off a television. */
@Composable
fun remoteIsOn(interaction: InteractionSource): Boolean {
    val context = LocalContext.current
    val focused by interaction.collectIsFocusedAsState()
    return remember(context) { context.isTelevision() } && focused
}

/** The transport buttons, for a remote to be put on one of them when the controls come up. */
class TransportFocus {
    val previous = FocusRequester()
    val play = FocusRequester()
    val next = FocusRequester()
}
