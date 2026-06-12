package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme =
  darkColorScheme(
    primary = ElegantDarkPrimary,
    onPrimary = ElegantDarkOnPrimary,
    primaryContainer = ElegantDarkPrimaryContainer,
    onPrimaryContainer = ElegantDarkOnPrimaryContainer,
    secondary = PurpleGrey80,
    tertiary = Pink80,
    background = ElegantDarkBg,
    surface = ElegantDarkSurface,
    onBackground = ElegantDarkText,
    onSurface = ElegantDarkText,
    surfaceVariant = ElegantDarkSurface,
    onSurfaceVariant = ElegantDarkTextSecondary,
    outline = ElegantDarkBorder
  )

private val LightColorScheme = DarkColorScheme // Keep it dark as requested for unified Elegant Dark theme experience

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = true, // Force dark theme for the Elegant Dark app
  dynamicColor: Boolean = false, // Disable dynamic color to enforce customized aesthetic
  content: @Composable () -> Unit,
) {
  val colorScheme = DarkColorScheme

  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}

