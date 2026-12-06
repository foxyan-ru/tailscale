package app.tailride.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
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
import app.tailride.ui.components.CourseErrorCard
import app.tailride.ui.components.RiskChip
import app.tailride.ui.components.SampleSnapshotBanner
import app.tailride.ui.components.TailrideButton
import app.tailride.ui.theme.Amber
import app.tailride.ui.theme.BrightGreen
import app.tailride.ui.theme.GeckoGreen
import app.tailride.ui.theme.Lambo
import app.tailride.ui.theme.MoonLight
import app.tailride.ui.theme.MoonNight
import app.tailride.ui.theme.Pink
import app.tailride.ui.theme.StarDust3
import app.tailride.ui.theme.StarDust7
import app.tailride.ui.theme.StarDust8
import app.tailride.ui.theme.StarDust9
import app.tailride.ui.theme.Tongue
import app.tailride.ui.theme.assetAccentForKey
import app.tailride.ui.theme.blendWithMoonNight
import app.tailride.ui.theme.tabular
import com.example.R
import java.util.Locale
import kotlin.math.max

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
    modifier = modifier.fillMaxSize().background(MoonNight),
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
          tint = MoonLight,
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

          // Asset header with accent glow (hides name/symbol/logo for Daily Mystery)
          Surface(
            shape = RoundedCornerShape(24.dp),
            color = accent.blendWithMoonNight(0.12f),
            border = BorderStroke(1.dp, accent.blendWithMoonNight(0.40f)),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(16.dp),
              modifier = Modifier.padding(16.dp),
            ) {
              if (hideIdentity) {
                RiderEmblem(
                  bodyColor = if (hasGoldenRiderUnlocked) Lambo else accent,
                  sledColor = if (hasGoldenRiderUnlocked) Amber else StarDust3,
                  modifier = Modifier.size(56.dp),
                )
              } else {
                AssetLogoAvatar(
                  logoUrl = loaded.asset.logoUrl,
                  symbol = loaded.asset.symbol,
                  accent = if (isSeekerHolder) Lambo else accent,
                  size = 56.dp,
                )
              }
              Column(modifier = Modifier.weight(1f)) {
                Surface(
                  shape = CircleShape,
                  color = StarDust9,
                  border = BorderStroke(1.dp, StarDust7),
                ) {
                  Text(
                    text = if (hideIdentity) "Mystery track" else loaded.asset.kind.displayLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = StarDust3,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                  )
                }
                if (hasGoldenRiderUnlocked) {
                  Text(
                    text = if (isSeekerHolder) "Seeker Genesis" else "Golden rider unlocked",
                    style = MaterialTheme.typography.labelSmall,
                    color = Lambo,
                    modifier = Modifier.padding(top = 5.dp),
                  )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                  text = if (hideIdentity) "Hidden asset" else loaded.asset.name,
                  style = MaterialTheme.typography.headlineMedium,
                  color = MoonLight,
                  modifier = Modifier.testTag("garage_asset_name"),
                )
                Text(
                  text =
                    if (hideIdentity) {
                      "Revealed on your Ride Report"
                    } else {
                      loaded.asset.symbol
                    },
                  style = MaterialTheme.typography.titleSmall,
                  color = StarDust3,
                  modifier = Modifier.testTag("garage_asset_symbol"),
                )
              }
            }
          }

          // Sparkline preview drawn with Canvas directly from Course (x, y, hazards)
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = StarDust9,
            border = BorderStroke(1.dp, StarDust7),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier.fillMaxWidth().testTag("garage_sparkline_card"),
          ) {
            Column(modifier = Modifier.padding(16.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = stringResource(R.string.garage_preview_label),
                  style = MaterialTheme.typography.labelMedium,
                  color = StarDust3,
                )
                val changeFormatted =
                  String.format(
                    Locale.US,
                    "%+.1f%%",
                    course.stats.returnPct,
                  )
                Text(
                  text = changeFormatted,
                  style = MaterialTheme.typography.titleMedium.tabular,
                  color = if (course.stats.returnPct >= 0.0) BrightGreen else Tongue,
                )
              }

              Spacer(modifier = Modifier.height(12.dp))

              CourseSparklineCanvas(
                course = course,
                modifier =
                  Modifier.fillMaxWidth().height(140.dp).testTag("garage_sparkline_canvas"),
              )

              Spacer(modifier = Modifier.height(12.dp))

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = "Start ${formatCompactPrice(course.stats.startPrice)}",
                  style = MaterialTheme.typography.bodySmall.tabular,
                  color = StarDust3,
                )
                Text(
                  text = "End ${formatCompactPrice(course.stats.endPrice)}",
                  style = MaterialTheme.typography.bodySmall.tabular,
                  color = MoonLight,
                )
              }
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
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = stringResource(R.string.garage_range_label),
              style = MaterialTheme.typography.labelMedium,
              color = StarDust3,
            )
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
                      .background(if (selected) GeckoGreen else StarDust9)
                      .border(
                        width = 1.dp,
                        color = if (selected) GeckoGreen else StarDust7,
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
                    color = if (selected) MoonNight else MoonLight,
                  )
                }
              }
            }
          }

          // Rookie assist toggle (persisted in DataStore)
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = StarDust9,
            border = BorderStroke(1.dp, StarDust7),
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
                  color = MoonLight,
                )
                Text(
                  text = stringResource(R.string.garage_rookie_assist_desc),
                  style = MaterialTheme.typography.bodySmall,
                  color = StarDust3,
                )
              }
              Switch(
                checked = rookieAssist,
                onCheckedChange = onRookieAssistChanged,
                colors =
                  SwitchDefaults.colors(
                    checkedThumbColor = MoonNight,
                    checkedTrackColor = GeckoGreen,
                    uncheckedThumbColor = StarDust3,
                    uncheckedTrackColor = StarDust8,
                    uncheckedBorderColor = StarDust7,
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

@Composable
private fun CourseSparklineCanvas(
  course: Course,
  modifier: Modifier = Modifier,
) {
  val xs = course.x
  val ys = course.y
  val hazards = course.hazards

  Canvas(modifier = modifier) {
    if (xs.size < 2 || ys.size < 2) return@Canvas
    val padX = 8.dp.toPx()
    val padY = 12.dp.toPx()
    val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
    val usableH = (size.height - padY * 2f).coerceAtLeast(1f)

    val maxX = max(1f, xs.last())
    var minY = Float.POSITIVE_INFINITY
    var maxY = Float.NEGATIVE_INFINITY
    for (v in ys) {
      if (v < minY) minY = v
      if (v > maxY) maxY = v
    }
    val spanY = max(1f, maxY - minY)

    fun mapPoint(i: Int): Offset {
      val nx = (xs[i] / maxX).coerceIn(0f, 1f)
      val ny = ((ys[i] - minY) / spanY).coerceIn(0f, 1f)
      return Offset(padX + nx * usableW, padY + (1f - ny) * usableH)
    }

    drawLine(
      color = StarDust7,
      start = Offset(padX, size.height - padY),
      end = Offset(size.width - padX, size.height - padY),
      strokeWidth = 1.dp.toPx(),
    )

    for (i in 1 until xs.size) {
      val start = mapPoint(i - 1)
      val end = mapPoint(i)
      val rising = ys[i] >= ys[i - 1]
      val segmentColor = if (rising) BrightGreen else Tongue

      drawLine(
        color = segmentColor,
        start = start,
        end = end,
        strokeWidth = 3.dp.toPx(),
        cap = StrokeCap.Round,
      )

      if (i % 4 == 0) {
        val tickDir = if (rising) -4.dp.toPx() else 4.dp.toPx()
        drawLine(
          color = segmentColor,
          start = end,
          end = Offset(end.x, end.y + tickDir),
          strokeWidth = 1.5.dp.toPx(),
          cap = StrokeCap.Round,
        )
      }
    }

    for (hazard in hazards) {
      val idx = hazard.binIndex.coerceIn(0, xs.lastIndex)
      val pos = mapPoint(idx)
      val markerColor =
        when (hazard.type) {
          HazardType.CLIFF -> Tongue
          HazardType.PUMP -> Lambo
          HazardType.CHASM,
          HazardType.END_OF_LINE -> Pink
          HazardType.BOOST,
          HazardType.MUD -> continue
        }
      drawCircle(
        color = MoonNight,
        radius = 5.dp.toPx(),
        center = pos,
      )
      drawCircle(
        color = markerColor,
        radius = 3.5.dp.toPx(),
        center = pos,
      )
    }
  }
}

private fun formatCompactPrice(price: Double): String =
  when {
    price >= 1000.0 -> String.format(Locale.US, "$%,.0f", price)
    price >= 1.0 -> String.format(Locale.US, "$%.2f", price)
    else -> String.format(Locale.US, "$%.4f", price)
  }
