package app.tailride.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.tailride.core.WalletState
import app.tailride.ui.PaperBuyOutcome
import app.tailride.ui.theme.TailColors
import app.tailride.ui.theme.BrightGreen
import app.tailride.ui.theme.GeckoGreen
import app.tailride.ui.theme.Tongue
import app.tailride.ui.theme.tabular
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaperBuySheet(
  assetName: String,
  assetSymbol: String,
  entryPriceUsd: Double,
  attribution: String,
  walletState: WalletState,
  onDismiss: () -> Unit,
  onConnectWallet: () -> Unit,
  onConfirm: suspend (Double, Double) -> PaperBuyOutcome,
  initialAmountUsd: Double = 50.0,
) {
  var selectedUsd by remember { mutableStateOf(initialAmountUsd.coerceAtLeast(1.0)) }
  var isConfirming by remember { mutableStateOf(false) }
  var message by remember { mutableStateOf<String?>(null) }
  var savedPosition by remember { mutableStateOf<app.tailride.core.PaperPosition?>(null) }
  val scope = rememberCoroutineScope()
  val uriHandler = LocalUriHandler.current
  val connected = walletState is WalletState.Connected
  val quantity = selectedUsd / entryPriceUsd

  ModalBottomSheet(
    onDismissRequest = { if (!isConfirming) onDismiss() },
    containerColor = TailColors.surface,
    contentColor = TailColors.textPrimary,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text("Paper buy", style = MaterialTheme.typography.headlineSmall, color = TailColors.textPrimary)
      Text("$assetName ($assetSymbol)", style = MaterialTheme.typography.titleMedium, color = TailColors.textPrimary)
      Text("Choose a simulated entry amount", style = MaterialTheme.typography.bodyMedium, color = TailColors.textSecondary)

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(10.0, 50.0, 100.0).forEach { amount ->
          FilterChip(
            selected = selectedUsd == amount,
            onClick = { selectedUsd = amount; message = null },
            label = { Text("$${amount.toInt()}") },
          )
        }
      }

      Surface(
        shape = RoundedCornerShape(16.dp),
        color = TailColors.background,
        border = BorderStroke(1.dp, TailColors.outline),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          ValueLine("Entry price", "$${String.format(Locale.US, "%.8f", entryPriceUsd)}")
          ValueLine("Estimated quantity", String.format(Locale.US, "%.8f %s", quantity, assetSymbol))
          ValueLine("Paper amount", "$${selectedUsd.toInt()}")
        }
      }

      Text(
        "Paper trade only. No real money moves.",
        style = MaterialTheme.typography.bodyMedium,
        color = TailColors.textPrimary,
        fontWeight = FontWeight.Medium,
      )
      Text(attribution, style = MaterialTheme.typography.labelSmall, color = TailColors.textSecondary)

      if (!connected && savedPosition == null) {
        OutlinedButton(
          onClick = onConnectWallet,
          modifier = Modifier.fillMaxWidth().height(50.dp),
        ) {
          Text("Connect Devnet wallet")
        }
      }

      message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = if (savedPosition != null) GeckoGreen else Tongue) }

      savedPosition?.let { position ->
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = BrightGreen.copy(alpha = 0.10f),
          border = BorderStroke(1.dp, BrightGreen),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Paper position saved", color = BrightGreen, style = MaterialTheme.typography.titleSmall)
            position.signature?.let { signature ->
              Text(signature, color = TailColors.textPrimary, style = MaterialTheme.typography.bodySmall, maxLines = 2)
              position.explorerUrl?.let { url ->
                TextButton(onClick = { uriHandler.openUri(url) }) {
                  Text("View on Solana Explorer")
                }
              }
            }
          }
        }
      }

      if (savedPosition == null) {
        Button(
          enabled = connected && !isConfirming,
          onClick = {
            if (!isConfirming) {
              isConfirming = true
              message = null
              scope.launch {
                try {
                  when (val outcome = onConfirm(selectedUsd, entryPriceUsd)) {
                    is PaperBuyOutcome.Success -> {
                      savedPosition = outcome.position
                      message = outcome.notice
                    }
                    is PaperBuyOutcome.Failure -> {
                      message = outcome.message
                    }
                  }
                } catch (cancelled: CancellationException) {
                  throw cancelled
                } catch (error: Throwable) {
                  message = error.message ?: "Paper buy failed. Nothing was saved."
                } finally {
                  isConfirming = false
                }
              }
            }
          },
          colors = ButtonDefaults.buttonColors(containerColor = TailColors.primary, contentColor = TailColors.onPrimary),
          modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
          if (isConfirming) {
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
          }
          Text(if (isConfirming) "Waiting for wallet…" else "Confirm paper buy")
        }
      } else {
        Button(
          onClick = onDismiss,
          colors = ButtonDefaults.buttonColors(containerColor = TailColors.primary, contentColor = TailColors.onPrimary),
          modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text("Done") }
      }

    }
  }
}

@Composable
private fun ValueLine(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(label, color = TailColors.textSecondary, style = MaterialTheme.typography.bodySmall)
    Text(value, color = TailColors.textPrimary, style = MaterialTheme.typography.bodySmall.tabular)
  }
}
