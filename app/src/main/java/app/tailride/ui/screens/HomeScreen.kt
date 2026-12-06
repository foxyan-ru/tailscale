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
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.tailride.core.AssetRef
import app.tailride.core.DailyChallenge
import app.tailride.core.LeaderboardEntry
import app.tailride.core.TimeRange
import app.tailride.core.WalletState
import app.tailride.data.RemoteState
import app.tailride.ui.MainUiState
import app.tailride.ui.components.AssetLogoAvatar
import app.tailride.ui.components.AttributionFooter
import app.tailride.ui.components.ConnectWalletChip
import app.tailride.ui.components.SampleSnapshotBanner
import app.tailride.ui.components.TransportStateCard
import app.tailride.ui.theme.Amber
import app.tailride.ui.theme.GeckoGreen
import app.tailride.ui.theme.JetBrainsMonoFontFamily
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
import com.example.BuildConfig
import com.example.R
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import android.content.Intent
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

@Composable
fun HomeScreen(
  uiState: MainUiState,
  dailyLeaderboardState: RemoteState<List<LeaderboardEntry>>,
  dailyStreakCount: Int,
  walletState: WalletState,
  hasGoldenRiderUnlocked: Boolean,
  onSearchQueryChanged: (String) -> Unit,
  onRetrySearch: () -> Unit,
  onRetryHome: () -> Unit,
  onWalletClick: () -> Unit,
  onDailyClick: (key: String, range: TimeRange, mystery: Boolean) -> Unit,
  onAssetClick: (AssetRef) -> Unit,
  modifier: Modifier = Modifier,
) {
  val isSeekerHolder = (walletState as? WalletState.Connected)?.isSeekerHolder == true
  val isSearching = uiState.searchQuery.isNotBlank()
  val hasOnchainOnScreen =
    ((uiState.searchState as? RemoteState.Success)?.data?.any { it.isOnchain } == true) ||
      ((uiState.featuredState as? RemoteState.Success)?.data?.any { it.isOnchain } == true) ||
      ((uiState.dailyState as? RemoteState.Success)?.data?.asset?.isOnchain == true)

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

      if (BuildConfig.USE_FIXTURES) {
        item {
          SampleSnapshotBanner()
        }
      }

      item {
        SearchBarField(
          query = uiState.searchQuery,
          onQueryChanged = onSearchQueryChanged,
        )
      }

      if (isSearching) {
        item {
          Text(
            text = "Search results",
            style = MaterialTheme.typography.titleMedium,
            color = MoonLight,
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
                  color = GeckoGreen,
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
            dailyLeaderboardState = dailyLeaderboardState,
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
            color = MoonLight,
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
                  color = GeckoGreen,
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
      modifier = Modifier.fillMaxSize().padding(start = 16.dp, end = 6.dp),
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
          modifier = Modifier.fillMaxWidth().testTag("home_search_input"),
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
            tint = StarDust3,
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
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = StarDust9,
    border = BorderStroke(1.dp, StarDust7),
    tonalElevation = 0.dp,
    shadowElevation = 0.dp,
    modifier =
      Modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = 68.dp)
        .clip(RoundedCornerShape(16.dp))
        .clickable(onClick = onClick)
        .testTag("search_result_${asset.assetKey}"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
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
          color = MoonLight,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = asset.symbol,
            style = MaterialTheme.typography.bodySmall,
            color = StarDust3,
            maxLines = 1,
          )
          val addr = asset.address
          if (!addr.isNullOrBlank() && addr.length > 10) {
            Text(
              text = "${addr.take(4)}...${addr.takeLast(4)}",
              style =
                MaterialTheme.typography.bodySmall.copy(
                  fontFamily = JetBrainsMonoFontFamily,
                ),
              color = StarDust3,
              maxLines = 1,
            )
          }
        }
      }

      Surface(
        shape = CircleShape,
        color = accent.blendWithMoonNight(0.18f),
        border = BorderStroke(1.dp, accent.blendWithMoonNight(0.45f)),
      ) {
        Text(
          text = asset.kind.displayLabel,
          style = MaterialTheme.typography.labelSmall,
          color = MoonLight,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
      }
    }
  }
}

@Composable
private fun DailyRideSection(
  dailyState: RemoteState<DailyChallenge>,
  dailyLeaderboardState: RemoteState<List<LeaderboardEntry>>,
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
        color = StarDust9,
        border = BorderStroke(1.dp, StarDust7),
        modifier = Modifier.fillMaxWidth().height(160.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          CircularProgressIndicator(color = GeckoGreen)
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
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        DailyRideCard(
          daily = daily,
          streakCount = dailyStreakCount,
          isSeekerHolder = isSeekerHolder,
          hasGoldenRiderUnlocked = hasGoldenRiderUnlocked,
          onClick = { onClick(daily.key, daily.range, daily.mystery) },
        )
        DailyLeaderboardPreview(state = dailyLeaderboardState)
      }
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

  val accent = if (daily.mystery) Sky else assetAccentForKey(daily.key)
  val cardBg = accent.blendWithMoonNight(0.12f)
  val cardBorder = accent.blendWithMoonNight(0.40f)
  val riderColor = if (hasGoldenRiderUnlocked) Lambo else accent
  val sledColor = if (hasGoldenRiderUnlocked) Amber else StarDust3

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
        .clickable(onClick = onClick)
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
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
          ) {
            if (daily.mystery) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                contentDescription = null,
                tint = Sky,
                modifier = Modifier.size(14.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
              text =
                if (daily.mystery) {
                  "Daily mystery · ${daily.date}"
                } else {
                  stringResource(R.string.daily_ride_badge)
                },
              style = MaterialTheme.typography.labelMedium,
              color = MoonLight,
            )
          }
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

      if (hasGoldenRiderUnlocked) {
        Surface(
          shape = CircleShape,
          color = Lambo.blendWithMoonNight(0.16f),
          border = BorderStroke(1.dp, Lambo),
          modifier = Modifier.padding(top = 10.dp),
        ) {
          Text(
            text = if (isSeekerHolder) "Seeker Genesis" else "Golden rider unlocked",
            style = MaterialTheme.typography.labelSmall,
            color = Lambo,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
          )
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
            text =
              if (daily.mystery) {
                "Ride today's mystery track"
              } else {
                stringResource(R.string.daily_ride_title)
              },
            style = MaterialTheme.typography.headlineSmall,
            color = MoonLight,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text =
              if (daily.mystery) {
                "Name and ticker stay hidden until you finish and read the report."
              } else {
                stringResource(R.string.daily_ride_subtitle)
              },
            style = MaterialTheme.typography.bodyMedium,
            color = StarDust3,
          )
        }
      }

      Spacer(modifier = Modifier.height(16.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text =
            if (daily.mystery) {
              "Hidden asset · ${daily.range.label} track"
            } else {
              "Today: ${daily.asset.name} (${daily.asset.symbol})"
            },
          style = MaterialTheme.typography.labelLarge,
          color = MoonLight,
          modifier = Modifier.testTag("daily_ride_footer_label"),
        )
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
          contentDescription = "Open daily ride",
          tint = GeckoGreen,
        )
      }
      Spacer(modifier = Modifier.height(8.dp))
      var nextCourseCountdown by remember(daily.date) { mutableStateOf(nextDailyCourseCountdown()) }
      LaunchedEffect(daily.date) {
        while (true) {
          nextCourseCountdown = nextDailyCourseCountdown()
          delay(1_000L)
        }
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "Daily streak · $streakCount ${if (streakCount == 1) "day" else "days"}",
          style = MaterialTheme.typography.labelSmall,
          color = Lambo,
        )
        Text(
          text = "Next course in $nextCourseCountdown",
          style = MaterialTheme.typography.labelSmall.tabular,
          color = StarDust3,
        )
      }
    }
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
    shape = RoundedCornerShape(16.dp),
    color = StarDust9,
    border = BorderStroke(1.dp, StarDust7),
    tonalElevation = 0.dp,
    shadowElevation = 0.dp,
    modifier =
      Modifier
        .width(204.dp)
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
        AssetLogoAvatar(
          logoUrl = asset.logoUrl,
          symbol = asset.symbol,
          accent = accent,
          size = 36.dp,
        )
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
    drawLine(
      color = sledColor,
      start = Offset(w * 0.16f, h * 0.78f),
      end = Offset(w * 0.82f, h * 0.72f),
      strokeWidth = h * 0.08f,
      cap = StrokeCap.Round,
    )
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
