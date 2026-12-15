package app.tailride.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tailride.core.AssetRef
import app.tailride.core.DailyChallenge
import app.tailride.core.TimeRange
import app.tailride.core.WalletState
import app.tailride.core.fullRangeLabel
import app.tailride.data.CourseLoadResult
import app.tailride.data.RemoteState
import app.tailride.ui.MainUiState
import app.tailride.ui.components.AssetLogoAvatar
import app.tailride.ui.components.AttributionFooter
import app.tailride.ui.components.SampleSnapshotBanner
import app.tailride.ui.components.TrailheadAppHeader
import app.tailride.ui.components.TrailheadButton
import app.tailride.ui.components.TrailheadButtonVariant
import app.tailride.ui.components.TrailheadRevealStamp
import app.tailride.ui.components.TrailheadRider
import app.tailride.ui.components.TransportStateCard
import app.tailride.ui.sound.LocalTrailheadSound
import app.tailride.ui.sound.TrailheadSound
import app.tailride.ui.theme.LocalReduceMotion
import app.tailride.ui.theme.TailColors
import app.tailride.ui.theme.TrailheadElevation
import app.tailride.ui.theme.TrailheadMotion
import app.tailride.ui.theme.TrailheadRadii
import app.tailride.ui.theme.TrailheadSpacing
import app.tailride.ui.theme.TrailheadType
import app.tailride.ui.theme.assetAccentForKey
import app.tailride.ui.theme.dashedRoundBorder
import app.tailride.ui.theme.hardOffsetShadow
import app.tailride.ui.theme.minTouchTarget
import com.example.BuildConfig
import com.example.R
import java.util.Locale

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
  loadCourse: suspend (String, TimeRange, Boolean) -> CourseLoadResult = { _, _, _ ->
    CourseLoadResult.Offline
  },
  modifier: Modifier = Modifier,
) {
  val isSeekerHolder = (walletState as? WalletState.Connected)?.isSeekerHolder == true
  val isSearching = uiState.searchQuery.isNotBlank()
  val hasOnchainOnScreen =
    ((uiState.searchState as? RemoteState.Success)?.data?.any { it.isOnchain } == true) ||
      ((uiState.featuredState as? RemoteState.Success)?.data?.any { it.isOnchain } == true) ||
      ((uiState.dailyState as? RemoteState.Success)?.data?.asset?.isOnchain == true)

  Column(
    modifier = modifier.fillMaxSize().background(TailColors.tokens.page),
  ) {
    LazyColumn(
      modifier = Modifier.weight(1f).fillMaxWidth(),
      contentPadding = PaddingValues(horizontal = TrailheadSpacing.screenX, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(TrailheadSpacing.screenGap),
    ) {
      item {
        TrailheadAppHeader(
          brand = stringResource(R.string.app_name).lowercase(),
          tagline = "Pick a trail",
          walletState = walletState,
          onWalletClick = onWalletClick,
        )
      }

      if (BuildConfig.USE_FIXTURES) {
        item { SampleSnapshotBanner() }
      }

      if (isSearching) {
        item {
          SearchBarField(
            query = uiState.searchQuery,
            onQueryChanged = onSearchQueryChanged,
            focusRequest = focusSearchRequest,
          )
        }
        item {
          SectionHead(left = "Search results", right = null)
        }
        when (val searchState = uiState.searchState) {
          null,
          is RemoteState.Loading -> {
            item {
              Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                contentAlignment = Alignment.Center,
              ) {
                CircularProgressIndicator(
                  color = TailColors.tokens.sky,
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
          DailyTicketSection(
            dailyState = uiState.dailyState,
            streakCount = dailyStreakCount,
            isSeekerHolder = isSeekerHolder,
            hasGoldenRiderUnlocked = hasGoldenRiderUnlocked,
            onRetry = onRetryHome,
            onOpenGarage = onDailyClick,
            loadCourse = loadCourse,
          )
        }

        item {
          SearchBarField(
            query = uiState.searchQuery,
            onQueryChanged = onSearchQueryChanged,
            focusRequest = focusSearchRequest,
          )
        }

        item {
          SectionHead(left = "Trail markers", right = "fresh today →")
        }

        item {
          FeaturedTrailsRow(
            state = uiState.featuredState,
            onRetry = onRetryHome,
            onAssetClick = onAssetClick,
            loadCourse = loadCourse,
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(26.dp))

    AttributionFooter(showGeckoTerminal = hasOnchainOnScreen)
  }
}

@Composable
private fun SectionHead(left: String, right: String?) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      left.uppercase(),
      style = TrailheadType.label.copy(letterSpacing = 1.8.sp),
      color = TailColors.tokens.ink2,
    )
    if (right != null) {
      Text(right, style = TrailheadType.handNote, color = TailColors.tokens.handInk)
    }
  }
}

@Composable
private fun DailyTicketSection(
  dailyState: RemoteState<DailyChallenge>,
  streakCount: Int,
  isSeekerHolder: Boolean,
  hasGoldenRiderUnlocked: Boolean,
  onRetry: () -> Unit,
  onOpenGarage: (key: String, range: TimeRange, mystery: Boolean) -> Unit,
  loadCourse: suspend (String, TimeRange, Boolean) -> CourseLoadResult,
) {
  when (dailyState) {
    is RemoteState.Loading -> {
      TicketLoading()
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
      DailyTicket(
        daily = dailyState.data,
        streakCount = streakCount,
        isSeekerHolder = isSeekerHolder,
        hasGoldenRiderUnlocked = hasGoldenRiderUnlocked,
        onOpenGarage = { onOpenGarage(dailyState.data.key, dailyState.data.range, dailyState.data.mystery) },
        loadCourse = loadCourse,
      )
    }
  }
}

@Composable
private fun TicketLoading() {
  Box(
    modifier =
      Modifier
        .fillMaxWidth()
        .height(220.dp)
        .clip(RoundedCornerShape(TrailheadRadii.card))
        .background(TailColors.tokens.ticket1)
        .border(2.dp, TailColors.tokens.lineStrong, RoundedCornerShape(TrailheadRadii.card)),
    contentAlignment = Alignment.Center,
  ) {
    CircularProgressIndicator(color = TailColors.tokens.forest)
  }
}

@Composable
private fun DailyTicket(
  daily: DailyChallenge,
  streakCount: Int,
  isSeekerHolder: Boolean,
  hasGoldenRiderUnlocked: Boolean,
  onOpenGarage: () -> Unit,
  loadCourse: suspend (String, TimeRange, Boolean) -> CourseLoadResult,
) {
  val tokens = TailColors.tokens
  var torn by remember(daily.key, daily.mystery) { mutableStateOf(false) }
  var routeFacts by remember(daily.key, torn) { mutableStateOf<String?>(null) }
  val sound = LocalTrailheadSound.current
  val shape = RoundedCornerShape(TrailheadRadii.card)
  val headline = if (daily.mystery) "Mystery ride," else "${daily.asset.name},"
  val emphasis = "${daily.range.fullRangeLabel()}."
  val sub =
    if (daily.mystery) {
      "No ticker. The reveal comes at the finish."
    } else {
      "${daily.asset.symbol} · ${daily.asset.kind.displayLabel}"
    }
  val tornSub =
    if (torn) {
      routeFacts ?: "Route details in Base camp."
    } else {
      sub
    }
  val ticketNumber = dayOfYearOf(daily.date)

  LaunchedEffect(torn, daily.key, daily.range, daily.mystery) {
    if (!torn) {
      routeFacts = null
    } else {
      routeFacts =
        when (val result = loadCourse(daily.key, daily.range, daily.mystery)) {
          is CourseLoadResult.Success ->
            "${result.loaded.course.hazards.size} hazards · ${result.loaded.course.checkpoints.size} camps"
          else -> null
        }
    }
  }

  LaunchedEffect(torn) {
    if (torn) {
      kotlinx.coroutines.delay(TrailheadMotion.CHIME_DELAY_MS)
      sound?.play(TrailheadSound.CHIME)
    }
  }

  val openTicket: () -> Unit = {
    if (!torn) {
      sound?.play(TrailheadSound.TEAR)
      torn = true
    } else {
      sound?.play(TrailheadSound.WHOOSH)
      onOpenGarage()
    }
  }

  Box(
    modifier =
      Modifier
        .fillMaxWidth()
        .testTag("daily_ride_card")
        .hardOffsetShadow(
          color = tokens.shadow,
          cornerRadius = TrailheadRadii.card,
          offsetX = 0.dp,
          offsetY = TrailheadElevation.cardY,
        ),
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .clip(shape)
          .background(Brush.linearGradient(listOf(tokens.ticket1, tokens.ticket2)))
          .border(2.dp, tokens.lineStrong, shape),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Box(
          modifier =
            Modifier
              .clip(RoundedCornerShape(TrailheadRadii.stamp))
              .background(tokens.clay)
              .padding(horizontal = 8.dp, vertical = 5.dp),
        ) {
          Text(
            if (torn) "Trail opened" else "Today's expedition",
            style = TrailheadType.ticketBadge,
            color = tokens.btnClayInk,
          )
        }
        if (ticketNumber != null || hasGoldenRiderUnlocked) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            if (hasGoldenRiderUnlocked) {
              Text(
                if (isSeekerHolder) "Seeker Genesis" else "Golden rider",
                style = TrailheadType.trailCardAction,
                color = tokens.clay,
                maxLines = 1,
              )
            }
            if (ticketNumber != null) {
              Text(
                "No. ${ticketNumber.toString().padStart(3, '0')}",
                style = TrailheadType.ticketBadge,
                color = tokens.ink2,
                maxLines = 1,
              )
            }
          }
        }
      }

      Column(
        modifier =
          Modifier
            .clickable(onClick = openTicket)
            .padding(start = 14.dp, end = 14.dp, top = 4.dp),
      ) {
        Text(
          headline,
          style = TrailheadType.ticketHeadline,
          color = tokens.ink,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(emphasis, style = TrailheadType.ticketHeadline, color = tokens.clay)
        Text(
          tornSub,
          style = TrailheadType.ticketSub,
          color = tokens.ink2,
          modifier = Modifier.padding(top = 6.dp),
        )
      }

      Box(modifier = Modifier.fillMaxWidth().height(100.dp).padding(top = 4.dp)) {
        Box(
          modifier =
            Modifier
              .align(Alignment.TopEnd)
              .padding(top = 10.dp, end = 26.dp)
              .size(30.dp)
              .clip(CircleShape)
              .background(tokens.sun)
              .border(2.dp, tokens.lineStrong, CircleShape),
        )
        Image(
          painter = androidx.compose.ui.res.painterResource(R.drawable.ridge_soft),
          contentDescription = null,
          contentScale = ContentScale.FillBounds,
          colorFilter = ColorFilter.tint(tokens.ticketHill),
          modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(62.dp),
        )
        Row(
          modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = 6.dp),
          verticalAlignment = Alignment.Bottom,
        ) {
          Spacer(modifier = Modifier.weight(0.32f))
          TrailheadRider(modifier = Modifier.size(width = 52.dp, height = 42.dp))
          Spacer(modifier = Modifier.weight(0.68f))
        }
        TrailheadRevealStamp(
          visible = torn,
          text = "Opened",
          modifier = Modifier.align(Alignment.TopEnd).padding(top = 40.dp, end = 12.dp),
        )
      }

      TicketPerforation(torn = torn)

      Row(
        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        TrailheadButton(
          text = if (torn) "Head out" else "Reveal & ride",
          onClick = openTicket,
          variant = TrailheadButtonVariant.FOREST,
          modifier = Modifier.weight(1f),
          testTag = "daily_ride_start_button",
        )
        StreakNote(count = streakCount)
      }

      TicketBarcode()
    }
  }
}

@Composable
private fun StreakNote(count: Int) {
  Column(
    modifier = Modifier.rotate(-3f).padding(start = 6.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      StreakFlame()
      Spacer(modifier = Modifier.width(2.dp))
      Text(
        "${count} ${if (count == 1) "day" else "days"}",
        style = TrailheadType.streakValue,
        color = TailColors.tokens.ink,
      )
    }
    Text("streak", style = TrailheadType.streakLabel, color = TailColors.tokens.ink2)
  }
}

@Composable
private fun StreakFlame(modifier: Modifier = Modifier) {
  val reduceMotion = LocalReduceMotion.current
  val transition = rememberInfiniteTransition(label = "streak_flame")
  val flickerRaw by
    transition.animateFloat(
      initialValue = 0.82f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 1100),
        repeatMode = RepeatMode.Reverse,
      ),
      label = "flame_flicker",
    )
  val flicker = if (reduceMotion) 1f else flickerRaw
  Icon(
    imageVector = Icons.Rounded.LocalFireDepartment,
    contentDescription = null,
    tint = TailColors.tokens.clay,
    modifier =
      modifier
        .size(15.dp)
        .graphicsLayer {
          scaleY = flicker
          transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
        },
  )
}

@Composable
private fun TicketPerforation(torn: Boolean) {
  val tokens = TailColors.tokens
  Canvas(modifier = Modifier.fillMaxWidth().height(16.dp)) {
    val cy = size.height / 2f
    val lineColor = if (torn) tokens.clay else tokens.dashSoft
    drawLine(
      color = lineColor,
      start = Offset(10.dp.toPx(), cy),
      end = Offset(size.width - 10.dp.toPx(), cy),
      strokeWidth = 2.dp.toPx(),
      pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
    )
    drawCircle(color = tokens.surf2, radius = 8.dp.toPx(), center = Offset(0f, cy))
    drawCircle(
      color = tokens.lineStrong,
      radius = 8.dp.toPx(),
      center = Offset(0f, cy),
      style = Stroke(width = 2.dp.toPx()),
    )
    drawCircle(color = tokens.surf2, radius = 8.dp.toPx(), center = Offset(size.width, cy))
    drawCircle(
      color = tokens.lineStrong,
      radius = 8.dp.toPx(),
      center = Offset(size.width, cy),
      style = Stroke(width = 2.dp.toPx()),
    )
  }
}

@Composable
private fun TicketBarcode() {
  val ink = TailColors.tokens.ink
  Canvas(
    modifier =
      Modifier
        .fillMaxWidth()
        .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 10.dp)
        .height(16.dp),
  ) {
    val pattern = floatArrayOf(2f, 1f, 1f, 3f, 2f, 1f, 3f, 2f, 1f, 1f, 2f, 3f)
    val unit = 1.dp.toPx()
    var x = 0f
    var index = 0
    while (x < size.width) {
      val barWidth = pattern[index % pattern.size] * unit
      if (index % 2 == 0) {
        drawRect(
          color = ink.copy(alpha = 0.5f),
          topLeft = Offset(x, 0f),
          size = Size(barWidth.coerceAtMost(size.width - x), size.height),
        )
      }
      x += barWidth
      index++
    }
  }
}

@Composable
private fun FeaturedTrailsRow(
  state: RemoteState<List<AssetRef>>,
  onRetry: () -> Unit,
  onAssetClick: (AssetRef) -> Unit,
  loadCourse: suspend (String, TimeRange, Boolean) -> CourseLoadResult,
) {
  when (state) {
    is RemoteState.Loading -> {
      Box(
        modifier = Modifier.fillMaxWidth().height(120.dp),
        contentAlignment = Alignment.Center,
      ) {
        CircularProgressIndicator(
          color = TailColors.tokens.sky,
          modifier = Modifier.testTag("featured_loading_indicator"),
        )
      }
    }
    is RemoteState.Empty,
    is RemoteState.Offline,
    is RemoteState.RateLimited,
    is RemoteState.ServerError -> {
      TransportStateCard(
        state = state,
        emptyMessage = "No featured rides are available right now.",
        onRetry = onRetry,
        testTag = "featured_transport_state",
      )
    }
    is RemoteState.Success -> {
      Row(
        modifier = Modifier.fillMaxWidth().testTag("featured_rides_row"),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        state.data.take(2).forEach { asset ->
          TrailMarkerCard(
            asset = asset,
            onClick = { onAssetClick(asset) },
            loadCourse = loadCourse,
            modifier = Modifier.weight(1f),
          )
        }
      }
    }
  }
}

@Composable
private fun TrailMarkerCard(
  asset: AssetRef,
  onClick: () -> Unit,
  loadCourse: suspend (String, TimeRange, Boolean) -> CourseLoadResult,
  modifier: Modifier = Modifier,
) {
  val tokens = TailColors.tokens
  val sound = LocalTrailheadSound.current
  val shape = RoundedCornerShape(TrailheadRadii.cardCompact)
  val accent = assetAccentForKey(asset.assetKey)
  var sparkline by remember(asset.assetKey) { mutableStateOf<FloatArray?>(null) }
  LaunchedEffect(asset.assetKey) {
    val result = loadCourse(asset.assetKey, TimeRange.D30, false)
    if (result is CourseLoadResult.Success) {
      val prices = result.loaded.course.binPrices
      sparkline =
        if (prices.size >= 2) {
          FloatArray(prices.size) { prices[it].toFloat() }
        } else {
          result.loaded.course.y
        }
    }
  }
  Column(
    modifier =
      modifier
        .minTouchTarget()
        .clip(shape)
        .background(tokens.surf)
        .border(2.dp, tokens.lineStrong, shape)
        .hardOffsetShadow(tokens.shadow, TrailheadRadii.cardCompact, 2.dp, 3.dp)
        .clickable(
          role = androidx.compose.ui.semantics.Role.Button,
          onClick = {
            sound?.play(TrailheadSound.BLIP)
            onClick()
          },
        )
        .padding(10.dp)
        .testTag("featured_card_${asset.id}"),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .height(42.dp)
          .clip(RoundedCornerShape(9.dp))
          .background(tokens.surf2),
      contentAlignment = Alignment.Center,
    ) {
      Canvas(modifier = Modifier.fillMaxWidth().height(42.dp)) {
        val points = sparkline
        if (points == null || points.size < 2) {
          drawLine(
            color = tokens.ink2.copy(alpha = 0.28f),
            start = Offset(8.dp.toPx(), size.height / 2f),
            end = Offset(size.width - 8.dp.toPx(), size.height / 2f),
            strokeWidth = 1.5.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())),
          )
        } else {
          var min = Float.POSITIVE_INFINITY
          var max = Float.NEGATIVE_INFINITY
          points.forEach {
            min = minOf(min, it)
            max = maxOf(max, it)
          }
          val span = (max - min).coerceAtLeast(1e-4f)
          val padX = 8.dp.toPx()
          val padY = 7.dp.toPx()
          val width = (size.width - padX * 2f).coerceAtLeast(1f)
          val height = (size.height - padY * 2f).coerceAtLeast(1f)
          val path = Path()
          points.forEachIndexed { index, value ->
            val px = padX + width * index / (points.size - 1)
            val py = padY + height * (1f - (value - min) / span)
            if (index == 0) path.moveTo(px, py) else path.lineTo(px, py)
          }
          drawPath(
            path = path,
            color = if (points.last() >= points.first()) tokens.moss else tokens.clay,
            style = Stroke(
              width = 2.dp.toPx(),
              cap = StrokeCap.Round,
              join = StrokeJoin.Round,
            ),
          )
        }
      }
    }
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
      AssetLogoAvatar(
        logoUrl = asset.logoUrl,
        symbol = asset.symbol,
        accent = accent,
        size = 32.dp,
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          asset.name,
          style = TrailheadType.trailCardTitle,
          color = tokens.ink,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          "${asset.symbol} · ${asset.kind.displayLabel}".uppercase(),
          style = TrailheadType.trailCardMeta,
          color = tokens.ink2,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
    Text("Explore →", style = TrailheadType.trailCardAction, color = tokens.clay)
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
  val tokens = TailColors.tokens
  val shape = RoundedCornerShape(16.dp)
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = 48.dp)
        .hardOffsetShadow(tokens.shadow, 16.dp, 2.dp, 3.dp)
        .clip(shape)
        .background(tokens.surf)
        .border(2.dp, tokens.lineStrong, shape)
        .padding(start = 16.dp, end = if (query.isNotEmpty()) 4.dp else 16.dp)
        .testTag("home_search_field"),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = Icons.Rounded.Search,
      contentDescription = "Search",
      tint = tokens.ink2,
      modifier = Modifier.size(18.dp),
    )
    Spacer(modifier = Modifier.width(10.dp))
    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
      if (query.isEmpty()) {
        Text(
          text = "Find your trail: coins, tokens, stocks…",
          style = TrailheadType.search,
          color = tokens.ink2,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      BasicTextField(
        value = query,
        onValueChange = onQueryChanged,
        singleLine = true,
        textStyle = TrailheadType.search.copy(color = tokens.ink),
        cursorBrush = SolidColor(tokens.clay),
        modifier = Modifier.fillMaxWidth().focusRequester(focusRequester).testTag("home_search_input"),
      )
    }
    if (query.isNotEmpty()) {
      IconButton(
        onClick = { onQueryChanged("") },
        modifier = Modifier.size(44.dp).testTag("home_search_clear"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Close,
          contentDescription = "Clear search",
          tint = tokens.ink2,
        )
      }
    }
  }
}

@Composable
private fun SearchResultCard(
  asset: AssetRef,
  onClick: () -> Unit,
) {
  val tokens = TailColors.tokens
  val sound = LocalTrailheadSound.current
  val accent = assetAccentForKey(asset.assetKey)
  val shape = RoundedCornerShape(TrailheadRadii.cardCompact)
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .minTouchTarget()
        .clip(shape)
        .background(tokens.surf)
        .border(1.5.dp, tokens.lineStrong, shape)
        .clickable(
          role = androidx.compose.ui.semantics.Role.Button,
          onClick = {
            sound?.play(TrailheadSound.BLIP)
            onClick()
          },
        )
        .testTag("search_result_${asset.assetKey}")
        .padding(horizontal = 10.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    AssetLogoAvatar(
      logoUrl = asset.logoUrl,
      symbol = asset.symbol,
      accent = accent,
      size = 32.dp,
    )
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = asset.name,
        style = TrailheadType.trailCardTitle,
        color = tokens.ink,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          "${asset.symbol} · ${asset.kind.displayLabel}".uppercase(),
          style = TrailheadType.trailCardMeta,
          color = tokens.ink2,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        val addr = asset.address
        if (!addr.isNullOrBlank() && addr.length > 10) {
          Text(
            text = "${addr.take(4)}...${addr.takeLast(4)}",
            style = TrailheadType.trailCardMeta,
            color = tokens.ink2,
            maxLines = 1,
          )
        }
      }
    }
    Text(
      text = asset.kind.displayLabel,
      style = TrailheadType.trailCardAction,
      color = accent,
    )
  }
}

private fun dayOfYearOf(date: String): Int? {
  val parsed =
    runCatching {
      java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US)
        .apply {
          isLenient = false
          timeZone = java.util.TimeZone.getTimeZone("UTC")
        }
        .parse(date.take(10))
    }.getOrNull() ?: return null
  return java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
    time = parsed
  }.get(java.util.Calendar.DAY_OF_YEAR)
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
