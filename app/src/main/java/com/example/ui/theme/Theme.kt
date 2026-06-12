package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = ActiveBlue,
    secondary = MutedPurple,
    tertiary = SuccessTeal,
    background = DarkNavy,
    surface = DarkNavyLight,
    onPrimary = White,
    onSecondary = White,
    onTertiary = White,
    onBackground = White,
    onSurface = White
)

private val LightColorScheme = lightColorScheme(
    primary = ActiveBlue,
    secondary = MutedPurple,
    tertiary = SuccessTeal,
    background = CleanGreyBg,
    surface = White,
    onPrimary = White,
    onSecondary = White,
    onTertiary = White,
    onBackground = DarkNavy,
    onSurface = DarkNavy

    /* Other default colors to override
    surfaceVariant = Color.White,
    outline = Color.LightGray,
    */
)

@Composable
fun ArcMateCaptureTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
