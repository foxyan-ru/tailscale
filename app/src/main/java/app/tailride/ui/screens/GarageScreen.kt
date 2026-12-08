package app.tailride.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.tailride.core.Course
import app.tailride.core.HazardType
import app.tailride.core.LoadedCourse
import app.tailride.core.TailrideConstants
import app.tailride.core.TimeRange
import app.tailride.core.WalletState
import app.tailride.data.CourseLoadResult
import app.tailride.ui.components.AssetLogoAvatar
import app.tailride.ui.components.AttributionFooter
import app.tailride.ui.components.ConnectWalletChip
import app.tailride.ui.components.CourseTerrainPreview
import app.tailride.ui.components.CourseErrorCard
import app.tailride.ui.components.RiskChip
import app.tailride.ui.components.SampleSnapshotBanner
import app.tailride.ui.components.StatStripCell
import app.tailride.ui.components.StatStripDivider
import app.tailride.ui.components.TailrideButton
import app.tailride.ui.theme.Amber
import app.tailride.ui.theme.TailColors
import app.tailride.ui.theme.GeckoGreen
import app.tailride.ui.theme.Lambo
import app.tailride.ui.theme.Sky
import app.tailride.ui.theme.Tongue
import app.tailride.ui.theme.assetAccentForKey
import app.tailride.ui.theme.tabular
import app.tailride.core.signedPercentLabel
import com.example.R
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GarageScreen(
  assetKey: String,
  initialRange: TimeRange = TimeRange.D30,
  isMystery: Boolean = false,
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

  val isSeekerHolder = (walletState as? WalletState.Connected)?.isSeekerHolder == true
  val accent = if (isMystery) app.tailride.ui.theme.Sky else assetAccentForKey(assetKey)

  Column(
    modifier = modifier.fillMaxSize().background(TailColors.background),
  ) {
    // Top bar
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = onBack,
        modifier = Modifier.size(48.dp).testTag("garage_back_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
          contentDescription = "Back",
          tint = TailColors.textPrimary,
        )
      }
      Column(modifier = Modifier.weight(1f).padding(horizontal = 8.dp)) {
        Text(
          text = "Garage",
          style = MaterialTheme.typography.titleMedium,
          color = TailColors.textPrimary,
        )
        Text(
          text = "Pick your track",
          style = MaterialTheme.typography.bodySmall,
          color = TailColors.textSecondary,
        )
      }
      ConnectWalletChip(walletState = walletState, onClick = onWalletClick)
    }

    when (val result = loadState) {
      null -> {
        Box(
          modifier = Modifier.weight(1f).fillMaxWidth(),
          contentAlignment = Alignment.Center,
        ) {
          CircularProgressIndicator(color = GeckoGreen)
        }
      }
      is CourseLoadResult.Empty,
      is CourseLoadResult.Offline,
      is CourseLoadResult.RateLimited,
      is CourseLoadResult.ServerError -> {
        Box(
          modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp),
          contentAlignment = Alignment.Center,
        ) {
          CourseErrorCard(
            result = result,
            onRetry = {
              loadState = null
              retryNonce++
            },
          )
        }
        AttributionFooter(showGeckoTerminal = false)
      }
      is CourseLoadResult.Success -> {
        val loaded: LoadedCourse = result.loaded
        val course: Course = loaded.course
        val hideIdentity = isMystery || loaded.isMystery

        Column(
          modifier =
            Modifier
              .weight(1f)
              .fillMaxWidth()
              .verticalScroll(rememberScrollState())
              .padding(horizontal = 16.dp),
          verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          if (loaded.isSavedSnapshot || loaded.isSampleSnapshot) {
            SampleSnapshotBanner(
              dateLabel = loaded.snapshotDateLabel,
              isSavedSnapshot = loaded.isSavedSnapshot,
            )
          }

          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(252.dp)
              .clip(RoundedCornerShape(28.dp))
              .background(TailColors.surface)
              .testTag("garage_course_hero"),
          ) {
            CourseTerrainPreview(
              x = course.x,
              y = course.y,
              hazards = course.hazards,
              accent = accent,
              modifier = Modifier.fillMaxSize().padding(top = 36.dp, bottom = 8.dp),
            )
            Row(
              modifier = Modifier.align(Alignment.TopStart).fillMaxWidth().padding(16.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              if (hideIdentity) {
                Surface(shape = CircleShape, color = accent.copy(alpha = 0.18f)) {
                  Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                    Text("?", style = MaterialTheme.typography.titleLarge, color = accent)
                  }
                }
              } else {
                AssetLogoAvatar(
                  logoUrl = loaded.asset.logoUrl,
                  symbol = loaded.asset.symbol,
                  accent = accent,
                  size = 44.dp,
                )
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  if (hideIdentity) "Mystery track" else loaded.asset.name,
                  style = MaterialTheme.typography.displaySmall,
                  color = TailColors.textPrimary,
                  maxLines = 1,
                  modifier = Modifier.testTag("garage_asset_name"),
                )
                Text(
                  if (hideIdentity) "The reveal comes at the finish" else "${loaded.asset.symbol} is your course",
                  style = MaterialTheme.typography.bodySmall,
                  color = TailColors.textSecondary,
                  modifier = Modifier.testTag("garage_asset_symbol"),
                )
              }
              if (hasGoldenRiderUnlocked) {
                Text(
                  if (isSeekerHolder) "Genesis" else "Gold",
                  style = MaterialTheme.typography.labelSmall,
                  color = Lambo,
                )
              }
            }
            Column(
              modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth(0.76f).padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
              Text(
                courseHeadline(course.hazards),
                style = MaterialTheme.typography.titleMedium,
                color = TailColors.textPrimary,
              )
              Text(
                if (course.hazards.isEmpty()) "Clear road ahead" else "${course.hazards.size} things to watch for",
                style = MaterialTheme.typography.bodySmall,
                color = TailColors.textSecondary,
              )
            }
            RiderEmblem(
              bodyColor = if (hasGoldenRiderUnlocked) Lambo else accent,
              sledColor = if (hasGoldenRiderUnlocked) Amber else TailColors.textSecondary,
              modifier = Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 8.dp).size(88.dp),
            )
          }

          // Stats for the selected range
          val stats = course.stats
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = TailColors.surface,
            border = BorderStroke(1.dp, TailColors.outline),
            modifier = Modifier.fillMaxWidth().testTag("garage_stats_strip"),
          ) {
            Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
              StatStripCell(
                label = "Return",
                value = signedPercentLabel(stats.returnPct),
                supporting = "over range",
                valueColor = if (stats.returnPct >= 0) TailColors.success else Tongue,
                modifier = Modifier.weight(1f),
              )
              StatStripDivider()
              StatStripCell(
                label = "Drawdown",
                value = if (stats.maxDrawdownPct == 0.0) "0%" else "-${stats.maxDrawdownPct.roundToInt()}%",
                supporting = "worst dip",
                valueColor = if (stats.maxDrawdownPct == 0.0) TailColors.textPrimary else Tongue,
                modifier = Modifier.weight(1f),
              )
              StatStripDivider()
              StatStripCell(
                label = "Best day",
                value = signedPercentLabel(stats.bestBinMovePct),
                supporting = "single move",
                valueColor = if (stats.bestBinMovePct >= 0) TailColors.success else Tongue,
                modifier = Modifier.weight(1f),
              )
            }
          }

          // RiskChips derived from Course hazards & SecuritySummary
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().testTag("garage_risk_chips"),
          ) {
            loaded.riskChips.forEach { chip ->
              RiskChip(data = chip)
            }
          }

          // Range selector
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          ) {
              TimeRange.entries.forEach { range ->
                val selected = range == selectedRange
                Box(
                  modifier =
                    Modifier
                      .defaultMinSize(minWidth = 52.dp, minHeight = 48.dp)
                      .clip(CircleShape)
                      .background(if (selected) TailColors.textPrimary else TailColors.surface)
                      .border(
                        width = 1.dp,
                        color = if (selected) TailColors.textPrimary else TailColors.outline,
                        shape = CircleShape,
                      )
                      .clickable { selectedRange = range }
                      .padding(horizontal = 16.dp, vertical = 10.dp)
                      .testTag("range_chip_${range.code}"),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = range.label,
                    style =
                      MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                      ).tabular,
                    color = if (selected) TailColors.background else TailColors.textPrimary,
                  )
                }
              }
            }

          // Rookie assist toggle (persisted in DataStore)
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = TailColors.surface,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                  text = stringResource(R.string.garage_rookie_assist),
                  style = MaterialTheme.typography.titleSmall,
                  color = TailColors.textPrimary,
                )
                Text(
                  text = stringResource(R.string.garage_rookie_assist_desc),
                  style = MaterialTheme.typography.bodySmall,
                  color = TailColors.textSecondary,
                )
              }
              Switch(
                checked = rookieAssist,
                onCheckedChange = onRookieAssistChanged,
                colors =
                  SwitchDefaults.colors(
                    checkedThumbColor = TailColors.background,
                    checkedTrackColor = Sky,
                    uncheckedThumbColor = TailColors.textSecondary,
                    uncheckedTrackColor = TailColors.surfaceAlt,
                    uncheckedBorderColor = TailColors.outline,
                  ),
                modifier = Modifier.testTag("rookie_assist_switch"),
              )
            }
          }

          TailrideButton(
            text = stringResource(R.string.garage_start_ride),
            onClick = { onStartRide(assetKey, selectedRange, rookieAssist, hideIdentity) },
            enabled = !isLoading,
            testTag = "garage_start_ride_button",
          )

          Spacer(modifier = Modifier.height(4.dp))
        }

        AttributionFooter(
          showGeckoTerminal = loaded.onchainDataPresent,
          attributionText = loaded.attributionText,
          onchainAttributionText =
            loaded.onchainAttributionText ?: TailrideConstants.DEFAULT_GECKOTERMINAL_ATTRIBUTION,
        )
      }
    }
  }
}

private fun courseHeadline(hazards: List<app.tailride.core.Hazard>): String {
  val drops = hazards.count { it.type == HazardType.CLIFF || it.type == HazardType.CHASM || it.type == HazardType.END_OF_LINE }
  val boosts = hazards.count { it.type == HazardType.PUMP || it.type == HazardType.BOOST }
  return when {
    drops >= 3 -> "A few sharp drops. Keep your balance."
    drops == 2 -> "Two big drops are waiting on this track."
    drops == 1 && boosts > 0 -> "One big drop, with a boost to help you through."
    drops == 1 -> "One big drop to watch for."
    boosts > 0 -> "Mostly smooth ground, with a little lift."
    else -> "A steady course. Find your rhythm."
  }
}


private fun formatCompactPrice(price: Double): String =
  when {
    price >= 1000.0 -> String.format(Locale.US, "$%,.0f", price)
    price >= 1.0 -> String.format(Locale.US, "$%.2f", price)
    else -> String.format(Locale.US, "$%.4f", price)
  }
