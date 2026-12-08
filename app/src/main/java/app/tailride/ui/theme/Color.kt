package app.tailride.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import app.tailride.core.RideVerdict

val GeckoGreen = Color(0xFF4BCC00)
val MoonNight = Color(0xFF0D1217)
val MoonLight = Color(0xFFFFFFFF)
val BrightGreen = Color(0xFFA6EF5F)
// Primary action only; success and ride outcomes keep their own semantic colours.
val ActionLime = Color(0xFFE7FF55)
val ForestGreen = Color(0xFF19412D)
val Tongue = Color(0xFFFF7761)
val Crimson = Color(0xFF4C0F23)
val Lambo = Color(0xFFF7931A)
val Rust = Color(0xFFB64B25)
val Yellow = Color(0xFFFFE866)
val Amber = Color(0xFF996316)
val Sky = Color(0xFF2FB3FC)
val DeepBlue = Color(0xFF032030)
val Lime = Color(0xFFB9DA38)
val Moss = Color(0xFF3C441E)
val Purple = Color(0xFF7A55FF)
val DeepPurple = Color(0xFF272053)
val Pink = Color(0xFFF29FE3)
val Plum = Color(0xFF530F47)

// Gameplay signals
val HazardRed = Color(0xFFFF776F)
val BoostAmber = Color(0xFFFFB84D)
val TerrainBlue = Color(0xFF73C7FF)
val TerrainViolet = Color(0xFFB69CFF)

// Verdict identity colours
val VerdictSmooth = Color(0xFF67D7BE)
val VerdictBumpy = Color(0xFF68B9FF)
val VerdictRollercoaster = Color(0xFFB59BFF)
val VerdictCliffDiver = Color(0xFFFF746C)
val VerdictRugShaped = Color(0xFFFFB45F)

// Dark neutral scale
val StarDust10 = Color(0xFF0D1217)
val StarDust9 = Color(0xFF1B232D)
val StarDust8 = Color(0xFF212D3B)
val StarDust7 = Color(0xFF384A61)
val StarDust6 = Color(0xFF4A6382)
val StarDust5 = Color(0xFF5D7CA2)
val StarDust4 = Color(0xFF7D96B5)
val StarDust3 = Color(0xFF8EA3BE)
val StarDust2 = Color(0xFFBECBDA)
val StarDust1 = Color(0xFFDFE5EC)

internal fun Color.blendWithMoonNight(fraction: Float): Color =
  lerp(MoonNight, this, fraction.coerceIn(0f, 1f))

/** A stable identity hue derived from the asset key, never a performance signal. */
fun assetAccentForKey(assetKey: String): Color {
  var hash = 0x811c9dc5.toInt()
  for (ch in assetKey) {
    hash = hash xor ch.code
    hash *= 0x01000193
  }
  val hue = (hash.toLong() and 0x7fffffffL) % 360L
  return Color.hsv(hue.toFloat(), 0.62f, 0.96f)
}

fun verdictAccentFor(verdict: RideVerdict): Color =
  when (verdict) {
    RideVerdict.SMOOTH_CRUISER -> VerdictSmooth
    RideVerdict.BUMPY -> VerdictBumpy
    RideVerdict.ROLLERCOASTER -> VerdictRollercoaster
    RideVerdict.CLIFF_DIVER -> VerdictCliffDiver
    RideVerdict.RUG_SHAPED -> VerdictRugShaped
  }

// ---------------------------------------------------------------------------
// Theme-aware palette
//
// The constants above are the fixed game palette (ride canvas, share cards):
// they never change with the theme. Everything in the app chrome reads the
// palette below instead, so the same screen works in light and dark mode.
//
// Light is the product default, built on CoinGecko's Moon Light surfaces and
// Gecko Green actions. Dark follows x.com "Lights out": pure black canvas,
// #16181C cards, #2F3336 hairlines, #E7E9EA text.
// ---------------------------------------------------------------------------

@Immutable
data class TailrideColors(
  val isDark: Boolean,
  val background: Color,
  val surface: Color,
  val surfaceAlt: Color,
  val surfaceInverse: Color,
  val outline: Color,
  val textPrimary: Color,
  val textSecondary: Color,
  val textTertiary: Color,
  val textInverse: Color,
  val primary: Color,
  val onPrimary: Color,
  val primarySoft: Color,
  val success: Color,
  val danger: Color,
  val warning: Color,
  val info: Color,
  val scrim: Color,
)

val LightTailrideColors =
  TailrideColors(
    isDark = false,
    background = Color(0xFFFFFFFF),
    surface = Color(0xFFF5F7FA),
    surfaceAlt = Color(0xFFEDF1F5),
    surfaceInverse = Color(0xFF0D1217),
    outline = Color(0xFFE3E8EF),
    textPrimary = Color(0xFF0D1217),
    textSecondary = Color(0xFF5B6470),
    textTertiary = Color(0xFF8A94A0),
    textInverse = Color(0xFFFFFFFF),
    primary = GeckoGreen,
    onPrimary = Color(0xFF0A1400),
    primarySoft = Color(0x1A4BCC00),
    success = Color(0xFF2F8F00),
    danger = Color(0xFFD93A2B),
    warning = Color(0xFFB06E00),
    info = Color(0xFF0B7FC4),
    scrim = Color(0x660D1217),
  )

val DarkTailrideColors =
  TailrideColors(
    isDark = true,
    background = Color(0xFF000000),
    surface = Color(0xFF16181C),
    surfaceAlt = Color(0xFF1D1F23),
    surfaceInverse = Color(0xFFE7E9EA),
    outline = Color(0xFF2F3336),
    textPrimary = Color(0xFFE7E9EA),
    textSecondary = Color(0xFFA0A6AD),
    textTertiary = Color(0xFF71767B),
    textInverse = Color(0xFF000000),
    primary = GeckoGreen,
    onPrimary = Color(0xFF0A1400),
    primarySoft = Color(0x264BCC00),
    success = Color(0xFF4BCC00),
    danger = Color(0xFFF4212E),
    warning = Color(0xFFFFD400),
    info = Color(0xFF1D9BF0),
    scrim = Color(0x99000000),
  )

val LocalTailrideColors = staticCompositionLocalOf { LightTailrideColors }

/**
 * Palette accessor for composables:
 *
 * ```
 * Text("Ride report", color = TailColors.textPrimary)
 * ```
 */
object TailColors {
  val isDark: Boolean
    @Composable @ReadOnlyComposable get() = LocalTailrideColors.current.isDark

  val background: Color
    @Composable @ReadOnlyComposable get() = LocalTailrideColors.current.background

  val surface: Color
    @Composable @ReadOnlyComposable get() = LocalTailrideColors.current.surface

  val surfaceAlt: Color
    @Composable @ReadOnlyComposable get() = LocalTailrideColors.current.surfaceAlt

  val surfaceInverse: Color
    @Composable @ReadOnlyComposable get() = LocalTailrideColors.current.surfaceInverse

  val outline: Color
    @Composable @ReadOnlyComposable get() = LocalTailrideColors.current.outline

  val textPrimary: Color
    @Composable @ReadOnlyComposable get() = LocalTailrideColors.current.textPrimary

  val textSecondary: Color
    @Composable @ReadOnlyComposable get() = LocalTailrideColors.current.textSecondary

  val textTertiary: Color
    @Composable @ReadOnlyComposable get() = LocalTailrideColors.current.textTertiary

  val textInverse: Color
    @Composable @ReadOnlyComposable get() = LocalTailrideColors.current.textInverse

  val primary: Color
    @Composable @ReadOnlyComposable get() = LocalTailrideColors.current.primary

  val onPrimary: Color
    @Composable @ReadOnlyComposable get() = LocalTailrideColors.current.onPrimary

  val primarySoft: Color
    @Composable @ReadOnlyComposable get() = LocalTailrideColors.current.primarySoft

  val success: Color
    @Composable @ReadOnlyComposable get() = LocalTailrideColors.current.success

  val danger: Color
    @Composable @ReadOnlyComposable get() = LocalTailrideColors.current.danger

  val warning: Color
    @Composable @ReadOnlyComposable get() = LocalTailrideColors.current.warning

  val info: Color
    @Composable @ReadOnlyComposable get() = LocalTailrideColors.current.info

  val scrim: Color
    @Composable @ReadOnlyComposable get() = LocalTailrideColors.current.scrim
}
