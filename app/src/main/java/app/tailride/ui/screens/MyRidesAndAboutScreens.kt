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
import app.tailride.core.RideVerdict
import app.tailride.ui.components.AttributionFooter
import app.tailride.ui.components.TailrideButton
import app.tailride.ui.theme.BrightGreen
import app.tailride.ui.theme.GeckoGreen
import app.tailride.ui.theme.MoonLight
import app.tailride.ui.theme.MoonNight
import app.tailride.ui.theme.Pink
import app.tailride.ui.theme.Sky
import app.tailride.ui.theme.StarDust3
import app.tailride.ui.theme.StarDust7
import app.tailride.ui.theme.StarDust8
import app.tailride.ui.theme.StarDust9
import app.tailride.ui.theme.Tongue
import app.tailride.ui.theme.Lambo
import app.tailride.ui.theme.blendWithMoonNight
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
  var bestFirst by remember { mutableStateOf(true) }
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
    modifier = modifier.fillMaxSize().background(MoonNight).padding(horizontal = 16.dp),
  ) {
    Spacer(modifier = Modifier.height(16.dp))
    Text(
      text = stringResource(R.string.nav_my_rides),
      style = MaterialTheme.typography.headlineLarge,
      color = MoonLight,
    )
    Spacer(modifier = Modifier.height(12.dp))
    TabRow(
      selectedTabIndex = selectedTab,
      containerColor = MoonNight,
      contentColor = GeckoGreen,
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
        FilterChip(
          selected = sealedOnly,
          onClick = { sealedOnly = !sealedOnly },
          label = { Text("Sealed only") },
        )
        FilterChip(
          selected = bestFirst,
          onClick = { bestFirst = !bestFirst },
          label = { Text(if (bestFirst) "Best first" else "Newest first") },
        )
      }
      if (filteredRides.isEmpty()) {
        Box(
          modifier = Modifier.weight(1f).fillMaxWidth(),
          contentAlignment = Alignment.Center,
        ) {
          Surface(
            shape = RoundedCornerShape(24.dp),
            color = StarDust9,
            border = BorderStroke(1.dp, StarDust7),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(12.dp),
              modifier = Modifier.padding(24.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.History,
                contentDescription = null,
                tint = StarDust3,
                modifier = Modifier.size(40.dp),
              )
              Text(
                text = if (rides.isEmpty()) "No rides saved yet" else "No rides match these filters",
                style = MaterialTheme.typography.headlineSmall,
                color = MoonLight,
              )
              Text(
                text = "Pick an asset on Home and test-drive its price history in 60 seconds.",
                style = MaterialTheme.typography.bodyMedium,
                color = StarDust3,
              )
              Spacer(modifier = Modifier.height(8.dp))
              TailrideButton(
                text = "Browse rides",
                onClick = onBrowseHome,
                testTag = "my_rides_browse_button",
              )
            }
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
            color = StarDust9,
            border = BorderStroke(1.dp, StarDust7),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text("No paper positions yet", style = MaterialTheme.typography.titleLarge, color = MoonLight)
              Text(
                "Open a ride report and make a Devnet paper buy to add your first simulated position.",
                style = MaterialTheme.typography.bodyMedium,
                color = StarDust3,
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
              onOpenExplorer = { uriHandler.openUri(position.explorerUrl) },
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
      pnl == null -> StarDust3
      pnl >= 0.0 -> BrightGreen
      else -> Tongue
    }

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = StarDust9,
    border = BorderStroke(1.dp, StarDust7),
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
          Text(position.assetName, style = MaterialTheme.typography.titleMedium, color = MoonLight)
          Text(
            text = "${position.assetSymbol} · $${position.usdAmount.toInt()} paper",
            style = MaterialTheme.typography.bodySmall,
            color = StarDust3,
          )
        }
        Surface(
          shape = CircleShape,
          color = BrightGreen.blendWithMoonNight(0.14f),
          border = BorderStroke(1.dp, BrightGreen),
        ) {
          Text(
            "Devnet",
            style = MaterialTheme.typography.labelSmall,
            color = BrightGreen,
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
        Text("Unrealized PnL", style = MaterialTheme.typography.bodySmall, color = StarDust3)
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
      TextButton(onClick = onOpenExplorer) {
        Text("View Devnet transaction")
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
    Text(label, style = MaterialTheme.typography.bodySmall, color = StarDust3)
    Text(value, style = MaterialTheme.typography.bodySmall.tabular, color = MoonLight)
  }
}

@Composable
private fun SavedRideRow(
  ride: RideResult,
  onClick: () -> Unit,
) {
  val dateLabel =
    remember(ride.completedAtMs) {
      SimpleDateFormat("MMM d", Locale.US).format(Date(ride.completedAtMs))
    }
  val verdictColor =
    when (ride.verdict) {
      RideVerdict.SMOOTH_CRUISER -> BrightGreen
      RideVerdict.BUMPY -> Sky
      RideVerdict.ROLLERCOASTER -> Pink
      RideVerdict.CLIFF_DIVER -> Tongue
      RideVerdict.RUG_SHAPED -> Pink
    }

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = StarDust9,
    border = BorderStroke(1.dp, StarDust7),
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(16.dp))
        .clickable(onClick = onClick)
        .testTag("my_ride_card_${ride.rideId}"),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
          Text(
            text = ride.asset.name,
            style = MaterialTheme.typography.titleMedium,
            color = MoonLight,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "${ride.asset.symbol} · ${ride.range.label} · $dateLabel",
            style = MaterialTheme.typography.bodySmall.tabular,
            color = StarDust3,
          )
        }

        Surface(
          shape = CircleShape,
          color = verdictColor.blendWithMoonNight(0.18f),
          border = BorderStroke(1.dp, verdictColor.blendWithMoonNight(0.55f)),
        ) {
          Text(
            text = ride.verdict.title,
            style = MaterialTheme.typography.labelMedium,
            color = verdictColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Survived ${ride.survivalPct}%",
          style = MaterialTheme.typography.labelLarge.tabular,
          color = MoonLight,
        )
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (ride.sealedSignature != null) {
            Surface(
              shape = CircleShape,
              color = BrightGreen.blendWithMoonNight(0.15f),
              border = BorderStroke(1.dp, BrightGreen.blendWithMoonNight(0.55f)),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector = Icons.Rounded.Lock,
                  contentDescription = null,
                  tint = BrightGreen,
                  modifier = Modifier.size(13.dp),
                )
                Text("Sealed", color = BrightGreen, style = MaterialTheme.typography.labelSmall)
              }
            }
          }
          Text(
            text = "${ride.points} pts",
            style = MaterialTheme.typography.labelLarge.tabular,
            color = StarDust3,
          )
        }
      }
    }
  }
}

@Composable
fun AboutScreen(
  reduceMotionEnabled: Boolean,
  onReduceMotionChanged: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxSize().background(MoonNight),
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
        color = MoonLight,
      )

      Surface(
        shape = RoundedCornerShape(16.dp),
        color = StarDust9,
        border = BorderStroke(1.dp, StarDust7),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = "What is Tailride",
            style = MaterialTheme.typography.titleMedium,
            color = MoonLight,
          )
          Text(
            text =
              "Tailride turns real price history into a 60-second one-thumb ride so you can feel how bumpy an asset really is before you buy it.",
            style = MaterialTheme.typography.bodyMedium,
            color = StarDust3,
          )
        }
      }

      Surface(
        shape = RoundedCornerShape(16.dp),
        color = StarDust9,
        border = BorderStroke(1.dp, StarDust7),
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
              color = MoonLight,
            )
            Text(
              text = "Use gentle fades, freeze parallax, and replace confetti with a calm banner.",
              style = MaterialTheme.typography.bodySmall,
              color = StarDust3,
            )
          }
          Switch(
            checked = reduceMotionEnabled,
            onCheckedChange = onReduceMotionChanged,
            colors =
              SwitchDefaults.colors(
                checkedThumbColor = MoonNight,
                checkedTrackColor = GeckoGreen,
                uncheckedThumbColor = StarDust3,
                uncheckedTrackColor = StarDust8,
                uncheckedBorderColor = StarDust7,
              ),
            modifier = Modifier.testTag("reduce_motion_switch"),
          )
        }
      }

      Surface(
        shape = RoundedCornerShape(16.dp),
        color = StarDust9,
        border = BorderStroke(1.dp, StarDust7),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = stringResource(R.string.disclaimer_nfa),
          style = MaterialTheme.typography.bodyMedium,
          color = StarDust3,
          modifier = Modifier.padding(16.dp),
        )
      }
    }

    AttributionFooter(showGeckoTerminal = true)
  }
}
