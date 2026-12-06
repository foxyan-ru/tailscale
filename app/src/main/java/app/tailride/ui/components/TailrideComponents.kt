package app.tailride.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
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
import app.tailride.ui.theme.MoonLight
import app.tailride.ui.theme.MoonNight
import app.tailride.ui.theme.MotionTokens
import app.tailride.ui.theme.Sky
import app.tailride.ui.theme.StarDust3
import app.tailride.ui.theme.StarDust7
import app.tailride.ui.theme.StarDust8
import app.tailride.ui.theme.StarDust9
import app.tailride.ui.theme.Tongue
import app.tailride.ui.theme.blendWithMoonNight
import app.tailride.ui.theme.tabular
import app.tailride.wallet.SeekerConstants
import com.example.R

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
    shape = RoundedCornerShape(16.dp),
    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
    colors =
      ButtonDefaults.buttonColors(
        containerColor = GeckoGreen,
        contentColor = MoonNight,
        disabledContainerColor = StarDust8,
        disabledContentColor = StarDust3,
      ),
    contentPadding = PaddingValues(horizontal = 24.dp),
    modifier =
      modifier
        .fillMaxWidth()
        .height(56.dp)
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
  val fill = accent.blendWithMoonNight(0.12f)
  val border = accent.blendWithMoonNight(0.40f)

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
          color = MoonLight,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false),
        )
        if (!data.subtitle.isNullOrBlank()) {
          Spacer(modifier = Modifier.width(6.dp))
          Icon(
            imageVector = Icons.Rounded.Info,
            contentDescription = "More information: ${data.subtitle}",
            tint = StarDust3,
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
  valueColor: Color = MoonLight,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = StarDust9,
    border = BorderStroke(1.dp, StarDust7),
    tonalElevation = 0.dp,
    shadowElevation = 0.dp,
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.bodySmall,
        color = StarDust3,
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
          color = StarDust3,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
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
      isSavedSnapshot && !dateLabel.isNullOrBlank() -> "Saved snapshot from $dateLabel"
      isSavedSnapshot -> "Saved snapshot from cache"
      !dateLabel.isNullOrBlank() -> "Sample snapshot · $dateLabel (dev fixture)"
      else -> stringResource(R.string.sample_snapshot_banner)
    }

  Surface(
    shape = RoundedCornerShape(12.dp),
    color = Sky.blendWithMoonNight(0.12f),
    border = BorderStroke(1.dp, Sky.blendWithMoonNight(0.40f)),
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
        color = MoonLight,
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
          .background(accent.blendWithMoonNight(0.24f))
          .border(1.dp, accent.blendWithMoonNight(0.45f), CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = symbol.take(2).ifBlank { "?" },
        style = MaterialTheme.typography.labelMedium,
        color = MoonLight,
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
          .background(StarDust8)
          .border(1.dp, StarDust7, CircleShape),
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
          "Check your connection and try again, or open a previously cached track.",
          Sky,
        )
      is RemoteState.RateLimited ->
        Quad(
          Icons.Rounded.HourglassTop,
          "Too many requests right now",
          "The price proxy asked us to slow down for a moment.",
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
          StarDust3,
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
          "Reconnect to fetch this track's candles. Future tracks you open are cached for offline play.",
          Sky,
        )
      is CourseLoadResult.RateLimited ->
        Quad(
          Icons.Rounded.HourglassTop,
          "Rate limited",
          "Please wait a few seconds and tap Retry.",
          Lambo,
        )
      is CourseLoadResult.Empty ->
        Quad(
          Icons.Rounded.SearchOff,
          "Not enough price history",
          "This asset needs at least 30 valid candles in the selected range.",
          StarDust3,
        )
      is CourseLoadResult.ServerError ->
        Quad(
          Icons.Rounded.WarningAmber,
          "Could not load track",
          result.message,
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
    color = StarDust9,
    border = BorderStroke(1.dp, StarDust7),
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
          color = MoonLight,
        )
      }
      Text(
        text = body,
        style = MaterialTheme.typography.bodySmall,
        color = StarDust3,
      )
      OutlinedButton(
        onClick = onRetry,
        shape = CircleShape,
        border = BorderStroke(1.dp, GeckoGreen),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = GeckoGreen),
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

  Column(
    modifier = modifier.fillMaxWidth().background(MoonNight).testTag("attribution_footer"),
  ) {
    HorizontalDivider(thickness = 1.dp, color = StarDust7)
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
          Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { uriHandler.openUri(TailrideConstants.COINGECKO_ATTRIBUTION_URL) }
            .padding(horizontal = 4.dp)
            .testTag("coingecko_attribution_link"),
      ) {
        Image(
          painter = painterResource(R.drawable.cg_logo),
          contentDescription = "CoinGecko logo",
          modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = attributionText,
          style = MaterialTheme.typography.bodySmall,
          color = StarDust3,
        )
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
          contentDescription = null,
          tint = StarDust3,
          modifier = Modifier.size(12.dp),
        )
      }

      if (showGeckoTerminal) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier
              .defaultMinSize(minHeight = 48.dp)
              .clip(RoundedCornerShape(12.dp))
              .clickable { uriHandler.openUri(TailrideConstants.GECKOTERMINAL_ATTRIBUTION_URL) }
              .padding(horizontal = 4.dp)
              .testTag("geckoterminal_attribution_link"),
        ) {
          Image(
            painter = painterResource(R.drawable.gt_logo),
            contentDescription = "GeckoTerminal logo",
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = onchainAttributionText,
            style = MaterialTheme.typography.bodySmall,
            color = StarDust3,
          )
          Spacer(modifier = Modifier.width(4.dp))
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
            contentDescription = null,
            tint = StarDust3,
            modifier = Modifier.size(12.dp),
          )
        }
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
      GeckoGreen.blendWithMoonNight(0.12f)
    } else {
      StarDust9
    }
  val border =
    if (isConnected) {
      GeckoGreen.blendWithMoonNight(0.40f)
    } else {
      StarDust7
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
            tint = GeckoGreen,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = stringResource(R.string.connect_wallet),
            style = MaterialTheme.typography.labelMedium,
            color = MoonLight,
          )
        }
        is WalletState.Connecting -> {
          CircularProgressIndicator(
            color = GeckoGreen,
            strokeWidth = 2.dp,
            modifier = Modifier.size(14.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = stringResource(R.string.connecting_wallet),
            style = MaterialTheme.typography.labelMedium,
            color = StarDust3,
          )
        }
        is WalletState.Connected -> {
          Box(
            modifier = Modifier.size(8.dp).clip(CircleShape).background(GeckoGreen),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = walletState.shortAddress,
            style =
              MaterialTheme.typography.labelMedium.copy(
                fontFamily = JetBrainsMonoFontFamily,
              ),
            color = MoonLight,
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
  onDismiss: () -> Unit,
  onDisconnect: () -> Unit,
) {
  val clipboard = LocalClipboardManager.current
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = StarDust9,
    contentColor = MoonLight,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text(
        text = "Wallet connected",
        style = MaterialTheme.typography.headlineSmall,
        color = MoonLight,
      )
      Text(
        text = "Solana address",
        style = MaterialTheme.typography.labelMedium,
        color = StarDust3,
      )
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MoonNight,
        border = BorderStroke(1.dp, StarDust7),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = walletState.shortAddress,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
            color = MoonLight,
          )
          OutlinedButton(
            onClick = { clipboard.setText(AnnotatedString(walletState.address)) },
            modifier = Modifier.defaultMinSize(minHeight = 44.dp),
          ) {
            Text("Copy address")
          }
        }
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Network", color = StarDust3, style = MaterialTheme.typography.bodyMedium)
        Text("Devnet · ${SeekerConstants.SOLANA_CLUSTER}", color = MoonLight, style = MaterialTheme.typography.labelMedium)
      }
      if (walletState.isSeekerHolder) {
        Surface(
          shape = CircleShape,
          color = Lambo.blendWithMoonNight(0.16f),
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
        onClick = onDisconnect,
        colors = ButtonDefaults.buttonColors(containerColor = Tongue, contentColor = MoonLight),
        modifier = Modifier.fillMaxWidth().height(50.dp),
      ) {
        Text("Disconnect wallet")
      }
    }
  }
}

@Composable
fun WalletNotInstalledDialog(
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = StarDust9,
    titleContentColor = MoonLight,
    textContentColor = StarDust3,
    shape = RoundedCornerShape(24.dp),
    title = {
      Text(
        text = stringResource(R.string.wallet_dialog_title),
        style = MaterialTheme.typography.headlineSmall,
      )
    },
    text = {
      Text(
        text = stringResource(R.string.wallet_dialog_body),
        style = MaterialTheme.typography.bodyMedium,
      )
    },
    confirmButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("wallet_dialog_dismiss"),
      ) {
        Text(
          text = stringResource(R.string.wallet_dialog_dismiss),
          color = GeckoGreen,
          style = MaterialTheme.typography.labelLarge,
        )
      }
    },
  )
}
