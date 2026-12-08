package app.tailride.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.tailride.core.PaperPosition
import app.tailride.core.RideResult
import app.tailride.core.outcomeHeadline
import app.tailride.core.pointCountLabel
import app.tailride.core.RideVerdict
import app.tailride.ui.components.AttributionFooter
import app.tailride.ui.components.CourseTerrainPreview
import app.tailride.ui.components.DailyRideBackdrop
import app.tailride.ui.components.TailrideButton
import app.tailride.ui.theme.TailColors.success
import app.tailride.ui.theme.TailColors
import app.tailride.ui.theme.Pink
import app.tailride.ui.theme.Sky
import app.tailride.ui.theme.Tongue
import app.tailride.ui.theme.Lambo
import app.tailride.ui.theme.assetAccentForKey
import app.tailride.ui.theme.verdictAccentFor
import app.tailride.ui.theme.TailColors.danger
import app.tailride.ui.theme.tabular
import com.example.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MyRidesScreen(
  rides: List<RideResult>,
  paperPositions: List<PaperPosition> = emptyList(),
  onRefreshPaperPositions: () -> Unit = {},
  onRideClick: (String) -> Unit,
  onBrowseHome: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedTab by remember { mutableStateOf(0) }
  var selectedAssetKey by remember { mutableStateOf("all") }
  var sealedOnly by remember { mutableStateOf(false) }
  var bestFirst by remember { mutableStateOf(false) }
  val uriHandler = LocalUriHandler.current

  androidx.compose.runtime.LaunchedEffect(selectedTab) {
    if (selectedTab == 1) onRefreshPaperPositions()
  }

  val assets = rides.distinctBy { it.asset.assetKey }.sortedBy { it.asset.name }
  val filteredRides =
    rides
      .filter { selectedAssetKey == "all" || it.asset.assetKey == selectedAssetKey }
      .filter { !sealedOnly || it.sealedSignature != null }
      .let { rows ->
        if (bestFirst) rows.sortedWith(compareByDescending<RideResult> { it.survivalPct }.thenByDescending { it.points })
        else rows.sortedByDescending { it.completedAtMs }
      }

  Column(
    modifier = modifier.fillMaxSize().background(TailColors.background).padding(horizontal = 16.dp),
  ) {
    Spacer(modifier = Modifier.height(16.dp))
    Text(
      text = stringResource(R.string.nav_my_rides),
      style = MaterialTheme.typography.headlineLarge,
      color = TailColors.textPrimary,
    )
    Spacer(modifier = Modifier.height(12.dp))
    TabRow(
      selectedTabIndex = selectedTab,
      containerColor = TailColors.background,
      contentColor = TailColors.textPrimary,
    ) {
      Tab(
        selected = selectedTab == 0,
        onClick = { selectedTab = 0 },
        text = { Text("Rides") },
        modifier = Modifier.testTag("my_rides_tab"),
      )
      Tab(
        selected = selectedTab == 1,
        onClick = { selectedTab = 1 },
        text = { Text("Paper positions") },
        modifier = Modifier.testTag("paper_positions_tab"),
      )
    }
    Spacer(modifier = Modifier.height(12.dp))

    if (selectedTab == 0) {
      if (rides.size >= 5) {
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FilterChip(
            selected = selectedAssetKey == "all",
            onClick = { selectedAssetKey = "all" },
            label = { Text("All assets") },
          )
          assets.forEach { asset ->
            FilterChip(
              selected = selectedAssetKey == asset.asset.assetKey,
              onClick = { selectedAssetKey = asset.asset.assetKey },
              label = { Text(asset.asset.symbol) },
            )
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilterChip(selected = sealedOnly, onClick = { sealedOnly = !sealedOnly }, label = { Text("Sealed only") })
          FilterChip(selected = bestFirst, onClick = { bestFirst = !bestFirst }, label = { Text(if (bestFirst) "Best first" else "Newest first") })
        }
      }

      if (filteredRides.isEmpty()) {
        Box(
          modifier = Modifier.weight(1f).fillMaxWidth(),
          contentAlignment = Alignment.Center,
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Box(
              modifier = Modifier.fillMaxWidth().height(188.dp).clip(RoundedCornerShape(28.dp)),
            ) {
              DailyRideBackdrop(accent = Sky, modifier = Modifier.fillMaxSize())
              RiderEmblem(
                bodyColor = Sky,
                sledColor = androidx.compose.ui.graphics.Color.White,
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 24.dp, bottom = 10.dp).size(116.dp),
              )
            }
            Text(
              text = if (rides.isEmpty()) "Your first ride is waiting" else "No rides found",
              style = MaterialTheme.typography.displaySmall,
              color = TailColors.textPrimary,
            )
            Text(
              text = if (rides.isEmpty()) "Pick a track on Home, find your line, and see how far you get."
                else "Clear your filters and take another look.",
              style = MaterialTheme.typography.bodyMedium,
              color = TailColors.textSecondary,
            )
            TailrideButton(
              text = "Find a track",
              onClick = onBrowseHome,
              testTag = "my_rides_browse_button",
            )
          }
        }
      } else {
        LazyColumn(
          modifier = Modifier.weight(1f).fillMaxWidth().testTag("my_rides_list"),
          verticalArrangement = Arrangement.spacedBy(12.dp),
          contentPadding = PaddingValues(bottom = 16.dp),
        ) {
          items(filteredRides, key = { it.rideId }) { ride ->
            SavedRideRow(
              ride = ride,
              onClick = { onRideClick(ride.rideId) },
            )
          }
        }
      }
    } else {
      if (paperPositions.isEmpty()) {
        Box(
          modifier = Modifier.weight(1f).fillMaxWidth(),
          contentAlignment = Alignment.Center,
        ) {
          Surface(
            shape = RoundedCornerShape(24.dp),
            color = TailColors.surface,
            border = BorderStroke(1.dp, TailColors.outline),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text("No paper positions yet", style = MaterialTheme.typography.titleLarge, color = TailColors.textPrimary)
              Text(
                "Open a ride report and make a Devnet paper buy to add your first simulated position.",
                style = MaterialTheme.typography.bodyMedium,
                color = TailColors.textSecondary,
              )
            }
          }
        }
      } else {
        LazyColumn(
          modifier = Modifier.weight(1f).fillMaxWidth().testTag("paper_positions_list"),
          verticalArrangement = Arrangement.spacedBy(12.dp),
          contentPadding = PaddingValues(bottom = 16.dp),
        ) {
          items(paperPositions, key = { it.positionId }) { position ->
            PaperPositionRow(
              position = position,
              onOpenExplorer = { position.explorerUrl?.let(uriHandler::openUri) },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun PaperPositionRow(
  position: PaperPosition,
  onOpenExplorer: () -> Unit,
) {
  val currentPrice = position.currentPriceUsd
  val pnl = position.unrealizedPnlUsd
  val pnlPct = position.unrealizedPnlPct
  val pnlColor =
    when {
      pnl == null -> TailColors.textSecondary
      pnl >= 0.0 -> TailColors.success
      else -> Tongue
    }

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = TailColors.surface,
    border = BorderStroke(1.dp, TailColors.outline),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(position.assetName, style = MaterialTheme.typography.titleMedium, color = TailColors.textPrimary)
          Text(
            text = "${position.assetSymbol} paper buy for $" + position.usdAmount.toInt(),
            style = MaterialTheme.typography.bodySmall,
            color = TailColors.textSecondary,
          )
        }
        Surface(
          shape = CircleShape,
          color = Sky.copy(alpha = 0.14f),
          border = BorderStroke(1.dp, Sky),
        ) {
          Text(
            "Devnet",
            style = MaterialTheme.typography.labelSmall,
            color = Sky,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
          )
        }
      }

      ValueLine(
        "Entry price",
        "$${String.format(Locale.US, "%.8f", position.entryPriceUsd)}",
      )
      ValueLine(
        "Current price",
        currentPrice?.let { "$${String.format(Locale.US, "%.8f", it)}" } ?: "Live price unavailable",
      )
      ValueLine(
        "Quantity",
        String.format(Locale.US, "%.8f %s", position.quantity, position.assetSymbol),
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text("Unrealized PnL", style = MaterialTheme.typography.bodySmall, color = TailColors.textSecondary)
        Column(horizontalAlignment = Alignment.End) {
          Text(
            pnl?.let { String.format(Locale.US, "%s$%.2f", if (it >= 0) "+" else "-", kotlin.math.abs(it)) } ?: "—",
            style = MaterialTheme.typography.labelLarge.tabular,
            color = pnlColor,
          )
          Text(
            pnlPct?.let { String.format(Locale.US, "%+.2f%%", it) } ?: "—",
            style = MaterialTheme.typography.bodySmall.tabular,
            color = pnlColor,
          )
        }
      }
      if (position.explorerUrl != null) {
        TextButton(onClick = onOpenExplorer) {
          Text("View Devnet transaction")
        }
      } else {
        Text("Saved locally", style = MaterialTheme.typography.labelSmall, color = TailColors.textSecondary)
      }
    }
  }
}

@Composable
private fun ValueLine(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(label, style = MaterialTheme.typography.bodySmall, color = TailColors.textSecondary)
    Text(value, style = MaterialTheme.typography.bodySmall.tabular, color = TailColors.textPrimary)
  }
}

@Composable
private fun SavedRideRow(
  ride: RideResult,
  onClick: () -> Unit,
) {
  val dateLabel = remember(ride.completedAtMs) {
    SimpleDateFormat("MMM d", Locale.US).format(Date(ride.completedAtMs))
  }
  val accent = assetAccentForKey(ride.asset.assetKey)
  val verdictAccent = verdictAccentFor(ride.verdict)
  val isCrash = ride.endReason != app.tailride.core.EndReason.FINISHED

  Column(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
        .clickable(onClick = onClick).padding(vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      CourseTerrainPreview(
        x = ride.terrainX,
        y = ride.terrainY,
        accent = accent,
        progressFraction = ride.survivalPct / 100f,
        crashAtProgress = isCrash,
        modifier = Modifier.size(104.dp, 68.dp).clip(RoundedCornerShape(12.dp)).background(TailColors.surface),
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
          text = ride.outcomeHeadline(),
          style = MaterialTheme.typography.titleMedium,
          color = if (isCrash) TailColors.danger else TailColors.success,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = ride.asset.name,
          style = MaterialTheme.typography.bodyMedium,
          color = TailColors.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(if (ride.fullRangeStats) ride.verdict.title else "Saved ${ride.verdict.title}", style = MaterialTheme.typography.labelSmall, color = verdictAccent, maxLines = 1)
          Text("${ride.asset.symbol} on $dateLabel", style = MaterialTheme.typography.bodySmall, color = TailColors.textSecondary, maxLines = 1)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(text = "You rode ${ride.survivalPct}% of it", style = MaterialTheme.typography.labelMedium.tabular, color = if (isCrash) TailColors.danger else TailColors.success)
          if (ride.sealedSignature != null) Text("Sealed", style = MaterialTheme.typography.labelSmall, color = TailColors.success)
          Text(pointCountLabel(ride.points), style = MaterialTheme.typography.labelSmall.tabular, color = TailColors.textSecondary)
        }
      }
    }
    androidx.compose.material3.HorizontalDivider(color = TailColors.surfaceAlt, thickness = 1.dp)
  }
}

@Composable
fun AboutScreen(
  reduceMotionEnabled: Boolean,
  onReduceMotionChanged: (Boolean) -> Unit,
  appearance: String = app.tailride.data.APPEARANCE_LIGHT,
  onAppearanceChanged: (String) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxSize().background(TailColors.background),
  ) {
    Column(
      modifier =
        Modifier
          .weight(1f)
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Text(
        text = stringResource(R.string.nav_about),
        style = MaterialTheme.typography.headlineLarge,
        color = TailColors.textPrimary,
      )

      Surface(
        shape = RoundedCornerShape(16.dp),
        color = TailColors.surface,
        border = BorderStroke(1.dp, TailColors.outline),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = "What is Tailride",
            style = MaterialTheme.typography.titleMedium,
            color = TailColors.textPrimary,
          )
          Text(
            text =
              "Tailride turns real price history into a 60-second one-thumb ride so you can feel how bumpy an asset really is before you buy it.",
            style = MaterialTheme.typography.bodyMedium,
            color = TailColors.textSecondary,
          )
        }
      }

      Surface(
        shape = RoundedCornerShape(16.dp),
        color = TailColors.surface,
        border = BorderStroke(1.dp, TailColors.outline),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
              text = "Reduce motion",
              style = MaterialTheme.typography.titleSmall,
              color = TailColors.textPrimary,
            )
            Text(
              text = "Use gentle fades, freeze parallax, and replace confetti with a calm banner.",
              style = MaterialTheme.typography.bodySmall,
              color = TailColors.textSecondary,
            )
          }
          Switch(
            checked = reduceMotionEnabled,
            onCheckedChange = onReduceMotionChanged,
            colors =
              SwitchDefaults.colors(
                checkedThumbColor = TailColors.background,
                checkedTrackColor = Sky,
                uncheckedThumbColor = TailColors.textSecondary,
                uncheckedTrackColor = TailColors.surfaceAlt,
                uncheckedBorderColor = TailColors.outline,
              ),
            modifier = Modifier.testTag("reduce_motion_switch"),
          )
        }
      }

      Surface(
        shape = RoundedCornerShape(16.dp),
        color = TailColors.surface,
        border = BorderStroke(1.dp, TailColors.outline),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Column(modifier = Modifier.fillMaxWidth()) {
            Text(
              text = "Appearance",
              style = MaterialTheme.typography.titleSmall,
              color = TailColors.textPrimary,
            )
            Text(
              text = "Light is the default. Dark uses the x.com night palette.",
              style = MaterialTheme.typography.bodySmall,
              color = TailColors.textSecondary,
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            listOf(
              app.tailride.data.APPEARANCE_LIGHT to "Light",
              app.tailride.data.APPEARANCE_DARK to "Dark",
              app.tailride.data.APPEARANCE_SYSTEM to "System",
            ).forEach { (value, label) ->
              FilterChip(
                selected = appearance == value,
                onClick = { onAppearanceChanged(value) },
                label = { Text(label) },
                modifier = Modifier.testTag("appearance_$value"),
              )
            }
          }
        }
      }

      Surface(
        shape = RoundedCornerShape(16.dp),
        color = TailColors.surface,
        border = BorderStroke(1.dp, TailColors.outline),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = stringResource(R.string.disclaimer_nfa),
          style = MaterialTheme.typography.bodyMedium,
          color = TailColors.textSecondary,
          modifier = Modifier.padding(16.dp),
        )
      }
    }

    AttributionFooter(showGeckoTerminal = true)
  }
}
