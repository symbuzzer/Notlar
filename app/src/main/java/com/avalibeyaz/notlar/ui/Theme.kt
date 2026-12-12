package com.avalibeyaz.notlar.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import com.avalibeyaz.notlar.R

// All colors come from res/values*/colors.xml, so the XML views and the
// Compose dialogs share a single palette.

@Composable
private fun notlarLightColorScheme(): ColorScheme = lightColorScheme(
    primary = colorResource(R.color.control_primary),
    onPrimary = colorResource(R.color.control_on_primary),
    primaryContainer = colorResource(R.color.control_primary),
    onPrimaryContainer = colorResource(R.color.bubble_text),
    secondary = colorResource(R.color.control_primary),
    onSecondary = colorResource(R.color.control_on_primary),
    surface = colorResource(R.color.dialog_bg),
    onSurface = colorResource(R.color.header_text),
    surfaceVariant = colorResource(R.color.dialog_surface_variant),
    onSurfaceVariant = colorResource(R.color.input_text),
    surfaceTint = Color.Transparent,
    background = colorResource(R.color.chat_background),
    onBackground = colorResource(R.color.header_text),
    outline = colorResource(R.color.outline_color)
)

@Composable
private fun notlarDarkColorScheme(): ColorScheme {
    val container = colorResource(R.color.dialog_bg)
    return darkColorScheme(
        primary = colorResource(R.color.control_primary),
        onPrimary = colorResource(R.color.control_on_primary),
        primaryContainer = colorResource(R.color.control_primary),
        onPrimaryContainer = colorResource(R.color.bubble_text),
        secondary = colorResource(R.color.control_primary),
        onSecondary = colorResource(R.color.control_on_primary),
        surface = container,
        onSurface = colorResource(R.color.header_text),
        surfaceVariant = colorResource(R.color.dialog_surface_variant),
        onSurfaceVariant = colorResource(R.color.input_text),
        surfaceContainer = container,
        surfaceContainerHigh = container,
        surfaceContainerHighest = container,
        surfaceContainerLow = container,
        surfaceContainerLowest = container,
        surfaceTint = Color.Transparent,
        background = colorResource(R.color.chat_background),
        onBackground = colorResource(R.color.header_text),
        outline = colorResource(R.color.outline_color)
    )
}

@Composable
private fun notlarOledColorScheme(): ColorScheme {
    val container = colorResource(R.color.oled_dialog_bg)
    return darkColorScheme(
        primary = colorResource(R.color.oled_control_primary),
        onPrimary = colorResource(R.color.oled_control_on_primary),
        primaryContainer = colorResource(R.color.oled_input_box_bg),
        onPrimaryContainer = colorResource(R.color.oled_bubble_text),
        secondary = colorResource(R.color.oled_control_primary),
        onSecondary = colorResource(R.color.oled_control_on_primary),
        surface = container,
        onSurface = colorResource(R.color.oled_header_text),
        surfaceVariant = colorResource(R.color.oled_dialog_surface_variant),
        onSurfaceVariant = colorResource(R.color.oled_input_text),
        surfaceContainer = container,
        surfaceContainerHigh = container,
        surfaceContainerHighest = container,
        surfaceContainerLow = container,
        surfaceContainerLowest = container,
        surfaceTint = Color.Transparent,
        background = colorResource(R.color.oled_chat_background),
        onBackground = colorResource(R.color.oled_header_text),
        outline = colorResource(R.color.oled_outline)
    )
}

@Composable
fun NotlarTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    oledTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        oledTheme -> notlarOledColorScheme()
        darkTheme -> notlarDarkColorScheme()
        else -> notlarLightColorScheme()
    }
    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}

/** Theme that follows the user's saved choice (Light / Dark / OLED / System). */
@Composable
fun NotlarAppTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    NotlarTheme(
        darkTheme = ThemeManager.isDark(context),
        oledTheme = ThemeManager.isOled(context),
        content = content
    )
}
