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
import com.melisma.app.lyrics.model.LyricLine
import com.melisma.app.lyrics.romanize.Spelling
import com.melisma.app.lyrics.romanize.lineKey
import com.melisma.app.media.TrackInfo
import com.melisma.app.settings.ChineseReading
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
 * The line is written out with its readings under it. One character offers the ways it is known to
 * be said; a neighbour can be added to make a word, which then has to be typed, because what a word
 * is said as is not each character's own list. Closed by saving, so the lyrics show the result.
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color(0xFF14141A),
        contentColor = Color.White,
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
        ) {
            Text("Change a reading", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            val readings = shown ?: return@Column
            Note("Tap a character. Tap the one beside it as well to change a word.")

            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                readings.characters.forEachIndexed { index, character ->
                    val isPicked = picked?.contains(index) == true
                    Column(
                        Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isPicked) accent.copy(alpha = 0.4f) else Color.White.copy(alpha = 0.06f))
                            .semantics {
                                selected = isPicked
                                contentDescription = "${character.char} ${character.now.orEmpty()}"
                            }
                            .clickable { picked = pick(picked, index, readings) }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .widthIn(min = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(character.char.toString(), fontSize = 20.sp)
                        Text(
                            character.now ?: "–",
                            fontSize = 12.sp,
                            color = if (character.now != character.usual) accent else Color.White.copy(alpha = 0.6f),
                        )
                    }
                }
            }

            val range = picked ?: return@Column
            val word = readings.characters.slice(range)
            val text = word.joinToString("") { it.char.toString() }
            val single = word.singleOrNull()
            // Kept with the character they are for: the last one's stay until this one's are found,
            // and must not be offered for it meanwhile.
            val found by produceState<Pair<Char, List<String>>?>(null, single?.char, readings.language) {
                value = single?.let { it.char to container.lyrics.alternatives(it.char, readings.language) }
            }
            val options = found?.takeIf { it.first == single?.char }?.second.orEmpty()

            fun save(reading: String?) {
                val place = reach == Reach.HERE
                val fix = ReadingFix(
                    language = readings.language,
                    text = text,
                    from = word.map { it.usual ?: return@map null }.takeIf { null !in it }?.joinToString(" "),
                    reading = reading,
                    at = 0,
                    line = if (place) lineKey(line.text) else null,
                    position = if (place) word.first().position else null,
                )
                scope.launch {
                    container.lyrics.setReadings(track, everySong = reach == Reach.EVERY_SONG, fix)
                    onDismiss()
                }
            }

            Spacer(Modifier.height(14.dp))
            Text("How far", fontSize = 14.sp)
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (option in Reach.entries) Chip(option.label, option == reach, accent) { reach = option }
            }
            Note(
                when {
                    reach == Reach.HERE -> "Only this place, each time the line is sung."
                    single == null -> "Wherever $text comes."
                    else -> "Wherever $text would be ${single.usual ?: "read"}. Where it is already said another way it is left alone."
                },
            )

            if (options.size > 1) {
                Text("Say it as", fontSize = 14.sp)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (option in options) Chip(option, option == single?.now, accent) { save(option) }
                }
                Spacer(Modifier.height(12.dp))
            }

            Text(if (options.size > 1) "Or type it" else "Say it as", fontSize = 14.sp)
            Note(howToType(readings.language, word.size))
            val reading = Spelling.parse(typed, readings.language, word.size)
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
                    Text(word.joinToString(" ") { it.now ?: "?" }, color = Color.White.copy(alpha = 0.3f), fontSize = 15.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (reading != null) Chip("Save $reading", true, accent) { save(reading) }
                if (readings.isCorrected(text, word, reach == Reach.EVERY_SONG, reach == Reach.HERE, lineKey(line.text))) {
                    Chip("Undo my change", false, accent) { save(null) }
                }
            }
        }
    }
}

/** One character, or a run of them with [index] added to an end of it. */
private fun pick(current: IntRange?, index: Int, readings: LineReadings): IntRange? = when {
    current == null -> index..index
    index in current -> if (current.first == current.last) null else index..index
    // Only a neighbour in the line itself: a comma between two characters keeps them apart.
    current.last - current.first + 1 < ReadingFix.MAX_TEXT && index == current.last + 1 && readings.adjoins(current.last) ->
        current.first..index
    current.last - current.first + 1 < ReadingFix.MAX_TEXT && index == current.first - 1 && readings.adjoins(index) ->
        index..current.last
    else -> index..index
}

private fun howToType(language: ChineseReading, count: Int): String {
    val each = if (count > 1) " One for each character, with spaces." else ""
    return when (language) {
        ChineseReading.CANTONESE -> "In Jyutping with its tone number, like nei5.$each"
        ChineseReading.HOKKIEN -> "In Tâi-lô, with marks or tone numbers, like guan5.$each"
        else -> "In pinyin, with marks or tone numbers, like liao3.$each"
    }
}

@Composable
private fun Note(text: String) =
    Text(text, color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp, modifier = Modifier.padding(vertical = 6.dp))

@Composable
private fun Chip(label: String, isSelected: Boolean, accent: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (isSelected) accent.copy(alpha = 0.4f) else Color.White.copy(alpha = 0.1f))
            .semantics { selected = isSelected }
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
    ) {
        Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}
