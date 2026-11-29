package com.scorebar.pro.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val DeepObsidian = Color(0xFF07080D)
val CardDark = Color(0xFF111420)
val CardElevated = Color(0xFF181D2E)
val BorderSubtle = Color(0xFF23293F)
val EmeraldAccent = Color(0xFF00E676)
val LiveRed = Color(0xFFFF3B5C)
val GoldHighlight = Color(0xFFFFD54F)
val GoogleBlue = Color(0xFF1A73E8)
val TextPrimary = Color(0xFFF5F7FC)
val TextMuted = Color(0xFF939DB8)

private val ScoreBarDarkScheme = darkColorScheme(
    primary = EmeraldAccent,
    onPrimary = Color(0xFF04140B),
    secondary = GoogleBlue,
    onSecondary = Color.White,
    background = DeepObsidian,
    onBackground = TextPrimary,
    surface = CardDark,
    onSurface = TextPrimary,
    surfaceVariant = CardElevated,
    onSurfaceVariant = TextMuted,
    error = LiveRed,
    outline = BorderSubtle
)

@Composable
fun ScoreBarTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ScoreBarDarkScheme,
        content = content
    )
}
