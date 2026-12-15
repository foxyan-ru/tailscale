package app.tailride.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import app.tailride.core.RideVerdict

// Fixed game palette used by gameplay art and the share card.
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

// Dark neutral scale (legacy gameplay palette)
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

/**
 * Theme-independent Trailhead colours. The ride signage deliberately stays cream/ink in
 * both Day and Dusk, and the share card keeps the fixed game palette.
 */
object TrailheadInvariant {
  val actionInk = Color(0xFF1F3B2C)
  val nearBlack = Color(0xFF10241A)
  val cream = Color(0xFFFFF4EA)
  val paperWhite = Color(0xFFFFFAF0)
  val signSurface = Color(0xFFFDF4E2)
  val signInk = Color(0xFF1F3B2C)
  val signShadow = Color(0x591F3B2C)
  val woodShadow = Color(0x401F3B2C)
  val progressTrack = Color(0xFFE6D4B4)
  val progressTick = Color(0x801F3B2C)
  val scoreMuted = Color(0xFFB9CBB9)
  val star = Color(0xFFF3EAD6)
  val cloudDay = Color(0x8CFFFAF0)
  val cloudDayShadow = Color(0x73FFFAF0)
  val cloudDusk = Color(0x1FF3EAD6)
  val cloudDuskShadow = Color(0x14F3EAD6)
  val birdInk = Color(0xA61F3B2C)
  val rideFooterBg = Color(0xE61F3B2C)
  val rideFooterInk = Color(0xFFD7E3D4)
  val postcardStampWash = Color(0x0FC45A38)
  val toastShadow = Color(0x4D1F3B2C)
  val sunButtonInk = Color(0xFF1F3B2C)
  val clayButtonShadow = Color(0xFF7C3320)
  val duskForestButtonShadow = Color(0xFF5D6A52)
  val duskActiveInk = Color(0xFF16231B)
  val duskStampInk = Color(0xFF241410)
}

/**
 * The single theme palette. Every property is a Trailhead token from design-tokens.json;
 * the legacy Tailride names below are aliases kept so existing screens keep compiling while
 * they are migrated screen by screen.
 */
@Immutable
data class TailrideColors(
  val isDark: Boolean,
  // Page and surfaces
  val page: Color,
  val pageGlow1: Color,
  val pageGlow2: Color,
  val surf: Color,
  val surf2: Color,
  val surf3: Color,
  // Ink and lines
  val ink: Color,
  val ink2: Color,
  val line: Color,
  val lineStrong: Color,
  // Identity and accents
  val forest: Color,
  val forest2: Color,
  val sun: Color,
  val clay: Color,
  val moss: Color,
  val sky: Color,
  // Depth
  val shadow: Color,
  val shadow2: Color,
  val grain: Color,
  val dashSoft: Color,
  // Ticket
  val ticket1: Color,
  val ticket2: Color,
  val ticketHill: Color,
  // Map and annotations
  val mapInk: Color,
  val handInk: Color,
  val gridLine: Color,
  val trailLine: Color,
  val trailGlow: Color,
  // Dock
  val dock: Color,
  val dockInk: Color,
  val dockOn: Color,
  // Buttons and selection
  val btnDarkBg: Color,
  val btnDarkInk: Color,
  val btnClayInk: Color,
  val chipOnBg: Color,
  val chipOnInk: Color,
  // Sticky notes
  val sticky1: Color,
  val sticky2: Color,
  val sticky3: Color,
  val sticky4: Color,
  // Passport
  val passport: Color,
  val passportInk: Color,
  val passportLine: Color,
  val passportMut: Color,
  val passportDim: Color,
  // Ride scene
  val rideSky1: Color,
  val rideSky2: Color,
  val rideSky3: Color,
  val rideSky4: Color,
  val rideSun: Color,
  val rideSunGlow: Color,
  val hills: Color,
  val hillsBack: Color,
  val rideInk: Color,
) {
  // Legacy aliases used across the pre-Trailhead screens.
  val background: Color get() = page
  val surface: Color get() = surf
  val surfaceAlt: Color get() = surf2
  val surfaceInverse: Color get() = forest
  val outline: Color get() = lineStrong
  val textPrimary: Color get() = ink
  val textSecondary: Color get() = ink2
  val textTertiary: Color get() = ink2
  val textInverse: Color get() = TrailheadInvariant.cream
  val primary: Color get() = sun
  val onPrimary: Color get() = TrailheadInvariant.sunButtonInk
  val primarySoft: Color get() = sun.copy(alpha = 0.18f)
  val success: Color get() = moss
  val danger: Color get() = clay
  val warning: Color get() = clay
  val info: Color get() = sky
  val scrim: Color get() = shadow2
}

val LightTailrideColors =
  TailrideColors(
    isDark = false,
    page = Color(0xFFEFE4CF),
    pageGlow1 = Color(0xFFFFF9EC),
    pageGlow2 = Color(0x2EF2B84B),
    surf = Color(0xFFFFFAF0),
    surf2 = Color(0xFFF7EFDF),
    surf3 = Color(0xFFFBF4E4),
    ink = Color(0xFF24312A),
    ink2 = Color(0xFF6F7767),
    line = Color(0xFFD8C8AA),
    lineStrong = Color(0xFF1F3B2C),
    forest = Color(0xFF1F3B2C),
    forest2 = Color(0xFF2E5540),
    sun = Color(0xFFF2B84B),
    clay = Color(0xFFC45A38),
    moss = Color(0xFF7E8F5B),
    sky = Color(0xFF7FB7C9),
    shadow = Color(0x241F3B2C),
    shadow2 = Color(0x401F3B2C),
    grain = Color(0x1A1F3B2C),
    dashSoft = Color(0x591F3B2C),
    ticket1 = Color(0xFFFDF4E2),
    ticket2 = Color(0xFFF6E4C0),
    ticketHill = Color(0xFF2E5540),
    mapInk = Color(0xFF2E5540),
    handInk = Color(0xFF2E5540),
    gridLine = Color(0x291F3B2C),
    trailLine = Color(0xFFFFF4EA),
    trailGlow = Color(0x73FFF4EA),
    dock = Color(0xFF1F3B2C),
    dockInk = Color(0xFFB9CBB9),
    dockOn = Color(0xFFF2B84B),
    btnDarkBg = Color(0xFF1F3B2C),
    btnDarkInk = Color(0xFFFFFAF0),
    btnClayInk = Color(0xFFFFF4EA),
    chipOnBg = Color(0xFF1F3B2C),
    chipOnInk = Color(0xFFFFFAF0),
    sticky1 = Color(0xFFF9E9B8),
    sticky2 = Color(0xFFDCE8CF),
    sticky3 = Color(0xFFF6D9C8),
    sticky4 = Color(0xFFD9E6EA),
    passport = Color(0xFF2F4A38),
    passportInk = Color(0xFFF7EFDF),
    passportLine = Color(0x59F7EFDF),
    passportMut = Color(0xFFC4D4C2),
    passportDim = Color(0xFFA9BCA7),
    rideSky1 = Color(0xFFF8D9A0),
    rideSky2 = Color(0xFFF0B874),
    rideSky3 = Color(0xFFD98A5A),
    rideSky4 = Color(0xFF8A5A43),
    rideSun = Color(0xFFFFF1C9),
    rideSunGlow = Color(0xCCFFF1C9),
    hills = Color(0xFF1F3B2C),
    hillsBack = Color(0xFF4C6B4F),
    rideInk = Color(0xFFFFF4EA),
  )

val DarkTailrideColors =
  TailrideColors(
    isDark = true,
    page = Color(0xFF0F1913),
    pageGlow1 = Color(0xFF17251B),
    pageGlow2 = Color(0x14F2B84B),
    surf = Color(0xFF1B2A20),
    surf2 = Color(0xFF16231A),
    surf3 = Color(0xFF1F3024),
    ink = Color(0xFFF3EAD6),
    ink2 = Color(0xFF9FAE97),
    line = Color(0xFF35473A),
    lineStrong = Color(0xFFE9DCC0),
    forest = Color(0xFF0C1611),
    forest2 = Color(0xFF24382A),
    sun = Color(0xFFF2B84B),
    clay = Color(0xFFE0784F),
    moss = Color(0xFFA3B87C),
    sky = Color(0xFF8FC3D4),
    shadow = Color(0x66000000),
    shadow2 = Color(0x8C000000),
    grain = Color(0x1AE9DCC0),
    dashSoft = Color(0x47E9DCC0),
    ticket1 = Color(0xFF223227),
    ticket2 = Color(0xFF1A271F),
    ticketHill = Color(0xFF4C6B4F),
    mapInk = Color(0xFFA3B87C),
    handInk = Color(0xFFCFD9B4),
    gridLine = Color(0x24F3EAD6),
    trailLine = Color(0xFFF3EAD6),
    trailGlow = Color(0x59F3EAD6),
    dock = Color(0xFF0A130E),
    dockInk = Color(0xFF93A48F),
    dockOn = Color(0xFFF2B84B),
    btnDarkBg = Color(0xFFE9DCC0),
    btnDarkInk = Color(0xFF16231B),
    btnClayInk = Color(0xFF241410),
    chipOnBg = Color(0xFFE9DCC0),
    chipOnInk = Color(0xFF16231B),
    sticky1 = Color(0xFF3A3524),
    sticky2 = Color(0xFF2A3A2B),
    sticky3 = Color(0xFF3D2A24),
    sticky4 = Color(0xFF24343A),
    passport = Color(0xFF0C1611),
    passportInk = Color(0xFFF3EAD6),
    passportLine = Color(0x47F3EAD6),
    passportMut = Color(0xFFA9BCA7),
    passportDim = Color(0xFF7F927E),
    rideSky1 = Color(0xFF101C33),
    rideSky2 = Color(0xFF2A2547),
    rideSky3 = Color(0xFF5D3049),
    rideSky4 = Color(0xFF241626),
    rideSun = Color(0xFFF4ECD2),
    rideSunGlow = Color(0x80F4ECD2),
    hills = Color(0xFF0A1410),
    hillsBack = Color(0xFF1C2E26),
    rideInk = Color(0xFFF3EAD6),
  )

val LocalTailrideColors = staticCompositionLocalOf { LightTailrideColors }

/**
 * Palette accessor for composables:
 *
 * ```
 * Text("Ride report", color = TailColors.textPrimary)
 * Text("Base camp", color = TailColors.tokens.ink)
 * ```
 */
object TailColors {
  val tokens: TailrideColors
    @Composable @ReadOnlyComposable get() = LocalTailrideColors.current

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
