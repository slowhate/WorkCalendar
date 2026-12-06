package com.slowhate.workcalendar.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.slowhate.workcalendar.ui.ThemeMode

private val LightColorPalette = lightColorScheme(
    primary = Color(0xFF898AE1),       // смягчённый фиолетово-синий
    onPrimary = Color.White,
    secondary = Color(0xFF818CF8),
    background = Color.White,
    surface = Color.White,
    onBackground = Color(0xFF1F2937),  // тёмно-серый текст вместо чёрного
    onSurface = Color(0xFF1F2937),
    error = Color(0xFFF43F5E),
    onError = Color.White
)

private val DarkColorPalette = darkColorScheme(
    primary = Color(0xFFA38FEA),       // светлый лавандовый
    onPrimary = Color(0xFF1E1E2E),
    secondary = Color(0xFFBFDBFE),
    background = Color(0xFF111827),
    surface = Color(0xFF111827),
    onBackground = Color.White,
    onSurface = Color.White,
    error = Color(0xFFF43F5E),
    onError = Color.White
)

@Composable
fun WorkCalendarTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit
) {
    val darkTheme = themeMode == ThemeMode.DARK ||
            (themeMode == ThemeMode.SYSTEM && isSystemInDarkTheme())

    // Dynamic color отключён сознательно: системная палитра Android 12+
    // перебивала бы фирменные цвета приложения.
    val colorScheme = if (darkTheme) DarkColorPalette else LightColorPalette

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
