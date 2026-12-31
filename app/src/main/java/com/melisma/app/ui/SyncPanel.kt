package com.melisma.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.melisma.app.lyrics.TapSync
import com.melisma.app.media.AudioOutputs
import com.melisma.app.ui.components.BottomPanel

/** What an [output] is called on screen, [television] or phone. */
internal fun outputLabel(output: String?, television: Boolean): String = when (output) {
    null, AudioOutputs.SPEAKER -> if (television) "this TV" else "this phone's speaker"
    else -> output
}

/**
 * Finding the offset by ear: a button to press as each line is heard to start. The lyrics move as soon
 * as there are enough presses to go by, so the last ones can be made to check the first.
 */
@Composable
internal fun SyncPanel(
    /** When each line starts. */
    starts: List<Int>,
    /** This song's own offset, which is not what is being found. */
    songOffsetMs: Int,
    /** The offset of what the music is heard through. */
    offsetMs: Int,
    outputName: String,
    /** Where the player is now, with no offset. */
    playerMs: () -> Long,
    /** Try [offsetMs] at this, without saving it. */
    onTry: (Int) -> Unit,
    onKeep: (Int) -> Unit,
    onCancel: () -> Unit,
) {
    val sync = remember(starts) { TapSync(starts, offsetMs + songOffsetMs) }
    var taps by remember(starts) { mutableIntStateOf(0) }
    var missed by remember { mutableStateOf(false) }
    val button = remember { FocusRequester() }
    BackHandler(onBack = onCancel)
    LaunchedEffect(Unit) { runCatching { button.requestFocus() } }

    val scheme = MaterialTheme.colorScheme
    val found = taps >= TapSync.NEEDED
    BottomPanel(
        "Sync by tapping",
        when {
            missed -> "No line starts near there. Tap as one is sung."
            found -> "Set for $outputName. Keep going to be surer."
            taps == 0 -> "Tap each time you hear a line start. For $outputName."
            else -> "Keep going: ${TapSync.NEEDED - taps} more"
        },
        onCancel,
    ) {
        // Lit one by one, so how much longer this takes is seen without reading.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(TapSync.NEEDED) { step ->
                val fill by animateColorAsState(if (step < taps) scheme.primary else scheme.surfaceContainerHighest, label = "step")
                Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(fill))
            }
        }
        // It gives under the finger: the eyes are on the lyrics, and the tap has to be felt to have landed.
        val pressed = remember { MutableInteractionSource() }
        val held by pressed.collectIsPressedAsState()
        val size by animateFloatAsState(if (held) 0.97f else 1f, label = "press")
        Button(
            onClick = {
                missed = !sync.tap(playerMs())
                taps = sync.taps
                sync.offset?.let { onTry(it - songOffsetMs) }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp)
                .focusRequester(button)
                .graphicsLayer {
                    scaleX = size
                    scaleY = size
                },
            shape = RoundedCornerShape(24.dp),
            interactionSource = pressed,
        ) {
            Text("Tap when a line starts", fontSize = 18.sp)
        }
        if (found) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${if (offsetMs > 0) "+" else ""}$offsetMs ms",
                    color = scheme.onSurface,
                    fontSize = 22.sp,
                    modifier = Modifier.weight(1f),
                )
                FilledTonalButton({ onKeep(offsetMs) }) { Text("Keep it") }
            }
        }
    }
}
