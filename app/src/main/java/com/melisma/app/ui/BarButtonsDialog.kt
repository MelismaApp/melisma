package com.melisma.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.melisma.app.settings.BarButton

/** The buttons a television has no use for: they need a finger, a keyboard, a window or a file. */
internal val NOT_ON_TELEVISION = setOf(
    BarButton.SWAP_SIDE, BarButton.POPUP, BarButton.FREE_READ, BarButton.SELECT, BarButton.IMPORT, BarButton.SEARCH,
)

/** Which buttons the bar holds. Changes show at once behind it. */
@Composable
internal fun BarButtonsDialog(
    shown: Set<BarButton>,
    television: Boolean,
    accent: Color,
    onChange: (BarButton, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onDismiss) { Text("Done", color = accent) } },
        title = { Text("Buttons in the bar") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("The rest are in the ⋯ menu.", fontSize = 13.sp, color = Color.White.copy(alpha = 0.6f))
                for (button in BarButton.entries) {
                    if (television && button in NOT_ON_TELEVISION) continue
                    Row(
                        Modifier.fillMaxWidth().clickable { onChange(button, button !in shown) }.padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(button in shown, onCheckedChange = null, Modifier.padding(10.dp), colors = CheckboxDefaults.colors(checkedColor = accent))
                        Text(button.label, fontSize = 15.sp, color = Color.White)
                    }
                }
            }
        },
        containerColor = Color(0xFF1C1C24),
        titleContentColor = Color.White,
        textContentColor = Color.White,
    )
}
