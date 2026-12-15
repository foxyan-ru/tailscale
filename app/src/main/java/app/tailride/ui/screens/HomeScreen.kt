package app.tailride.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.tailride.core.AssetRef
import app.tailride.core.DailyChallenge
import app.tailride.core.TimeRange
import app.tailride.core.WalletState
import app.tailride.data.RemoteState
import app.tailride.ui.MainUiState
import app.tailride.ui.components.AssetLogoAvatar
import app.tailride.ui.components.AttributionFooter
import app.tailride.ui.components.ConnectWalletChip
import app.tailride.ui.components.SampleSnapshotBanner
import app.tailride.ui.components.TransportStateCard
import app.tailride.ui.components.TailrideGlyph
import app.tailride.ui.theme.TailColors
import app.tailride.ui.theme.GeckoGreen
import app.tailride.ui.theme.JetBrainsMonoFontFamily
import app.tailride.ui.theme.Lambo
import app.tailride.ui.theme.LocalReduceMotion
import app.tailride.ui.theme.MoonNight
import app.tailride.ui.theme.MotionTokens
import app.tailride.ui.theme.Sky
import app.tailride.ui.theme.assetAccentForKey
import app.tailride.ui.theme.tabular
import com.example.BuildConfig
import com.example.R
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

@Composable
fun HomeScreen(
  uiState: MainUiState,
  dailyStreakCount: Int,
  walletState: WalletState,
  hasGoldenRiderUnlocked: Boolean,
  onSearchQueryChanged: (String) -> Unit,
  onRetrySearch: () -> Unit,
  onRetryHome: () -> Unit,
  onWalletClick: () -> Unit,
  onDailyClick: (key: String, range: TimeRange, mystery: Boolean) -> Unit,
  onAssetClick: (AssetRef) -> Unit,
  focusSearchRequest: Int = 0,
  modifier: Modifier = Modifier,
) {
  val isSeekerHolder = (walletState as? WalletState.Connected)?.isSeekerHolder == true
  val isSearching = uiState.searchQuery.isNotBlank()
  val hasOnchainOnScreen =
    ((uiState.searchState as? RemoteState.Success)?.data?.any { it.isOnchain } == true) ||
      ((uiState.featuredState as? RemoteState.Success)?.data?.any { it.isOnchain } == true) ||
      ((uiState.dailyState as? RemoteState.Success)?.data?.asset?.isOnchain == true)

  Column(
    modifier = modifier.fillMaxSize().background(TailColors.background),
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
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            TailrideGlyph(modifier = Modifier.size(26.dp, 20.dp))
            Text(
              text = stringResource(R.string.app_name).lowercase(),
              style = MaterialTheme.typography.headlineSmall,
              color = TailColors.textPrimary,
            )
          }
          ConnectWalletChip(
            walletState = walletState,
            onClick = onWalletClick,
          )
        }
      }

      if (BuildConfig.USE_FIXTURES) {
        item {
          SampleSnapshotBanner()
        }
      }

      item {
        SearchBarField(
          query = uiState.searchQuery,
          onQueryChanged = onSearchQueryChanged,
          focusRequest = focusSearchRequest,
        )
      }

      if (isSearching) {
        item {
          Text(
            text = "Search results",
            style = MaterialTheme.typography.titleMedium,
            color = TailColors.textPrimary,
          )
        }

        when (val searchState = uiState.searchState) {
          null,
          is RemoteState.Loading -> {
            item {
              Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                contentAlignment = Alignment.Center,
              ) {
                CircularProgressIndicator(
                  color = Sky,
                  modifier = Modifier.testTag("search_loading_indicator"),
                )
              }
            }
          }
          is RemoteState.Empty,
          is RemoteState.Offline,
          is RemoteState.RateLimited,
          is RemoteState.ServerError -> {
            item {
              TransportStateCard(
                state = searchState,
                emptyMessage = "No matching coins, Solana tokens, stocks, or commodities found.",
                onRetry = onRetrySearch,
                testTag = "search_transport_state",
              )
            }
          }
          is RemoteState.Success -> {
            items(searchState.data, key = { it.assetKey }) { asset ->
              SearchResultCard(
                asset = asset,
                onClick = { onAssetClick(asset) },
              )
            }
          }
        }
      } else {
        item {
          DailyRideSection(
            dailyState = uiState.dailyState,
            dailyStreakCount = dailyStreakCount,
            isSeekerHolder = isSeekerHolder,
            hasGoldenRiderUnlocked = hasGoldenRiderUnlocked,
            onRetry = onRetryHome,
            onClick = onDailyClick,
          )
        }

        item {
          Text(
            text = stringResource(R.string.featured_rides_title),
            style = MaterialTheme.typography.titleLarge,
            color = TailColors.textPrimary,
            modifier = Modifier.padding(top = 4.dp),
          )
        }

        when (val featured = uiState.featuredState) {
          is RemoteState.Loading -> {
            item {
              Box(
                modifier = Modifier.fillMaxWidth().height(140.dp),
                contentAlignment = Alignment.Center,
              ) {
                CircularProgressIndicator(
                  color = Sky,
                  modifier = Modifier.testTag("featured_loading_indicator"),
                )
              }
            }
          }
          is RemoteState.Empty,
          is RemoteState.Offline,
          is RemoteState.RateLimited,
          is RemoteState.ServerError -> {
            item {
              TransportStateCard(
                state = featured,
                emptyMessage = "No featured rides are available right now.",
                onRetry = onRetryHome,
                testTag = "featured_transport_state",
              )
            }
          }
          is RemoteState.Success -> {
            item {
              LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(end = 8.dp),
                modifier = Modifier.fillMaxWidth().testTag("featured_rides_row"),
              ) {
                items(featured.data, key = { it.assetKey }) { asset ->
                  FeaturedRideCard(
                    asset = asset,
                    onClick = { onAssetClick(asset) },
                  )
                }
              }
            }
          }
        }
      }
    }

    AttributionFooter(showGeckoTerminal = hasOnchainOnScreen)
  }
}

@Composable
private fun SearchBarField(
  query: String,
  onQueryChanged: (String) -> Unit,
  focusRequest: Int = 0,
) {
  val focusRequester = remember { FocusRequester() }
  val keyboard = LocalSoftwareKeyboardController.current
  LaunchedEffect(focusRequest) {
    if (focusRequest > 0) {
      focusRequester.requestFocus()
      keyboard?.show()
    }
  }
  Surface(
    shape = CircleShape,
    color = TailColors.surface,
    tonalElevation = 0.dp,
    shadowElevation = 0.dp,
    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("home_search_field"),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxSize().padding(start = 16.dp, end = 6.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.Search,
        contentDescription = "Search",
        tint = TailColors.textSecondary,
        modifier = Modifier.size(20.dp),
      )
      Spacer(modifier = Modifier.width(12.dp))
      Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
        if (query.isEmpty()) {
          Text(
            text = stringResource(R.string.search_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = TailColors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        BasicTextField(
          value = query,
          onValueChange = onQueryChanged,
          singleLine = true,
          textStyle = MaterialTheme.typography.bodyMedium.copy(color = TailColors.textPrimary),
          cursorBrush = SolidColor(Sky),
          modifier = Modifier.fillMaxWidth().focusRequester(focusRequester).testTag("home_search_input"),
        )
      }
      if (query.isNotEmpty()) {
        IconButton(
          onClick = { onQueryChanged("") },
          modifier = Modifier.size(48.dp).testTag("home_search_clear"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Clear search",
            tint = TailColors.textSecondary,
          )
        }
      }
    }
  }
}

@Composable
private fun SearchResultCard(
  asset: AssetRef,
  onClick: () -> Unit,
) {
  val accent = assetAccentForKey(asset.assetKey)
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .defaultMinSize(minHeight = 68.dp)
      .clip(RoundedCornerShape(12.dp))
      .clickable(onClick = onClick)
      .testTag("search_result_${asset.assetKey}")
      .padding(horizontal = 8.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    AssetLogoAvatar(
      logoUrl = asset.logoUrl,
      symbol = asset.symbol,
      accent = accent,
      size = 42.dp,
    )
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = asset.name,
        style = MaterialTheme.typography.titleSmall,
        color = TailColors.textPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(asset.symbol, style = MaterialTheme.typography.bodySmall, color = TailColors.textSecondary, maxLines = 1)
        val addr = asset.address
        if (!addr.isNullOrBlank() && addr.length > 10) {
          Text(
            text = "${addr.take(4)}...${addr.takeLast(4)}",
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
            color = TailColors.textSecondary,
            maxLines = 1,
          )
        }
      }
    }
    Text(
      text = asset.kind.displayLabel,
      style = MaterialTheme.typography.labelSmall,
      color = accent,
    )
  }
}

@Composable
private fun DailyRideSection(
  dailyState: RemoteState<DailyChallenge>,
  dailyStreakCount: Int,
  isSeekerHolder: Boolean,
  hasGoldenRiderUnlocked: Boolean,
  onRetry: () -> Unit,
  onClick: (key: String, range: TimeRange, mystery: Boolean) -> Unit,
) {
  when (dailyState) {
    is RemoteState.Loading -> {
      Surface(
        shape = RoundedCornerShape(24.dp),
        color = TailColors.surface,
            modifier = Modifier.fillMaxWidth().height(160.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          CircularProgressIndicator(color = TailColors.textPrimary)
        }
      }
    }
    is RemoteState.Empty,
    is RemoteState.Offline,
    is RemoteState.RateLimited,
    is RemoteState.ServerError -> {
      TransportStateCard(
        state = dailyState,
        emptyMessage = "No daily challenge is available today.",
        onRetry = onRetry,
        testTag = "daily_transport_state",
      )
    }
    is RemoteState.Success -> {
      val daily = dailyState.data
      DailyRideCard(
        daily = daily,
        streakCount = dailyStreakCount,
        isSeekerHolder = isSeekerHolder,
        hasGoldenRiderUnlocked = hasGoldenRiderUnlocked,
        onClick = { onClick(daily.key, daily.range, daily.mystery) },
      )
    }
  }
}

@Composable
private fun DailyRideCard(
  daily: DailyChallenge,
  streakCount: Int,
  isSeekerHolder: Boolean,
  hasGoldenRiderUnlocked: Boolean,
  onClick: () -> Unit,
) {
  val reduceMotion = LocalReduceMotion.current
  var isBobbingActive by remember { mutableStateOf(!reduceMotion) }
  LaunchedEffect(isBobbingActive, reduceMotion) {
    if (reduceMotion) isBobbingActive = false
    else if (isBobbingActive) {
      delay(MotionTokens.IDLE_BOB_LIMIT_MS)
      isBobbingActive = false
    }
  }
  val bobOffsetPx =
    if (isBobbingActive && !reduceMotion) {
      val transition = rememberInfiniteTransition(label = "daily_rider_bob")
      val offset by transition.animateFloat(
        initialValue = -3f, targetValue = 3f,
        animationSpec = infiniteRepeatable(
          animation = tween(durationMillis = 900, easing = MotionTokens.StandardEasing),
          repeatMode = RepeatMode.Reverse,
        ),
        label = "daily_rider_bob_offset",
      )
      offset
    } else 0f

  Box(
    modifier =
      Modifier
        .fillMaxWidth()
        .height(258.dp)
        .clip(RoundedCornerShape(28.dp))
        .clickable(onClick = onClick)
        .testTag("daily_ride_card"),
  ) {
    MysteryHeroScene(bobOffsetPx = bobOffsetPx, modifier = Modifier.fillMaxSize())
    Box(
      modifier =
        Modifier
          .matchParentSize()
          .background(
            Brush.verticalGradient(
              0f to Color.Transparent,
              0.55f to Color.Transparent,
              1f to Color(0xAA08120C),
            ),
          ),
    )
    Column(
      modifier = Modifier.fillMaxWidth(0.74f).align(Alignment.TopStart).padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(shape = CircleShape, color = GeckoGreen.copy(alpha = 0.18f)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
          ) {
            Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(GeckoGreen))
            Text(
              if (daily.mystery) "Mystery ride" else "Daily ride",
              style = MaterialTheme.typography.labelMedium,
              color = Color.White,
            )
          }
        }
        if (hasGoldenRiderUnlocked) {
          Text(
            if (isSeekerHolder) "Seeker Genesis" else "Golden rider",
            style = MaterialTheme.typography.labelSmall,
            color = Lambo,
          )
        }
      }
      Text(
        if (daily.mystery) "No ticker. Just reflexes." else "${daily.asset.name}, ${daily.range.label}.",
        style = MaterialTheme.typography.headlineMedium,
        color = Color.White,
      )
      Text(
        if (daily.mystery) {
          "The asset stays secret until you cross the line."
        } else {
          "A course built from real price moves. One thumb, one minute."
        },
        style = MaterialTheme.typography.bodyMedium,
        color = Color.White.copy(alpha = 0.72f),
      )
    }
    Row(
      modifier = Modifier.align(Alignment.BottomStart).padding(start = 20.dp, bottom = 20.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.LocalFireDepartment,
        contentDescription = null,
        tint = GeckoGreen,
        modifier = Modifier.size(16.dp),
      )
      Text("Streak", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.7f))
      Text(
        "$streakCount ${if (streakCount == 1) "day" else "days"}",
        style = MaterialTheme.typography.labelMedium.tabular,
        color = Color.White,
      )
    }
    Surface(
      shape = CircleShape,
      color = Color.White,
      modifier =
        Modifier
          .align(Alignment.BottomEnd)
          .padding(end = 16.dp, bottom = 16.dp)
          .clip(CircleShape)
          .clickable(onClick = onClick)
          .testTag("daily_ride_start_button"),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
      ) {
        Text(
          if (daily.mystery) "Reveal" else "Ride",
          style = MaterialTheme.typography.labelLarge,
          color = MoonNight,
        )
        Icon(
          Icons.AutoMirrored.Rounded.ArrowForward,
          contentDescription = null,
          tint = MoonNight,
          modifier = Modifier.size(14.dp),
        )
      }
    }
  }
}

@Composable
private fun MysteryHeroScene(
  bobOffsetPx: Float,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    drawRect(
      Brush.verticalGradient(
        0f to Color(0xFF16241A),
        0.55f to Color(0xFF122018),
        1f to Color(0xFF0E1A14),
      ),
    )
    drawCircle(Color(0xFFEAFFCF).copy(alpha = 0.85f), radius = w * 0.067f, center = Offset(w * 0.816f, h * 0.225f))
    drawCircle(Color(0xFFEAFFCF).copy(alpha = 0.12f), radius = w * 0.106f, center = Offset(w * 0.816f, h * 0.225f))

    val sx = w / 358f
    val sy = h / 240f
    val ridgePoints =
      listOf(
        0f to 178f, 26f to 170f, 44f to 174f, 68f to 156f, 92f to 164f, 116f to 144f,
        140f to 154f, 166f to 132f, 190f to 142f, 214f to 120f, 238f to 130f, 262f to 110f,
        286f to 120f, 310f to 100f, 334f to 108f, 358f to 94f,
      )
    val ridge =
      Path().apply {
        moveTo(ridgePoints[0].first * sx, ridgePoints[0].second * sy)
        for (i in 1 until ridgePoints.size) {
          lineTo(ridgePoints[i].first * sx, ridgePoints[i].second * sy)
        }
      }
    val fill =
      Path().apply {
        addPath(ridge)
        lineTo(w, h)
        lineTo(0f, h)
        close()
      }
    drawPath(
      fill,
      Brush.verticalGradient(
        listOf(Color(0xFF4BCC00).copy(alpha = 0.30f), Color(0xFF4BCC00).copy(alpha = 0f)),
        startY = h * 0.35f,
        endY = h,
      ),
    )
    drawPath(
      ridge,
      Brush.horizontalGradient(
        listOf(Color(0xFF4FE3C1), Color(0xFF8FDC63), Color(0xFF4BCC00), Color(0xFFB6F07A)),
      ),
      style = Stroke(width = 2.6f * sx, join = StrokeJoin.Round, cap = StrokeCap.Round),
    )

    val checkpoint = Offset(214f * sx, 120f * sy)
    drawCircle(Color(0xFF0D1217), radius = 3.4f * sx, center = checkpoint)
    drawCircle(GeckoGreen, radius = 3.4f * sx, center = checkpoint, style = Stroke(width = 1.8f * sx))

    val s = (sx + sy) / 2f
    val rider = Offset(238f * sx, 130f * sy + bobOffsetPx)
    fun rp(dx: Float, dy: Float) = Offset(rider.x + dx * sx, rider.y + dy * sy)
    drawCircle(Color.White, radius = 3.3f * s, center = rp(0f, -13f))
    drawLine(Color.White, rp(-1f, -9f), rp(-6f, -1f), strokeWidth = 4f * s, cap = StrokeCap.Round)
    drawLine(Color.White, rp(-2f, -7f), rp(7f, -4f), strokeWidth = 2.5f * s, cap = StrokeCap.Round)
    drawLine(Color.White, rp(-5f, -2f), rp(-11f, 3f), strokeWidth = 2.5f * s, cap = StrokeCap.Round)
    drawLine(Color.White, rp(-4f, -2f), rp(5f, 2f), strokeWidth = 2.5f * s, cap = StrokeCap.Round)
    drawLine(GeckoGreen, rp(-14f, 5f), rp(9f, 3f), strokeWidth = 2.3f * s, cap = StrokeCap.Round)
  }
}

private fun nextDailyCourseCountdown(nowMs: Long = System.currentTimeMillis()): String {
  val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
    timeInMillis = nowMs
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 5)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
    if (timeInMillis <= nowMs) add(Calendar.DAY_OF_YEAR, 1)
  }
  val seconds = ((utc.timeInMillis - nowMs).coerceAtLeast(0L) / 1_000L)
  val hours = seconds / 3_600L
  val minutes = (seconds % 3_600L) / 60L
  val remainder = seconds % 60L
  return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, remainder)
}

@Composable
private fun FeaturedRideCard(
  asset: AssetRef,
  onClick: () -> Unit,
) {
  val accent = assetAccentForKey(asset.assetKey)
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = TailColors.surface,
    border = BorderStroke(1.dp, TailColors.outline),
    modifier =
      Modifier
        .width(204.dp)
        .clickable(onClick = onClick)
        .testTag("featured_card_${asset.id}"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AssetLogoAvatar(logoUrl = asset.logoUrl, symbol = asset.symbol, accent = accent, size = 36.dp)
        Column(modifier = Modifier.weight(1f)) {
          Text(
            asset.name,
            style = MaterialTheme.typography.titleSmall,
            color = TailColors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            "${asset.symbol}, ${asset.kind.displayLabel}",
            style = MaterialTheme.typography.bodySmall,
            color = TailColors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text("Ride", style = MaterialTheme.typography.labelMedium, color = TailColors.primary)
        Icon(
          Icons.AutoMirrored.Rounded.ArrowForward,
          contentDescription = null,
          tint = TailColors.primary,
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
  val shadowColor = Color.Black.copy(alpha = 0.42f)
  val helmetColor = Color.White
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height

    // Hover shadow and board give the rider a readable silhouette at small sizes.
    drawOval(
      color = shadowColor,
      topLeft = Offset(w * 0.10f, h * 0.82f),
      size = androidx.compose.ui.geometry.Size(w * 0.82f, h * 0.10f),
    )
    drawLine(sledColor, Offset(w * 0.14f, h * 0.78f), Offset(w * 0.88f, h * 0.72f), h * 0.075f, cap = StrokeCap.Round)
    drawCircle(sledColor, w * 0.045f, Offset(w * 0.24f, h * 0.82f))
    drawCircle(sledColor, w * 0.045f, Offset(w * 0.78f, h * 0.77f))

    // Knees bent, torso forward and arm extended as the rider leans into the course.
    drawLine(bodyColor, Offset(w * 0.48f, h * 0.43f), Offset(w * 0.37f, h * 0.61f), w * 0.16f, cap = StrokeCap.Round)
    drawLine(bodyColor, Offset(w * 0.43f, h * 0.49f), Offset(w * 0.68f, h * 0.56f), w * 0.09f, cap = StrokeCap.Round)
    drawLine(bodyColor, Offset(w * 0.39f, h * 0.60f), Offset(w * 0.25f, h * 0.73f), w * 0.09f, cap = StrokeCap.Round)
    drawLine(bodyColor, Offset(w * 0.40f, h * 0.60f), Offset(w * 0.58f, h * 0.70f), w * 0.09f, cap = StrokeCap.Round)
    drawCircle(bodyColor, w * 0.16f, Offset(w * 0.59f, h * 0.28f))
    drawArc(
      color = helmetColor,
      startAngle = 202f,
      sweepAngle = 142f,
      useCenter = false,
      topLeft = Offset(w * 0.43f, h * 0.12f),
      size = androidx.compose.ui.geometry.Size(w * 0.33f, h * 0.32f),
      style = Stroke(width = w * 0.045f, cap = StrokeCap.Round),
    )
  }
}
