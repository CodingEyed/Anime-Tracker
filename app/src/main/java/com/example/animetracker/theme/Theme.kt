package com.example.animetracker.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
  primary = PremiumPurple,
  secondary = PremiumTeal,
  tertiary = PremiumCoral,
  background = DarkBackground,
  surface = DarkSurface,
  onPrimary = Color.White,
  onSecondary = Color.White,
  onBackground = LightText,
  onSurface = LightText
)

@Composable
fun AnimeTrackerTheme(
  content: @Composable () -> Unit,
) {
  MaterialTheme(
    colorScheme = DarkColorScheme,
    typography = Typography,
    content = content
  )
}
