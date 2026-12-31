package com.melisma.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.melisma.app.AppContainer
import com.melisma.app.settings.SettingsBackup
import com.melisma.app.settings.Transfer
import com.melisma.app.util.homeNetwork
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** How long a code is good for with nobody scanning it. */
private const val INVITATION_MS = 5 * 60_000L

@Composable
private fun Panel(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .clip(RoundedCornerShape(28.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
        ) {
            Text(title, color = Color.White, fontSize = 24.sp)
            content()
        }
    }
}

@Composable
private fun Words(text: String) = Text(
    text,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    fontSize = 13.sp,
    modifier = Modifier.padding(vertical = 12.dp),
)

/**
 * A television waiting for a phone.
 *
 * Listens only while this is on screen: leaving the app closes it, and coming back makes another
 * code.
 */
@Composable
internal fun ReceiveDialog(container: AppContainer, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var code by remember { mutableStateOf<String?>(null) }
    var outcome by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            if (outcome != null) return@repeatOnLifecycle
            val home = context.homeNetwork()
            if (home == null) {
                outcome = "This TV is not on Wi-Fi or a wired network."
                return@repeatOnLifecycle
            }
            try {
                withTimeoutOrNull(INVITATION_MS) {
                    withContext(Dispatchers.IO) {
                        val listening = this
                        Transfer.Receiver(home.address).use { receiver ->
                            code = receiver.invitation.encode()
                            receiver.receive(wanted = { listening.isActive }) {
                                val sent = SettingsBackup.read(it) as? SettingsBackup.Restore.Ready
                                // Not cancelled halfway by the code running out or the screen going.
                                sent != null && runCatching {
                                    outcome = runBlocking { container.restore(sent) }
                                }.isSuccess
                            }
                        }
                    }
                }
                if (outcome == null) outcome = "That code has run out. Open this again for a new one."
            } catch (_: java.io.IOException) {
                outcome = "Could not start listening on this network."
            } finally {
                code = null
            }
        }
    }

    Panel("Receive from your phone", onDismiss) {
        val shown = code
        when {
            outcome != null -> Words(outcome.orEmpty())
            shown == null -> Words("Getting ready…")
            else -> {
                Words(
                    "In Melisma on your phone, open Settings → App → Storage and backup → Send to a " +
                        "TV, and scan this. Both have to be on the same network.",
                )
                QrCode(shown, Modifier.size(200.dp).align(Alignment.CenterHorizontally))
                Spacer(Modifier.height(14.dp))
            }
        }
        DialogButton(if (outcome == null) "Cancel" else "Done", filled = outcome != null, onClick = onDismiss)
    }
}

@Composable
private fun QrCode(text: String, modifier: Modifier) {
    val matrix = remember(text) {
        QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 2))
    }
    Canvas(modifier.background(Color.White).semantics { contentDescription = "Code to scan with your phone" }) {
        // Whole pixels, or the seams between squares show and a camera reads them.
        val cell = (size.minDimension / matrix.width).toInt().coerceAtLeast(1)
        val left = ((size.width - cell * matrix.width) / 2).toInt()
        val top = ((size.height - cell * matrix.height) / 2).toInt()
        for (y in 0 until matrix.height) for (x in 0 until matrix.width) {
            if (matrix[x, y]) {
                drawRect(
                    Color.Black,
                    Offset((left + x * cell).toFloat(), (top + y * cell).toFloat()),
                    Size(cell.toFloat(), cell.toFloat()),
                )
            }
        }
    }
}

/** The phone's side: what to send, then the camera. */
@Composable
internal fun SendDialog(container: AppContainer, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tokens by remember { mutableStateOf(true) }
    var said by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var sent by remember { mutableStateOf(false) }

    fun deliver(scanned: String) {
        val invitation = Transfer.Invitation.decode(scanned)
        if (invitation == null) {
            said = "That is not a code from Melisma on a TV."
            return
        }
        busy = true
        said = "Sending…"
        val withTokens = tokens
        scope.launch {
            sent = withContext(Dispatchers.IO) {
                runCatching {
                    val store = container.settings
                    val credentials = if (withTokens) store.exportableCredentials() else emptyMap()
                    // In the clear inside, because the whole of it is encrypted on the way.
                    val text = SettingsBackup.write(
                        settings = store.settingsForTelevision(),
                        credentials = credentials,
                        passphrase = null,
                        plainCredentials = credentials.isNotEmpty(),
                    )
                    // Over the shared network by name, or a VPN on the phone would carry it off.
                    val home = context.homeNetwork() ?: error("not on Wi-Fi")
                    Transfer.send(invitation, text) { address, port ->
                        home.network.socketFactory.createSocket().apply {
                            connect(java.net.InetSocketAddress(address, port), 5_000)
                        }
                    }
                }.isSuccess
            }
            busy = false
            said = if (sent) {
                "Sent. The TV has your settings now."
            } else {
                "Could not reach the TV. Check that this phone is on the same Wi-Fi, that the code is " +
                    "still on the TV, and try again. Guest networks often keep devices apart."
            }
        }
    }

    val photo = remember { CodePhoto(context.cacheDir) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        if (!taken) {
            photo.delete()
            return@rememberLauncherForActivityResult
        }
        busy = true
        said = "Reading the code…"
        scope.launch {
            val scanned = withContext(Dispatchers.Default) { photo.read() }
            busy = false
            if (scanned == null) {
                said = "There was no code to read in that picture. Get the whole of it in, and close enough to be sharp."
            } else {
                deliver(scanned)
            }
        }
    }

    Panel("Send to a TV", { if (!busy) onDismiss() }) {
        Words(
            said ?: (
                "On the TV, open Melisma's Settings → App → Storage and backup → Receive from your phone. " +
                    "It shows a code to take a picture of here. Everything is encrypted for that TV alone and goes " +
                    "straight to it over your Wi-Fi."
                ),
        )
        if (!sent) {
            Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Include your tokens", color = Color.White, fontSize = 14.sp)
                    Text(
                        "Signs the TV in to your lyrics sources",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                    )
                }
                Switch(checked = tokens, onCheckedChange = { tokens = it }, enabled = !busy)
            }
            if (!busy) {
                DialogButton("Take a picture of the code", filled = true) {
                    try {
                        camera.launch(photo.uri(context))
                    } catch (_: android.content.ActivityNotFoundException) {
                        said = "This phone has no camera app to take the picture with."
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
        if (!busy) DialogButton(if (sent) "Done" else "Cancel", filled = sent, onClick = onDismiss)
    }
}

/**
 * A backup another app opened with this one. Asked about rather than applied: any app may send a
 * file here, and this replaces settings and tokens.
 */
@Composable
internal fun RestoreDialog(container: AppContainer, text: String, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var passphrase by remember { mutableStateOf("") }
    var said by remember { mutableStateOf<String?>(null) }
    var finished by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val contents by produceState<SettingsBackup.Restore?>(null, text) {
        value = withContext(Dispatchers.Default) { SettingsBackup.read(text) }
    }

    Panel("Restore this backup?", { if (!busy) onDismiss() }) {
        val found = contents
        Words(
            said ?: when (found) {
                null -> "Reading it…"
                is SettingsBackup.Restore.Ready -> {
                    val with = buildList {
                        add("${found.settings.size} settings")
                        if (found.credentials.isNotEmpty()) add("tokens")
                        if (found.lyrics.isNotEmpty()) add("${found.lyrics.size} songs' lyrics")
                    }
                    val listed = if (with.size == 1) with[0] else with.dropLast(1).joinToString(", ") + " and " + with.last()
                    "It holds $listed, which replace the ones here. Only restore a backup you made yourself."
                }
                SettingsBackup.Restore.NeedsPassphrase ->
                    "It holds tokens. Type the passphrase it was made with. Only restore a backup you made yourself."
                else -> "This is not a Melisma backup this version can read."
            },
        )
        if (!finished && found == SettingsBackup.Restore.NeedsPassphrase) {
            OutlinedTextField(
                value = passphrase,
                onValueChange = { passphrase = it },
                label = { Text("Passphrase") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
            )
        }
        val usable = found is SettingsBackup.Restore.Ready || found == SettingsBackup.Restore.NeedsPassphrase
        if (!finished && usable && !busy) {
            DialogButton("Restore", filled = true) {
                busy = true
                scope.launch {
                    val opened = withContext(Dispatchers.Default) {
                        SettingsBackup.read(text, passphrase.takeIf { it.isNotBlank() })
                    }
                    if (opened is SettingsBackup.Restore.Ready) {
                        said = container.restore(opened)
                        finished = true
                    } else {
                        said = "That passphrase does not open the tokens in this file."
                    }
                    busy = false
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        if (!busy) DialogButton(if (finished) "Done" else "Cancel", filled = finished, onClick = onDismiss)
    }
}
