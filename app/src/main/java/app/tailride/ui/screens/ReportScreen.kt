package app.tailride.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tailride.core.AssetKind
import app.tailride.core.AssetRef
import app.tailride.core.EndReason
import app.tailride.core.LeaderboardEntry
import app.tailride.core.RideResult
import app.tailride.core.RideVerdict
import app.tailride.core.TimeRange
import app.tailride.core.WalletState
import app.tailride.core.fullRangeLabel
import app.tailride.core.outcomeHeadline
import app.tailride.core.shortOutcomeLabel
import app.tailride.core.signedPercentLabel
import app.tailride.core.survivalGaugeSweep
import app.tailride.data.RemoteState
import app.tailride.ui.PaperBuyOutcome
import app.tailride.ui.PaperPriceResult
import app.tailride.ui.SealRideOutcome
import app.tailride.ui.components.AssetLogoAvatar
import app.tailride.ui.components.AttributionFooter
import app.tailride.ui.components.LeaderboardPanel
import app.tailride.ui.components.PaperBuySheet
import app.tailride.ui.components.SampleSnapshotBanner
import app.tailride.ui.components.StatStripCell
import app.tailride.ui.components.StatStripDivider
import app.tailride.ui.components.TailrideButton
import app.tailride.ui.share.ShareCardRenderer
import app.tailride.ui.theme.BrightGreen
import app.tailride.ui.theme.Lambo
import app.tailride.ui.theme.LocalReduceMotion
import app.tailride.ui.theme.MotionTokens
import app.tailride.ui.theme.Pink
import app.tailride.ui.theme.Purple
import app.tailride.ui.theme.Sky
import app.tailride.ui.theme.TailColors
import app.tailride.ui.theme.TailrideTheme
import app.tailride.ui.theme.Yellow
import app.tailride.ui.theme.assetAccentForKey
import app.tailride.ui.theme.tabular
import app.tailride.ui.theme.verdictAccentFor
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
    Box(modifier = modifier.fillMaxSize().background(TailColors.background), contentAlignment = Alignment.Center) {
      CircularProgressIndicator(color = Sky)
    }
    return
  }

  val result = rideResult
  if (result == null) {
    Column(
      modifier = modifier.fillMaxSize().background(TailColors.background).padding(24.dp),
      verticalArrangement = Arrangement.Center,
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = stringResource(R.string.report_not_found),
        style = MaterialTheme.typography.headlineSmall,
        color = TailColors.textPrimary,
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
  var leaderboardState by remember(result.courseHash) {
    mutableStateOf<RemoteState<List<LeaderboardEntry>>>(RemoteState.Loading)
  }
  var isSealed by remember(result.rideId) { mutableStateOf(result.sealedSignature != null) }
  var paperPriceState by remember(result.asset.assetKey) {
    mutableStateOf<PaperPriceResult?>(null)
  }
  var showPaperBuySheet by remember(result.rideId) { mutableStateOf(false) }
  var reopenPaperBuyAfterConnect by remember(result.rideId) { mutableStateOf(false) }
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
      modifier = modifier.fillMaxSize().background(TailColors.background).padding(24.dp),
      verticalArrangement = Arrangement.Center,
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = stringResource(R.string.report_early_ending),
        style = MaterialTheme.typography.headlineSmall,
        color = TailColors.textPrimary,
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

  var revealed by remember(result.rideId) { mutableStateOf(reduceMotion) }
  LaunchedEffect(result.rideId, reduceMotion) {
    if (!reduceMotion) {
      delay(40L)
      revealed = true
    }
  }

  val ringProgress by
    animateFloatAsState(
      targetValue = if (revealed) (result.survivalPct / 100f) else 0f,
      animationSpec =
        tween(
          durationMillis =
            if (reduceMotion) MotionTokens.DURATION_FAST_MS else MotionTokens.DURATION_CELEBRATE_MS,
          easing = MotionTokens.StandardEasing,
        ),
      label = "survival_ring",
    )

  var confettiProgress by remember(result.rideId) { mutableFloatStateOf(0f) }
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

  var isSharing by remember { mutableStateOf(false) }
  var isSealing by remember(result.rideId) { mutableStateOf(false) }
  var sealError by remember(result.rideId) { mutableStateOf<String?>(null) }
  var sealedRank by remember(result.rideId) { mutableStateOf<Int?>(null) }
  var selectedPaperUsd by remember(result.rideId) { mutableStateOf(50.0) }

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

  Box(modifier = modifier.fillMaxSize().background(TailColors.background)) {
    Column(modifier = Modifier.fillMaxSize()) {
      ReportTopBar(isSharing = isSharing, onClose = onDone, onShare = shareRide)

      Column(
        modifier =
          Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Column(
          modifier =
            Modifier
              .widthIn(max = 480.dp)
              .fillMaxWidth()
              .padding(horizontal = 20.dp)
              .padding(top = 4.dp, bottom = 24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          if (result.isSavedSnapshot || result.isSampleSnapshot) {
            SampleSnapshotBanner(
              dateLabel = result.snapshotDateLabel,
              isSavedSnapshot = result.isSavedSnapshot,
              modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(16.dp))
          }

          if (result.survivalPct == 100 && reduceMotion) {
            Surface(
              shape = CircleShape,
              color = TailColors.success.copy(alpha = 0.24f),
              border = BorderStroke(1.dp, TailColors.success),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
              ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = TailColors.success, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = stringResource(R.string.report_finished_banner),
                  style = MaterialTheme.typography.labelLarge,
                  color = TailColors.textPrimary,
                )
              }
            }
            Spacer(modifier = Modifier.height(16.dp))
          }

          ResultHeadline(result = result)

          ScoreGauge(
            score = result.survivalPct,
            outcomeLabel = result.shortOutcomeLabel(),
            accent = outcomeAccentFor(result.endReason),
            progress = ringProgress,
            modifier = Modifier.padding(top = 18.dp),
          )

          AssetRow(
            result = result,
            modifier = Modifier.padding(top = 20.dp),
          )

          StatsGrid(
            result = result,
            revealed = revealed,
            modifier = Modifier.padding(top = 24.dp),
          )

          HazardNote(
            result = result,
            modifier = Modifier.padding(top = 16.dp),
          )

          TailrideButton(
            text = stringResource(R.string.report_ride_again),
            onClick = onRideAgain,
            testTag = "report_ride_again_button",
            modifier = Modifier.padding(top = 16.dp),
          )

          SealCard(
            walletState = walletState,
            isSealed = isSealed,
            isSealing = isSealing,
            sealedRank = sealedRank,
            sealError = sealError,
            onAction = sealRide,
            modifier = Modifier.padding(top = 16.dp),
          )

          Surface(
            shape = RoundedCornerShape(24.dp),
            color = TailColors.surface,
            border = BorderStroke(1.dp, TailColors.outline),
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
          ) {
            Column(
              modifier = Modifier.padding(20.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text(
                text = stringResource(R.string.report_paper_buy_title),
                style = MaterialTheme.typography.titleMedium,
                color = TailColors.textPrimary,
              )
              Text(
                text = stringResource(R.string.report_paper_buy_body),
                style = MaterialTheme.typography.bodyMedium,
                color = TailColors.textSecondary,
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                listOf(10.0, 50.0, 100.0).forEach { amount ->
                  val selected = selectedPaperUsd == amount
                  Surface(
                    shape = CircleShape,
                    color = if (selected) TailColors.primarySoft else TailColors.background,
                    border = BorderStroke(1.dp, if (selected) TailColors.primary else TailColors.outline),
                    modifier =
                      Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .clickable { selectedPaperUsd = amount },
                  ) {
                    Box(
                      modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 4.dp),
                      contentAlignment = Alignment.Center,
                    ) {
                      Text(
                        text = stringResource(R.string.report_paper_amount, amount.toInt()),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) TailColors.primary else TailColors.textSecondary,
                      )
                    }
                  }
                }
              }
              TailrideButton(
                text =
                  when (paperPriceState) {
                    null -> stringResource(R.string.report_paper_checking)
                    is PaperPriceResult.Available ->
                      stringResource(R.string.report_paper_buy_cta, selectedPaperUsd.toInt())
                    is PaperPriceResult.Unavailable -> stringResource(R.string.report_paper_unavailable)
                  },
                onClick = { showPaperBuySheet = true },
                enabled = paperPriceState is PaperPriceResult.Available,
                testTag = "report_buy_button",
              )
              (paperPriceState as? PaperPriceResult.Unavailable)?.let { unavailable ->
                Text(
                  text = stringResource(R.string.report_paper_disabled, unavailable.message),
                  style = MaterialTheme.typography.bodySmall,
                  color = TailColors.textSecondary,
                  modifier = Modifier.testTag("report_buy_unavailable"),
                )
              }
            }
          }

          TextButton(
            onClick = onDone,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).testTag("report_done_button"),
          ) {
            Text(
              text = stringResource(R.string.report_back_home),
              style = MaterialTheme.typography.labelLarge,
              color = TailColors.textSecondary,
            )
          }

          LeaderboardPanel(
            state = leaderboardState,
            userAddress = (walletState as? WalletState.Connected)?.address,
            hasGoldenRiderUnlocked = hasGoldenRiderUnlocked,
          )

          Text(
            text = stringResource(R.string.disclaimer_nfa),
            style = MaterialTheme.typography.bodySmall,
            color = TailColors.textSecondary,
            modifier = Modifier.padding(top = 16.dp),
          )
        }
      }

      AttributionFooter(showGeckoTerminal = result.onchainDataPresent)
    }

    // One confetti burst on 100% survival (<= 60 pieces, 1.4s, disabled when Reduce Motion is ON)
    if (result.survivalPct == 100 && !reduceMotion && confettiProgress in 0.01f..0.99f) {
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
        onConfirm = onPaperBuy,
      )
    }
  }
}

@Composable
private fun outcomeAccentFor(endReason: EndReason): Color =
  when (endReason) {
    EndReason.FINISHED -> TailColors.success
    EndReason.CRASH, EndReason.CHASM -> TailColors.danger
    EndReason.STALL -> TailColors.warning
  }

@Composable
private fun ResultHeadline(
  result: RideResult,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxWidth(),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(
      text = result.outcomeHeadline(),
      style = MaterialTheme.typography.displayMedium,
      color = TailColors.textPrimary,
      textAlign = TextAlign.Center,
      modifier = Modifier.testTag("report_verdict_title"),
    )
    Text(
      text = stringResource(R.string.report_ridden_subtitle, result.survivalPct),
      style = MaterialTheme.typography.bodyLarge,
      color = TailColors.textSecondary,
      textAlign = TextAlign.Center,
    )
  }
}

@Composable
private fun ScoreGauge(
  score: Int,
  outcomeLabel: String,
  accent: Color,
  progress: Float,
  modifier: Modifier = Modifier,
) {
  val clampedScore = score.coerceIn(0, 100)
  val description =
    stringResource(R.string.report_gauge_description, clampedScore, outcomeLabel.lowercase())
  val trackColor = TailColors.outline
  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .clearAndSetSemantics { contentDescription = description },
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Box(modifier = Modifier.width(223.dp).height(120.dp)) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val stroke = 18.dp.toPx()
        val radius = (size.width - stroke) / 2f
        val center = Offset(size.width / 2f, size.height - stroke / 2f)
        val topLeft = Offset(center.x - radius, center.y - radius)
        val arcSize = Size(radius * 2f, radius * 2f)
        drawArc(
          color = trackColor,
          startAngle = 180f,
          sweepAngle = 180f,
          useCenter = false,
          topLeft = topLeft,
          size = arcSize,
          style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        drawArc(
          color = accent,
          startAngle = 180f,
          sweepAngle = survivalGaugeSweep(progress * 100f),
          useCenter = false,
          topLeft = topLeft,
          size = arcSize,
          style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
      }
      Row(
        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp),
        verticalAlignment = Alignment.Bottom,
      ) {
        Text(
          text = "$clampedScore",
          style = MaterialTheme.typography.displayLarge.tabular,
          color = TailColors.textPrimary,
        )
        Text(
          text = stringResource(R.string.report_score_out_of),
          style = MaterialTheme.typography.titleLarge,
          color = TailColors.textTertiary,
        )
      }
    }
    Text(
      text = outcomeLabel.uppercase(),
      style =
        MaterialTheme.typography.labelSmall.copy(
          fontWeight = FontWeight.Bold,
          letterSpacing = 1.5.sp,
        ),
      color = accent,
      modifier = Modifier.padding(top = 4.dp),
    )
  }
}

@Composable
private fun AssetRow(
  result: RideResult,
  modifier: Modifier = Modifier,
) {
  val verdictAccent = verdictAccentFor(result.verdict)
  Row(
    modifier = modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    AssetLogoAvatar(
      logoUrl = result.asset.logoUrl,
      symbol = result.asset.symbol,
      accent = assetAccentForKey(result.asset.assetKey),
      size = 44.dp,
    )
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = result.asset.name,
        style = MaterialTheme.typography.titleLarge,
        color = TailColors.textPrimary,
      )
      Text(
        text =
          stringResource(
            R.string.report_asset_meta,
            result.asset.symbol,
            if (result.fullRangeStats) result.range.fullRangeLabel() else stringResource(R.string.report_saved_ride),
          ),
        style = MaterialTheme.typography.bodyMedium,
        color = TailColors.textSecondary,
      )
    }
    Surface(
      shape = CircleShape,
      color = verdictAccent.copy(alpha = 0.14f),
      border = BorderStroke(1.dp, verdictAccent.copy(alpha = 0.35f)),
    ) {
      Text(
        text = result.verdict.title,
        style = MaterialTheme.typography.labelMedium,
        color = TailColors.textPrimary,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
      )
    }
  }
}

@Composable
private fun StatsGrid(
  result: RideResult,
  revealed: Boolean,
  modifier: Modifier = Modifier,
) {
  val worstInt = result.maxDropPct.roundToInt()
  val worstDropLabel = if (worstInt == 0) "0%" else "-${abs(worstInt)}%"
  val underwaterInt = result.daysUnderwaterPct.roundToInt()

  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.Bottom,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text =
          if (result.fullRangeStats) {
            stringResource(R.string.report_stats_over_range, result.range.fullRangeLabel())
          } else {
            stringResource(R.string.report_stats_saved)
          },
        style = MaterialTheme.typography.titleLarge,
        color = TailColors.textPrimary,
        modifier = Modifier.weight(1f),
      )
      Text(
        text = stringResource(R.string.report_ridden_progress_separate),
        style = MaterialTheme.typography.labelSmall,
        color = TailColors.textSecondary,
        textAlign = TextAlign.End,
        modifier = Modifier.weight(1f),
      )
    }

    AnimatedVisibility(
      visible = revealed,
      enter =
        if (LocalReduceMotion.current) {
          fadeIn(MotionTokens.fastFadeTween())
        } else {
          fadeIn(tween(220)) + slideInVertically(tween(220)) { 24 }
        },
    ) {
      Surface(
        shape = RoundedCornerShape(24.dp),
        color = TailColors.surface,
        border = BorderStroke(1.dp, TailColors.outline),
        modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
      ) {
        Column {
          Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            StatStripCell(
              label = stringResource(R.string.report_stat_return),
              value = signedPercentLabel(result.riddenReturnPct),
              supporting =
                if (result.fullRangeStats) {
                  stringResource(R.string.report_caption_full_range)
                } else {
                  stringResource(R.string.report_caption_ridden_part)
                },
              valueColor =
                when {
                  result.riddenReturnPct.roundToInt() > 0 -> TailColors.success
                  result.riddenReturnPct.roundToInt() < 0 -> TailColors.danger
                  else -> TailColors.textPrimary
                },
              labelStyle = MaterialTheme.typography.bodyMedium,
              valueStyle = MaterialTheme.typography.displaySmall.tabular,
              supportingStyle = MaterialTheme.typography.bodySmall,
              modifier = Modifier.weight(1f).padding(vertical = 8.dp),
            )
            StatStripDivider()
            StatStripCell(
              label = stringResource(R.string.report_stat_drawdown),
              value = worstDropLabel,
              supporting = stringResource(R.string.report_caption_worst_dip),
              valueColor = if (worstInt == 0) TailColors.textPrimary else TailColors.danger,
              labelStyle = MaterialTheme.typography.bodyMedium,
              valueStyle = MaterialTheme.typography.displaySmall.tabular,
              supportingStyle = MaterialTheme.typography.bodySmall,
              modifier = Modifier.weight(1f).padding(vertical = 8.dp),
            )
          }
          HorizontalDivider(color = TailColors.outline)
          Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            StatStripCell(
              label = stringResource(R.string.report_stat_best_day),
              value = signedPercentLabel(result.bestMovePct),
              supporting = stringResource(R.string.report_caption_single_move),
              valueColor = if (result.bestMovePct.roundToInt() > 0) TailColors.success else TailColors.textPrimary,
              labelStyle = MaterialTheme.typography.bodyMedium,
              valueStyle = MaterialTheme.typography.displaySmall.tabular,
              supportingStyle = MaterialTheme.typography.bodySmall,
              modifier = Modifier.weight(1f).padding(vertical = 8.dp),
            )
            StatStripDivider()
            StatStripCell(
              label = stringResource(R.string.report_stat_below_start),
              value = "$underwaterInt%",
              supporting = stringResource(R.string.report_caption_of_range),
              valueColor = TailColors.textPrimary,
              labelStyle = MaterialTheme.typography.bodyMedium,
              valueStyle = MaterialTheme.typography.displaySmall.tabular,
              supportingStyle = MaterialTheme.typography.bodySmall,
              modifier = Modifier.weight(1f).padding(vertical = 8.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun HazardNote(
  result: RideResult,
  modifier: Modifier = Modifier,
) {
  val recap =
    if (result.hazardsTotal > 0) {
      val noun =
        if (result.hasLiquidityDrops) {
          stringResource(R.string.report_hazard_liquidity_drops)
        } else {
          stringResource(R.string.report_hazard_drops)
        }
      stringResource(R.string.report_hazard_cleared, result.hazardsCleared, result.hazardsTotal, noun)
    } else {
      stringResource(R.string.report_no_hazard_drops)
    }
  Row(
    modifier = modifier.fillMaxWidth(),
    verticalAlignment = Alignment.Top,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Icon(
      imageVector = Icons.Rounded.WarningAmber,
      contentDescription = null,
      tint = TailColors.warning,
      modifier = Modifier.padding(top = 2.dp).size(16.dp),
    )
    Text(
      text = recap,
      style = MaterialTheme.typography.bodyMedium,
      color = TailColors.textSecondary,
      modifier = Modifier.testTag("report_hazard_recap"),
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SealCard(
  walletState: WalletState,
  isSealed: Boolean,
  isSealing: Boolean,
  sealedRank: Int?,
  sealError: String?,
  onAction: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(24.dp),
    color = TailColors.surface,
    border = BorderStroke(1.dp, TailColors.outline),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(20.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = stringResource(R.string.report_seal_title),
          style = MaterialTheme.typography.titleMedium,
          color = TailColors.textPrimary,
        )
        Surface(shape = CircleShape, color = TailColors.primarySoft) {
          Text(
            text = stringResource(R.string.report_message_signature),
            style = MaterialTheme.typography.labelSmall,
            color = TailColors.primary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
          )
        }
      }
      Text(
        text = stringResource(R.string.report_seal_body),
        style = MaterialTheme.typography.bodyMedium,
        color = TailColors.textSecondary,
      )
      if (isSealed) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.testTag("report_seal_badge"),
        ) {
          Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = TailColors.success, modifier = Modifier.size(16.dp))
          Text(
            text = stringResource(R.string.report_sealed),
            color = TailColors.success,
            style = MaterialTheme.typography.labelLarge,
          )
          sealedRank?.let { rank ->
            Text(
              text = stringResource(R.string.report_rank, rank),
              color = TailColors.success,
              style = MaterialTheme.typography.labelSmall,
            )
          }
        }
      } else {
        Button(
          onClick = onAction,
          enabled = !isSealing,
          shape = CircleShape,
          colors =
            ButtonDefaults.buttonColors(
              containerColor = TailColors.surfaceInverse,
              contentColor = TailColors.textInverse,
              disabledContainerColor = TailColors.surfaceAlt,
              disabledContentColor = TailColors.textSecondary,
            ),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("report_seal_button"),
        ) {
          if (isSealing) {
            CircularProgressIndicator(color = TailColors.textInverse, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
          } else {
            Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(16.dp))
          }
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text =
              when {
                isSealing -> stringResource(R.string.report_signing)
                walletState is WalletState.Connected -> stringResource(R.string.report_seal_action)
                else -> stringResource(R.string.report_connect_and_seal)
              },
            style = MaterialTheme.typography.labelLarge,
          )
        }
      }
      if (sealError != null) {
        Text(
          text = sealError.orEmpty(),
          style = MaterialTheme.typography.bodySmall,
          color = TailColors.danger,
          modifier = Modifier.testTag("report_seal_error"),
        )
      }
    }
  }
}

@Composable
private fun ReportTopBar(
  isSharing: Boolean,
  onClose: () -> Unit,
  onShare: () -> Unit,
) {
  Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    Row(
      modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(onClick = onClose) {
        Icon(
          Icons.Rounded.Close,
          contentDescription = stringResource(R.string.report_close),
          tint = TailColors.textPrimary,
        )
      }
      Text(
        text = stringResource(R.string.report_title),
        style = MaterialTheme.typography.titleMedium,
        color = TailColors.textPrimary,
        textAlign = TextAlign.Center,
        modifier = Modifier.weight(1f),
      )
      IconButton(
        onClick = onShare,
        enabled = !isSharing,
        modifier = Modifier.testTag("report_share_button"),
      ) {
        Icon(
          Icons.Rounded.Share,
          contentDescription = stringResource(R.string.report_share),
          tint = if (isSharing) TailColors.textTertiary else TailColors.textPrimary,
        )
      }
    }
  }
}

@Composable
private fun ConfettiBurstOverlay(
  progress: Float,
  modifier: Modifier = Modifier,
) {
  val palette = remember { listOf(BrightGreen, Yellow, Sky, Pink, Purple, Lambo) }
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

@Preview(name = "Report 360dp", widthDp = 360, heightDp = 780, showBackground = true)
@Preview(name = "Report 375dp", widthDp = 375, heightDp = 812, showBackground = true)
@Preview(name = "Report 412dp", widthDp = 412, heightDp = 915, showBackground = true)
@Preview(name = "Report font scale 2.0", widthDp = 375, heightDp = 812, fontScale = 2f, showBackground = true)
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
