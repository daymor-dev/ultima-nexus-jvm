package dev.daymor.ultimanexus.kmp.frontend.generated

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.daymor.ultimanexus.kmp.frontend.isDarkAppearance

/**
 * The brand's colours in light mode.
 *
 * This file is yours: it is written once and never regenerated, so an edit
 * here is kept. Change a colour to rebrand every generated screen at once —
 * none of them names a colour of its own.
 */
private val LightColors = lightColorScheme(
    primary = Color(0xFF3B5BDB),
    surface = Color(0xFFFFFFFF),
    background = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1A1A1A),
    onBackground = Color(0xFF1A1A1A),
)

/** The brand's colours in dark mode, derived from the same primary. */
private val DarkColors = darkColorScheme(
    primary = Color(0xFF3B5BDB),
)

/** The corner radius every generated surface is drawn with. */
private val AppShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(24.dp),
)

/**
 * Themes the generated screens.
 *
 * Wrap the application's content in it — the screens read their colours,
 * shapes and typography from the surrounding `MaterialTheme`, so nothing
 * below needs to know the brand.
 *
 * @param darkTheme whether to use the dark palette. It defaults to the
 *        appearance the person chose, falling back to the system setting
 *        when they chose to follow it — so a switch anywhere above this
 *        reaches the palette without this file being edited.
 * @param content the themed content.
 */
@Composable
public fun AppTheme(
    darkTheme: Boolean = isDarkAppearance(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        shapes = AppShapes,
        content = content,
    )
}
