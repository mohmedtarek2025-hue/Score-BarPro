package com.scorebar.pro.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val PitchBlack = Color(0xFF050507)
val CardSurface = Color(0xFF101118)
val CardSurfaceElevated = Color(0xFF171924)
val EmeraldLive = Color(0xFF00E676)
val BlaugranaRed = Color(0xFFA50044)
val BlaugranaBlue = Color(0xFF004D98)
val GoalGold = Color(0xFFFFD700)
val AlertRed = Color(0xFFFF1744)
val TextSecondary = Color(0xFF9EA4B8)

private val ScoreBarDarkScheme = darkColorScheme(
    primary = EmeraldLive,
    onPrimary = Color(0xFF04140B),
    secondary = BlaugranaRed,
    onSecondary = Color.White,
    tertiary = BlaugranaBlue,
    background = PitchBlack,
    onBackground = Color(0xFFF4F6FA),
    surface = CardSurface,
    onSurface = Color(0xFFF4F6FA),
    surfaceVariant = CardSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    error = AlertRed,
    outline = Color(0xFF282C3E)
)

@Composable
fun ScoreBarTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ScoreBarDarkScheme,
        content = content
    )
}
