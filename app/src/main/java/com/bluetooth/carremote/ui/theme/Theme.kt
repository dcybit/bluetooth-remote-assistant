package com.bluetooth.carremote.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val BlackColorScheme = darkColorScheme(
    primary = Color(0xFF3DDC84),
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF1B5E20),
    onPrimaryContainer = Color(0xFFC8FFD4),
    secondary = Color(0xFF8A8A8A),
    onSecondary = Color(0xFF000000),
    background = Color(0xFF000000),
    onBackground = Color(0xFFE6E6E6),
    surface = Color(0xFF121212),
    onSurface = Color(0xFFE6E6E6),
    surfaceVariant = Color(0xFF1C1C1C),
    onSurfaceVariant = Color(0xFFB3B3B3),
    outline = Color(0xFF333333),
    error = Color(0xFFE57373),
)

@Composable
fun CarRemoteTheme(content: @Composable () -> Unit) {
    // 强制纯黑简约风，不跟随系统
    MaterialTheme(
        colorScheme = BlackColorScheme,
        typography = CarRemoteTypography,
        content = content,
    )
}
