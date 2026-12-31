package com.melisma.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.melisma.app.lyrics.TapSync
import com.melisma.app.media.AudioOutputs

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
    accent: Color,
    /** Where the player is now, with no offset. */
    playerMs: () -> Long,
    /** Try [offsetMs] at this, without saving it. */
    onTry: (Int) -> Unit,
    onKeep: (Int) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sync = remember(starts) { TapSync(starts, offsetMs + songOffsetMs) }
    var taps by remember(starts) { mutableIntStateOf(0) }
    var missed by remember { mutableStateOf(false) }
    val button = remember { FocusRequester() }
    BackHandler(onBack = onCancel)
    LaunchedEffect(Unit) { runCatching { button.requestFocus() } }

    Column(
        modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            when {
                missed -> "No line starts near there. Press as one is sung."
                taps == 0 -> "Press each time you hear a line start. For $outputName."
                taps < TapSync.NEEDED -> "${TapSync.NEEDED - taps} more"
                else -> "${if (offsetMs > 0) "+" else ""}$offsetMs ms for $outputName. Keep going to be surer."
            },
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
        Box(
            Modifier
                .fillMaxWidth()
                .height(64.dp)
                .focusRequester(button)
                .clip(RoundedCornerShape(18.dp))
                .background(accent.copy(alpha = 0.4f))
                .clickable {
                    missed = !sync.tap(playerMs())
                    taps = sync.taps
                    sync.offset?.let { onTry(it - songOffsetMs) }
                },
            contentAlignment = Alignment.Center,
        ) {
            Text("A line starts", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton("Cancel", Color.White.copy(alpha = 0.4f), onCancel)
            if (taps >= TapSync.NEEDED) TextButton("Keep it", accent) { onKeep(offsetMs) }
        }
    }
}
