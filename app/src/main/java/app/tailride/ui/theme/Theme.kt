package app.tailride.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

private val LightPrimaryContainer = Color(0xFFDDF5C6)
private val LightInfoContainer = Color(0xFFD7ECFA)
private val LightTertiaryContainer = Color(0xFFE8E1FF)
private val LightErrorContainer = Color(0xFFFFDAD5)

private val TailrideLightColorScheme =
  lightColorScheme(
    primary = GeckoGreen,
    onPrimary = LightTailrideColors.onPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = ForestGreen,
    secondary = LightTailrideColors.info,
    onSecondary = MoonLight,
    secondaryContainer = LightInfoContainer,
    onSecondaryContainer = DeepBlue,
    tertiary = Purple,
    onTertiary = MoonLight,
    tertiaryContainer = LightTertiaryContainer,
    onTertiaryContainer = DeepPurple,
    background = LightTailrideColors.background,
    onBackground = LightTailrideColors.textPrimary,
    surface = LightTailrideColors.surface,
    onSurface = LightTailrideColors.textPrimary,
    surfaceVariant = LightTailrideColors.surfaceAlt,
    onSurfaceVariant = LightTailrideColors.textSecondary,
    outline = LightTailrideColors.outline,
    outlineVariant = LightTailrideColors.outline,
    error = LightTailrideColors.danger,
    onError = MoonLight,
    errorContainer = LightErrorContainer,
    onErrorContainer = Crimson,
  )

/** x.com "Lights out" neutrals with Tailride's brand accents kept intact. */
private val TailrideDarkColorScheme =
  darkColorScheme(
    primary = GeckoGreen,
    onPrimary = DarkTailrideColors.onPrimary,
    primaryContainer = ForestGreen,
    onPrimaryContainer = BrightGreen,
    secondary = DarkTailrideColors.info,
    onSecondary = MoonLight,
    secondaryContainer = DeepBlue,
    onSecondaryContainer = MoonLight,
    tertiary = Purple,
    onTertiary = MoonLight,
    tertiaryContainer = DeepPurple,
    onTertiaryContainer = Pink,
    background = DarkTailrideColors.background,
    onBackground = DarkTailrideColors.textPrimary,
    surface = DarkTailrideColors.surface,
    onSurface = DarkTailrideColors.textPrimary,
    surfaceVariant = DarkTailrideColors.surfaceAlt,
    onSurfaceVariant = DarkTailrideColors.textSecondary,
    outline = DarkTailrideColors.outline,
    outlineVariant = DarkTailrideColors.outline,
    error = DarkTailrideColors.danger,
    onError = MoonLight,
    errorContainer = Crimson,
    onErrorContainer = MoonLight,
  )

/** Light is the product default; pass [darkTheme] to opt into the x.com-inspired dark palette. */
@Composable
fun TailrideTheme(darkTheme: Boolean = false, content: @Composable () -> Unit) {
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
