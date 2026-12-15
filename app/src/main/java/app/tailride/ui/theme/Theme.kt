package app.tailride.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

private val TailrideLightColorScheme =
  lightColorScheme(
    primary = LightTailrideColors.sun,
    onPrimary = TrailheadInvariant.sunButtonInk,
    primaryContainer = LightTailrideColors.sticky1,
    onPrimaryContainer = LightTailrideColors.forest,
    secondary = LightTailrideColors.sky,
    onSecondary = TrailheadInvariant.nearBlack,
    secondaryContainer = LightTailrideColors.surf3,
    onSecondaryContainer = LightTailrideColors.ink,
    tertiary = LightTailrideColors.clay,
    onTertiary = TrailheadInvariant.cream,
    tertiaryContainer = LightTailrideColors.sticky3,
    onTertiaryContainer = LightTailrideColors.ink,
    background = LightTailrideColors.page,
    onBackground = LightTailrideColors.ink,
    surface = LightTailrideColors.surf,
    onSurface = LightTailrideColors.ink,
    surfaceVariant = LightTailrideColors.surf2,
    onSurfaceVariant = LightTailrideColors.ink2,
    outline = LightTailrideColors.lineStrong,
    outlineVariant = LightTailrideColors.line,
    error = LightTailrideColors.clay,
    onError = TrailheadInvariant.cream,
    errorContainer = LightTailrideColors.sticky3,
    onErrorContainer = LightTailrideColors.ink,
    scrim = LightTailrideColors.shadow2,
  )

private val TailrideDarkColorScheme =
  darkColorScheme(
    primary = DarkTailrideColors.sun,
    onPrimary = TrailheadInvariant.sunButtonInk,
    primaryContainer = DarkTailrideColors.sticky1,
    onPrimaryContainer = DarkTailrideColors.ink,
    secondary = DarkTailrideColors.sky,
    onSecondary = TrailheadInvariant.nearBlack,
    secondaryContainer = DarkTailrideColors.surf3,
    onSecondaryContainer = DarkTailrideColors.ink,
    tertiary = DarkTailrideColors.clay,
    onTertiary = TrailheadInvariant.cream,
    tertiaryContainer = DarkTailrideColors.sticky3,
    onTertiaryContainer = DarkTailrideColors.ink,
    background = DarkTailrideColors.page,
    onBackground = DarkTailrideColors.ink,
    surface = DarkTailrideColors.surf,
    onSurface = DarkTailrideColors.ink,
    surfaceVariant = DarkTailrideColors.surf2,
    onSurfaceVariant = DarkTailrideColors.ink2,
    outline = DarkTailrideColors.lineStrong,
    outlineVariant = DarkTailrideColors.line,
    error = DarkTailrideColors.clay,
    onError = TrailheadInvariant.cream,
    errorContainer = DarkTailrideColors.sticky3,
    onErrorContainer = DarkTailrideColors.ink,
    scrim = DarkTailrideColors.shadow2,
  )

/** Day is the light scheme, Dusk is the dark scheme. System resolves before this call. */
@Composable
fun TrailheadTheme(darkTheme: Boolean = false, content: @Composable () -> Unit) {
  CompositionLocalProvider(
    LocalTailrideColors provides if (darkTheme) DarkTailrideColors else LightTailrideColors,
  ) {
    MaterialTheme(
      colorScheme = if (darkTheme) TailrideDarkColorScheme else TailrideLightColorScheme,
      typography = TailrideTypography,
      shapes = TailrideShapes,
      content = content,
    )
  }
}

/** Legacy entry point kept for existing callers and previews. */
@Composable
fun TailrideTheme(darkTheme: Boolean = false, content: @Composable () -> Unit) {
  TrailheadTheme(darkTheme = darkTheme, content = content)
}
