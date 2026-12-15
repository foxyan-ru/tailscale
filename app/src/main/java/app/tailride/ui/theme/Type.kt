@file:OptIn(ExperimentalTextApi::class)

package app.tailride.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.R

val InterFontFamily =
  FontFamily(
    Font(
      resId = R.font.inter,
      weight = FontWeight.Normal,
      variationSettings = FontVariation.Settings(FontVariation.weight(400)),
    ),
    Font(
      resId = R.font.inter,
      weight = FontWeight.SemiBold,
      variationSettings = FontVariation.Settings(FontVariation.weight(600)),
    ),
    Font(
      resId = R.font.inter,
      weight = FontWeight.Bold,
      variationSettings = FontVariation.Settings(FontVariation.weight(700)),
    ),
  )

val SpaceGroteskFontFamily =
  FontFamily(
    Font(resId = R.font.space_grotesk, weight = FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(resId = R.font.space_grotesk, weight = FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(resId = R.font.space_grotesk, weight = FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(resId = R.font.space_grotesk, weight = FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
  )

/** Trailhead display face. Variable font: opsz, wdth and wght axes. */
val BricolageFontFamily =
  FontFamily(
    Font(R.font.bricolage_grotesque, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.bricolage_grotesque, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.bricolage_grotesque, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.bricolage_grotesque, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
    Font(R.font.bricolage_grotesque, FontWeight.ExtraBold, variationSettings = FontVariation.Settings(FontVariation.weight(800))),
  )

/** Trailhead hand-annotation face. Never use it for body copy. */
val CaveatFontFamily =
  FontFamily(
    Font(R.font.caveat, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.caveat, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.caveat, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.caveat, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
  )

val JetBrainsMonoFontFamily =
  FontFamily(
    Font(
      resId = R.font.jetbrains_mono,
      weight = FontWeight.Normal,
      variationSettings = FontVariation.Settings(FontVariation.weight(400)),
    ),
    Font(
      resId = R.font.jetbrains_mono,
      weight = FontWeight.SemiBold,
      variationSettings = FontVariation.Settings(FontVariation.weight(600)),
    ),
  )

val TextStyle.tabular: TextStyle
  get() = copy(fontFeatureSettings = "tnum")

val TailrideTypography =
  Typography(
    // Display: weight 700, 120% line height, -0.01em tracking
    displayLarge =
      TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = (36f * 1.2f).sp,
        letterSpacing = (-0.01).em,
      ),
    displayMedium =
      TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = (30f * 1.2f).sp,
        letterSpacing = (-0.01).em,
      ),
    displaySmall =
      TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = (26f * 1.2f).sp,
        letterSpacing = (-0.01).em,
      ),
    // Headlines: weight 700, 130% line height, -0.02em tracking
    headlineLarge =
      TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = (24f * 1.3f).sp,
        letterSpacing = (-0.02).em,
      ),
    headlineMedium =
      TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = (20f * 1.3f).sp,
        letterSpacing = (-0.02).em,
      ),
    headlineSmall =
      TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = (18f * 1.3f).sp,
        letterSpacing = (-0.02).em,
      ),
    // Subtitles: weight 600, 140% line height, -0.01em tracking
    titleLarge =
      TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = (18f * 1.4f).sp,
        letterSpacing = (-0.01).em,
      ),
    titleMedium =
      TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = (16f * 1.4f).sp,
        letterSpacing = (-0.01).em,
      ),
    titleSmall =
      TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = (14f * 1.4f).sp,
        letterSpacing = (-0.01).em,
      ),
    // Body: weight 400, 150% line height, 0 tracking
    bodyLarge =
      TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = (16f * 1.5f).sp,
        letterSpacing = 0.sp,
      ),
    bodyMedium =
      TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = (14f * 1.5f).sp,
        letterSpacing = 0.sp,
      ),
    bodySmall =
      TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = (12f * 1.5f).sp,
        letterSpacing = 0.sp,
      ),
    // Labels: weight 600, 0 tracking (never positive)
    labelLarge =
      TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = (15f * 1.3f).sp,
        letterSpacing = 0.sp,
      ),
    labelMedium =
      TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = (13f * 1.3f).sp,
        letterSpacing = 0.sp,
      ),
    labelSmall =
      TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = (11f * 1.3f).sp,
        letterSpacing = 0.sp,
      ),
  )

private fun trailStyle(
  family: FontFamily,
  sizeSp: Float,
  weight: FontWeight,
  spacingEm: Float = 0f,
  lineHeightFactor: Float = 1.4f,
): TextStyle =
  TextStyle(
    fontFamily = family,
    fontSize = sizeSp.sp,
    fontWeight = weight,
    letterSpacing = spacingEm.em,
    lineHeight = (sizeSp * lineHeightFactor).sp,
  )

/**
 * Trailhead type scale from design-tokens.json with the D5 floor applied:
 * essential labels are at least 10 sp, decorative micro-text at least 9 sp.
 */
object TrailheadType {
  val brand = trailStyle(BricolageFontFamily, 20f, FontWeight.ExtraBold, -0.02f, 1.05f)
  val brandSub = trailStyle(InterFontFamily, 10f, FontWeight.SemiBold, 0.14f)
  val walletChip = trailStyle(InterFontFamily, 10f, FontWeight.SemiBold)
  val label = trailStyle(InterFontFamily, 10f, FontWeight.Bold, 0.16f)
  val ticketBadge = trailStyle(InterFontFamily, 10f, FontWeight.ExtraBold, 0.14f)
  val ticketHeadline = trailStyle(BricolageFontFamily, 29f, FontWeight.ExtraBold, -0.03f, 1f)
  val ticketSub = trailStyle(InterFontFamily, 11f, FontWeight.Medium)
  val streakValue = trailStyle(CaveatFontFamily, 16f, FontWeight.SemiBold, 0f, 1f)
  val streakLabel = trailStyle(InterFontFamily, 9f, FontWeight.Bold, 0.1f)
  val revealStamp = trailStyle(InterFontFamily, 9f, FontWeight.ExtraBold, 0.14f, 1.2f)
  val search = trailStyle(InterFontFamily, 12f, FontWeight.Medium)
  val handNote = trailStyle(CaveatFontFamily, 17f, FontWeight.SemiBold, 0f, 1.1f)
  val trailCardTitle = trailStyle(BricolageFontFamily, 13f, FontWeight.Bold, 0f, 1.2f)
  val trailCardMeta = trailStyle(InterFontFamily, 10f, FontWeight.SemiBold, 0.05f)
  val trailCardAction = trailStyle(InterFontFamily, 10f, FontWeight.Bold)
  val dockLabel = trailStyle(InterFontFamily, 10f, FontWeight.SemiBold, 0.06f, 1.2f)
  val attribution = trailStyle(InterFontFamily, 10f, FontWeight.SemiBold, 0.06f)
  val pageTitle = trailStyle(BricolageFontFamily, 19f, FontWeight.ExtraBold, 0f, 1.1f)
  val pageSub = trailStyle(InterFontFamily, 10f, FontWeight.SemiBold, 0.14f)
  val campName = trailStyle(BricolageFontFamily, 15f, FontWeight.Bold, 0f, 1.2f)
  val campSub = trailStyle(InterFontFamily, 10f, FontWeight.SemiBold, 0.08f)
  val avatarLabel = trailStyle(BricolageFontFamily, 14f, FontWeight.ExtraBold, 0f, 1f)
  val fieldNoteKey = trailStyle(InterFontFamily, 10f, FontWeight.Bold, 0.1f)
  val fieldNoteValue = trailStyle(BricolageFontFamily, 15f, FontWeight.ExtraBold, 0f, 1.2f)
  val routeChip = trailStyle(InterFontFamily, 10f, FontWeight.Bold, 0f, 1.2f)
  val toggleTitle = trailStyle(BricolageFontFamily, 13f, FontWeight.Bold, 0f, 1.2f)
  val toggleSub = trailStyle(InterFontFamily, 10f, FontWeight.Normal)
  val button = trailStyle(InterFontFamily, 12f, FontWeight.Bold, 0.02f, 1.2f)
  val fieldTip = trailStyle(InterFontFamily, 11f, FontWeight.Normal, 0f, 1.5f)
  val rideSign = trailStyle(InterFontFamily, 10f, FontWeight.Bold, 0.08f, 1.3f)
  val woodSign = trailStyle(CaveatFontFamily, 18f, FontWeight.Normal, 0f, 1.1f)
  val scoreValue = trailStyle(BricolageFontFamily, 14f, FontWeight.ExtraBold, 0f, 1f)
  val scoreMeta = trailStyle(InterFontFamily, 9f, FontWeight.Bold, 0.08f, 1.3f)
  val speedValue = trailStyle(BricolageFontFamily, 34f, FontWeight.ExtraBold, 0f, 0.9f)
  val speedLabel = trailStyle(InterFontFamily, 10f, FontWeight.Bold, 0.12f, 1.3f)
  val rideSide = trailStyle(InterFontFamily, 10f, FontWeight.Bold, 0f, 1.7f)
  val rideHint = trailStyle(CaveatFontFamily, 17f, FontWeight.SemiBold, 0f, 1.2f)
  val rideFooter = trailStyle(InterFontFamily, 10f, FontWeight.SemiBold, 0.08f, 1.3f)
  val rideToastTitle = trailStyle(BricolageFontFamily, 16f, FontWeight.ExtraBold, 0f, 1.15f)
  val rideToastSub = trailStyle(InterFontFamily, 10f, FontWeight.Bold, 0.12f, 1.3f)
  val toastButton = trailStyle(InterFontFamily, 10f, FontWeight.ExtraBold, 0.1f, 1.2f)
  val postcardKicker = trailStyle(InterFontFamily, 10f, FontWeight.Bold, 0.16f)
  val postcardHeadline = trailStyle(BricolageFontFamily, 27f, FontWeight.ExtraBold, -0.03f, 1.02f)
  val postcardMessage = trailStyle(CaveatFontFamily, 18f, FontWeight.SemiBold, 0f, 1.15f)
  val postcardSignature = trailStyle(CaveatFontFamily, 17f, FontWeight.SemiBold, 0f, 1.15f)
  val postcardStampNumber = trailStyle(BricolageFontFamily, 20f, FontWeight.ExtraBold, 0f, 1f)
  val postcardStampLabel = trailStyle(InterFontFamily, 9f, FontWeight.Bold, 0.12f, 1.3f)
  val figureCaption = trailStyle(InterFontFamily, 10f, FontWeight.Medium, 0f, 1.5f)
  val stickyKey = trailStyle(InterFontFamily, 10f, FontWeight.Bold, 0.1f)
  val stickyValue = trailStyle(BricolageFontFamily, 18f, FontWeight.ExtraBold, 0f, 1.2f)
  val stickySub = trailStyle(InterFontFamily, 9f, FontWeight.Normal)
  val verdictStamp = trailStyle(InterFontFamily, 9f, FontWeight.ExtraBold, 0.1f, 1.2f)
  val leaderboardRank = trailStyle(BricolageFontFamily, 11f, FontWeight.ExtraBold, 0f, 1.2f)
  val leaderboardAddress = trailStyle(InterFontFamily, 10f, FontWeight.SemiBold)
  val leaderboardPoints = trailStyle(InterFontFamily, 10f, FontWeight.Bold)
  val pocketChip = trailStyle(InterFontFamily, 10f, FontWeight.Bold)
  val passportTitle = trailStyle(BricolageFontFamily, 15f, FontWeight.Bold, 0.04f, 1.2f)
  val passportSub = trailStyle(InterFontFamily, 9f, FontWeight.Normal, 0.18f)
  val stampTitle = trailStyle(BricolageFontFamily, 11f, FontWeight.ExtraBold, 0f, 1.2f)
  val stampStatus = trailStyle(InterFontFamily, 9f, FontWeight.SemiBold, 0.08f)
  val stampPercent = trailStyle(BricolageFontFamily, 16f, FontWeight.ExtraBold, 0f, 1.2f)
  val stampDate = trailStyle(InterFontFamily, 9f, FontWeight.Normal)
  val sealedBadge = trailStyle(InterFontFamily, 9f, FontWeight.ExtraBold, 0.08f, 1.2f)
  val summaryValue = trailStyle(BricolageFontFamily, 18f, FontWeight.ExtraBold, 0f, 1.2f)
  val summaryKey = trailStyle(InterFontFamily, 10f, FontWeight.Bold, 0.1f)
  val tokenName = trailStyle(BricolageFontFamily, 11f, FontWeight.Bold, 0f, 1.2f)
  val tokenMeta = trailStyle(InterFontFamily, 9f, FontWeight.SemiBold)
  val tokenPnl = trailStyle(InterFontFamily, 10f, FontWeight.ExtraBold, 0f, 1.2f)
  val guideHeadline = trailStyle(BricolageFontFamily, 24f, FontWeight.ExtraBold, -0.02f, 1.15f)
  val guideTagline = trailStyle(CaveatFontFamily, 18f, FontWeight.Normal, 0f, 1.15f)
  val guideRowTitle = trailStyle(BricolageFontFamily, 13f, FontWeight.Bold, 0f, 1.2f)
  val guideRowSub = trailStyle(InterFontFamily, 10f, FontWeight.Normal)
  val guideRowAction = trailStyle(InterFontFamily, 10f, FontWeight.Bold, 0f, 1.2f)
  val appearanceChip = trailStyle(InterFontFamily, 10f, FontWeight.Bold, 0f, 1.2f)
  val compassNorth = trailStyle(InterFontFamily, 9f, FontWeight.ExtraBold, 0f, 1f)
  val finePrint = trailStyle(InterFontFamily, 10f, FontWeight.Normal, 0f, 1.6f)
}
