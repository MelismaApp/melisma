package com.melisma.app.ui.theme

import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.melisma.app.util.isTelevision

private val scheme = darkColorScheme(
    primary = Color(0xFFE8DEF8),
    onPrimary = Color(0xFF1A1420),
    surface = Color(0xFF101014),
    onSurface = Color(0xFFF2F0F5),
    surfaceVariant = Color(0x1FFFFFFF),
    onSurfaceVariant = Color(0xB3FFFFFF),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF2F0F5),
    outline = Color(0x33FFFFFF),
)

private val typography = Typography(
    titleMedium = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
    bodyMedium = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
    bodySmall = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
)

/**
 * What a remote has landed on, bright enough to find from a sofa.
 *
 * Material's own focus tint is a tenth of an opacity, which suits a keyboard at arm's length.
 */
@OptIn(ExperimentalMaterial3Api::class)
private val televisionRipple = RippleConfiguration(
    color = Color.White,
    rippleAlpha = RippleAlpha(
        draggedAlpha = 0.4f,
        focusedAlpha = 0.4f,
        hoveredAlpha = 0.2f,
        pressedAlpha = 0.5f,
    ),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MelismaTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val television = remember(context) { context.isTelevision() }
    MaterialTheme(colorScheme = scheme, typography = typography) {
        if (television) {
            CompositionLocalProvider(LocalRippleConfiguration provides televisionRipple, content = content)
        } else {
            content()
        }
    }
}
