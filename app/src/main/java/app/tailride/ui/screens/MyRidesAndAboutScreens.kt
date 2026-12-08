package app.tailride.ui.screens

import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.tailride.core.PaperPosition
import app.tailride.core.RideResult
import app.tailride.core.pointCountLabel
import app.tailride.core.shortOutcomeLabel
import app.tailride.ui.components.AssetLogoAvatar
import app.tailride.ui.components.AttributionFooter
import app.tailride.ui.components.CourseTerrainPreview
import app.tailride.ui.components.DailyRideBackdrop
import app.tailride.ui.components.TailrideButton
import app.tailride.ui.components.TailrideGlyph
import app.tailride.ui.theme.BrightGreen
import app.tailride.ui.theme.JetBrainsMonoFontFamily
import app.tailride.ui.theme.LocalReduceMotion
import app.tailride.ui.theme.TailColors
import app.tailride.ui.theme.Sky
import app.tailride.ui.theme.Tongue
import app.tailride.ui.theme.assetAccentForKey
import app.tailride.ui.theme.verdictAccentFor
import app.tailride.ui.theme.tabular
import com.example.BuildConfig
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
    Text(
      text = "Everything you've ridden",
      style = MaterialTheme.typography.bodySmall,
      color = TailColors.textSecondary,
      modifier = Modifier.padding(top = 2.dp),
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
      if (rides.isNotEmpty()) {
        RidesSummaryStrip(rides = rides)
        Spacer(modifier = Modifier.height(12.dp))
      }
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
private fun RidesSummaryStrip(rides: List<RideResult>) {
  val reduceMotion = LocalReduceMotion.current
  val spec = tween<Int>(durationMillis = if (reduceMotion) 0 else 650)
  val bestPct = rides.maxOfOrNull { it.survivalPct } ?: 0
  val totalPoints = rides.sumOf { it.points }
  val animatedRides by animateIntAsState(targetValue = rides.size, animationSpec = spec, label = "summary_rides")
  val animatedBest by animateIntAsState(targetValue = bestPct, animationSpec = spec, label = "summary_best")
  val animatedPoints by animateIntAsState(targetValue = totalPoints, animationSpec = spec, label = "summary_points")

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = TailColors.surfaceInverse,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      SummaryCell(value = "$animatedRides", label = "rides", modifier = Modifier.weight(1f))
      SummaryCell(value = "$animatedBest%", label = "best course", modifier = Modifier.weight(1f))
      SummaryCell(value = compactPointsLabel(animatedPoints), label = "points", modifier = Modifier.weight(1f))
    }
  }
}

@Composable
private fun SummaryCell(
  value: String,
  label: String,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier,
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Text(
      text = value,
      style = MaterialTheme.typography.titleLarge.tabular,
      color = TailColors.textInverse,
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = TailColors.textInverse.copy(alpha = 0.6f),
    )
  }
}

private fun compactPointsLabel(points: Int): String =
  if (points >= 1000) String.format(Locale.US, "%.1fk", points / 1000.0) else "$points"

private fun relativeDateLabel(completedAtMs: Long): String {
  val diffDays = ((System.currentTimeMillis() - completedAtMs) / 86_400_000L).toInt()
  return when {
    diffDays <= 0 -> "Today"
    diffDays == 1 -> "Yesterday"
    diffDays < 7 -> "$diffDays days ago"
    else -> SimpleDateFormat("MMM d", Locale.US).format(Date(completedAtMs))
  }
}

@Composable
private fun SavedRideRow(
  ride: RideResult,
  onClick: () -> Unit,
) {
  val dateLabel = remember(ride.completedAtMs) { relativeDateLabel(ride.completedAtMs) }
  val accent = assetAccentForKey(ride.asset.assetKey)
  val verdictAccent = verdictAccentFor(ride.verdict)
  val isCrash = ride.endReason != app.tailride.core.EndReason.FINISHED
  val outcomeColor = if (isCrash) TailColors.danger else TailColors.success

  Column(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
        .clickable(onClick = onClick).padding(horizontal = 4.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      AssetLogoAvatar(
        logoUrl = ride.asset.logoUrl,
        symbol = ride.asset.symbol,
        accent = accent,
        size = 34.dp,
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = ride.asset.name,
            style = MaterialTheme.typography.titleSmall,
            color = TailColors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          OutcomeChip(text = ride.shortOutcomeLabel(), color = outcomeColor)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(dateLabel, style = MaterialTheme.typography.bodySmall, color = TailColors.textSecondary, maxLines = 1)
          Text(
            text = if (ride.fullRangeStats) ride.verdict.title else "Saved ${ride.verdict.title}",
            style = MaterialTheme.typography.labelSmall,
            color = verdictAccent,
            maxLines = 1,
          )
          if (ride.sealedSignature != null) {
            Text("Sealed", style = MaterialTheme.typography.labelSmall, color = TailColors.success)
          }
        }
      }
      if (ride.terrainX.size >= 2 && ride.terrainY.size >= 2) {
        CourseTerrainPreview(
          x = ride.terrainX,
          y = ride.terrainY,
          accent = accent,
          modifier = Modifier.size(48.dp, 24.dp),
        )
      }
      Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = "${ride.survivalPct}%",
          style = MaterialTheme.typography.titleMedium.tabular,
          color = outcomeColor,
        )
        Text(
          text = pointCountLabel(ride.points),
          style = MaterialTheme.typography.labelSmall,
          color = TailColors.textSecondary,
        )
      }
    }
    androidx.compose.material3.HorizontalDivider(color = TailColors.outline, thickness = 1.dp)
  }
}

@Composable
private fun OutcomeChip(text: String, color: androidx.compose.ui.graphics.Color) {
  Surface(shape = CircleShape, color = color.copy(alpha = 0.12f)) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      color = color,
      modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
    )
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
  val uriHandler = LocalUriHandler.current
  var scoringExpanded by remember { mutableStateOf(false) }

  Column(
    modifier = modifier.fillMaxSize().background(TailColors.background),
  ) {
    Column(
      modifier =
        Modifier
          .weight(1f)
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp),
    ) {
      Spacer(modifier = Modifier.height(24.dp))
      Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = TailColors.surfaceInverse,
          modifier = Modifier.size(58.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            TailrideGlyph(modifier = Modifier.size(30.dp, 24.dp))
          }
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
          text = "tailride",
          style = MaterialTheme.typography.headlineMedium,
          color = TailColors.textPrimary,
        )
        Spacer(modifier = Modifier.height(5.dp))
        Text(
          text = "Ride the shape of a real market. One thumb, one minute, one tiny rider.",
          style = MaterialTheme.typography.bodySmall,
          color = TailColors.textSecondary,
          textAlign = androidx.compose.ui.text.style.TextAlign.Center,
          modifier = Modifier.padding(horizontal = 24.dp),
        )
        Spacer(modifier = Modifier.height(20.dp))
        GeckoDoodle(modifier = Modifier.size(120.dp, 54.dp))
      }
      Spacer(modifier = Modifier.height(18.dp))

      Surface(
        shape = RoundedCornerShape(16.dp),
        color = TailColors.surface,
        border = BorderStroke(1.dp, TailColors.outline),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column {
          AboutLinkRow(
            leading = {
              androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(R.drawable.cg_logo),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
            },
            title = "Data provided by CoinGecko",
            subtitle = "Market prices, charts and coin data",
            onClick = { uriHandler.openUri(app.tailride.core.TailrideConstants.COINGECKO_ATTRIBUTION_URL) },
          )
          androidx.compose.material3.HorizontalDivider(color = TailColors.outline)
          AboutLinkRow(
            leading = {
              androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(R.drawable.gt_logo),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
            },
            title = "On-chain data by GeckoTerminal",
            subtitle = "Shown when a token's pools are on screen",
            onClick = { uriHandler.openUri(app.tailride.core.TailrideConstants.GECKOTERMINAL_ATTRIBUTION_URL) },
          )
          androidx.compose.material3.HorizontalDivider(color = TailColors.outline)
          AboutLinkRow(
            leading = {
              Icon(
                Icons.Rounded.AccountBalanceWallet,
                contentDescription = null,
                tint = TailColors.textSecondary,
                modifier = Modifier.size(16.dp),
              )
            },
            title = "Built on Solana Devnet",
            subtitle = "Wallet signing through Mobile Wallet Adapter",
            onClick = null,
          )
          androidx.compose.material3.HorizontalDivider(color = TailColors.outline)
          AboutLinkRow(
            leading = {
              Icon(
                Icons.AutoMirrored.Rounded.HelpOutline,
                contentDescription = null,
                tint = TailColors.textSecondary,
                modifier = Modifier.size(16.dp),
              )
            },
            title = "How scoring works",
            subtitle = "Course, hazards and points",
            onClick = { scoringExpanded = !scoringExpanded },
            expanded = scoringExpanded,
          )
        }
      }
      if (scoringExpanded) {
        Text(
          text =
            "Your course is built from real price candles. Staying on the track earns distance points, and clean landings and hazards add more. A crash, a chasm or a stall ends the ride, and your report shows how much of the course you covered.",
          style = MaterialTheme.typography.bodySmall,
          color = TailColors.textSecondary,
          modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp),
        )
      }
      Spacer(modifier = Modifier.height(16.dp))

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
      Spacer(modifier = Modifier.height(16.dp))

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
      Spacer(modifier = Modifier.height(16.dp))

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
      Spacer(modifier = Modifier.height(16.dp))
      Text(
        text = "v${BuildConfig.VERSION_NAME}",
        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
        color = TailColors.textTertiary,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
      )
      Spacer(modifier = Modifier.height(12.dp))
    }

    AttributionFooter(showGeckoTerminal = true)
  }
}

@Composable
private fun AboutLinkRow(
  leading: @Composable () -> Unit,
  title: String,
  subtitle: String,
  onClick: (() -> Unit)?,
  expanded: Boolean = false,
) {
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .padding(horizontal = 14.dp, vertical = 13.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(11.dp),
  ) {
    Box(
      modifier =
        Modifier
          .size(30.dp)
          .clip(RoundedCornerShape(9.dp))
          .background(TailColors.surfaceAlt),
      contentAlignment = Alignment.Center,
    ) {
      leading()
    }
    Column(modifier = Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.bodyMedium, color = TailColors.textPrimary)
      Text(subtitle, style = MaterialTheme.typography.labelSmall, color = TailColors.textTertiary)
    }
    if (onClick != null) {
      Icon(
        imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
        contentDescription = null,
        tint = TailColors.textTertiary,
        modifier = Modifier.size(16.dp),
      )
    }
  }
}

@Composable
private fun GeckoDoodle(modifier: Modifier = Modifier) {
  val green = TailColors.primary
  val light = BrightGreen
  val ink = TailColors.textPrimary
  Canvas(modifier = modifier) {
    val sx = size.width / 120f
    val sy = size.height / 54f
    val body =
      Path().apply {
        moveTo(14f * sx, 34f * sy)
        cubicTo(24f * sx, 32f * sy, 28f * sx, 20f * sy, 38f * sx, 20f * sy)
        cubicTo(48f * sx, 20f * sy, 48f * sx, 28f * sy, 56f * sx, 28f * sy)
        cubicTo(64f * sx, 28f * sy, 64f * sx, 22f * sy, 68f * sx, 22f * sy)
      }
    drawPath(body, green, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f * sx, cap = androidx.compose.ui.graphics.StrokeCap.Round))
    drawCircle(green, radius = 5f * sx, center = Offset(20f * sx, 40f * sy), style = androidx.compose.ui.graphics.drawscope.Stroke(2.4f * sx))
    drawCircle(green, radius = 4f * sx, center = Offset(34f * sx, 44f * sy), style = androidx.compose.ui.graphics.drawscope.Stroke(2.2f * sx))
    drawCircle(ink, radius = 3f * sx, center = Offset(84f * sx, 18f * sy))
    val belly =
      Path().apply {
        moveTo(70f * sx, 22f * sy)
        cubicTo(67f * sx, 25f * sy, 67f * sx, 29f * sy, 69f * sx, 32f * sy)
      }
    drawPath(belly, light, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f * sx, cap = androidx.compose.ui.graphics.StrokeCap.Round))
    drawCircle(light, radius = 2f * sx, center = Offset(52f * sx, 26f * sy))
    drawCircle(light, radius = 1.6f * sx, center = Offset(60f * sx, 30f * sy))
  }
}
