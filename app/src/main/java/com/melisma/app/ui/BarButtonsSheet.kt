package com.melisma.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.melisma.app.settings.BarButton
import com.melisma.app.ui.components.AppIcons
import com.melisma.app.ui.components.ListRow
import com.melisma.app.ui.components.SheetHandle

/** The buttons a television has no use for: they need a finger, a keyboard, a window or a file. */
internal val NOT_ON_TELEVISION = setOf(
    BarButton.SWAP_SIDE, BarButton.POPUP, BarButton.FREE_READ, BarButton.SELECT, BarButton.CORRECT, BarButton.IMPORT,
    BarButton.SEARCH,
)

/** Null for romanization, which is lettered. */
internal val BarButton.icon: ImageVector?
    get() = when (this) {
        BarButton.ROMANIZATION -> null
        BarButton.TRANSLATION -> AppIcons.Translate
        BarButton.CINEMA -> AppIcons.Cinema
        BarButton.SWAP_SIDE -> AppIcons.SwapSides
        BarButton.POPUP -> AppIcons.PopupWindow
        BarButton.SCREENSAVER -> AppIcons.Moon
        BarButton.FREE_READ -> AppIcons.FreeRead
        BarButton.SELECT -> AppIcons.Copy
        BarButton.CORRECT -> AppIcons.Edit
        BarButton.SEARCH -> AppIcons.Search
        BarButton.UP_NEXT -> AppIcons.Queue
        BarButton.THIS_SONG -> AppIcons.MusicNote
        BarButton.SYNC -> AppIcons.Timer
        BarButton.IMPORT -> AppIcons.NoteAdd
        BarButton.LOOK_UP -> AppIcons.Refresh
        BarButton.SETTINGS -> AppIcons.Tune
    }

/** Which buttons the bar holds. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BarButtonsSheet(
    shown: Set<BarButton>,
    television: Boolean,
    onChange: (BarButton, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        dragHandle = null,
    ) {
        SheetHandle()
        Column(
            Modifier
                .fillMaxWidth()
                .nestedScroll(SheetStaysPut)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .navigationBarsPadding(),
        ) {
            Text("Buttons in the bar", fontSize = 24.sp)
            Text(
                "The rest are in the ⋯ menu.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 14.sp,
                modifier = Modifier.padding(top = 4.dp, bottom = 16.dp),
            )
            val buttons = BarButton.entries.filter { !television || it !in NOT_ON_TELEVISION }
            buttons.forEachIndexed { index, button ->
                val on = button in shown
                ListRow(
                    icon = button.icon,
                    title = button.label,
                    first = index == 0,
                    last = index == buttons.lastIndex,
                    modifier = Modifier.toggleable(on, role = Role.Switch) { onChange(button, it) },
                ) {
                    Switch(on, onCheckedChange = null)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
