package com.melisma.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
            Text(title, color = scheme.onSurface, fontSize = 16.sp)
            if (about != null) Text(about, color = scheme.onSurfaceVariant, fontSize = 13.sp)
        }
        Spacer(Modifier.width(12.dp))
        trailing()
    }
}

/** What stands in for an icon on the romanization button, which no drawing says as well. */
internal const val ROMANIZATION_MARK = "文A"
