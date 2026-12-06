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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.tailride.core.RideResult
import app.tailride.core.LeaderboardEntry
import app.tailride.core.WalletState
import app.tailride.data.RemoteState
import app.tailride.ui.SealRideOutcome
import app.tailride.ui.SealReceiptOutcome
import app.tailride.ui.PaperBuyOutcome
import app.tailride.ui.PaperPriceResult
import app.tailride.core.RideVerdict
import app.tailride.ui.components.AttributionFooter
import app.tailride.ui.components.LeaderboardPanel
import app.tailride.ui.components.PaperBuySheet
import app.tailride.ui.components.SampleSnapshotBanner
import app.tailride.ui.components.StatCard
import app.tailride.ui.components.TailrideButton
import app.tailride.ui.share.ShareCardRenderer
import app.tailride.ui.theme.BrightGreen
import app.tailride.ui.theme.HazardRed
import app.tailride.ui.theme.Crimson
import app.tailride.ui.theme.DeepBlue
import app.tailride.ui.theme.DeepPurple
import app.tailride.ui.theme.ForestGreen
import app.tailride.ui.theme.Lambo
import app.tailride.ui.theme.LocalReduceMotion
import app.tailride.ui.theme.MoonLight
import app.tailride.ui.theme.MoonNight
import app.tailride.ui.theme.MotionTokens
import app.tailride.ui.theme.Pink
import app.tailride.ui.theme.Plum
import app.tailride.ui.theme.Purple
import app.tailride.ui.theme.Sky
import app.tailride.ui.theme.StarDust3
import app.tailride.ui.theme.StarDust7
import app.tailride.ui.theme.StarDust9
import app.tailride.ui.theme.Tongue
import app.tailride.ui.theme.Yellow
import app.tailride.ui.theme.blendWithMoonNight
import app.tailride.ui.theme.verdictAccentFor
import app.tailride.ui.theme.tabular
import com.example.R
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun rideOutcomeHeadline(result: RideResult): String =
  when (result.endReason) {
    app.tailride.core.EndReason.FINISHED -> "You reached the finish"
    app.tailride.core.EndReason.CRASH -> "You crashed at ${result.survivalPct}%"
    app.tailride.core.EndReason.CHASM -> "The track dropped at ${result.survivalPct}%"
    app.tailride.core.EndReason.STALL -> "You stalled at ${result.survivalPct}%"
  }

@Composable
fun ReportScreen(
  rideId: String,
  loadRideResult: suspend (String) -> RideResult?,
  walletState: WalletState,
  onConnectWallet: () -> Unit,
  onSealRide: suspend (String) -> SealRideOutcome,
  onRequestDevnetSol: suspend (String) -> SealReceiptOutcome,
  onLoadLeaderboard: suspend (String) -> RemoteState<List<LeaderboardEntry>>,
  onLoadPaperBuyPrice: suspend (String) -> PaperPriceResult,
  onPaperBuy: suspend (String, Double, Double) -> PaperBuyOutcome,
  onGetDevnetSolForPaperBuy: suspend () -> Boolean,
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
    Box(modifier = modifier.fillMaxSize().background(MoonNight), contentAlignment = Alignment.Center) {
      CircularProgressIndicator(color = Sky)
    }
    return
  }

  val result = rideResult
  if (result == null) {
    Column(
      modifier = modifier.fillMaxSize().background(MoonNight).padding(24.dp),
      verticalArrangement = Arrangement.Center,
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = "Ride report not found.",
        style = MaterialTheme.typography.headlineSmall,
        color = MoonLight,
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
    onRequestDevnetSol = { onRequestDevnetSol(rideId) },
    onLoadLeaderboard = onLoadLeaderboard,
    onLoadPaperBuyPrice = onLoadPaperBuyPrice,
    onPaperBuy = { amount, price -> onPaperBuy(rideId, amount, price) },
    onGetDevnetSolForPaperBuy = onGetDevnetSolForPaperBuy,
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
  onRequestDevnetSol: suspend () -> SealReceiptOutcome,
  onLoadLeaderboard: suspend (String) -> RemoteState<List<LeaderboardEntry>>,
  onLoadPaperBuyPrice: suspend (String) -> PaperPriceResult,
  onPaperBuy: suspend (Double, Double) -> PaperBuyOutcome,
  onGetDevnetSolForPaperBuy: suspend () -> Boolean,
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

  LaunchedEffect(result.courseHash, isSealed) {
    leaderboardState =
      if (result.courseHash.isBlank()) RemoteState.Empty
      else onLoadLeaderboard(result.courseHash)
  }
  LaunchedEffect(result.asset.assetKey) {
    paperPriceState = onLoadPaperBuyPrice(result.asset.assetKey)
  }

  val targetBg = MoonNight
  val verdictAccent = verdictAccentFor(result.verdict)
  val outcomeAccent = if (result.endReason == app.tailride.core.EndReason.FINISHED) BrightGreen else HazardRed

  var revealed by remember(result.rideId) { mutableStateOf(reduceMotion) }
  LaunchedEffect(result.rideId, reduceMotion) {
    if (!reduceMotion) {
      delay(40L)
      revealed = true
    }
  }

  val bgColor by
    animateColorAsState(
      targetValue = if (revealed) targetBg else MoonNight,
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
  var receiptOutcome by remember(result.rideId) { mutableStateOf<SealReceiptOutcome?>(null) }
  var isAirdropping by remember(result.rideId) { mutableStateOf(false) }
  val uriHandler = LocalUriHandler.current

  Box(modifier = modifier.fillMaxSize().background(bgColor)) {
    Column(modifier = Modifier.fillMaxSize()) {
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
            color = BrightGreen.blendWithMoonNight(0.24f),
            border = BorderStroke(1.dp, BrightGreen),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
              Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = BrightGreen, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "You reached the finish!",
                style = MaterialTheme.typography.labelLarge,
                color = MoonLight,
              )
            }
          }
        }

        // Show what happened to the rider first; the verdict describes the course style.
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
          Text(result.asset.name, style = MaterialTheme.typography.labelLarge, color = StarDust3)
          Text("${result.asset.symbol} price history", style = MaterialTheme.typography.bodySmall, color = StarDust3)
          Text(
            text = rideOutcomeHeadline(result),
            style = MaterialTheme.typography.displayMedium,
            color = MoonLight,
            modifier = Modifier.testTag("report_verdict_title"),
          )
          Row(
            modifier = Modifier.clip(CircleShape).background(verdictAccent.copy(alpha = 0.16f))
              .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Market pattern", style = MaterialTheme.typography.labelSmall, color = StarDust3)
            Spacer(modifier = Modifier.width(8.dp))
            Text(result.verdict.title, style = MaterialTheme.typography.labelMedium, color = verdictAccent)
          }
          Text(result.verdict.summary, style = MaterialTheme.typography.bodyLarge, color = MoonLight)
        }

        // Big Survival % Ring
        Box(
          modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
          contentAlignment = Alignment.Center,
        ) {
          Box(modifier = Modifier.size(168.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
              val strokeW = 14.dp.toPx()
              drawArc(
                color = StarDust7,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = strokeW, cap = StrokeCap.Round),
              )
              drawArc(
                color = outcomeAccent,
                startAngle = -90f,
                sweepAngle = 360f * ringProgress,
                useCenter = false,
                style = Stroke(width = strokeW, cap = StrokeCap.Round),
              )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text(
                text = "${result.survivalPct}%",
                style = MaterialTheme.typography.displayMedium.tabular,
                color = MoonLight,
                modifier = Modifier.testTag("report_survival_pct"),
              )
              Text(
                text = "track covered",
                style = MaterialTheme.typography.bodySmall,
                color = StarDust3,
              )
            }
          }
        }

        // Plain-English sentence template
        val worstInt = result.maxDropPct.roundToInt()
        val boughtLossInt = result.worstFromStartPct?.roundToInt()
        val underwaterInt = result.daysUnderwaterPct.roundToInt()
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MoonNight.copy(alpha = 0.65f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text =
                boughtLossInt?.let { loss ->
                  "A buy at the start would have been down $loss% at the worst point. Price stayed below that entry for $underwaterInt% of the ride."
                } ?: "We do not have enough saved price history to work out the worst loss from the start.",
              style = MaterialTheme.typography.bodyMedium,
              color = MoonLight,
            )
            val recapText =
              if (result.hazardsTotal > 0) {
                val noun = if (result.hasLiquidityDrops) "liquidity drops" else "drops"
                "You cleared ${result.hazardsCleared} of ${result.hazardsTotal} $noun."
              } else {
                "No major drops on this run."
              }
            Text(
              text = recapText,
              style = MaterialTheme.typography.labelLarge.tabular,
              color = verdictAccent,
              modifier = Modifier.testTag("report_hazard_recap"),
            )
          }
        }

        // Four StatCards with 60ms stagger
        val cards =
          listOf(
            Triple("Worst drop", "-$worstInt%", Tongue),
            Triple("Time underwater", "$underwaterInt%", MoonLight),
            Triple(
              "Return from start",
              "${if (result.riddenReturnPct >= 0) "+" else ""}${result.riddenReturnPct.roundToInt()}%",
              if (result.riddenReturnPct >= 0) BrightGreen else Tongue,
            ),
            Triple("Best day", "+${result.bestMovePct.roundToInt()}%", BrightGreen),
          )

        for (rowIdx in 0..1) {
          AnimatedVisibility(
            visible = revealed,
            enter =
              if (reduceMotion) {
                fadeIn(MotionTokens.fastFadeTween())
              } else {
                fadeIn(tween(220, delayMillis = rowIdx * MotionTokens.STAT_CARD_STAGGER_MS)) +
                  slideInVertically(
                    tween(220, delayMillis = rowIdx * MotionTokens.STAT_CARD_STAGGER_MS),
                  ) { 24 }
              },
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              val first = cards[rowIdx * 2]
              val second = cards[rowIdx * 2 + 1]
              StatCard(
                label = first.first,
                value = first.second,
                valueColor = first.third,
                modifier = Modifier.weight(1f),
              )
              StatCard(
                label = second.first,
                value = second.second,
                valueColor = second.third,
                modifier = Modifier.weight(1f),
              )
            }
          }
        }

        // Actions in lower half: Ride again, Share, Home, Seal, and the Phase 7 paper-buy placeholder
        TailrideButton(
          text = "Ride again",
          onClick = onRideAgain,
          testTag = "report_ride_again_button",
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          OutlinedButton(
            onClick = {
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
            },
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, StarDust7),
            colors =
              ButtonDefaults.outlinedButtonColors(
                containerColor = StarDust9,
                contentColor = MoonLight,
              ),
            contentPadding = PaddingValues(horizontal = 16.dp),
            modifier =
              Modifier
                .weight(1f)
                .height(52.dp)
                .testTag("report_share_button"),
          ) {
            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = if (isSharing) "Preparing" else "Share",
              style = MaterialTheme.typography.labelLarge,
            )
          }

          OutlinedButton(
            onClick = onDone,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, StarDust7),
            colors =
              ButtonDefaults.outlinedButtonColors(
                containerColor = StarDust9,
                contentColor = MoonLight,
              ),
            contentPadding = PaddingValues(horizontal = 16.dp),
            modifier =
              Modifier
                .weight(1f)
                .height(52.dp)
                .testTag("report_done_button"),
          ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = "Home", style = MaterialTheme.typography.labelLarge)
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          if (isSealed) {
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = BrightGreen.blendWithMoonNight(0.16f),
              border = BorderStroke(1.dp, BrightGreen),
              modifier = Modifier.weight(1f).height(52.dp).testTag("report_seal_badge"),
            ) {
              Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 10.dp),
              ) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = BrightGreen, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Sealed", color = BrightGreen, style = MaterialTheme.typography.labelLarge)
                sealedRank?.let { rank ->
                  Text("Rank #$rank", color = BrightGreen, style = MaterialTheme.typography.labelSmall)
                }
              }
            }
          } else {
            OutlinedButton(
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
                          receiptOutcome = outcome.receipt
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
              shape = RoundedCornerShape(16.dp),
              border = BorderStroke(1.dp, if (walletState is WalletState.Connected) Lambo else StarDust7),
              colors =
                ButtonDefaults.outlinedButtonColors(
                  containerColor = StarDust9,
                  contentColor = MoonLight,
                  disabledContentColor = StarDust3,
                ),
              modifier =
                Modifier
                  .weight(1f)
                  .height(52.dp)
                  .testTag("report_seal_button"),
            ) {
              if (isSealing) {
                CircularProgressIndicator(color = Lambo, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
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
                style = MaterialTheme.typography.labelMedium,
              )
            }
          }

          OutlinedButton(
            onClick = { if (paperPriceState is PaperPriceResult.Available) showPaperBuySheet = true },
            enabled = paperPriceState is PaperPriceResult.Available,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(
              1.dp,
              if (paperPriceState is PaperPriceResult.Available) Sky else StarDust7,
            ),
            colors =
              ButtonDefaults.outlinedButtonColors(
                containerColor = StarDust9,
                contentColor = MoonLight,
                disabledContentColor = StarDust3,
              ),
            modifier =
              Modifier
                .weight(1f)
                .height(52.dp)
                .testTag("report_buy_button"),
          ) {
            Icon(
              Icons.Rounded.ShoppingBag,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = when (paperPriceState) {
                null -> "Checking price…"
                is PaperPriceResult.Available -> "Paper buy"
                is PaperPriceResult.Unavailable -> "Unavailable"
              },
              style = MaterialTheme.typography.labelMedium,
            )
          }
        }

        if (receiptOutcome != null) {
          when (val receipt = receiptOutcome) {
            is SealReceiptOutcome.Submitted -> {
              Text(
                text = "Devnet receipt added. Signature ${receipt.signature.take(8)}…",
                style = MaterialTheme.typography.bodySmall,
                color = BrightGreen,
                modifier = Modifier.testTag("report_receipt_submitted"),
              )
            }
            SealReceiptOutcome.NeedsDevnetSol -> {
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                  text = "Your ride is sealed. Add devnet SOL to publish its optional on-chain receipt.",
                  style = MaterialTheme.typography.bodySmall,
                  color = StarDust3,
                )
                OutlinedButton(
                  onClick = {
                    if (!isAirdropping) {
                      isAirdropping = true
                      scope.launch {
                        try {
                          receiptOutcome = onRequestDevnetSol()
                        } finally {
                          isAirdropping = false
                        }
                      }
                    }
                  },
                  enabled = !isAirdropping,
                  modifier = Modifier.fillMaxWidth().height(48.dp).testTag("report_devnet_airdrop_button"),
                ) {
                  if (isAirdropping) {
                    CircularProgressIndicator(
                      color = Lambo,
                      strokeWidth = 2.dp,
                      modifier = Modifier.size(16.dp),
                    )
                  } else {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                  }
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(if (isAirdropping) "Requesting 1 SOL…" else "Get devnet SOL")
                }
              }
            }
            is SealReceiptOutcome.Skipped -> {
              Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                  text = receipt.message,
                  style = MaterialTheme.typography.bodySmall,
                  color = StarDust3,
                  modifier = Modifier.testTag("report_receipt_skipped"),
                )
                androidx.compose.material3.TextButton(
                  onClick = { uriHandler.openUri("https://faucet.solana.com") },
                ) {
                  Text("Open Solana devnet faucet")
                }
              }
            }
            null -> Unit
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

        (paperPriceState as? PaperPriceResult.Unavailable)?.let { unavailable ->
          Text(
            text = "Paper buy disabled: ${unavailable.message}",
            style = MaterialTheme.typography.bodySmall,
            color = StarDust3,
            modifier = Modifier.testTag("report_buy_unavailable"),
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
          color = StarDust3,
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
        walletState = walletState,
        onDismiss = { showPaperBuySheet = false },
        onConnectWallet = onConnectWallet,
        onConfirm = onPaperBuy,
        onGetDevnetSol = onGetDevnetSolForPaperBuy,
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
