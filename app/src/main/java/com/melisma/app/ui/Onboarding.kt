package com.melisma.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.melisma.app.R
import com.melisma.app.ui.components.SheetHandle
import com.melisma.app.ui.components.takesDrags

/**
 * What to read before using the app.
 *
 * There is exactly one thing it cannot work without (notification access) and several
 * things it works better with (tokens). Those are easy to confuse, and a lyrics app that
 * silently finds nothing is indistinguishable from a broken one — so this says plainly
 * which is which, once, on the first run.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WelcomeSheet(
    accent: Color,
    permissionGranted: Boolean,
    onGrantPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetGesturesEnabled = sheetState.takesDrags,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        dragHandle = null,
    ) {
        SheetHandle()
        Row(
            Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The sheet is dark whatever the system theme is, so the artwork drawn for a
            // dark surface is named explicitly rather than left to a night qualifier the
            // app would ignore. Its black field blends into the sheet, leaving the mark.
            Image(
                painter = painterResource(R.drawable.ic_brand),
                contentDescription = null,
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(13.dp)),
            )
            Spacer(Modifier.width(14.dp))
            Text(
                "Welcome to Melisma",
                color = Color.White,
                fontSize = 24.sp,
                modifier = Modifier.weight(1f),
            )
        }
        Column(
            Modifier
                .fillMaxWidth()
                .nestedScroll(SheetStaysPut)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .navigationBarsPadding(),
        ) {
            Text(
                "Word-by-word lyrics for Spotify, YouTube Music, local players and anything else playing on your phone.",
                color = Color.White.copy(alpha = 0.62f),
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 6.dp, bottom = 4.dp),
            )

            Step(
                number = "1",
                title = "Allow notification access",
                body = "Required. It lets Melisma see which song is playing and where it is up to.\n\nOnly song details leave your phone, and only to look the song up. Your notifications are never read.\n\nTo save battery, the app stops after ten minutes with nothing playing and starts again when you open it. Change this in Settings → Playback → Battery.",
                accent = accent,
                done = permissionGranted,
            )

            Step(
                number = "2",
                title = "No account needed",
                body = "These sources work right away:\n\n•  AMLL TTML Database — hand-timed word-by-word lyrics\n•  LRCLIB — open community database\n•  lrc.red — Apple Music's word-by-word lyrics, romanizations and translations\n•  NetEase — word-by-word lyrics for East Asian music, with romanization and translation\n\nYou can also import your own .lrc or .ttml file for any song.",
                accent = accent,
            )

            Step(
                number = "3",
                title = "Optional: add tokens",
                body = "They stay on this device, in Settings → Lyrics sources → Tokens and endpoints.\n\n•  Spotify — its lyrics, artist images, full-size covers and tempo. The access token lasts about an hour and goes under Settings → App → Developer.\n\n•  Apple Music — word-by-word lyrics with official romanizations and translations. Needs a subscription.\n\n•  Spicy Lyrics — hand-made community syncs. The client key is free, from Melisma's page in their catalog.",
                accent = accent,
            )

            Spacer(Modifier.height(8.dp))

            if (!permissionGranted) {
                PrimaryButton("Open notification access", accent, onGrantPermission)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Greyed out? Go to Settings → Apps → Melisma → ⋮ → Allow restricted settings.",
                    color = Color.White.copy(alpha = 0.45f),
                    fontSize = 12.sp,
                )
                Spacer(Modifier.height(10.dp))
            }
            SecondaryButton("Add tokens in settings", accent, onOpenSettings)
            Spacer(Modifier.height(10.dp))
            SecondaryButton(
                if (permissionGranted) "Start listening" else "Later",
                accent,
                onDismiss,
            )

            Spacer(Modifier.height(12.dp))
            Text(
                "Read this again in Settings → App → About.",
                color = Color.White.copy(alpha = 0.4f),
                fontSize = 12.sp,
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Step(
    number: String,
    title: String,
    body: String,
    accent: Color,
    done: Boolean = false,
) {
    Row(Modifier.fillMaxWidth().padding(top = 18.dp)) {
        Box(
            Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(if (done) accent.copy(alpha = 0.55f) else accent.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                if (done) "✓" else number,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(
                body,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun PrimaryButton(label: String, accent: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(accent.copy(alpha = 0.9f))
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = Color.Black.copy(alpha = 0.86f),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun SecondaryButton(label: String, accent: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = accent, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}
