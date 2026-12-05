package app.tailride.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.tailride.core.AssetRef
import app.tailride.core.WalletState
import app.tailride.ui.MainUiState
import app.tailride.ui.components.AttributionFooter
import app.tailride.ui.components.ConnectWalletChip
import app.tailride.ui.components.SampleSnapshotBanner
import app.tailride.ui.theme.Amber
import app.tailride.ui.theme.GeckoGreen
import app.tailride.ui.theme.Lambo
import app.tailride.ui.theme.LocalReduceMotion
import app.tailride.ui.theme.MoonLight
import app.tailride.ui.theme.MoonNight
import app.tailride.ui.theme.MotionTokens
import app.tailride.ui.theme.Sky
import app.tailride.ui.theme.StarDust3
import app.tailride.ui.theme.StarDust7
import app.tailride.ui.theme.StarDust8
import app.tailride.ui.theme.StarDust9
import app.tailride.ui.theme.assetAccentForKey
import app.tailride.ui.theme.blendWithMoonNight
import com.example.R
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
  uiState: MainUiState,
  walletState: WalletState,
  onSearchQueryChanged: (String) -> Unit,
  onWalletClick: () -> Unit,
  onAssetClick: (AssetRef) -> Unit,
  modifier: Modifier = Modifier,
) {
  val isSeekerHolder = (walletState as? WalletState.Connected)?.isSeekerHolder == true

  Column(
    modifier = modifier.fillMaxSize().background(MoonNight),
  ) {
    LazyColumn(
      modifier = Modifier.weight(1f).fillMaxWidth(),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text(
              text = stringResource(R.string.app_name),
              style = MaterialTheme.typography.headlineLarge,
              color = MoonLight,
            )
            Text(
              text = "Test-drive risk in 60 seconds",
              style = MaterialTheme.typography.bodySmall,
              color = StarDust3,
            )
          }
          ConnectWalletChip(
            walletState = walletState,
            onClick = onWalletClick,
          )
        }
      }

      item {
        SampleSnapshotBanner()
      }

      item {
        SearchBarField(
          query = uiState.searchQuery,
          onQueryChanged = onSearchQueryChanged,
        )
      }

      item {
        DailyRideCard(
          asset = uiState.dailyAsset,
          isSeekerHolder = isSeekerHolder,
          onClick = { uiState.dailyAsset?.let(onAssetClick) },
        )
      }

      item {
        Text(
          text = stringResource(R.string.featured_rides_title),
          style = MaterialTheme.typography.titleLarge,
          color = MoonLight,
          modifier = Modifier.padding(top = 4.dp),
        )
      }

      item {
        LazyRow(
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          contentPadding = PaddingValues(end = 8.dp),
          modifier = Modifier.fillMaxWidth().testTag("featured_rides_row"),
        ) {
          items(uiState.featuredAssets, key = { it.assetKey }) { asset ->
            FeaturedRideCard(
              asset = asset,
              onClick = { onAssetClick(asset) },
            )
          }
        }
      }
    }

    AttributionFooter(showGeckoTerminal = false)
  }
}

@Composable
private fun SearchBarField(
  query: String,
  onQueryChanged: (String) -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = StarDust9,
    border = BorderStroke(1.dp, StarDust7),
    tonalElevation = 0.dp,
    shadowElevation = 0.dp,
    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("home_search_field"),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.Search,
        contentDescription = "Search",
        tint = StarDust3,
        modifier = Modifier.size(20.dp),
      )
      Spacer(modifier = Modifier.width(12.dp))
      Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
        if (query.isEmpty()) {
          Text(
            text = stringResource(R.string.search_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = StarDust3,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        BasicTextField(
          value = query,
          onValueChange = onQueryChanged,
          singleLine = true,
          textStyle = MaterialTheme.typography.bodyMedium.copy(color = MoonLight),
          cursorBrush = SolidColor(GeckoGreen),
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }
  }
}

@Composable
private fun DailyRideCard(
  asset: AssetRef?,
  isSeekerHolder: Boolean,
  onClick: () -> Unit,
) {
  val reduceMotion = LocalReduceMotion.current
  var isBobbingActive by remember { mutableStateOf(!reduceMotion) }

  // Accessibility: idle rider bobbing stops after 5 seconds and has a manual pause control.
  LaunchedEffect(isBobbingActive, reduceMotion) {
    if (reduceMotion) {
      isBobbingActive = false
    } else if (isBobbingActive) {
      delay(MotionTokens.IDLE_BOB_LIMIT_MS)
      isBobbingActive = false
    }
  }

  val bobOffsetPx =
    if (isBobbingActive && !reduceMotion) {
      val transition = rememberInfiniteTransition(label = "daily_rider_bob")
      val offset by
        transition.animateFloat(
          initialValue = -4f,
          targetValue = 4f,
          animationSpec =
            infiniteRepeatable(
              animation = tween(durationMillis = 900, easing = MotionTokens.StandardEasing),
              repeatMode = RepeatMode.Reverse,
            ),
          label = "bob_y",
        )
      offset
    } else {
      0f
    }

  val accent = asset?.let { assetAccentForKey(it.assetKey) } ?: Sky
  val cardBg = accent.blendWithMoonNight(0.12f)
  val cardBorder = accent.blendWithMoonNight(0.40f)
  val riderColor = if (isSeekerHolder) Lambo else accent
  val sledColor = if (isSeekerHolder) Amber else StarDust3

  Surface(
    shape = RoundedCornerShape(24.dp),
    color = cardBg,
    border = BorderStroke(1.dp, cardBorder),
    tonalElevation = 0.dp,
    shadowElevation = 0.dp,
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(24.dp))
        .clickable(enabled = asset != null, onClick = onClick)
        .testTag("daily_ride_card"),
  ) {
    Column(modifier = Modifier.padding(20.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          shape = CircleShape,
          color = accent.blendWithMoonNight(0.24f),
          border = BorderStroke(1.dp, accent.blendWithMoonNight(0.40f)),
        ) {
          Text(
            text = stringResource(R.string.daily_ride_badge),
            style = MaterialTheme.typography.labelMedium,
            color = MoonLight,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
          )
        }

        if (!reduceMotion) {
          IconButton(
            onClick = { isBobbingActive = !isBobbingActive },
            modifier = Modifier.size(48.dp).testTag("daily_bob_toggle"),
          ) {
            Icon(
              imageVector = if (isBobbingActive) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
              contentDescription = if (isBobbingActive) "Pause rider motion" else "Play rider motion",
              tint = StarDust3,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        RiderEmblem(
          bodyColor = riderColor,
          sledColor = sledColor,
          modifier =
            Modifier
              .size(64.dp)
              .offset { IntOffset(0, bobOffsetPx.roundToInt()) },
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.daily_ride_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MoonLight,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = stringResource(R.string.daily_ride_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = StarDust3,
          )
        }
      }

      if (asset != null) {
        Spacer(modifier = Modifier.height(16.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Today: ${asset.name} (${asset.symbol})",
            style = MaterialTheme.typography.labelLarge,
            color = MoonLight,
          )
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
            contentDescription = "Open daily ride",
            tint = GeckoGreen,
          )
        }
      }
    }
  }
}

@Composable
private fun FeaturedRideCard(
  asset: AssetRef,
  onClick: () -> Unit,
) {
  val accent = assetAccentForKey(asset.assetKey)
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = StarDust9,
    border = BorderStroke(1.dp, StarDust7),
    tonalElevation = 0.dp,
    shadowElevation = 0.dp,
    modifier =
      Modifier
        .width(200.dp)
        .clip(RoundedCornerShape(16.dp))
        .clickable(onClick = onClick)
        .testTag("featured_card_${asset.id}"),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Box(
          modifier =
            Modifier
              .size(36.dp)
              .clip(CircleShape)
              .background(accent.blendWithMoonNight(0.24f))
              .border(1.dp, accent.blendWithMoonNight(0.40f), CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = asset.symbol.take(2),
            style = MaterialTheme.typography.labelMedium,
            color = MoonLight,
          )
        }
        Surface(
          shape = CircleShape,
          color = StarDust8,
        ) {
          Text(
            text = asset.kind.displayLabel,
            style = MaterialTheme.typography.labelSmall,
            color = StarDust3,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      Text(
        text = asset.name,
        style = MaterialTheme.typography.titleMedium,
        color = MoonLight,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = asset.symbol,
        style = MaterialTheme.typography.bodySmall,
        color = StarDust3,
        maxLines = 1,
      )

      Spacer(modifier = Modifier.height(12.dp))

      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
          text = "Inspect track",
          style = MaterialTheme.typography.labelMedium,
          color = GeckoGreen,
        )
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
          contentDescription = null,
          tint = GeckoGreen,
          modifier = Modifier.size(14.dp),
        )
      }
    }
  }
}

@Composable
fun RiderEmblem(
  bodyColor: Color,
  sledColor: Color,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    // Sled runner
    drawLine(
      color = sledColor,
      start = Offset(w * 0.16f, h * 0.78f),
      end = Offset(w * 0.82f, h * 0.72f),
      strokeWidth = h * 0.08f,
      cap = StrokeCap.Round,
    )
    // Round rider body (never green or yellow for standard rider)
    drawCircle(
      color = bodyColor,
      radius = w * 0.28f,
      center = Offset(w * 0.50f, h * 0.45f),
    )
    drawCircle(
      color = MoonNight,
      radius = w * 0.28f,
      center = Offset(w * 0.50f, h * 0.45f),
      style = Stroke(width = w * 0.03f),
    )
    // White eyes
    drawCircle(
      color = MoonLight,
      radius = w * 0.06f,
      center = Offset(w * 0.43f, h * 0.42f),
    )
    drawCircle(
      color = MoonLight,
      radius = w * 0.06f,
      center = Offset(w * 0.58f, h * 0.42f),
    )
  }
}
