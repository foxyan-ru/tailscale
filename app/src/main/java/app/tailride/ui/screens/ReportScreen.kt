package app.tailride.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.tailride.core.RideResult
import app.tailride.core.fullRangeLabel
import app.tailride.core.outcomeHeadline
import app.tailride.core.shortOutcomeLabel
import app.tailride.core.signedPercentLabel
import app.tailride.core.LeaderboardEntry
import app.tailride.core.WalletState
import app.tailride.data.RemoteState
import app.tailride.ui.SealRideOutcome
import app.tailride.ui.PaperBuyOutcome
import app.tailride.ui.PaperPriceResult
import app.tailride.ui.components.AssetLogoAvatar
import app.tailride.ui.components.AttributionFooter
import app.tailride.ui.components.LeaderboardPanel
import app.tailride.ui.components.PaperBuySheet
import app.tailride.ui.components.SampleSnapshotBanner
import app.tailride.ui.components.StatStripCell
import app.tailride.ui.components.StatStripDivider
import app.tailride.ui.components.TailrideButton
import app.tailride.ui.share.ShareCardRenderer
import app.tailride.ui.theme.TailColors.success
import app.tailride.ui.theme.TailColors
import app.tailride.ui.theme.BrightGreen
import app.tailride.ui.theme.GeckoGreen
import app.tailride.ui.theme.Lambo
import app.tailride.ui.theme.LocalReduceMotion
import app.tailride.ui.theme.MotionTokens
import app.tailride.ui.theme.Pink
import app.tailride.ui.theme.Purple
import app.tailride.ui.theme.Sky
import app.tailride.ui.theme.Tongue
import app.tailride.ui.theme.VerdictSmooth
import app.tailride.ui.theme.Yellow
import app.tailride.ui.theme.assetAccentForKey
import app.tailride.ui.theme.verdictAccentFor
import app.tailride.ui.theme.tabular
import com.example.R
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
        text = "Ride report not found.",
        style = MaterialTheme.typography.headlineSmall,
        color = TailColors.textPrimary,
      )
      Spacer(modifier = Modifier.height(16.dp))
      TailrideButton(text = "Back to Home", onClick = onDone)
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
        text = "That one ended at the start. Try again.",
        style = MaterialTheme.typography.headlineSmall,
        color = TailColors.textPrimary,
      )
      Spacer(modifier = Modifier.height(16.dp))
      TailrideButton(text = "Ride again", onClick = onRideAgain, testTag = "report_early_ride_again")
    }
    return
  }

  val targetBg = TailColors.background
  val verdictAccent = verdictAccentFor(result.verdict)

  var revealed by remember(result.rideId) { mutableStateOf(reduceMotion) }
  LaunchedEffect(result.rideId, reduceMotion) {
    if (!reduceMotion) {
      delay(40L)
      revealed = true
    }
  }

  val bgColor by
    animateColorAsState(
      targetValue = if (revealed) targetBg else TailColors.background,
      animationSpec =
        tween(
          durationMillis =
            if (reduceMotion) MotionTokens.DURATION_FAST_MS else MotionTokens.DURATION_SLOW_MS,
          easing = MotionTokens.StandardEasing,
        ),
      label = "verdict_bg",
    )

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

  Box(modifier = modifier.fillMaxSize().background(bgColor)) {
    Column(modifier = Modifier.fillMaxSize()) {
      ReportTopBar(isSharing = isSharing, onClose = onDone, onShare = shareRide)
      Column(
        modifier =
          Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        if (result.isSavedSnapshot || result.isSampleSnapshot) {
          SampleSnapshotBanner(
            dateLabel = result.snapshotDateLabel,
            isSavedSnapshot = result.isSavedSnapshot,
          )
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
                text = "You reached the finish!",
                style = MaterialTheme.typography.labelLarge,
                color = TailColors.textPrimary,
              )
            }
          }
        }

        Column(
          modifier = Modifier.fillMaxWidth(),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = result.outcomeHeadline(),
            style = MaterialTheme.typography.headlineLarge,
            color = TailColors.textPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("report_verdict_title"),
          )
          Text(
            text = "You rode ${result.survivalPct}% of it.",
            style = MaterialTheme.typography.bodyMedium,
            color = TailColors.textSecondary,
          )
        }

        SurvivalGauge(
          survivalPct = result.survivalPct,
          shortOutcome = result.shortOutcomeLabel(),
          progress = ringProgress,
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          AssetLogoAvatar(
            logoUrl = result.asset.logoUrl,
            symbol = result.asset.symbol,
            accent = assetAccentForKey(result.asset.assetKey),
            size = 26.dp,
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = result.asset.name,
              style = MaterialTheme.typography.titleSmall,
              color = TailColors.textPrimary,
            )
            Text(
              text = "${result.asset.symbol}, ${if (result.fullRangeStats) result.range.fullRangeLabel() else "saved ride"}",
              style = MaterialTheme.typography.bodySmall,
              color = TailColors.textSecondary,
            )
          }
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Surface(shape = CircleShape, color = verdictAccent.copy(alpha = 0.16f)) {
            Text(
              text = result.verdict.title,
              style = MaterialTheme.typography.labelMedium,
              color = verdictAccent,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
          }
          Text(
            text = result.verdict.summary,
            style = MaterialTheme.typography.bodySmall,
            color = TailColors.textSecondary,
            modifier = Modifier.weight(1f),
          )
        }

        // Plain-English sentence template
        val worstInt = result.maxDropPct.roundToInt()
        val worstDropLabel = if (worstInt == 0) "0%" else "-${kotlin.math.abs(worstInt)}%"
        val underwaterInt = result.daysUnderwaterPct.roundToInt()
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text =
              if (result.fullRangeStats) "Stats over ${result.range.fullRangeLabel()}"
              else "Saved stats from this ride",
            style = MaterialTheme.typography.labelLarge,
            color = TailColors.textSecondary,
          )
          Text(
            text = "Ridden progress is separate",
            style = MaterialTheme.typography.labelSmall,
            color = TailColors.textTertiary,
          )
        }

        AnimatedVisibility(
          visible = revealed,
          enter =
            if (reduceMotion) {
              fadeIn(MotionTokens.fastFadeTween())
            } else {
              fadeIn(tween(220)) + slideInVertically(tween(220)) { 24 }
            },
        ) {
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = TailColors.surface,
            border = BorderStroke(1.dp, TailColors.outline),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column {
              Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                StatStripCell(
                  label = "Return",
                  value = signedPercentLabel(result.riddenReturnPct),
                  supporting = if (result.fullRangeStats) "full range" else "ridden part",
                  valueColor =
                    when {
                      result.riddenReturnPct.roundToInt() > 0 -> TailColors.success
                      result.riddenReturnPct.roundToInt() < 0 -> Tongue
                      else -> TailColors.textPrimary
                    },
                  modifier = Modifier.weight(1f),
                )
                StatStripDivider()
                StatStripCell(
                  label = "Drawdown",
                  value = worstDropLabel,
                  supporting = "worst dip",
                  valueColor = if (worstInt == 0) TailColors.textPrimary else Tongue,
                  modifier = Modifier.weight(1f),
                )
              }
              androidx.compose.material3.HorizontalDivider(color = TailColors.outline)
              Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                StatStripCell(
                  label = "Best day",
                  value = signedPercentLabel(result.bestMovePct),
                  supporting = "single move",
                  valueColor = if (result.bestMovePct.roundToInt() > 0) TailColors.success else TailColors.textPrimary,
                  modifier = Modifier.weight(1f),
                )
                StatStripDivider()
                StatStripCell(
                  label = "Below start",
                  value = "$underwaterInt%",
                  supporting = "of range",
                  valueColor = TailColors.textPrimary,
                  modifier = Modifier.weight(1f),
                )
              }
            }
          }
        }

        val recapText =
          if (result.hazardsTotal > 0) {
            val noun = if (result.hasLiquidityDrops) "liquidity drops" else "drops"
            "You cleared ${result.hazardsCleared} of ${result.hazardsTotal} $noun."
          } else {
            "No hazard drops on this run."
          }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.WarningAmber,
            contentDescription = null,
            tint = TailColors.warning,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = recapText,
            style = MaterialTheme.typography.bodySmall,
            color = TailColors.textSecondary,
            modifier = Modifier.testTag("report_hazard_recap"),
          )
        }

        TailrideButton(
          text = "Ride again",
          onClick = onRideAgain,
          testTag = "report_ride_again_button",
        )

        Surface(
          shape = RoundedCornerShape(20.dp),
          color = TailColors.surface,
          border = BorderStroke(1.dp, TailColors.outline),
          modifier = Modifier.fillMaxWidth(),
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
              Text("Seal this ride", style = MaterialTheme.typography.titleSmall, color = TailColors.textPrimary)
              Surface(shape = CircleShape, color = TailColors.primarySoft) {
                Text(
                  text = "Message signature",
                  style = MaterialTheme.typography.labelSmall,
                  color = TailColors.primary,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
              }
            }
            Text(
              text = "No SOL needed. Signs with your wallet.",
              style = MaterialTheme.typography.bodySmall,
              color = TailColors.textSecondary,
            )
            if (isSealed) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.testTag("report_seal_badge"),
              ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = TailColors.success, modifier = Modifier.size(16.dp))
                Text("Sealed", color = TailColors.success, style = MaterialTheme.typography.labelLarge)
                sealedRank?.let { rank ->
                  Text("Rank #$rank", color = TailColors.success, style = MaterialTheme.typography.labelSmall)
                }
              }
            } else {
              Button(
                onClick = {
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
                        sealError = error.message ?: "Could not seal this ride. Please retry."
                      } finally {
                        isSealing = false
                      }
                    }
                  }
                },
                enabled = !isSealing,
                shape = RoundedCornerShape(14.dp),
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = TailColors.surfaceInverse,
                    contentColor = TailColors.textInverse,
                    disabledContainerColor = TailColors.surfaceAlt,
                    disabledContentColor = TailColors.textSecondary,
                  ),
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("report_seal_button"),
              ) {
                if (isSealing) {
                  CircularProgressIndicator(color = TailColors.textInverse, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                } else {
                  Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = when {
                    isSealing -> "Signing…"
                    walletState is WalletState.Connected -> "Seal this ride"
                    else -> "Connect to seal"
                  },
                  style = MaterialTheme.typography.labelLarge,
                )
              }
            }
            if (sealError != null) {
              Text(
                text = sealError.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = Tongue,
                modifier = Modifier.testTag("report_seal_error"),
              )
            }
          }
        }

        Surface(
          shape = RoundedCornerShape(20.dp),
          color = TailColors.surface,
          border = BorderStroke(1.dp, TailColors.outline),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text("Paper buy", style = MaterialTheme.typography.titleSmall, color = TailColors.textPrimary)
            Text(
              text = "Saved locally. Memo on devnet when you have SOL.",
              style = MaterialTheme.typography.bodySmall,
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
                    modifier = Modifier.padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                  ) {
                    Text(
                      text = "$${amount.toInt()}",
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
                  null -> "Checking price…"
                  is PaperPriceResult.Available -> "Buy paper for $${selectedPaperUsd.toInt()}"
                  is PaperPriceResult.Unavailable -> "Unavailable"
                },
              onClick = { showPaperBuySheet = true },
              enabled = paperPriceState is PaperPriceResult.Available,
              testTag = "report_buy_button",
            )
            (paperPriceState as? PaperPriceResult.Unavailable)?.let { unavailable ->
              Text(
                text = "Paper buy disabled: ${unavailable.message}",
                style = MaterialTheme.typography.bodySmall,
                color = TailColors.textSecondary,
                modifier = Modifier.testTag("report_buy_unavailable"),
              )
            }
          }
        }

        TextButton(
          onClick = onDone,
          modifier = Modifier.fillMaxWidth().testTag("report_done_button"),
        ) {
          Text(
            text = "Back home",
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
        )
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
private fun ReportTopBar(
  isSharing: Boolean,
  onClose: () -> Unit,
  onShare: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    IconButton(onClick = onClose) {
      Icon(Icons.Rounded.Close, contentDescription = "Close ride report", tint = TailColors.textPrimary)
    }
    Text(
      text = "Ride report",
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
        contentDescription = "Share ride report",
        tint = if (isSharing) TailColors.textTertiary else TailColors.textPrimary,
      )
    }
  }
}

@Composable
private fun SurvivalGauge(
  survivalPct: Int,
  shortOutcome: String,
  progress: Float,
) {
  val trackColor = TailColors.outline
  val needleColor = TailColors.textPrimary
  Box(
    modifier = Modifier.fillMaxWidth().height(140.dp),
    contentAlignment = Alignment.BottomCenter,
  ) {
    Canvas(modifier = Modifier.fillMaxWidth().height(132.dp)) {
      val strokeW = 10.dp.toPx()
      val baseY = size.height - 10.dp.toPx()
      val radius = minOf(size.width / 2f - 22.dp.toPx(), baseY - 8.dp.toPx())
      val center = Offset(size.width / 2f, baseY)
      val arcTopLeft = Offset(center.x - radius, center.y - radius)
      val arcSize = Size(radius * 2f, radius * 2f)

      drawArc(
        color = trackColor,
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = arcTopLeft,
        size = arcSize,
        style = Stroke(width = strokeW, cap = StrokeCap.Round),
      )
      drawArc(
        brush = Brush.horizontalGradient(listOf(VerdictSmooth, GeckoGreen, BrightGreen)),
        startAngle = 180f,
        sweepAngle = 180f * progress.coerceIn(0f, 1f),
        useCenter = false,
        topLeft = arcTopLeft,
        size = arcSize,
        style = Stroke(width = strokeW, cap = StrokeCap.Round),
      )

      val angleRad = Math.toRadians((180f + 180f * progress.coerceIn(0f, 1f)).toDouble())
      val needleEnd =
        Offset(
          center.x + cos(angleRad).toFloat() * (radius - 16.dp.toPx()),
          center.y + sin(angleRad).toFloat() * (radius - 16.dp.toPx()),
        )
      drawLine(needleColor, center, needleEnd, strokeWidth = 2.4.dp.toPx(), cap = StrokeCap.Round)
      drawCircle(needleColor, radius = 5.dp.toPx(), center = center)
      drawCircle(Color.White, radius = 2.dp.toPx(), center = center)
    }
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.padding(bottom = 2.dp),
    ) {
      Text(
        text = shortOutcome,
        style = MaterialTheme.typography.titleMedium,
        color = TailColors.textPrimary,
      )
      Text(
        text = "$survivalPct / 100",
        style = MaterialTheme.typography.headlineSmall.tabular,
        color = TailColors.textPrimary,
        modifier = Modifier.testTag("report_survival_pct"),
      )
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
