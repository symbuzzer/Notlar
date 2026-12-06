package com.avalibeyaz.notlar.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val NotlarLightColorScheme = lightColorScheme(
    primary = Color(0xFF3390EC),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF3390EC),
    onPrimaryContainer = Color.White,
    secondary = Color(0xFF3390EC),
    onSecondary = Color.White,
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1F2937),
    surfaceVariant = Color(0xFFF4F4F5),
    onSurfaceVariant = Color(0xFF1F2937),
    surfaceTint = Color.Transparent,
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF1F2937),
    outline = Color(0xFF9CA3AF)
)

val NotlarDarkColorScheme = darkColorScheme(
    primary = Color(0xFF2B5278),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF2B5278),
    onPrimaryContainer = Color(0xFFF1F5F9),
    secondary = Color(0xFF2B5278),
    onSecondary = Color.White,
    surface = Color(0xFF242F3D),
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF242F3D),
    onSurfaceVariant = Color(0xFFF8FAFC),
    surfaceContainer = Color(0xFF242F3D),
    surfaceContainerHigh = Color(0xFF242F3D),
    surfaceContainerHighest = Color(0xFF242F3D),
    surfaceContainerLow = Color(0xFF242F3D),
    surfaceContainerLowest = Color(0xFF242F3D),
    surfaceTint = Color.Transparent,
    background = Color(0xFF17212B),
    onBackground = Color(0xFFF8FAFC),
    outline = Color(0xFF64748B)
)

val NotlarOledColorScheme = darkColorScheme(
    primary = Color(0xFF5288C1),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF1E1E1E),
    onPrimaryContainer = Color(0xFFF1F5F9),
    secondary = Color(0xFF5288C1),
    onSecondary = Color.White,
    surface = Color(0xFF000000),
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF1E1E1E),
    onSurfaceVariant = Color(0xFFF8FAFC),
    surfaceContainer = Color(0xFF000000),
    surfaceContainerHigh = Color(0xFF000000),
    surfaceContainerHighest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceTint = Color.Transparent,
    background = Color(0xFF000000),
    onBackground = Color(0xFFF8FAFC),
    outline = Color(0xFF64748B)
)

@Composable
fun NotlarTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    oledTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        oledTheme -> NotlarOledColorScheme
        darkTheme -> NotlarDarkColorScheme
        else -> NotlarLightColorScheme
    }
    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
