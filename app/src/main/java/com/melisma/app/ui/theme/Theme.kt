package com.melisma.app.ui.theme

import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.ColorScheme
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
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

/**
 * Material's roles filled in from the cover's colour, for the sheets, menus and dialogs over the lyrics.
 *
 * Always dark, like the page behind them. Each surface is a step nearer the accent, which is how one
 * lying on another is told apart.
 */
internal fun accentScheme(accent: Color): ColorScheme {
    val ground = Color(0xFF101013)
    fun surface(step: Float) = lerp(ground, accent, step)
    val primary = lerp(accent, Color.White, 0.45f)
    val container = lerp(ground, accent, 0.42f)
    val onContainer = lerp(accent, Color.White, 0.85f)
    return darkColorScheme(
        primary = primary,
        onPrimary = if (primary.luminance() > 0.18f) Color(0xFF141316) else Color.White,
        primaryContainer = container,
        onPrimaryContainer = onContainer,
        secondaryContainer = container,
        onSecondaryContainer = onContainer,
        surface = surface(0.04f),
        surfaceContainerLowest = ground,
        surfaceContainerLow = surface(0.04f),
        surfaceContainer = surface(0.13f),
        surfaceContainerHigh = surface(0.17f),
        surfaceContainerHighest = surface(0.25f),
        surfaceVariant = surface(0.25f),
        onSurface = Color(0xFFF2F0F5),
        onSurfaceVariant = Color(0xFFC6C3CC),
        outline = Color(0xFF8F8C96),
        outlineVariant = surface(0.32f),
        background = ground,
        onBackground = Color(0xFFF2F0F5),
    )
}

@Composable
internal fun AccentTheme(accent: Color, content: @Composable () -> Unit) {
    val scheme = remember(accent) { accentScheme(accent) }
    val usual = MaterialTheme.typography
    // Set by the size of the text: Material's own is for its default size, and spaces out anything smaller.
    val type = remember(usual) { usual.copy(bodyLarge = usual.bodyLarge.copy(lineHeight = 1.35.em)) }
    MaterialTheme(colorScheme = scheme, typography = type, content = content)
}
