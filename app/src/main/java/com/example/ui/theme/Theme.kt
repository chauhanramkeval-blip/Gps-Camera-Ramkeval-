package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val GeoStampDarkScheme = darkColorScheme(
  primary = SurveyAmber,
  onPrimary = OnAmber,
  primaryContainer = SurveyAmberDim,
  onPrimaryContainer = SurveyAmber,
  secondary = SignalEmerald,
  onSecondary = Obsidian,
  secondaryContainer = SignalEmeraldDim,
  onSecondaryContainer = SignalEmerald,
  error = AlertCoral,
  onError = Obsidian,
  background = Obsidian,
  onBackground = IceWhite,
  surface = SlateSurface,
  onSurface = IceWhite,
  surfaceVariant = SlateSurfaceHigh,
  onSurfaceVariant = FogGrey,
  outline = HairlineBorder,
  outlineVariant = HairlineBorder,
)

@Composable
fun GeoStampTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = GeoStampDarkScheme,
    typography = GeoStampTypography,
    content = content,
  )
}
