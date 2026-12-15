package app.tailride.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.tailride.core.Course
import app.tailride.core.LoadedCourse
import app.tailride.core.TailrideConstants
import app.tailride.core.TimeRange
import app.tailride.core.WalletState
import app.tailride.core.signedPercentLabel
import app.tailride.data.CourseLoadResult
import app.tailride.ui.components.AssetLogoAvatar
import app.tailride.ui.components.AttributionFooter
import app.tailride.ui.components.CourseErrorCard
import app.tailride.ui.components.CourseTerrainPreview
import app.tailride.ui.components.RiskChip
import app.tailride.ui.components.SampleSnapshotBanner
import app.tailride.ui.components.TrailheadButton
import app.tailride.ui.components.TrailheadFieldNote
import app.tailride.ui.components.TrailheadPageHeader
import app.tailride.ui.components.TrailheadRouteChips
import app.tailride.ui.components.TrailheadToggle
import app.tailride.ui.sound.LocalTrailheadSound
import app.tailride.ui.sound.TrailheadSound
import app.tailride.ui.theme.TailColors
import app.tailride.ui.theme.TrailheadElevation
import app.tailride.ui.theme.TrailheadRadii
import app.tailride.ui.theme.TrailheadSpacing
import app.tailride.ui.theme.TrailheadType
import app.tailride.ui.theme.assetAccentForKey
import app.tailride.ui.theme.dashedRoundBorder
import app.tailride.ui.theme.hardOffsetShadow
import com.example.R
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GarageScreen(
  assetKey: String,
  initialRange: TimeRange = TimeRange.D30,
  isMystery: Boolean = false,
  dailyRangeLocked: Boolean = false,
  rookieAssist: Boolean,
  onRookieAssistChanged: (Boolean) -> Unit,
  walletState: WalletState,
  hasGoldenRiderUnlocked: Boolean,
  loadCourse: suspend (String, TimeRange, Boolean) -> CourseLoadResult,
  onBack: () -> Unit,
  onWalletClick: () -> Unit,
  onStartRide: (String, TimeRange, Boolean, Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedRange by remember(assetKey, initialRange) { mutableStateOf(initialRange) }
  var retryNonce by remember { mutableIntStateOf(0) }
  var loadState by remember { mutableStateOf<CourseLoadResult?>(null) }
  var isLoading by remember { mutableStateOf(true) }

  LaunchedEffect(assetKey, selectedRange, isMystery, retryNonce) {
    isLoading = true
    loadState = loadCourse(assetKey, selectedRange, isMystery)
    isLoading = false
  }

  val tokens = TailColors.tokens
  val sound = LocalTrailheadSound.current
  val isSeekerHolder = (walletState as? WalletState.Connected)?.isSeekerHolder == true
  val accent = if (isMystery) tokens.sky else assetAccentForKey(assetKey)
  val loaded = (loadState as? CourseLoadResult.Success)?.loaded
  val hideIdentity = isMystery || loaded?.isMystery == true

  Column(
    modifier = modifier.fillMaxSize().background(tokens.page),
  ) {
    TrailheadPageHeader(
      title = "Base camp",
      sub = "Pack your ride",
      onBack = onBack,
      walletState = walletState,
      onWalletClick = onWalletClick,
      modifier = Modifier.padding(horizontal = 16.dp).padding(top = 12.dp),
    )

    Column(
      modifier =
        Modifier
          .weight(1f)
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp)
          .padding(top = 13.dp),
      verticalArrangement = Arrangement.spacedBy(13.dp),
    ) {
      when (val result = loadState) {
        null -> {
          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .height(200.dp)
                .clip(RoundedCornerShape(TrailheadRadii.card))
                .background(tokens.surf)
                .border(2.dp, tokens.lineStrong, RoundedCornerShape(TrailheadRadii.card)),
            contentAlignment = Alignment.Center,
          ) {
            CircularProgressIndicator(color = tokens.forest)
          }
        }
        is CourseLoadResult.Empty,
        is CourseLoadResult.Offline,
        is CourseLoadResult.RateLimited,
        is CourseLoadResult.ServerError -> {
          CourseErrorCard(
            result = result,
            onRetry = {
              loadState = null
              retryNonce++
            },
          )
        }
        is CourseLoadResult.Success -> {
          val course = result.loaded.course
          if (result.loaded.isSavedSnapshot || result.loaded.isSampleSnapshot) {
            SampleSnapshotBanner(
              dateLabel = result.loaded.snapshotDateLabel,
              isSavedSnapshot = result.loaded.isSavedSnapshot,
            )
          }
          CampHero(
            loaded = result.loaded,
            course = course,
            hideIdentity = hideIdentity,
            hasGoldenRiderUnlocked = hasGoldenRiderUnlocked,
            isSeekerHolder = isSeekerHolder,
            accent = accent,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().testTag("garage_risk_chips"),
          ) {
            result.loaded.riskChips.forEach { chip -> RiskChip(data = chip) }
          }
        }
      }

      Column {
        Text(
          "Route length".uppercase(),
          style = TrailheadType.label,
          color = tokens.ink2,
          modifier = Modifier.padding(bottom = 6.dp),
        )
        TrailheadRouteChips(
          values = TimeRange.entries.map { it.label },
          selected = selectedRange.label,
          onSelected = { label ->
            TimeRange.entries.firstOrNull { it.label == label }?.let {
              sound?.play(TrailheadSound.BLIP)
              selectedRange = it
            }
          },
          enabled = !dailyRangeLocked,
          lockLabel =
            if (dailyRangeLocked) "Daily route locked. Practice another range from Home." else null,
        )
      }

      GarageAssistCard(
        rookieAssist = rookieAssist,
        onRookieAssistChanged = {
          sound?.play(TrailheadSound.BLIP)
          onRookieAssistChanged(it)
        },
      )

      GarageFieldTip()

      Spacer(modifier = Modifier.height(4.dp))
    }

    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .background(Brush.verticalGradient(listOf(Color.Transparent, tokens.page)))
          .padding(horizontal = 16.dp)
          .padding(top = 8.dp),
    ) {
      TrailheadButton(
        text = "⛰ Head out",
        onClick = {
          sound?.play(TrailheadSound.WHOOSH)
          onStartRide(assetKey, selectedRange, rookieAssist, hideIdentity)
        },
        enabled = loaded != null && !isLoading,
        testTag = "garage_start_ride_button",
      )
    }

    AttributionFooter(
      showGeckoTerminal = loaded?.onchainDataPresent == true,
      attributionText = loaded?.attributionText ?: TailrideConstants.DEFAULT_COINGECKO_ATTRIBUTION,
      onchainAttributionText =
        loaded?.onchainAttributionText ?: TailrideConstants.DEFAULT_GECKOTERMINAL_ATTRIBUTION,
      rightLabel = "No real money",
    )
  }
}

@Composable
private fun CampHero(
  loaded: LoadedCourse,
  course: Course,
  hideIdentity: Boolean,
  hasGoldenRiderUnlocked: Boolean,
  isSeekerHolder: Boolean,
  accent: Color,
) {
  val tokens = TailColors.tokens
  val shape = RoundedCornerShape(TrailheadRadii.card)
  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .hardOffsetShadow(
          color = tokens.shadow,
          cornerRadius = TrailheadRadii.card,
          offsetX = TrailheadElevation.cardX,
          offsetY = TrailheadElevation.cardY,
        )
        .clip(shape)
        .background(tokens.surf)
        .border(2.dp, tokens.lineStrong, shape)
        .padding(TrailheadSpacing.cardPadding)
        .testTag("garage_course_hero"),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      if (hideIdentity) {
        Box(
          modifier =
            Modifier
              .size(40.dp)
              .clip(RoundedCornerShape(13.dp))
              .background(accent.copy(alpha = 0.18f))
              .border(2.dp, tokens.lineStrong, RoundedCornerShape(13.dp)),
          contentAlignment = Alignment.Center,
        ) {
          Text("?", style = TrailheadType.campName, color = accent)
        }
      } else {
        AssetLogoAvatar(
          logoUrl = loaded.asset.logoUrl,
          symbol = loaded.asset.symbol,
          accent = accent,
          size = 40.dp,
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          if (hideIdentity) "Mystery track" else loaded.asset.name,
          style = TrailheadType.campName,
          color = tokens.ink,
          maxLines = 1,
          modifier = Modifier.testTag("garage_asset_name"),
        )
        Text(
          if (hideIdentity) "The reveal comes at the finish" else "${loaded.asset.symbol} is your trail",
          style = TrailheadType.campSub,
          color = tokens.ink2,
          maxLines = 1,
          modifier = Modifier.testTag("garage_asset_symbol"),
        )
      }
      if (hasGoldenRiderUnlocked) {
        Text(
          if (isSeekerHolder) "Seeker Genesis" else "Golden rider",
          style = TrailheadType.trailCardAction,
          color = tokens.clay,
        )
      }
    }

    Spacer(modifier = Modifier.height(9.dp))

    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .height(128.dp)
          .clip(RoundedCornerShape(TrailheadRadii.map))
          .background(tokens.surf3)
          .dashedRoundBorder(
            color = tokens.dashSoft,
            width = 2.dp,
            cornerRadius = TrailheadRadii.map,
          ),
    ) {
      CourseTerrainPreview(
        x = course.x,
        y = course.y,
        hazards = course.hazards,
        checkpoints = course.checkpoints,
        showStartMarker = true,
        showGrain = true,
        accent = tokens.mapInk,
        modifier = Modifier.fillMaxSize().padding(top = 8.dp),
      )
      Text(
        "${course.hazards.size} hazards · ${course.checkpoints.size} camps",
        style = TrailheadType.handNote,
        color = tokens.handInk,
        modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
      )
    }

    Spacer(modifier = Modifier.height(10.dp))

    val stats = course.stats
    Row(
      modifier = Modifier.fillMaxWidth().testTag("garage_stats_strip"),
      horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
      TrailheadFieldNote(
        key = "Return",
        value = signedPercentLabel(stats.returnPct),
        sub = "over range",
        background = tokens.sticky1,
        valueColor = if (stats.returnPct >= 0) tokens.moss else tokens.clay,
        modifier = Modifier.weight(1f),
      )
      TrailheadFieldNote(
        key = "Worst dip",
        value = if (stats.maxDrawdownPct == 0.0) "0%" else "-${stats.maxDrawdownPct.roundToInt()}%",
        sub = "from peak",
        background = tokens.sticky3,
        rotation = 0.6f,
        valueColor = tokens.clay,
        modifier = Modifier.weight(1f),
      )
      TrailheadFieldNote(
        key = "Best move",
        value = signedPercentLabel(stats.bestBinMovePct),
        sub = "one stretch",
        background = tokens.sticky2,
        rotation = -0.7f,
        valueColor = tokens.moss,
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@Composable
private fun GarageAssistCard(
  rookieAssist: Boolean,
  onRookieAssistChanged: (Boolean) -> Unit,
) {
  val tokens = TailColors.tokens
  val shape = RoundedCornerShape(TrailheadRadii.cardCompact)
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .hardOffsetShadow(tokens.shadow, TrailheadRadii.cardCompact, 2.dp, 3.dp)
        .clip(shape)
        .background(tokens.surf)
        .border(2.dp, tokens.lineStrong, shape)
        .padding(horizontal = 12.dp, vertical = 11.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
      Text(
        text = stringResource(R.string.garage_rookie_assist),
        style = TrailheadType.toggleTitle,
        color = tokens.ink,
      )
      Text(
        text = stringResource(R.string.garage_rookie_assist_desc),
        style = TrailheadType.toggleSub,
        color = tokens.ink2,
      )
    }
    TrailheadToggle(
      checked = rookieAssist,
      onCheckedChange = onRookieAssistChanged,
      label = "Training wheels",
      modifier = Modifier.testTag("rookie_assist_switch"),
    )
  }
}

@Composable
private fun GarageFieldTip() {
  val tokens = TailColors.tokens
  val shape = RoundedCornerShape(TrailheadRadii.cardCompact)
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(shape)
        .background(tokens.surf)
        .border(2.dp, tokens.lineStrong, shape)
        .padding(horizontal = 12.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(9.dp),
  ) {
    Box(
      modifier =
        Modifier
          .size(30.dp)
          .clip(CircleShape)
          .background(tokens.sun)
          .border(1.5.dp, tokens.lineStrong, CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      Text("!", style = TrailheadType.button, color = tokens.ink)
    }
    Text(
      text =
        buildAnnotatedString {
          withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Field tip.") }
          append(" Hold anywhere to dive, release to float over the gap.")
        },
      style = TrailheadType.fieldTip,
      color = tokens.ink,
    )
  }
}
