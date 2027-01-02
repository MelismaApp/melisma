package com.melisma.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.sp

/** How far in from a card's edge its contents start. */
internal val CARD_INSET = 16.dp

/** Settings that belong together. */
@Composable
internal fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = CARD_INSET, vertical = 4.dp),
        content = content,
    )
}

/** Undoes the card's inset, so what lights up under a finger is the whole width of the card. */
internal fun Modifier.toCardEdges(): Modifier = layout { measurable, constraints ->
    val inset = CARD_INSET.roundToPx()
    val placeable = measurable.measure(constraints.offset(horizontal = inset * 2))
    layout(placeable.width - inset * 2, placeable.height) { placeable.place(-inset, 0) }
}

/** One of a run of rows that read as a single card, rounded where the run starts and ends. */
@Composable
internal fun ListRow(
    icon: ImageVector?,
    title: String,
    first: Boolean,
    last: Boolean,
    /** Applied inside the row's shape: what pressing it does. */
    modifier: Modifier,
    about: String? = null,
    trailing: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val top = if (first) 24.dp else 4.dp
    val bottom = if (last) 24.dp else 4.dp
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = if (last) 0.dp else 2.dp)
            .clip(RoundedCornerShape(top, top, bottom, bottom))
            .background(scheme.surfaceContainer)
            .then(modifier)
            .heightIn(min = if (about == null) 56.dp else 72.dp)
            .padding(horizontal = CARD_INSET, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(scheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = scheme.onPrimaryContainer, modifier = Modifier.size(22.dp))
            } else {
                Text(ROMANIZATION_MARK, color = scheme.onPrimaryContainer, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = scheme.onSurface, fontSize = 15.sp)
            if (about != null) Text(about, color = scheme.onSurfaceVariant, fontSize = 12.sp)
        }
        Spacer(Modifier.width(12.dp))
        trailing()
    }
}

/** What stands in for an icon on the romanization button, which no drawing says as well. */
internal const val ROMANIZATION_MARK = "文A"

/** A menu kept off the edges of the screen, which Material puts one against when it fits neither side of its button. */
@Composable
internal fun InsetMenu(open: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    // The menu's own surface is invisible, and the one drawn is inside it.
    DropdownMenu(
        open,
        onDismissRequest = onDismiss,
        modifier = Modifier
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .shadow(6.dp, shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, shape),
        containerColor = Color.Transparent,
        shadowElevation = 0.dp,
        content = content,
    )
}

/** What takes the place of the player's controls while the lyrics are being used for something else. */
@Composable
internal fun BottomPanel(
    title: String,
    about: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(scheme.surfaceContainerLow)
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = scheme.onSurface, fontSize = 18.sp, fontWeight = FontWeight.Medium)
                Text(about, color = scheme.onSurfaceVariant, fontSize = 12.sp)
            }
            IconButton(onClose, Modifier.offset(x = 12.dp)) {
                Icon(AppIcons.Close, contentDescription = "Cancel", tint = scheme.onSurfaceVariant)
            }
        }
        content()
    }
}

/**
 * Whether a sheet should answer to being dragged: not while it is moving by itself. Material takes every
 * touch on a moving sheet for a drag, so a tap made as the sheet opened did nothing and set it moving again,
 * and quick taps after it were lost the same way.
 */
@OptIn(ExperimentalMaterial3Api::class)
internal val SheetState.takesDrags: Boolean get() = !isAnimationRunning

/**
 * The bar at the top of a sheet, drawn as part of what is in it. Material's own is a button as well, and
 * lights up a square around itself when it is touched. The sheet is dragged by whatever in it does not
 * scroll, this and its [SheetHeader] included.
 */
@Composable
internal fun SheetHandle() {
    Box(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 12.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(width = 36.dp, height = 4.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outline))
    }
}

/** A sheet's title. Kept out of what scrolls, so that it stays in view and can be pulled down to close the sheet. */
@Composable
internal fun SheetHeader(title: String, about: String? = null) {
    Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 16.dp)) {
        Text(title, fontSize = 24.sp)
        if (about != null) {
            Text(about, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        }
    }
}
