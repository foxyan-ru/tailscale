package app.tailride.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.tailride.core.PaperPosition
import app.tailride.core.RideResult
import app.tailride.core.WalletState
import app.tailride.core.shortOutcomeLabel
import app.tailride.data.APPEARANCE_DARK
import app.tailride.data.APPEARANCE_LIGHT
import app.tailride.data.APPEARANCE_SYSTEM
import app.tailride.ui.components.AttributionFooter
import app.tailride.ui.components.TrailheadAppHeader
import app.tailride.ui.components.TrailheadButton
import app.tailride.ui.components.TrailheadRider
import app.tailride.ui.components.TrailheadToggle
import app.tailride.ui.sound.LocalTrailheadSound
import app.tailride.ui.sound.TrailheadSound
import app.tailride.ui.theme.TailColors
import app.tailride.ui.theme.TrailheadInvariant
import app.tailride.ui.theme.TrailheadRadii
import app.tailride.ui.theme.TrailheadType
import app.tailride.ui.theme.minTouchTarget
import app.tailride.ui.theme.tabular
import com.example.BuildConfig
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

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
  val tokens = TailColors.tokens

  LaunchedEffect(selectedTab) {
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
  val hasOnchain = rides.any { it.onchainDataPresent } || paperPositions.any { it.assetKey.startsWith("onchain:") }

  Column(modifier = modifier.fillMaxSize().background(tokens.page)) {
    Column(
      modifier =
        Modifier
          .weight(1f)
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp),
    ) {
      Spacer(modifier = Modifier.height(12.dp))
      TrailheadAppHeader(
        brand = "Journal",
        tagline = "Every trail you've taken",
        markTone = tokens.clay,
      )
      Spacer(modifier = Modifier.height(13.dp))
      JournalTabs(
        selectedTab = selectedTab,
        onSelected = { selectedTab = it },
      )
      Spacer(modifier = Modifier.height(13.dp))

      if (selectedTab == 0) {
        if (rides.isNotEmpty()) {
          RidesSummaryStrip(rides = rides)
          Spacer(modifier = Modifier.height(13.dp))
        }
        if (rides.size >= 5) {
          JournalFilters(
            assets = assets.map { it.asset },
            selectedAssetKey = selectedAssetKey,
            onAssetSelected = { selectedAssetKey = it },
            sealedOnly = sealedOnly,
            onSealedOnlyChanged = { sealedOnly = it },
            bestFirst = bestFirst,
            onBestFirstChanged = { bestFirst = it },
          )
          Spacer(modifier = Modifier.height(13.dp))
        }
        if (filteredRides.isEmpty()) {
          JournalEmptyState(noRidesAtAll = rides.isEmpty(), onBrowseHome = onBrowseHome)
        } else {
          PassportCard(rides = filteredRides, onRideClick = onRideClick)
        }
      } else {
        if (paperPositions.isEmpty()) {
          PaperEmptyState()
        } else {
          PocketTokensCard(positions = paperPositions, onOpenExplorer = { uriHandler.openUri(it) })
        }
      }
      Spacer(modifier = Modifier.height(16.dp))
    }
    AttributionFooter(showGeckoTerminal = hasOnchain)
  }
}

@Composable
private fun JournalTabs(selectedTab: Int, onSelected: (Int) -> Unit) {
  val tokens = TailColors.tokens
  Row(
    modifier = Modifier.fillMaxWidth().selectableGroup(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    listOf("Rides", "Paper positions").forEachIndexed { index, label ->
      val selected = selectedTab == index
      Box(
        modifier =
          Modifier
            .weight(1f)
            .minTouchTarget()
            .clip(RoundedCornerShape(TrailheadRadii.control))
            .background(if (selected) tokens.chipOnBg else tokens.surf)
            .border(1.5.dp, tokens.lineStrong, RoundedCornerShape(TrailheadRadii.control))
            .selectable(selected = selected, role = Role.Tab, onClick = { onSelected(index) })
            .padding(vertical = 9.dp)
            .testTag(if (index == 0) "my_rides_tab" else "paper_positions_tab"),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          label,
          style = TrailheadType.routeChip,
          color = if (selected) tokens.chipOnInk else tokens.ink,
          maxLines = 1,
        )
      }
    }
  }
}

@Composable
private fun RidesSummaryStrip(rides: List<RideResult>) {
  val tokens = TailColors.tokens
  val bestPct = rides.maxOfOrNull { it.survivalPct } ?: 0
  val totalPoints = rides.sumOf { it.points }
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
    SummaryPill(value = "${rides.size}", label = "Rides", valueColor = tokens.ink, modifier = Modifier.weight(1f))
    SummaryPill(value = "$bestPct%", label = "Best", valueColor = tokens.moss, modifier = Modifier.weight(1f))
    SummaryPill(value = compactPoints(totalPoints), label = "Points", valueColor = tokens.clay, modifier = Modifier.weight(1f))
  }
}

@Composable
private fun SummaryPill(
  value: String,
  label: String,
  valueColor: Color,
  modifier: Modifier = Modifier,
) {
  val tokens = TailColors.tokens
  Column(
    modifier =
      modifier
        .background(tokens.surf, RoundedCornerShape(12.dp))
        .border(2.dp, tokens.lineStrong, RoundedCornerShape(12.dp))
        .padding(8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(value, style = TrailheadType.summaryValue.tabular, color = valueColor)
    Text(label.uppercase(), style = TrailheadType.summaryKey, color = tokens.ink2)
  }
}

private fun compactPoints(points: Int): String =
  if (points >= 1000) String.format(Locale.US, "%.1fk", points / 1000.0) else "$points"

@Composable
private fun JournalFilters(
  assets: List<app.tailride.core.AssetRef>,
  selectedAssetKey: String,
  onAssetSelected: (String) -> Unit,
  sealedOnly: Boolean,
  onSealedOnlyChanged: (Boolean) -> Unit,
  bestFirst: Boolean,
  onBestFirstChanged: (Boolean) -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      JournalChip("All assets", selectedAssetKey == "all") { onAssetSelected("all") }
      assets.forEach { asset ->
        JournalChip(asset.symbol, selectedAssetKey == asset.assetKey) { onAssetSelected(asset.assetKey) }
      }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      JournalChip("Sealed only", sealedOnly) { onSealedOnlyChanged(!sealedOnly) }
      JournalChip(if (bestFirst) "Best first" else "Newest first", bestFirst) { onBestFirstChanged(!bestFirst) }
    }
  }
}

@Composable
private fun JournalChip(label: String, selected: Boolean, onClick: () -> Unit) {
  val tokens = TailColors.tokens
  Box(
    modifier =
      Modifier
        .minTouchTarget()
        .clip(RoundedCornerShape(10.dp))
        .background(if (selected) tokens.chipOnBg else tokens.surf)
        .border(1.5.dp, tokens.lineStrong, RoundedCornerShape(10.dp))
        .clickable(role = Role.Button, onClick = onClick)
        .padding(horizontal = 10.dp, vertical = 7.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      label,
      style = TrailheadType.routeChip,
      color = if (selected) tokens.chipOnInk else tokens.ink,
      maxLines = 1,
    )
  }
}

@Composable
private fun PassportCard(rides: List<RideResult>, onRideClick: (String) -> Unit) {
  val tokens = TailColors.tokens
  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(TrailheadRadii.passport))
        .background(tokens.passport)
        .border(2.dp, TrailheadInvariant.nearBlack, RoundedCornerShape(TrailheadRadii.passport))
        .padding(12.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(bottom = 7.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text("Trail passport", style = TrailheadType.passportTitle, color = tokens.passportInk)
      Text("STAMPED RUNS", style = TrailheadType.passportSub, color = tokens.passportMut)
    }
    DashedRule(color = tokens.passportLine)
    rides.chunked(2).forEach { pair ->
      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
      ) {
        pair.forEach { ride ->
          StampCard(ride = ride, onClick = { onRideClick(ride.rideId) }, modifier = Modifier.weight(1f))
        }
        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
      }
    }
    Row(
      modifier = Modifier.fillMaxWidth().padding(top = 9.dp),
      horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
      Box(
        modifier =
          Modifier
            .weight(1f)
            .height(62.dp)
            .border(1.5.dp, tokens.passportLine, RoundedCornerShape(9.dp)),
        contentAlignment = Alignment.Center,
      ) {
        Text("next trail?", style = TrailheadType.handNote, color = tokens.passportMut)
      }
      Spacer(modifier = Modifier.weight(1f))
    }
  }
}

@Composable
private fun StampCard(ride: RideResult, onClick: () -> Unit, modifier: Modifier = Modifier) {
  val tokens = TailColors.tokens
  val sound = LocalTrailheadSound.current
  val dateLabel = remember(ride.completedAtMs) {
    SimpleDateFormat("MMM d", Locale.US).format(Date(ride.completedAtMs))
  }
  Box(
    modifier =
      modifier
        .minTouchTarget()
        .clip(RoundedCornerShape(9.dp))
        .border(1.5.dp, tokens.passportLine, RoundedCornerShape(9.dp))
        .clickable(
          role = Role.Button,
          onClickLabel = "Open ride report",
          onClick = {
            sound?.play(TrailheadSound.STAMP)
            onClick()
          },
        )
        .padding(horizontal = 8.dp, vertical = 7.dp)
        .testTag("journal_stamp_${ride.rideId}"),
  ) {
    Column {
      Text(
        ride.asset.name,
        style = TrailheadType.stampTitle,
        color = tokens.sun,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        if (ride.fullRangeStats) ride.shortOutcomeLabel() else "Saved stats",
        style = TrailheadType.stampStatus,
        color = tokens.passportMut,
        maxLines = 1,
      )
      Text(
        "${ride.survivalPct}%",
        style = TrailheadType.stampPercent,
        color = if (ride.fullRangeStats) tokens.passportInk else tokens.passportMut,
        modifier = Modifier.padding(top = 2.dp),
      )
      Text(
        "$dateLabel · ${ride.points} pts",
        style = TrailheadType.stampDate,
        color = tokens.passportDim,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    if (ride.sealedSignature != null) {
      Box(
        modifier =
          Modifier
            .align(Alignment.TopEnd)
            .background(tokens.sun, RoundedCornerShape(3.dp))
            .padding(horizontal = 4.dp, vertical = 2.dp),
      ) {
        Text("SEALED", style = TrailheadType.sealedBadge, color = tokens.passport)
      }
    }
  }
}

@Composable
private fun PocketTokensCard(positions: List<PaperPosition>, onOpenExplorer: (String) -> Unit) {
  val tokens = TailColors.tokens
  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .background(tokens.surf, RoundedCornerShape(TrailheadRadii.cardCompact))
        .border(2.dp, tokens.lineStrong, RoundedCornerShape(TrailheadRadii.cardCompact))
        .padding(horizontal = 10.dp, vertical = 8.dp)
        .testTag("paper_positions_list"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text("Pocket tokens", style = TrailheadType.guideRowTitle, color = tokens.ink)
      Text("${positions.size}", style = TrailheadType.stampStatus, color = tokens.ink2)
    }
    positions.forEachIndexed { index, position ->
      if (index > 0) DashedRule(color = tokens.line)
      TokenRow(position = position, onOpenExplorer = onOpenExplorer)
    }
  }
}

@Composable
private fun TokenRow(position: PaperPosition, onOpenExplorer: (String) -> Unit) {
  val tokens = TailColors.tokens
  val pnl = position.unrealizedPnlUsd
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Box(
      modifier =
        Modifier
          .size(26.dp)
          .clip(CircleShape)
          .background(tokens.sun)
          .border(1.5.dp, tokens.lineStrong, CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        position.assetSymbol.take(2).uppercase(),
        style = TrailheadType.sealedBadge,
        color = TrailheadInvariant.sunButtonInk,
      )
    }
    Column(modifier = Modifier.weight(1f)) {
      Text(position.assetName, style = TrailheadType.tokenName, color = tokens.ink, maxLines = 1)
      Text(
        "$${position.usdAmount.toInt()} paper · ${if (position.signature != null) "Devnet memo" else "saved locally"}",
        style = TrailheadType.tokenMeta,
        color = tokens.ink2,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
          modifier =
            Modifier
              .background(
                if (position.signature != null) tokens.sky.copy(alpha = 0.16f) else tokens.surf2,
                CircleShape,
              )
              .padding(horizontal = 6.dp, vertical = 2.dp),
        ) {
          Text(
            if (position.signature != null) "Devnet" else "Local",
            style = TrailheadType.tokenMeta,
            color = if (position.signature != null) tokens.sky else tokens.ink2,
          )
        }
        if (position.explorerUrl != null) {
          val explorerUrl = position.explorerUrl
          TextButton(onClick = { onOpenExplorer(explorerUrl) }) {
            Text("View", style = TrailheadType.tokenMeta)
          }
        }
      }
    }
    Text(
      pnl?.let { String.format(Locale.US, "%s$%.2f", if (it >= 0) "+" else "-", kotlin.math.abs(it)) } ?: "—",
      style = TrailheadType.tokenPnl.tabular,
      color = if (pnl != null && pnl >= 0) tokens.moss else tokens.clay,
    )
  }
}

@Composable
private fun JournalEmptyState(noRidesAtAll: Boolean, onBrowseHome: () -> Unit) {
  val tokens = TailColors.tokens
  Column(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .height(170.dp)
          .clip(RoundedCornerShape(TrailheadRadii.card))
          .background(tokens.sticky1)
          .border(2.dp, tokens.lineStrong, RoundedCornerShape(TrailheadRadii.card)),
      contentAlignment = Alignment.Center,
    ) {
      TrailheadRider(modifier = Modifier.size(width = 116.dp, height = 92.dp))
    }
    Text(
      if (noRidesAtAll) "Your first ride is waiting" else "No rides found",
      style = TrailheadType.guideHeadline,
      color = tokens.ink,
      textAlign = TextAlign.Center,
    )
    Text(
      if (noRidesAtAll) "Pick a track on Home, find your line, and see how far you get."
      else "Clear your filters and take another look.",
      style = TrailheadType.guideRowSub,
      color = tokens.ink2,
      textAlign = TextAlign.Center,
    )
    TrailheadButton(
      text = "Find a track",
      onClick = onBrowseHome,
      testTag = "my_rides_browse_button",
    )
  }
}

@Composable
private fun PaperEmptyState() {
  val tokens = TailColors.tokens
  Box(
    modifier =
      Modifier
        .fillMaxWidth()
        .background(tokens.surf, RoundedCornerShape(TrailheadRadii.card))
        .border(2.dp, tokens.lineStrong, RoundedCornerShape(TrailheadRadii.card))
        .padding(24.dp),
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text("No paper positions yet", style = TrailheadType.guideHeadline, color = tokens.ink)
      Text(
        "Open a ride report and make a Devnet paper buy to add your first simulated position.",
        style = TrailheadType.guideRowSub,
        color = tokens.ink2,
      )
    }
  }
}

@Composable
private fun DashedRule(color: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier.fillMaxWidth().height(1.5.dp)) {
    drawLine(
      color = color,
      start = Offset(0f, size.height / 2f),
      end = Offset(size.width, size.height / 2f),
      strokeWidth = size.height,
      pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())),
    )
  }
}

@Composable
fun AboutScreen(
  reduceMotionEnabled: Boolean,
  onReduceMotionChanged: (Boolean) -> Unit,
  appearance: String = APPEARANCE_LIGHT,
  onAppearanceChanged: (String) -> Unit = {},
  soundEnabled: Boolean = true,
  onSoundEnabledChanged: (Boolean) -> Unit = {},
  walletState: WalletState = WalletState.Disconnected,
  onWalletClick: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val tokens = TailColors.tokens
  val uriHandler = LocalUriHandler.current
  val sound = LocalTrailheadSound.current
  var howToPlayExpanded by remember { mutableStateOf(false) }
  val connected = walletState is WalletState.Connected

  Column(modifier = modifier.fillMaxSize().background(tokens.page)) {
    Column(
      modifier =
        Modifier
          .weight(1f)
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp),
    ) {
      Spacer(modifier = Modifier.height(16.dp))
      GuideHero()
      Spacer(modifier = Modifier.height(13.dp))

      GuideCard(
        rows =
          listOf(
            GuideRowData(
              title = "CoinGecko",
              sub = "Market data for every course",
              right = "Open ↗",
              onClick = { uriHandler.openUri(app.tailride.core.TailrideConstants.COINGECKO_ATTRIBUTION_URL) },
            ),
            GuideRowData(
              title = "GeckoTerminal",
              sub = "On-chain Solana data",
              right = "Open ↗",
              onClick = { uriHandler.openUri(app.tailride.core.TailrideConstants.GECKOTERMINAL_ATTRIBUTION_URL) },
            ),
            GuideRowData(
              title = "Solana Devnet",
              sub = "Wallet, seals and paper tokens",
              right = if (connected) "Connected" else "Devnet",
              rightColor = if (connected) tokens.moss else tokens.clay,
              onClick = onWalletClick,
            ),
            GuideRowData(
              title = "How to play",
              sub = "Controls, hazards, what a seal means",
              right = if (howToPlayExpanded) "Close ⌃" else "Read ⌄",
              onClick = {
                sound?.play(TrailheadSound.BLIP)
                howToPlayExpanded = !howToPlayExpanded
              },
              last = true,
            ),
          ),
      )
      if (howToPlayExpanded) {
        Text(
          "Hold anywhere on the trail to dive; release to float over gaps. Rising ground is green and falling ground is clay, with ticks showing direction. Cliffs, launch ramps, mud, boosts and liquidity chasms are hazards; flags mark the four camps (checkpoints). A crash, a chasm fall or lost momentum ends the ride. On the report, sealing the ride is a free wallet signature that joins this trail's leaderboard - no SOL needed - and a paper buy is a simulated position with no real money.",
          style = TrailheadType.guideRowSub,
          color = tokens.ink2,
          modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp),
        )
      }

      Spacer(modifier = Modifier.height(13.dp))
      SettingsCard(
        soundEnabled = soundEnabled,
        onSoundEnabledChanged = {
          sound?.play(TrailheadSound.BLIP, force = it)
          onSoundEnabledChanged(it)
        },
        reduceMotionEnabled = reduceMotionEnabled,
        onReduceMotionChanged = {
          sound?.play(TrailheadSound.BLIP)
          onReduceMotionChanged(it)
        },
        appearance = appearance,
        onAppearanceChanged = {
          sound?.play(TrailheadSound.BLIP)
          onAppearanceChanged(it)
        },
      )
      Spacer(modifier = Modifier.height(13.dp))
      WalletCard(walletState = walletState, onWalletClick = onWalletClick)
      Spacer(modifier = Modifier.height(13.dp))
      Text(
        "Not financial advice. Past rides do not predict future prices.",
        style = TrailheadType.finePrint,
        color = tokens.ink2,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
      )
      Text(
        "Tailride v${BuildConfig.VERSION_NAME} · made for Seeker",
        style = TrailheadType.finePrint,
        color = tokens.ink2,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
      )
      Spacer(modifier = Modifier.height(16.dp))
    }
    AttributionFooter(showGeckoTerminal = true, rightLabel = null)
  }
}

@Composable
private fun GuideHero() {
  val tokens = TailColors.tokens
  Column(
    modifier = Modifier.fillMaxWidth(),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Box(contentAlignment = Alignment.Center) {
      Canvas(modifier = Modifier.size(58.dp)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension / 2f - 1.dp.toPx()
        drawCircle(tokens.lineStrong, radius, center, style = Stroke(2.dp.toPx()))
        drawCircle(
          tokens.dashSoft,
          radius - 6.dp.toPx(),
          center,
          style =
            Stroke(
              1.5.dp.toPx(),
              pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
            ),
        )
        rotate(20f, center) {
          val up =
            Path().apply {
              moveTo(center.x, center.y - 14.dp.toPx())
              lineTo(center.x - 5.dp.toPx(), center.y)
              lineTo(center.x + 5.dp.toPx(), center.y)
              close()
            }
          drawPath(up, tokens.clay)
          val down =
            Path().apply {
              moveTo(center.x, center.y + 14.dp.toPx())
              lineTo(center.x - 5.dp.toPx(), center.y)
              lineTo(center.x + 5.dp.toPx(), center.y)
              close()
            }
          drawPath(down, tokens.lineStrong)
        }
      }
      Text(
        "N",
        style = TrailheadType.compassNorth,
        color = tokens.clay,
        modifier = Modifier.align(Alignment.TopCenter).padding(top = 3.dp),
      )
    }
    Text(
      "Field guide",
      style = TrailheadType.guideHeadline,
      color = tokens.ink,
      modifier = Modifier.padding(top = 8.dp),
    )
    Text("ride the shape of a real market", style = TrailheadType.guideTagline, color = tokens.handInk)
  }
}

private data class GuideRowData(
  val title: String,
  val sub: String,
  val right: String,
  val rightColor: Color? = null,
  val onClick: (() -> Unit)? = null,
  val last: Boolean = false,
)

@Composable
private fun GuideCard(rows: List<GuideRowData>) {
  val tokens = TailColors.tokens
  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .background(tokens.surf, RoundedCornerShape(TrailheadRadii.cardCompact))
        .border(2.dp, tokens.lineStrong, RoundedCornerShape(TrailheadRadii.cardCompact))
        .padding(horizontal = 12.dp, vertical = 2.dp),
  ) {
    rows.forEach { row ->
      GuideRow(row = row)
      if (!row.last) DashedRule(color = tokens.line)
    }
  }
}

@Composable
private fun GuideRow(row: GuideRowData) {
  val tokens = TailColors.tokens
  val action = row.onClick
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .minTouchTarget()
        .then(
          if (action != null) {
            Modifier.clickable(role = Role.Button, onClickLabel = row.title, onClick = action)
          } else {
            Modifier
          },
        )
        .padding(horizontal = 2.dp, vertical = 9.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(row.title, style = TrailheadType.guideRowTitle, color = tokens.ink)
      Text(row.sub, style = TrailheadType.guideRowSub, color = tokens.ink2)
    }
    Text(
      row.right,
      style = TrailheadType.guideRowAction,
      color = row.rightColor ?: tokens.clay,
      maxLines = 1,
    )
  }
}

@Composable
private fun SettingsCard(
  soundEnabled: Boolean,
  onSoundEnabledChanged: (Boolean) -> Unit,
  reduceMotionEnabled: Boolean,
  onReduceMotionChanged: (Boolean) -> Unit,
  appearance: String,
  onAppearanceChanged: (String) -> Unit,
) {
  val tokens = TailColors.tokens
  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .background(tokens.surf, RoundedCornerShape(TrailheadRadii.cardCompact))
        .border(2.dp, tokens.lineStrong, RoundedCornerShape(TrailheadRadii.cardCompact))
        .padding(horizontal = 12.dp, vertical = 2.dp),
  ) {
    SettingToggleRow(
      title = "Sound",
      sub = "Chimes, stamps and trail ambience",
      checked = soundEnabled,
      onCheckedChange = onSoundEnabledChanged,
      testTag = "sound_switch",
    )
    DashedRule(color = tokens.line)
    SettingToggleRow(
      title = "Reduce motion",
      sub = "Calmer particles and transitions",
      checked = reduceMotionEnabled,
      onCheckedChange = onReduceMotionChanged,
      testTag = "reduce_motion_switch",
    )
    DashedRule(color = tokens.line)
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp)) {
      Text("Appearance", style = TrailheadType.guideRowTitle, color = tokens.ink)
      Text("How the trail looks", style = TrailheadType.guideRowSub, color = tokens.ink2)
      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        listOf(
          APPEARANCE_LIGHT to "Day",
          APPEARANCE_DARK to "Dusk",
          APPEARANCE_SYSTEM to "System",
        ).forEach { (value, label) ->
          AppearanceChip(
            value = value,
            label = label,
            selected = appearance == value,
            onClick = { onAppearanceChanged(value) },
          )
        }
      }
    }
  }
}

@Composable
private fun SettingToggleRow(
  title: String,
  sub: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String,
) {
  val tokens = TailColors.tokens
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
      Text(title, style = TrailheadType.guideRowTitle, color = tokens.ink)
      Text(sub, style = TrailheadType.guideRowSub, color = tokens.ink2)
    }
    TrailheadToggle(
      checked = checked,
      onCheckedChange = onCheckedChange,
      label = title,
      modifier = Modifier.testTag(testTag),
    )
  }
}

@Composable
private fun AppearanceChip(
  value: String,
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
) {
  val tokens = TailColors.tokens
  Box(
    modifier =
      Modifier
        .minTouchTarget()
        .clip(RoundedCornerShape(10.dp))
        .background(if (selected) tokens.chipOnBg else tokens.surf)
        .border(1.5.dp, tokens.lineStrong, RoundedCornerShape(10.dp))
        .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
        .padding(horizontal = 8.dp, vertical = 5.dp)
        .testTag("appearance_$value"),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      label,
      style = TrailheadType.appearanceChip,
      color = if (selected) tokens.chipOnInk else tokens.ink2,
    )
  }
}

@Composable
private fun WalletCard(walletState: WalletState, onWalletClick: () -> Unit) {
  val tokens = TailColors.tokens
  val connected = walletState as? WalletState.Connected
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .background(tokens.surf, RoundedCornerShape(TrailheadRadii.cardCompact))
        .border(2.dp, tokens.lineStrong, RoundedCornerShape(TrailheadRadii.cardCompact))
        .clickable(role = Role.Button, onClickLabel = "Wallet", onClick = onWalletClick)
        .padding(horizontal = 12.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Column {
      Text("WALLET", style = TrailheadType.summaryKey, color = tokens.ink2)
      Text(
        connected?.shortAddress ?: "Not connected",
        style = TrailheadType.guideRowTitle,
        color = tokens.ink,
        modifier = Modifier.padding(top = 3.dp),
      )
    }
    Column(horizontalAlignment = Alignment.End) {
      Text("NETWORK", style = TrailheadType.summaryKey, color = tokens.ink2)
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier.padding(top = 3.dp),
      ) {
        Box(
          modifier =
            Modifier
              .size(7.dp)
              .clip(CircleShape)
              .background(if (connected != null) tokens.moss else tokens.ink2),
        )
        Text(
          if (connected != null) "Devnet" else "Connect",
          style = TrailheadType.guideRowTitle,
          color = if (connected != null) tokens.moss else tokens.clay,
        )
      }
    }
  }
}
