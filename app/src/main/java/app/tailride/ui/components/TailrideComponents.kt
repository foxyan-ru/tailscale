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
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.tailride.core.RiskChipData
import app.tailride.core.RiskTone
import app.tailride.core.TailrideConstants
import app.tailride.core.WalletState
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

  Surface(
    shape = CircleShape,
    color = fill,
    border = BorderStroke(1.dp, border),
    tonalElevation = 0.dp,
    shadowElevation = 0.dp,
    modifier = modifier.defaultMinSize(minHeight = 48.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
      Box(
        modifier = Modifier.size(8.dp).clip(CircleShape).background(accent),
      )
      Spacer(modifier = Modifier.width(8.dp))
      Column {
        Text(
          text = data.title,
          style = MaterialTheme.typography.labelMedium.tabular,
          color = MoonLight,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        if (!data.subtitle.isNullOrBlank()) {
          Text(
            text = data.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = StarDust3,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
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
  modifier: Modifier = Modifier,
) {
  val text =
    if (!dateLabel.isNullOrBlank()) {
      "Sample snapshot · $dateLabel (dev fixture)"
    } else {
      stringResource(R.string.sample_snapshot_banner)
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
fun AttributionFooter(
  showGeckoTerminal: Boolean,
  modifier: Modifier = Modifier,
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
          text = stringResource(R.string.attribution_coingecko),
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
            text = stringResource(R.string.attribution_geckoterminal),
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
