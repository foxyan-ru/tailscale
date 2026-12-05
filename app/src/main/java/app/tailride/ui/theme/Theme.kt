package app.tailride.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val TailrideDarkColorScheme =
  darkColorScheme(
    primary = GeckoGreen,
    onPrimary = MoonNight,
    primaryContainer = ForestGreen,
    onPrimaryContainer = BrightGreen,
    secondary = Sky,
    onSecondary = MoonNight,
    secondaryContainer = DeepBlue,
    onSecondaryContainer = MoonLight,
    tertiary = Purple,
    onTertiary = MoonLight,
    tertiaryContainer = DeepPurple,
    onTertiaryContainer = Pink,
    background = MoonNight,
    onBackground = MoonLight,
    surface = StarDust9,
    onSurface = MoonLight,
    surfaceVariant = StarDust8,
    onSurfaceVariant = StarDust3,
    outline = StarDust7,
    outlineVariant = StarDust7,
    error = Tongue,
    onError = MoonNight,
    errorContainer = Crimson,
    onErrorContainer = MoonLight,
  )

@Composable
fun TailrideTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = TailrideDarkColorScheme,
    typography = TailrideTypography,
    shapes = TailrideShapes,
    content = content,
  )
}
