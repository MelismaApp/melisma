package com.melisma.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.melisma.app.AppContainer
import com.melisma.app.lyrics.LineReadings
import com.melisma.app.lyrics.ReadingFix
import com.melisma.app.lyrics.SpokenLanguage
import com.melisma.app.lyrics.model.LyricLine
import com.melisma.app.lyrics.romanize.Romaji
import com.melisma.app.lyrics.romanize.Romanizer
import com.melisma.app.lyrics.romanize.Spelling
import com.melisma.app.lyrics.romanize.lineKey
import com.melisma.app.media.TrackInfo
import com.melisma.app.ui.components.SheetHandle
import com.melisma.app.ui.components.SheetHeader
import com.melisma.app.ui.components.takesDrags
import kotlinx.coroutines.launch

/** How far a changed reading reaches. */
private enum class Reach(val label: String) {
    HERE("Just here"),
    SONG("This song"),
    EVERY_SONG("Every song"),
}

/**
 * Changing how a character in one line is said.
 *
 * The line is written out with its readings under it, a character at a time, or a word at a time in
 * Japanese. One of them offers the ways it is known to be said; a neighbour can be added to make a
 * longer word, which then has to be typed, because its reading is not on either's list. Closed by saving, so the lyrics show the result.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReadingSheet(container: AppContainer, track: TrackInfo, line: LyricLine, accent: Color, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val settings by container.settings.settings.collectAsStateWithLifecycle()
    val shown by produceState<LineReadings?>(null, line, settings) { value = container.lyrics.readingsOf(track, line) }

    var picked by remember(line) { mutableStateOf<IntRange?>(null) }
    var typed by remember(picked) { mutableStateOf("") }
    var reach by remember { mutableStateOf(Reach.HERE) }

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
        SheetHeader("Change a reading")
        Column(
            Modifier.fillMaxWidth().nestedScroll(SheetStaysPut).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
        ) {
            val readings = shown ?: return@Column
            val japanese = readings.language == SpokenLanguage.JAPANESE
            Note(
                if (japanese) {
                    "Tap a word. Tap the one beside it as well when the two are said as one."
                } else {
                    "Tap a character. Tap the one beside it as well to change a word."
                },
            )
            // Someone following in romaji may not read kana, and the furigana is kana.
            fun label(piece: Romanizer.Piece): String =
                piece.romaji?.takeIf { settings.showRomanization } ?: piece.now ?: "–"

            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                readings.pieces.forEachIndexed { index, piece ->
                    val isPicked = picked?.contains(index) == true
                    Column(
                        Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isPicked) accent.copy(alpha = 0.4f) else MaterialTheme.colorScheme.surfaceContainerHighest)
                            .semantics {
                                selected = isPicked
                                contentDescription = "${piece.text} ${piece.now.orEmpty()}"
                            }
                            .clickable { picked = pick(picked, index, readings) }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .widthIn(min = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(piece.text, fontSize = 20.sp)
                        Text(
                            label(piece),
                            fontSize = 12.sp,
                            color = if (piece.now != piece.usual) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            val range = picked ?: return@Column
            val word = readings.pieces.slice(range)
            val text = word.joinToString("") { it.text }
            if (text.length > ReadingFix.MAX_TEXT) {
                Note("$text is too long to change. Up to ${ReadingFix.MAX_TEXT} characters can be.")
                return@Column
            }
            val single = word.singleOrNull()
            // Kept with the character they are for: the last one's stay until this one's are found,
            // and must not be offered for it meanwhile.
            val found by produceState<Pair<String, List<String>>?>(null, single?.text, readings.language) {
                value = single?.let { it.text to container.lyrics.alternatives(it.text, readings.language) }
            }
            val options = found?.takeIf { it.first == single?.text }?.second.orEmpty()

            fun fix(reading: String?) = readings.fix(word, reading, lineKey(line.text).takeIf { reach == Reach.HERE })
            fun save(reading: String?) {
                scope.launch {
                    container.lyrics.setReadings(track, everySong = reach == Reach.EVERY_SONG, fix(reading))
                    onDismiss()
                }
            }

            Spacer(Modifier.height(14.dp))
            Text("How far", fontSize = 15.sp)
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (option in Reach.entries) Chip(option.label, option == reach, accent) { reach = option }
            }
            Note(
                when {
                    reach == Reach.HERE -> "Only this place, each time the line is sung."
                    text.length > 1 -> "Wherever $text comes."
                    else -> "Wherever $text would be ${word.first().usual ?: "read"}. Where it is already said another way it is left alone."
                },
            )

            // One reading of a Chinese character is the one it has. One for a Japanese word is a suggestion.
            val offered = options.size > 1 || japanese && options.isNotEmpty()
            if (offered) {
                Text("Say it as", fontSize = 15.sp)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (option in options) {
                        val shown = if (japanese) "$option ${Romaji.fromKana(option)}" else option
                        Chip(shown, option == single?.now, accent) { save(option) }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            Text(if (offered) "Or type it" else "Say it as", fontSize = 15.sp)
            Note(howToType(readings.language, text.length))
            val reading = Spelling.parse(typed, readings.language, text.length)
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.07f)).padding(12.dp),
            ) {
                BasicTextField(
                    value = typed,
                    onValueChange = { typed = it },
                    textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                    cursorBrush = SolidColor(accent),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Done,
                    ),
                    // The keyboard can cover the button below.
                    keyboardActions = KeyboardActions(onDone = { reading?.let { save(it) } }),
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Reading" },
                )
                if (typed.isEmpty()) {
                    Text(word.joinToString(if (japanese) "" else " ") { label(it) }, color = Color.White.copy(alpha = 0.3f), fontSize = 15.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (reading != null) Chip(if (japanese) "Save $reading ${Romaji.fromKana(reading)}" else "Save $reading", true, accent) { save(reading) }
                if (readings.isCorrected(fix(null), everySong = reach == Reach.EVERY_SONG)) {
                    Chip("Undo my change", false, accent) { save(null) }
                }
            }
        }
    }
}

/** One piece, or a run of them with [index] added to an end of it. */
private fun pick(current: IntRange?, index: Int, readings: LineReadings): IntRange? {
    if (current == null) return index..index
    if (index in current) return if (current.first == current.last) null else index..index
    // Only a neighbour in the line itself: a comma between two keeps them apart.
    val wider = when {
        index == current.last + 1 && readings.adjoins(current.last) -> current.first..index
        index == current.first - 1 && readings.adjoins(index) -> index..current.last
        else -> return index..index
    }
    return wider.takeIf { range -> readings.pieces.slice(range).sumOf { it.text.length } <= ReadingFix.MAX_TEXT } ?: index..index
}

private fun howToType(language: SpokenLanguage, count: Int): String {
    val each = if (count > 1) " One for each character, with spaces." else ""
    return when (language) {
        SpokenLanguage.CANTONESE -> "In Jyutping with its tone number, like nei5.$each"
        SpokenLanguage.HOKKIEN -> "In Tâi-lô, with marks or tone numbers, like guan5.$each"
        SpokenLanguage.JAPANESE -> "In kana or in Roman letters, like sora."
        SpokenLanguage.MANDARIN -> "In pinyin, with marks or tone numbers, like liao3.$each"
    }
}

@Composable
private fun Note(text: String) =
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(vertical = 6.dp))

@Composable
private fun Chip(label: String, isSelected: Boolean, accent: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (isSelected) accent.copy(alpha = 0.4f) else MaterialTheme.colorScheme.surfaceContainerHighest)
            .semantics { selected = isSelected }
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
    ) {
        Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}
