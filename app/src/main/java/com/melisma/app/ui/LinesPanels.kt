package com.melisma.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.melisma.app.settings.ChineseReading
import com.melisma.app.ui.components.BottomPanel

/** Whether [c] is a Chinese character or a kanji, which can be read more than one way. */
internal fun isHan(c: Char): Boolean = c in '\u4e00'..'\u9fff'

private fun lines(count: Int) = if (count == 1) "1 line" else "$count lines"

/** Picking out lines to copy. */
@Composable
internal fun SelectionPanel(count: Int, onCopy: () -> Unit, onSelectAll: () -> Unit, onCancel: () -> Unit) {
    BackHandler(onBack = onCancel)
    BottomPanel("Select lines", if (count == 0) "Tap the lines to copy" else "${lines(count)} selected", onCancel) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onSelectAll, Modifier.weight(1f)) { Text("Select all") }
            Button(onCopy, Modifier.weight(1f)) { Text(if (count == 0) "Copy all" else "Copy") }
        }
    }
}

/** Saying that lines are read wrong: in the wrong language, or one word of one. */
@Composable
internal fun CorrectingPanel(
    count: Int,
    /** What the selected lines are read as now, or null when they differ. */
    readAs: ChineseReading?,
    /** Null when nothing selected is Chinese. */
    onReadAs: ((ChineseReading) -> Unit)?,
    /** Null unless exactly one line is selected and it has Chinese characters or kanji in it. */
    onChangeReading: (() -> Unit)?,
    onCancel: () -> Unit,
) {
    BackHandler(onBack = onCancel)
    BottomPanel(
        "Correct a reading",
        when {
            count == 0 -> "Tap a line that is read wrong"
            onReadAs == null && onChangeReading == null ->
                if (count == 1) "Nothing in that line to correct" else "Pick one line to change a word in it"
            onReadAs == null -> "${lines(count)} selected"
            else -> "${lines(count)} selected. Tap more to change their language together."
        },
        onCancel,
    ) {
        if (onReadAs != null) {
            Text("Read as", color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp)
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Following the song goes last: it only undoes one of the others.
                for (reading in ChineseReading.entries - ChineseReading.AUTO + ChineseReading.AUTO) {
                    FilterChip(
                        selected = reading == readAs,
                        onClick = { onReadAs(reading) },
                        label = { Text(if (reading == ChineseReading.AUTO) "Same as song" else reading.label) },
                    )
                }
            }
        }
        if (onChangeReading != null) {
            Button(onChangeReading, Modifier.fillMaxWidth()) { Text("Change a word in this line") }
        }
    }
}
