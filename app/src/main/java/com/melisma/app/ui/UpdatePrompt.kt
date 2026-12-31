package com.melisma.app.ui

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.melisma.app.util.isTelevision
import com.melisma.app.ui.components.remoteIsOn
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.melisma.app.update.Updater

/**
 * "There is a new version" — said once, and answerable.
 *
 * Distributed as an APK, so an update the user is never told about is an update they never
 * get. This is deliberately small: what version, what changed, and three honest answers —
 * install it, not now, or stop asking about this one.
 */
@Composable
fun UpdatePrompt(
    state: Updater.State,
    currentVersion: String,
    onInstall: () -> Unit,
    onSkip: () -> Unit,
    onDismiss: () -> Unit,
) {
    val release = when (state) {
        is Updater.State.Available -> state.release
        is Updater.State.Downloading -> state.release
        is Updater.State.ReadyToInstall -> state.release
        else -> return
    }
    val downloading = state as? Updater.State.Downloading
    // Only a download in flight counts as busy. "Downloaded, not installed" used to as well, which
    // is how this dialog became a trap: Android tells an app nothing when its install screen is
    // cancelled, so the app sat in that state with no buttons and a back gesture that did nothing,
    // for as long as the process lived. Nobody noticed because a *successful* install replaces the
    // process before the state is ever seen again.
    val busy = downloading != null

    Dialog(onDismissRequest = { if (!busy) onDismiss() }) {
        Column(
            Modifier
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(24.dp),
        ) {
            Text(
                "Version ${release.versionName} is out",
                color = Color.White,
                fontSize = 24.sp,
            )
            Text(
                "You have $currentVersion" +
                    if (release.apkSizeBytes > 0) {
                        " · %.1f MB to download".format(release.apkSizeBytes / 1_048_576f)
                    } else {
                        ""
                    },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 2.dp),
            )

            if (release.notes.isNotBlank()) {
                ReleaseNotes(
                    release.notes,
                    // Release notes are as long as they are; scroll rather than truncate,
                    // but never take over the screen.
                    modifier = Modifier
                        .padding(top = 14.dp)
                        .heightIn(max = 300.dp)
                        .verticalScroll(rememberScrollState()),
                )
            }

            Spacer(Modifier.height(18.dp))

            when {
                downloading != null -> {
                    Text(
                        if (downloading.fraction < 0f) {
                            "Downloading…"
                        } else {
                            "Downloading — ${(downloading.fraction * 100).toInt()}%"
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    if (downloading.fraction < 0f) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    } else {
                        LinearProgressIndicator(
                            progress = { downloading.fraction },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                else -> {
                    if (state is Updater.State.ReadyToInstall) {
                        // Covers every moment this state is on screen: while Android installs,
                        // before its confirmation appears when it asks for one, and after that has
                        // been dismissed. So it says something true of all of them.
                        Text(
                            "Installing. Melisma closes while Android updates it — open it again " +
                                "afterwards. If Android asked you to confirm and you closed that, " +
                                "press Install again; it will not download a second time.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(bottom = 14.dp),
                        )
                    }
                    DialogButton("Install", filled = true, onClick = onInstall)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) {
                            DialogButton("Not now", filled = false, onClick = onDismiss)
                        }
                        Box(Modifier.weight(1f)) {
                            DialogButton("Skip this one", filled = false, onClick = onSkip)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun DialogButton(label: String, filled: Boolean, onClick: () -> Unit) {
    val context = LocalContext.current
    val television = remember(context) { context.isTelevision() }
    val interaction = remember { MutableInteractionSource() }
    // On a television, bright means where the remote is, so nothing else may be.
    val bright = if (television) remoteIsOn(interaction) else filled
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(if (bright) Color.White else Color.White.copy(alpha = 0.09f))
            .clickable(interaction, if (television) null else LocalIndication.current, onClick = onClick)
            .padding(vertical = 13.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (bright) Color.Black.copy(alpha = 0.87f) else Color.White,
            fontSize = 14.sp,
            fontWeight = if (filled) FontWeight.SemiBold else FontWeight.Medium,
        )
    }
}
