package app.tailride.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.tailride.core.RiskChipData
import app.tailride.core.RiskTone
import app.tailride.core.TailrideConstants
import app.tailride.core.WalletState
import app.tailride.data.CourseLoadResult
import app.tailride.data.RemoteState
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import app.tailride.ui.theme.GeckoGreen
import app.tailride.ui.theme.JetBrainsMonoFontFamily
import app.tailride.ui.theme.Lambo
import app.tailride.ui.theme.LocalReduceMotion
import app.tailride.ui.theme.MotionTokens
import app.tailride.ui.theme.TailColors
import app.tailride.ui.theme.Sky
import app.tailride.ui.theme.Tongue
import app.tailride.ui.theme.tabular
import com.example.R
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

@Composable
fun TailrideButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  testTag: String = "tailride_button",
) {
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val reduceMotion = LocalReduceMotion.current
  val scale by
    animateFloatAsState(
      targetValue = if (isPressed && enabled && !reduceMotion) MotionTokens.ButtonPressScale else 1f,
      animationSpec = MotionTokens.playfulSpring(),
      label = "tailride_button_scale",
    )

  Button(
    onClick = onClick,
    enabled = enabled,
    interactionSource = interactionSource,
    shape = RoundedCornerShape(18.dp),
    elevation = ButtonDefaults.buttonElevation(6.dp, 1.dp, 6.dp, 7.dp, 0.dp),
    colors =
      ButtonDefaults.buttonColors(
        containerColor = TailColors.primary,
        contentColor = TailColors.onPrimary,
        disabledContainerColor = TailColors.surfaceAlt,
        disabledContentColor = TailColors.textSecondary,
      ),
    contentPadding = PaddingValues(horizontal = 24.dp),
    modifier =
      modifier
        .fillMaxWidth()
        .height(60.dp)
        .scale(scale)
        .testTag(testTag),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RiskChip(
  data: RiskChipData,
  modifier: Modifier = Modifier,
) {
  val accent =
    when (data.tone) {
      RiskTone.GOOD -> GeckoGreen
      RiskTone.INFO -> Sky
      RiskTone.CAUTION -> Lambo
      RiskTone.DANGER -> Tongue
    }
  val fill = accent.copy(alpha = 0.12f)
  val border = accent.copy(alpha = 0.40f)

  TooltipBox(
    positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
    tooltip = {
      if (!data.subtitle.isNullOrBlank()) {
        PlainTooltip {
          Text(
            text = data.subtitle,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    },
    state = rememberTooltipState(),
    modifier = modifier,
  ) {
    Surface(
      shape = CircleShape,
      color = fill,
      border = BorderStroke(1.dp, border),
      tonalElevation = 0.dp,
      shadowElevation = 0.dp,
      modifier = Modifier.defaultMinSize(minHeight = 48.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
      ) {
        Box(
          modifier = Modifier.size(8.dp).clip(CircleShape).background(accent),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = data.title,
          style = MaterialTheme.typography.labelMedium.tabular,
          color = TailColors.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false),
        )
        if (!data.subtitle.isNullOrBlank()) {
          Spacer(modifier = Modifier.width(6.dp))
          Icon(
            imageVector = Icons.Rounded.Info,
            contentDescription = "More information: ${data.subtitle}",
            tint = TailColors.textSecondary,
            modifier = Modifier.size(14.dp),
          )
        }
      }
    }
  }
}

@Composable
fun StatCard(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
  supporting: String? = null,
  valueColor: Color = TailColors.textPrimary,
) {
  Column(
    modifier = modifier.padding(horizontal = 4.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
      Text(
        text = label,
        style = MaterialTheme.typography.bodySmall,
        color = TailColors.textSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = value,
        style = MaterialTheme.typography.headlineMedium.tabular,
        color = valueColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (!supporting.isNullOrBlank()) {
        Text(
          text = supporting,
          style = MaterialTheme.typography.bodySmall,
          color = TailColors.textSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
  }
}

@Composable
fun SampleSnapshotBanner(
  dateLabel: String? = null,
  isSavedSnapshot: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val text =
    when {
      isSavedSnapshot && !dateLabel.isNullOrBlank() -> "Saved track from ${friendlySnapshotDate(dateLabel)}"
      isSavedSnapshot -> "Saved track ready offline"
      !dateLabel.isNullOrBlank() -> "Sample track from ${friendlySnapshotDate(dateLabel)}"
      else -> stringResource(R.string.sample_snapshot_banner)
    }

  Surface(
    shape = RoundedCornerShape(12.dp),
    color = Sky.copy(alpha = 0.12f),
    border = BorderStroke(1.dp, Sky.copy(alpha = 0.40f)),
    tonalElevation = 0.dp,
    shadowElevation = 0.dp,
    modifier = modifier.fillMaxWidth().testTag("sample_snapshot_banner"),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.Info,
        contentDescription = null,
        tint = Sky,
        modifier = Modifier.size(16.dp),
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = TailColors.textPrimary,
      )
    }
  }
}

@Composable
fun AssetLogoAvatar(
  logoUrl: String?,
  symbol: String,
  accent: Color,
  size: Dp = 40.dp,
  modifier: Modifier = Modifier,
) {
  val monogram: @Composable () -> Unit = {
    Box(
      modifier =
        Modifier
          .size(size)
          .clip(CircleShape)
          .background(accent.copy(alpha = 0.24f))
          .border(1.dp, accent.copy(alpha = 0.45f), CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = symbol.take(2).ifBlank { "?" },
        style = MaterialTheme.typography.labelMedium,
        color = TailColors.textPrimary,
      )
    }
  }

  if (logoUrl.isNullOrBlank()) {
    Box(modifier = modifier) { monogram() }
  } else {
    val context = LocalContext.current
    SubcomposeAsyncImage(
      model =
        ImageRequest.Builder(context)
          .data(logoUrl)
          .crossfade(true)
          .build(),
      contentDescription = "$symbol logo",
      contentScale = ContentScale.Crop,
      loading = { monogram() },
      error = { monogram() },
      modifier =
        modifier
          .size(size)
          .clip(CircleShape)
          .background(TailColors.surfaceAlt)
          .border(1.dp, TailColors.outline, CircleShape),
    )
  }
}

@Composable
fun TransportStateCard(
  state: RemoteState<*>,
  emptyMessage: String,
  onRetry: () -> Unit,
  modifier: Modifier = Modifier,
  testTag: String = "transport_state_card",
) {
  val (icon, title, body, tint) =
    when (state) {
      is RemoteState.Offline ->
        Quad(
          Icons.Rounded.CloudOff,
          "You appear to be offline",
          "Check your connection and try again, or ride a track you saved earlier.",
          Sky,
        )
      is RemoteState.RateLimited ->
        Quad(
          Icons.Rounded.HourglassTop,
          "Too many requests right now",
          "The data service is taking a breather. Try again in a moment.",
          Lambo,
        )
      is RemoteState.ServerError ->
        Quad(
          Icons.Rounded.WarningAmber,
          "Could not load market data",
          "The data server returned an unexpected response.",
          Tongue,
        )
      is RemoteState.Empty ->
        Quad(
          Icons.Rounded.SearchOff,
          "Nothing found",
          emptyMessage,
          TailColors.textSecondary,
        )
      else -> return
    }

  TransportErrorBannerContent(
    icon = icon,
    title = title,
    body = body,
    tint = tint,
    onRetry = onRetry,
    modifier = modifier.testTag(testTag),
  )
}

@Composable
fun CourseErrorCard(
  result: CourseLoadResult,
  onRetry: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val (icon, title, body, tint) =
    when (result) {
      is CourseLoadResult.Offline ->
        Quad(
          Icons.Rounded.CloudOff,
          "Offline and no saved snapshot",
          "Reconnect to bring this track back, or choose one you've saved for offline play.",
          Sky,
        )
      is CourseLoadResult.RateLimited ->
        Quad(
          Icons.Rounded.HourglassTop,
          "One moment",
          "This track data is busy. Give it a moment, then try again.",
          Lambo,
        )
      is CourseLoadResult.Empty ->
        Quad(
          Icons.Rounded.SearchOff,
          "Not enough price history",
          "There isn't enough price history to build a ride yet.",
          TailColors.textSecondary,
        )
      is CourseLoadResult.ServerError ->
        Quad(
          Icons.Rounded.WarningAmber,
          "Could not load track",
          "Something went wrong while building this track. Try again in a moment.",
          Tongue,
        )
      is CourseLoadResult.Success -> return
    }

  TransportErrorBannerContent(
    icon = icon,
    title = title,
    body = body,
    tint = tint,
    onRetry = onRetry,
    modifier = modifier.testTag("course_error_card"),
  )
}

private fun friendlySnapshotDate(raw: String): String {
  val candidate = raw.take(10)
  if (candidate.length != 10 || candidate[4] != '-' || candidate[7] != '-') return raw
  val parsed = runCatching {
    SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
      isLenient = false
      timeZone = TimeZone.getTimeZone("UTC")
    }.parse(candidate)
  }.getOrNull() ?: return raw
  return SimpleDateFormat("MMM d, yyyy", Locale.US).apply {
    timeZone = TimeZone.getTimeZone("UTC")
  }.format(parsed)
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
private fun TransportErrorBannerContent(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  body: String,
  tint: Color,
  onRetry: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = TailColors.surface,
    border = BorderStroke(1.dp, TailColors.outline),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = tint,
          modifier = Modifier.size(22.dp),
        )
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          color = TailColors.textPrimary,
        )
      }
      Text(
        text = body,
        style = MaterialTheme.typography.bodySmall,
        color = TailColors.textSecondary,
      )
      OutlinedButton(
        onClick = onRetry,
        shape = CircleShape,
        border = BorderStroke(1.dp, Sky),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Sky),
        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("retry_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Refresh,
          contentDescription = null,
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = "Retry", style = MaterialTheme.typography.labelLarge)
      }
    }
  }
}

@Composable
fun AttributionFooter(
  showGeckoTerminal: Boolean,
  modifier: Modifier = Modifier,
  attributionText: String = stringResource(R.string.attribution_coingecko),
  onchainAttributionText: String = stringResource(R.string.attribution_geckoterminal),
) {
  val uriHandler = LocalUriHandler.current
  Row(
    modifier = modifier.fillMaxWidth().background(TailColors.background).padding(horizontal = 16.dp).testTag("attribution_footer"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Row(
      modifier = Modifier.defaultMinSize(minHeight = 48.dp).clip(RoundedCornerShape(10.dp))
        .clickable { uriHandler.openUri(TailrideConstants.COINGECKO_ATTRIBUTION_URL) }
        .padding(horizontal = 4.dp, vertical = 8.dp).testTag("coingecko_attribution_link"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
      Image(painter = painterResource(R.drawable.cg_logo), contentDescription = attributionText, modifier = Modifier.size(14.dp))
      Text("CoinGecko", style = MaterialTheme.typography.labelSmall, color = TailColors.textSecondary)
    }
    if (showGeckoTerminal) {
      Row(
        modifier = Modifier.defaultMinSize(minHeight = 48.dp).clip(RoundedCornerShape(10.dp))
          .clickable { uriHandler.openUri(TailrideConstants.GECKOTERMINAL_ATTRIBUTION_URL) }
          .padding(horizontal = 4.dp, vertical = 8.dp).testTag("geckoterminal_attribution_link"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
      ) {
        Image(painter = painterResource(R.drawable.gt_logo), contentDescription = onchainAttributionText, modifier = Modifier.size(14.dp))
        Text("GeckoTerminal", style = MaterialTheme.typography.labelSmall, color = TailColors.textSecondary)
      }
    }
  }
}

@Composable
fun ConnectWalletChip(
  walletState: WalletState,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isConnected = walletState is WalletState.Connected
  val isConnecting = walletState is WalletState.Connecting

  val background =
    if (isConnected) {
      Sky.copy(alpha = 0.12f)
    } else {
      TailColors.surface
    }
  val border =
    if (isConnected) {
      Sky.copy(alpha = 0.40f)
    } else {
      TailColors.outline
    }

  Box(
    modifier =
      modifier
        .defaultMinSize(minHeight = 48.dp)
        .clip(CircleShape)
        .background(background)
        .border(1.dp, border, CircleShape)
        .clickable(enabled = !isConnecting, onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 10.dp)
        .testTag("connect_wallet_chip"),
    contentAlignment = Alignment.Center,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      when (walletState) {
        is WalletState.Disconnected -> {
          Icon(
            imageVector = Icons.Rounded.AccountBalanceWallet,
            contentDescription = stringResource(R.string.connect_wallet),
            tint = Sky,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = stringResource(R.string.connect_wallet),
            style = MaterialTheme.typography.labelMedium,
            color = TailColors.textPrimary,
          )
        }
        is WalletState.Connecting -> {
          CircularProgressIndicator(
            color = Sky,
            strokeWidth = 2.dp,
            modifier = Modifier.size(14.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = stringResource(R.string.connecting_wallet),
            style = MaterialTheme.typography.labelMedium,
            color = TailColors.textSecondary,
          )
        }
        is WalletState.Connected -> {
          Box(
            modifier = Modifier.size(8.dp).clip(CircleShape).background(Sky),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = walletState.shortAddress,
            style =
              MaterialTheme.typography.labelMedium.copy(
                fontFamily = JetBrainsMonoFontFamily,
              ),
            color = TailColors.textPrimary,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletSheet(
  walletState: WalletState.Connected,
  balanceLamports: Long?,
  isBalanceLoading: Boolean,
  isAirdropping: Boolean,
  airdropMessage: String?,
  airdropFailed: Boolean,
  onRefreshBalance: () -> Unit,
  onGetDevnetSol: () -> Unit,
  onDismiss: () -> Unit,
  onDisconnect: () -> Unit,
) {
  val clipboard = LocalClipboardManager.current
  val uriHandler = LocalUriHandler.current
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = TailColors.surface,
    contentColor = TailColors.textPrimary,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text("Wallet connected", style = MaterialTheme.typography.headlineSmall, color = TailColors.textPrimary)
      Text("Solana address", style = MaterialTheme.typography.labelMedium, color = TailColors.textSecondary)
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = TailColors.background,
        border = BorderStroke(1.dp, TailColors.outline),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = walletState.shortAddress,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
            color = TailColors.textPrimary,
          )
          OutlinedButton(
            onClick = { clipboard.setText(AnnotatedString(walletState.address)) },
            modifier = Modifier.defaultMinSize(minHeight = 44.dp),
          ) { Text("Copy address") }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Network", color = TailColors.textSecondary, style = MaterialTheme.typography.bodyMedium)
        Surface(
          shape = CircleShape,
          color = Sky.copy(alpha = 0.14f),
          border = BorderStroke(1.dp, Sky),
        ) {
          Text(
            "Devnet",
            color = Sky,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
          )
        }
      }

      Surface(
        shape = RoundedCornerShape(14.dp),
        color = TailColors.background,
        border = BorderStroke(1.dp, TailColors.outline),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("SOL balance", color = TailColors.textSecondary, style = MaterialTheme.typography.labelMedium)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            val balanceLabel =
              when {
                isBalanceLoading -> "Checking balance…"
                balanceLamports == null -> "Unavailable"
                else -> String.format(Locale.US, "%.4f SOL", balanceLamports / 1_000_000_000.0)
              }
            Text(
              balanceLabel,
              color = TailColors.textPrimary,
              style = MaterialTheme.typography.titleMedium.tabular,
            )
            TextButton(onClick = onRefreshBalance, enabled = !isBalanceLoading) {
              Text("Refresh")
            }
          }
        }
      }

      if (walletState.isSeekerHolder) {
        Surface(
          shape = CircleShape,
          color = Lambo.copy(alpha = 0.16f),
          border = BorderStroke(1.dp, Lambo),
        ) {
          Text(
            text = "Seeker Genesis",
            color = Lambo,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
          )
        }
      }

      Button(
        onClick = onGetDevnetSol,
        enabled = !isAirdropping,
        colors = ButtonDefaults.buttonColors(containerColor = TailColors.primary, contentColor = TailColors.onPrimary),
        modifier = Modifier.fillMaxWidth().height(52.dp),
      ) {
        if (isAirdropping) {
          CircularProgressIndicator(
            strokeWidth = 2.dp,
            modifier = Modifier.size(18.dp),
            color = TailColors.onPrimary,
          )
          Spacer(modifier = Modifier.width(8.dp))
        }
        Text(if (isAirdropping) "Requesting 1 SOL…" else "Get devnet SOL")
      }

      airdropMessage?.let { message ->
        Text(
          text = message,
          color = if (airdropFailed) Tongue else GeckoGreen,
          style = MaterialTheme.typography.bodySmall,
        )
      }
      if (airdropFailed) {
        OutlinedButton(
          onClick = {
            clipboard.setText(AnnotatedString(walletState.address))
            uriHandler.openUri("https://faucet.solana.com")
          },
          modifier = Modifier.fillMaxWidth().height(48.dp),
        ) { Text("Copy address & open faucet") }
      }

      Button(
        onClick = onDisconnect,
        colors = ButtonDefaults.buttonColors(containerColor = Tongue, contentColor = androidx.compose.ui.graphics.Color.White),
        modifier = Modifier.fillMaxWidth().height(50.dp),
      ) { Text("Disconnect wallet") }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletNotInstalledSheet(onDismiss: () -> Unit, onRetry: () -> Unit) {
  val uriHandler = LocalUriHandler.current
  ModalBottomSheet(onDismissRequest = onDismiss, containerColor = TailColors.surface, contentColor = TailColors.textPrimary) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text(
        "You need a Solana wallet app to sign rides",
        style = MaterialTheme.typography.headlineSmall,
        color = TailColors.textPrimary,
      )
      Text(
        "1. Install a Solana wallet app that supports Mobile Wallet Adapter (MWA).",
        style = MaterialTheme.typography.bodyMedium,
        color = TailColors.textSecondary,
      )
      Text(
        "For testing, install the Mock MWA Wallet.",
        style = MaterialTheme.typography.bodyMedium,
        color = TailColors.textPrimary,
      )
      TextButton(
        onClick = { uriHandler.openUri("https://github.com/solana-mobile/mock-mwa-wallet") },
        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 44.dp),
      ) { Text("Open Mock MWA Wallet on GitHub") }
      Text(
        "2. Set a screen lock PIN on the emulator in Android Settings.",
        style = MaterialTheme.typography.bodyMedium,
        color = TailColors.textSecondary,
      )
      Text(
        "3. Come back to Tailride and tap Connect.",
        style = MaterialTheme.typography.bodyMedium,
        color = TailColors.textSecondary,
      )
      Button(
        onClick = onRetry,
        colors = ButtonDefaults.buttonColors(containerColor = TailColors.primary, contentColor = TailColors.onPrimary),
        modifier = Modifier.fillMaxWidth().height(52.dp),
      ) { Text("Connect", style = MaterialTheme.typography.titleMedium) }
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
      ) { Text("Not now", color = TailColors.textSecondary) }
    }
  }
}

@Composable
fun TailrideGlyph(modifier: Modifier = Modifier) {
  val accent = TailColors.primary
  val soft = accent.copy(alpha = 0.55f)
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val stroke = h * 0.13f
    val tail =
      Path().apply {
        moveTo(w * 0.06f, h * 0.78f)
        lineTo(w * 0.32f, h * 0.40f)
        lineTo(w * 0.52f, h * 0.60f)
        lineTo(w * 0.74f, h * 0.20f)
      }
    drawPath(tail, accent, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawCircle(accent, radius = stroke * 0.95f, center = Offset(w * 0.80f, h * 0.19f))
    drawLine(soft, Offset(w * 0.06f, h * 0.94f), Offset(w * 0.94f, h * 0.94f), strokeWidth = stroke * 0.8f, cap = StrokeCap.Round)
  }
}

@Composable
fun StatStripCell(
  label: String,
  value: String,
  supporting: String,
  valueColor: Color,
  modifier: Modifier = Modifier,
  labelStyle: TextStyle = MaterialTheme.typography.labelSmall,
  valueStyle: TextStyle = MaterialTheme.typography.titleLarge.tabular,
  supportingStyle: TextStyle = MaterialTheme.typography.labelSmall,
) {
  Column(
    modifier = modifier.padding(horizontal = 10.dp, vertical = 12.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Text(
      text = label,
      style = labelStyle,
      color = TailColors.textSecondary,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      textAlign = TextAlign.Center,
    )
    Text(
      text = value,
      style = valueStyle,
      color = valueColor,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Text(
      text = supporting,
      style = supportingStyle,
      color = TailColors.textSecondary,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
      textAlign = TextAlign.Center,
    )
  }
}

@Composable
fun StatStripDivider(modifier: Modifier = Modifier) {
  Box(modifier = modifier.width(1.dp).fillMaxHeight().background(TailColors.outline))
}
