package com.melisma.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.melisma.app.lyrics.LyricsSearch
import com.melisma.app.lyrics.model.LyricsDocument
import com.melisma.app.ui.components.SheetHandle
import com.melisma.app.ui.components.takesDrags
import com.melisma.app.ui.components.formatTime

/** Looking for a line of the song playing, and going to it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LyricsSearchSheet(
    document: LyricsDocument,
    accent: Color,
    /** The source's terms want its credit wherever its words are shown, and this covers the one on the page. */
    creditRequired: Boolean,
    /** Opens the source's page; null when it has none. */
    onCredit: (() -> Unit)?,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val found = remember(document, query) { LyricsSearch.find(document, query) }
    val field = remember { FocusRequester() }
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
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.8f).imePadding().padding(horizontal = 20.dp)) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 20.dp, vertical = 17.dp),
            ) {
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                    cursorBrush = SolidColor(accent),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    modifier = Modifier.fillMaxWidth().focusRequester(field),
                )
                if (query.isEmpty()) Text("Search this song's lyrics", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
            }
            LaunchedEffect(Unit) { runCatching { field.requestFocus() } }
            if (query.isNotBlank()) {
                Text(
                    when (found.size) {
                        0 -> "No line has that in it."
                        1 -> "1 line"
                        else -> "${found.size} lines"
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(vertical = 10.dp),
                )
            }
            if (creditRequired && found.isNotEmpty()) {
                Text(
                    "Lyrics from ${document.providerName}",
                    color = if (onCredit != null) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.clickable(enabled = onCredit != null) { onCredit?.invoke() }.padding(bottom = 8.dp),
                )
            }
            LazyColumn(Modifier.fillMaxWidth().nestedScroll(SheetStaysPut)) {
                items(found) { index ->
                    val line = document.lines[index]
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onPick(index) }.padding(vertical = 10.dp),
                    ) {
                        if (document.isSynced) {
                            Text(formatTime(line.startMs.toLong()), color = accent, fontSize = 12.sp, modifier = Modifier.width(44.dp).padding(top = 2.dp))
                            Spacer(Modifier.width(8.dp))
                        }
                        Column {
                            Text(line.text, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                            val under = line.romanized ?: line.translated
                            if (under != null) Text(under, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}
