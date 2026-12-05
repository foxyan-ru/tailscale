package app.tailride.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import kotlin.math.abs

// Core
val GeckoGreen = Color(0xFF4BCC00)
val MoonNight = Color(0xFF0D1217)
val MoonLight = Color(0xFFFFFFFF)

// Secondary
val BrightGreen = Color(0xFFA6EF5F)
val ForestGreen = Color(0xFF19412D)

// Accents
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

// Dark neutrals only (Star Dust scale)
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

private val AssetAccentPalette = listOf(Sky, Purple, Pink, Lambo, Plum)

// Blend an accent with MoonNight at 12%, 24%, or 40% for chips, badges, and tracks.
internal fun Color.blendWithMoonNight(fraction: Float): Color =
  lerp(MoonNight, this, fraction.coerceIn(0f, 1f))

fun assetAccentForKey(assetKey: String): Color {
  var hash = 0x811c9dc5.toInt()
  for (ch in assetKey) {
    hash = hash xor ch.code
    hash *= 0x01000193
  }
  val idx = abs(hash) % AssetAccentPalette.size
  return AssetAccentPalette[idx]
}
