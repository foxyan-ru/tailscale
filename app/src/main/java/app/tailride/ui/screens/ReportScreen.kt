package app.tailride.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.tailride.core.AssetKind
import app.tailride.core.AssetRef
import app.tailride.core.EndReason
import app.tailride.core.LeaderboardEntry
import app.tailride.core.PaperPosition
import app.tailride.core.RideResult
import app.tailride.core.RideVerdict
import app.tailride.core.TimeRange
import app.tailride.core.WalletState
import app.tailride.core.fullRangeLabel
import app.tailride.core.outcomeHeadline
import app.tailride.core.perfectLandingLabel
import app.tailride.core.pointCountLabel
import app.tailride.core.shortOutcomeLabel
import app.tailride.core.signedPercentLabel
import app.tailride.data.RemoteState
import app.tailride.ui.PaperBuyOutcome
import app.tailride.ui.PaperPriceResult
import app.tailride.ui.SealRideOutcome
import app.tailride.ui.components.AttributionFooter
import app.tailride.ui.components.CourseTerrainPreview
import app.tailride.ui.components.LeaderboardPanel
import app.tailride.ui.components.PaperBuySheet
import app.tailride.ui.components.SampleSnapshotBanner
import app.tailride.ui.components.TailrideButton
import app.tailride.ui.components.TrailheadButton
import app.tailride.ui.components.TrailheadButtonVariant
import app.tailride.ui.components.TrailheadFieldNote
import app.tailride.ui.components.TrailheadRouteChips
import app.tailride.ui.components.TrailheadSealSticker
import app.tailride.ui.components.TrailheadVerdictStamp
import app.tailride.ui.share.ShareCardRenderer
import app.tailride.ui.sound.LocalTrailheadSound
import app.tailride.ui.sound.TrailheadSound
import app.tailride.ui.theme.LocalReduceMotion
import app.tailride.ui.theme.MotionTokens
import app.tailride.ui.theme.TailColors
import app.tailride.ui.theme.TrailheadElevation
import app.tailride.ui.theme.TrailheadInvariant
import app.tailride.ui.theme.TrailheadRadii
import app.tailride.ui.theme.TrailheadType
import app.tailride.ui.theme.TailrideTheme
import app.tailride.ui.theme.dashedRoundBorder
import app.tailride.ui.theme.hardOffsetShadow
import app.tailride.ui.theme.minTouchTarget
import app.tailride.ui.theme.tabular
import com.example.R
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ReportScreen(
  rideId: String,
  loadRideResult: suspend (String) -> RideResult?,
  walletState: WalletState,
  onConnectWallet: () -> Unit,
  onSealRide: suspend (String) -> SealRideOutcome,
  onLoadLeaderboard: suspend (String) -> RemoteState<List<LeaderboardEntry>>,
  onLoadPaperBuyPrice: suspend (String) -> PaperPriceResult,
  onPaperBuy: suspend (String, Double, Double) -> PaperBuyOutcome,
  hasGoldenRiderUnlocked: Boolean,
  onRideAgain: (assetKey: String, rangeCode: String, rookieAssist: Boolean) -> Unit,
  onDone: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var rideResult by remember(rideId) { mutableStateOf<RideResult?>(null) }
  var isLoading by remember(rideId) { mutableStateOf(true) }

  LaunchedEffect(rideId) {
    isLoading = true
    rideResult = loadRideResult(rideId)
    isLoading = false
  }

  if (isLoading) {
    Box(
      modifier = modifier.fillMaxSize().background(TailColors.tokens.page),
      contentAlignment = Alignment.Center,
    ) {
      CircularProgressIndicator(color = TailColors.tokens.sun)
    }
    return
  }

  val result = rideResult
  if (result == null) {
    Column(
      modifier = modifier.fillMaxSize().background(TailColors.tokens.page).padding(24.dp),
      verticalArrangement = Arrangement.Center,
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = stringResource(R.string.report_not_found),
        style = TrailheadType.postcardHeadline,
        color = TailColors.tokens.ink,
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(16.dp))
      TailrideButton(text = stringResource(R.string.report_back_to_home), onClick = onDone)
    }
    return
  }

  ReportContent(
    result = result,
    walletState = walletState,
    onConnectWallet = onConnectWallet,
    onSealRide = { onSealRide(rideId) },
    onLoadLeaderboard = onLoadLeaderboard,
    onLoadPaperBuyPrice = onLoadPaperBuyPrice,
    onPaperBuy = { amount, price -> onPaperBuy(rideId, amount, price) },
    hasGoldenRiderUnlocked = hasGoldenRiderUnlocked,
    onRideAgain = {
      onRideAgain(result.asset.assetKey, result.range.code, result.rookieAssist)
    },
    onDone = onDone,
    modifier = modifier,
  )
}

@Composable
private fun ReportContent(
  result: RideResult,
  walletState: WalletState,
  onConnectWallet: () -> Unit,
  onSealRide: suspend () -> SealRideOutcome,
  onLoadLeaderboard: suspend (String) -> RemoteState<List<LeaderboardEntry>>,
  onLoadPaperBuyPrice: suspend (String) -> PaperPriceResult,
  onPaperBuy: suspend (Double, Double) -> PaperBuyOutcome,
  hasGoldenRiderUnlocked: Boolean,
  onRideAgain: () -> Unit,
  onDone: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val reduceMotion = LocalReduceMotion.current
  val tokens = TailColors.tokens
  val sound = LocalTrailheadSound.current
  var leaderboardState by remember(result.courseHash) {
    mutableStateOf<RemoteState<List<LeaderboardEntry>>>(RemoteState.Loading)
  }
  var isSealed by remember(result.rideId) { mutableStateOf(result.sealedSignature != null) }
  var paperPriceState by remember(result.asset.assetKey) {
    mutableStateOf<PaperPriceResult?>(null)
  }
  var showPaperBuySheet by remember(result.rideId) { mutableStateOf(false) }
  var reopenPaperBuyAfterConnect by remember(result.rideId) { mutableStateOf(false) }
  var resumeSealAfterConnect by remember(result.rideId) { mutableStateOf(false) }
  var savedPaperPosition by remember(result.rideId) { mutableStateOf<PaperPosition?>(null) }
  var isSharing by remember { mutableStateOf(false) }
  var isSealing by remember(result.rideId) { mutableStateOf(false) }
  var sealError by remember(result.rideId) { mutableStateOf<String?>(null) }
  var sealedRank by remember(result.rideId) { mutableStateOf<Int?>(null) }
  var selectedPaperUsd by remember(result.rideId) { mutableStateOf(50.0) }
  val endedAtStart = result.survivalPct < 3

  LaunchedEffect(result.courseHash, isSealed, endedAtStart) {
    leaderboardState =
      if (endedAtStart || result.courseHash.isBlank()) RemoteState.Empty
      else onLoadLeaderboard(result.courseHash)
  }
  LaunchedEffect(result.asset.assetKey, endedAtStart) {
    if (!endedAtStart) paperPriceState = onLoadPaperBuyPrice(result.asset.assetKey)
  }
  LaunchedEffect(walletState, reopenPaperBuyAfterConnect) {
    if (reopenPaperBuyAfterConnect && walletState is WalletState.Connected) {
      reopenPaperBuyAfterConnect = false
      showPaperBuySheet = true
    }
  }

  if (endedAtStart) {
    Column(
      modifier = modifier.fillMaxSize().background(tokens.page).padding(24.dp),
      verticalArrangement = Arrangement.Center,
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = stringResource(R.string.report_early_ending),
        style = TrailheadType.postcardHeadline,
        color = tokens.ink,
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(16.dp))
      TailrideButton(
        text = stringResource(R.string.report_ride_again),
        onClick = onRideAgain,
        testTag = "report_early_ride_again",
      )
    }
    return
  }

  val shareRide: () -> Unit = {
    if (!isSharing) {
      isSharing = true
      scope.launch {
        try {
          ShareCardRenderer.renderAndShare(context, result)
        } finally {
          isSharing = false
        }
      }
    }
  }

  val sealRide: () -> Unit = {
    if (walletState !is WalletState.Connected) {
      resumeSealAfterConnect = true
      onConnectWallet()
    } else if (!isSealing) {
      isSealing = true
      sealError = null
      scope.launch {
        try {
          when (val outcome = onSealRide()) {
            is SealRideOutcome.Success -> {
              isSealed = true
              sealedRank = outcome.rank
              sound?.play(TrailheadSound.STAMP)
            }
            is SealRideOutcome.Failure -> sealError = outcome.message
          }
        } catch (error: Throwable) {
          sealError = error.message ?: context.getString(R.string.report_seal_error_fallback)
        } finally {
          isSealing = false
        }
      }
    }
  }

  LaunchedEffect(walletState, resumeSealAfterConnect) {
    if (resumeSealAfterConnect && walletState is WalletState.Connected) {
      resumeSealAfterConnect = false
      sealRide()
    }
  }

  var confettiProgress by remember(result.rideId) { mutableStateOf(0f) }
  LaunchedEffect(result.rideId, result.survivalPct, reduceMotion) {
    if (result.survivalPct == 100 && !reduceMotion) {
      val start = System.currentTimeMillis()
      while (confettiProgress < 1f) {
        val elapsed = (System.currentTimeMillis() - start).toFloat()
        confettiProgress = (elapsed / MotionTokens.DURATION_CONFETTI_MS).coerceIn(0f, 1f)
        delay(16L)
      }
    }
  }

  Box(modifier = modifier.fillMaxSize().background(tokens.page)) {
    Column(modifier = Modifier.fillMaxSize()) {
      ReportTopBar(isSharing = isSharing, onClose = onDone, onShare = shareRide)

      Column(
        modifier =
          Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 4.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Column(
          modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(13.dp),
        ) {
          if (result.isSavedSnapshot || result.isSampleSnapshot) {
            SampleSnapshotBanner(
              dateLabel = result.snapshotDateLabel,
              isSavedSnapshot = result.isSavedSnapshot,
              modifier = Modifier.fillMaxWidth(),
            )
          }

          PostcardCard(result = result, isSealed = isSealed)

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            TrailheadVerdictStamp(result.verdict.title)
            Text(
              if (result.fullRangeStats) "full range" else "saved stats",
              style = TrailheadType.handNote,
              color = tokens.ink2,
            )
          }

          FullRangeNotes(result = result)

          if (result.hazardsTotal > 0) {
            HazardRecap(result = result)
          }

          SealSection(
            walletState = walletState,
            isSealed = isSealed,
            isSealing = isSealing,
            sealedRank = sealedRank,
            sealError = sealError,
            onAction = sealRide,
          )

          PaperBuySection(
            selectedUsd = selectedPaperUsd,
            onSelectUsd = {
              sound?.play(TrailheadSound.BLIP)
              selectedPaperUsd = it
            },
            paperPriceState = paperPriceState,
            onOpenSheet = { showPaperBuySheet = true },
          )

          savedPaperPosition?.let { position ->
            PocketChip(position = position)
          }

          TailrideButton(
            text = "↻ Ride it again",
            onClick = {
              sound?.play(TrailheadSound.WHOOSH)
              onRideAgain()
            },
            testTag = "report_ride_again_button",
          )

          LeaderboardPanel(
            state = leaderboardState,
            userAddress = if (isSealed) (walletState as? WalletState.Connected)?.address else null,
            hasGoldenRiderUnlocked = hasGoldenRiderUnlocked,
          )

          Text(
            text = stringResource(R.string.disclaimer_nfa),
            style = TrailheadType.finePrint,
            color = tokens.ink2,
            modifier = Modifier.padding(top = 4.dp),
          )
        }
      }

      AttributionFooter(showGeckoTerminal = result.onchainDataPresent)
    }

    if (confettiProgress in 0.01f..0.99f) {
      ConfettiBurstOverlay(progress = confettiProgress, modifier = Modifier.fillMaxSize())
    }

    val availablePaperPrice = paperPriceState as? PaperPriceResult.Available
    if (showPaperBuySheet && availablePaperPrice != null) {
      PaperBuySheet(
        assetName = result.asset.name,
        assetSymbol = result.asset.symbol,
        entryPriceUsd = availablePaperPrice.priceUsd,
        attribution = availablePaperPrice.attribution,
        initialAmountUsd = selectedPaperUsd,
        walletState = walletState,
        onDismiss = { showPaperBuySheet = false },
        onConnectWallet = {
          reopenPaperBuyAfterConnect = true
          showPaperBuySheet = false
          onConnectWallet()
        },
        onConfirm = { amount, price ->
          val outcome = onPaperBuy(amount, price)
          if (outcome is PaperBuyOutcome.Success) {
            savedPaperPosition = outcome.position
            sound?.play(TrailheadSound.COIN)
          }
          outcome
        },
      )
    }
  }
}

@Composable
private fun ReportTopBar(
  isSharing: Boolean,
  onClose: () -> Unit,
  onShare: () -> Unit,
) {
  val tokens = TailColors.tokens
  Box(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
    contentAlignment = Alignment.Center,
  ) {
    Row(
      modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier =
          Modifier
            .size(36.dp)
            .minTouchTarget()
            .clip(CircleShape)
            .background(tokens.surf)
            .border(2.dp, tokens.lineStrong, CircleShape)
            .clickable(
              role = androidx.compose.ui.semantics.Role.Button,
              onClickLabel = "Close ride report",
              onClick = onClose,
            )
            .semantics { contentDescription = "Close ride report" },
        contentAlignment = Alignment.Center,
      ) {
        Text("←", style = TrailheadType.button, color = tokens.ink)
      }
      Text(
        text = stringResource(R.string.report_title),
        style = TrailheadType.pageTitle,
        color = tokens.ink,
        textAlign = TextAlign.Center,
        modifier = Modifier.weight(1f),
      )
      IconButton(
        onClick = onShare,
        enabled = !isSharing,
        modifier = Modifier.size(44.dp).testTag("report_share_button"),
      ) {
        Icon(
          Icons.Rounded.Share,
          contentDescription = stringResource(R.string.report_share),
          tint = if (isSharing) tokens.ink2 else tokens.ink,
        )
      }
    }
  }
}

@Composable
private fun PostcardCard(result: RideResult, isSealed: Boolean) {
  val tokens = TailColors.tokens
  val shape = RoundedCornerShape(TrailheadRadii.card)
  val kicker =
    if (result.fullRangeStats) {
      "Ride report · ${result.asset.name} · ${result.range.fullRangeLabel()}"
    } else {
      "Ride report · ${result.asset.name} · saved stats"
    }
  val message =
    "You rode ${result.survivalPct}% of it. " +
      "${pointCountLabel(result.points)}, ${perfectLandingLabel(result.perfectLandings)}. " +
      (result.endMessage ?: result.verdict.summary)

  Box(
    modifier =
      Modifier
        .fillMaxWidth()
        .hardOffsetShadow(
          color = tokens.shadow,
          cornerRadius = TrailheadRadii.card,
          offsetX = TrailheadElevation.cardX,
          offsetY = TrailheadElevation.cardY,
        ),
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .clip(shape)
          .background(tokens.surf)
          .border(2.dp, tokens.lineStrong, shape)
          .padding(12.dp),
    ) {
      Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column(modifier = Modifier.weight(1f)) {
          Text(kicker.uppercase(), style = TrailheadType.postcardKicker, color = tokens.ink2)
          Text(
            result.outcomeHeadline(),
            style = TrailheadType.postcardHeadline,
            color = tokens.ink,
            modifier = Modifier.padding(top = 6.dp).testTag("report_verdict_title"),
          )
        }
        PostcardStamp(
          percent = result.survivalPct,
          modifier = Modifier.padding(start = 10.dp),
        )
      }

      Text(
        message,
        style = TrailheadType.postcardMessage,
        color = tokens.handInk,
        modifier = Modifier.padding(top = 8.dp),
      )
      Text(
        "— the tiny rider",
        style = TrailheadType.postcardSignature,
        color = tokens.clay,
        textAlign = TextAlign.End,
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
      )

      if (result.terrainX.size >= 2 && result.terrainY.size >= 2) {
        val progress =
          if (result.terrainX.size > 1) {
            (result.endBinIndex.toFloat() / (result.terrainX.size - 1)).coerceIn(0f, 1f)
          } else {
            0f
          }
        Box(
          modifier =
            Modifier
              .fillMaxWidth()
              .height(84.dp)
              .padding(top = 8.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(tokens.surf3)
              .border(1.5.dp, tokens.lineStrong, RoundedCornerShape(10.dp)),
        ) {
          CourseTerrainPreview(
            x = result.terrainX,
            y = result.terrainY,
            accent = tokens.mapInk,
            progressFraction = progress,
            crashAtProgress = result.endReason != EndReason.FINISHED,
            showGrain = true,
            modifier = Modifier.fillMaxSize(),
          )
        }
        Text(
          if (result.endReason == EndReason.FINISHED) {
            "Your run against the whole course. You reached the end of the trail."
          } else {
            "Your run against the whole course. The X is where you stopped; the rest of the trail is what you missed."
          },
          style = TrailheadType.figureCaption,
          color = tokens.ink2,
          modifier = Modifier.padding(top = 5.dp),
        )
      }

      TrailheadSealSticker(
        visible = isSealed,
        modifier = Modifier.align(Alignment.End).padding(top = 6.dp),
      )
    }
  }
}

@Composable
private fun PostcardStamp(percent: Int, modifier: Modifier = Modifier) {
  val tokens = TailColors.tokens
  Column(
    modifier =
      modifier
        .rotate(3f)
        .size(width = 58.dp, height = 68.dp)
        .background(TrailheadInvariant.postcardStampWash, RoundedCornerShape(3.dp))
        .dashedRoundBorder(color = tokens.clay, width = 2.dp, cornerRadius = 3.dp)
        .padding(4.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Text("$percent", style = TrailheadType.postcardStampNumber, color = tokens.clay)
    Text(
      "Tailride\npost",
      style = TrailheadType.postcardStampLabel,
      color = tokens.clay,
      textAlign = TextAlign.Center,
    )
  }
}

@Composable
private fun FullRangeNotes(result: RideResult) {
  val tokens = TailColors.tokens
  val worstInt = result.maxDropPct.roundToInt()
  val worstDropLabel = if (worstInt == 0) "0%" else "-${abs(worstInt)}%"
  val underwaterInt = result.daysUnderwaterPct.roundToInt()
  val rangeLabel = result.range.fullRangeLabel()

  Column(modifier = Modifier.fillMaxWidth()) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
      Text(
        if (result.fullRangeStats) "Field notes · full range" else "Saved stats from this ride",
        style = TrailheadType.label,
        color = tokens.ink2,
        modifier = Modifier.weight(1f),
      )
      Text(
        "You rode ${result.survivalPct}%",
        style = TrailheadType.handNote,
        color = tokens.clay,
      )
    }
    Row(
      modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      TrailheadFieldNote(
        key = "Return",
        value = signedPercentLabel(result.riddenReturnPct),
        sub = if (result.fullRangeStats) "over $rangeLabel" else "ridden part",
        background = tokens.sticky1,
        valueColor = if (result.riddenReturnPct >= 0) tokens.moss else tokens.clay,
        modifier = Modifier.weight(1f),
      )
      TrailheadFieldNote(
        key = "Worst dip",
        value = worstDropLabel,
        sub = "from the peak",
        background = tokens.sticky2,
        rotation = 0.6f,
        valueColor = if (worstInt == 0) tokens.ink else tokens.clay,
        modifier = Modifier.weight(1f),
      )
    }
    Row(
      modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      TrailheadFieldNote(
        key = "Best move",
        value = signedPercentLabel(result.bestMovePct),
        sub = "in one stretch",
        background = tokens.sticky3,
        rotation = -0.7f,
        valueColor = if (result.bestMovePct >= 0) tokens.moss else tokens.clay,
        modifier = Modifier.weight(1f),
      )
      TrailheadFieldNote(
        key = "Below start",
        value = "$underwaterInt%",
        sub = "of the range",
        background = tokens.sticky4,
        rotation = 0.4f,
        valueColor = tokens.ink,
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@Composable
private fun HazardRecap(result: RideResult) {
  if (result.hazardsTotal <= 0) return
  val tokens = TailColors.tokens
  val noun =
    if (result.hasLiquidityDrops) {
      stringResource(R.string.report_hazard_liquidity_drops)
    } else {
      stringResource(R.string.report_hazard_drops)
    }
  val recap =
    stringResource(R.string.report_hazard_cleared, result.hazardsCleared, result.hazardsTotal, noun)
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.Top,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Box(
      modifier =
        Modifier
          .padding(top = 5.dp)
          .size(7.dp)
          .clip(CircleShape)
          .background(tokens.clay),
    )
    Text(
      recap,
      style = TrailheadType.guideRowSub,
      color = tokens.ink2,
      modifier = Modifier.testTag("report_hazard_recap"),
    )
  }
}

@Composable
private fun SealSection(
  walletState: WalletState,
  isSealed: Boolean,
  isSealing: Boolean,
  sealedRank: Int?,
  sealError: String?,
  onAction: () -> Unit,
) {
  val tokens = TailColors.tokens
  val shape = RoundedCornerShape(TrailheadRadii.cardCompact)
  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(shape)
        .background(tokens.surf)
        .border(2.dp, tokens.lineStrong, shape)
        .padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(stringResource(R.string.report_seal_title), style = TrailheadType.toggleTitle, color = tokens.ink)
      Box(
        modifier =
          Modifier
            .clip(RoundedCornerShape(TrailheadRadii.stamp))
            .background(tokens.sun.copy(alpha = 0.22f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
      ) {
        Text(
          stringResource(R.string.report_message_signature),
          style = TrailheadType.stampStatus,
          color = tokens.ink,
        )
      }
    }
    Text(
      "Joins this trail's leaderboard. Free, no SOL needed.",
      style = TrailheadType.toggleSub,
      color = tokens.ink2,
    )
    if (isSealed) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.testTag("report_seal_badge"),
      ) {
        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(tokens.moss))
        Text(stringResource(R.string.report_sealed), color = tokens.moss, style = TrailheadType.stampStatus)
        sealedRank?.let { rank ->
          Text(stringResource(R.string.report_rank, rank), color = tokens.moss, style = TrailheadType.stampStatus)
        }
      }
    } else {
      TrailheadButton(
        text =
          when {
            isSealing -> stringResource(R.string.report_signing)
            walletState is WalletState.Connected -> stringResource(R.string.report_seal_action)
            else -> "Connect to seal"
          },
        onClick = onAction,
        enabled = !isSealing,
        variant = TrailheadButtonVariant.FOREST,
        testTag = "report_seal_button",
      )
    }
    sealError?.let { error ->
      Text(
        error,
        style = TrailheadType.guideRowSub,
        color = tokens.clay,
        modifier = Modifier.testTag("report_seal_error"),
      )
    }
  }
}

@Composable
private fun PaperBuySection(
  selectedUsd: Double,
  onSelectUsd: (Double) -> Unit,
  paperPriceState: PaperPriceResult?,
  onOpenSheet: () -> Unit,
) {
  val tokens = TailColors.tokens
  val shape = RoundedCornerShape(TrailheadRadii.cardCompact)
  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(shape)
        .background(tokens.surf)
        .border(2.dp, tokens.lineStrong, shape)
        .padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(stringResource(R.string.report_paper_buy_title), style = TrailheadType.toggleTitle, color = tokens.ink)
    Text(
      stringResource(R.string.report_paper_buy_body),
      style = TrailheadType.toggleSub,
      color = tokens.ink2,
    )
    TrailheadRouteChips(
      values = listOf("$10", "$50", "$100"),
      selected = "$${selectedUsd.toInt()}",
      onSelected = { label -> label.removePrefix("$").toDoubleOrNull()?.let(onSelectUsd) },
    )
    TrailheadButton(
      text =
        when (paperPriceState) {
          null -> stringResource(R.string.report_paper_checking)
          is PaperPriceResult.Available ->
            stringResource(R.string.report_paper_buy_cta, selectedUsd.toInt())
          is PaperPriceResult.Unavailable -> stringResource(R.string.report_paper_unavailable)
        },
      onClick = onOpenSheet,
      enabled = paperPriceState is PaperPriceResult.Available,
      variant = TrailheadButtonVariant.GHOST,
      testTag = "report_buy_button",
    )
    (paperPriceState as? PaperPriceResult.Unavailable)?.let { unavailable ->
      Text(
        stringResource(R.string.report_paper_disabled, unavailable.message),
        style = TrailheadType.guideRowSub,
        color = tokens.ink2,
        modifier = Modifier.testTag("report_buy_unavailable"),
      )
    }
  }
}

@Composable
private fun PocketChip(position: PaperPosition) {
  val tokens = TailColors.tokens
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .dashedRoundBorder(color = tokens.moss, width = 1.5.dp, cornerRadius = 10.dp)
        .padding(horizontal = 10.dp, vertical = 7.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Box(
      modifier =
        Modifier
          .size(14.dp)
          .clip(CircleShape)
          .background(tokens.sun)
          .border(1.dp, tokens.lineStrong, CircleShape),
    )
    Text(
      "${position.assetSymbol} · $${position.usdAmount.toInt()} paper position saved locally",
      style = TrailheadType.pocketChip,
      color = tokens.moss,
      maxLines = 2,
    )
  }
}

@Composable
private fun ConfettiBurstOverlay(
  progress: Float,
  modifier: Modifier = Modifier,
) {
  val tokens = TailColors.tokens
  val palette =
    remember(tokens) {
      listOf(tokens.moss, tokens.sun, tokens.sky, tokens.clay, tokens.forest2, tokens.sticky1)
    }
  Canvas(modifier = modifier) {
    val cx = size.width * 0.5f
    val cy = size.height * 0.28f
    val count = 54
    for (i in 0 until count) {
      val angle = (i * 137.5f) * (Math.PI / 180.0)
      val speed = 180f + (i % 7) * 55f
      val px = cx + (cos(angle) * speed * progress).toFloat()
      val py = cy + (sin(angle) * speed * progress + 360f * progress * progress).toFloat()
      val alpha = (1f - progress).coerceIn(0f, 1f)
      drawRect(
        color = palette[i % palette.size].copy(alpha = alpha),
        topLeft = Offset(px, py),
        size = Size(10f, 14f),
      )
    }
  }
}

private val previewRideResult =
  RideResult(
    rideId = "preview-ride",
    asset = AssetRef(kind = AssetKind.COIN, id = "stellar", name = "Stellar", symbol = "XLM"),
    range = TimeRange.D30,
    rookieAssist = true,
    survivalPct = 14,
    verdict = RideVerdict.BUMPY,
    maxDropPct = 32.0,
    riddenReturnPct = -17.0,
    daysUnderwaterPct = 92.0,
    bestMovePct = 9.0,
    hazardsCleared = 0,
    hazardsTotal = 0,
    perfectLandings = 2,
    crashes = 1,
    durationSec = 67,
    distanceMeters = 410,
    points = 320,
    endReason = EndReason.CRASH,
    completedAtMs = 0L,
    isSampleSnapshot = false,
    snapshotDateLabel = null,
  )

@androidx.compose.ui.tooling.preview.Preview(
  name = "Report 360dp",
  widthDp = 360,
  heightDp = 780,
  showBackground = true,
)
@androidx.compose.ui.tooling.preview.Preview(
  name = "Report 375dp",
  widthDp = 375,
  heightDp = 812,
  showBackground = true,
)
@androidx.compose.ui.tooling.preview.Preview(
  name = "Report 412dp",
  widthDp = 412,
  heightDp = 915,
  showBackground = true,
)
@androidx.compose.ui.tooling.preview.Preview(
  name = "Report font scale 2.0",
  widthDp = 375,
  heightDp = 812,
  fontScale = 2f,
  showBackground = true,
)
@Composable
private fun RideReportPreview() {
  CompositionLocalProvider(LocalReduceMotion provides true) {
    TailrideTheme {
      ReportContent(
        result = previewRideResult,
        walletState = WalletState.Disconnected,
        onConnectWallet = {},
        onSealRide = { SealRideOutcome.Failure("Preview") },
        onLoadLeaderboard = { RemoteState.Empty },
        onLoadPaperBuyPrice = { PaperPriceResult.Unavailable("Preview") },
        onPaperBuy = { _, _ -> PaperBuyOutcome.Failure("Preview") },
        hasGoldenRiderUnlocked = false,
        onRideAgain = {},
        onDone = {},
      )
    }
  }
}
