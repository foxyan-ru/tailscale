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
import app.tailride.ui.theme.ActionLime
import app.tailride.ui.theme.BrightGreen
import app.tailride.ui.theme.GeckoGreen
import app.tailride.ui.theme.MoonLight
import app.tailride.ui.theme.MoonNight
import app.tailride.ui.theme.StarDust3
import app.tailride.ui.theme.StarDust7
import app.tailride.ui.theme.StarDust9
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
  onGetDevnetSol: suspend () -> Boolean,
) {
  var selectedUsd by remember { mutableStateOf(50.0) }
  var isConfirming by remember { mutableStateOf(false) }
  var isAirdropping by remember { mutableStateOf(false) }
  var needsDevnetSol by remember { mutableStateOf(false) }
  var message by remember { mutableStateOf<String?>(null) }
  var transactionSignature by remember { mutableStateOf<String?>(null) }
  val scope = rememberCoroutineScope()
  val uriHandler = LocalUriHandler.current
  val connected = walletState is WalletState.Connected
  val quantity = selectedUsd / entryPriceUsd

  ModalBottomSheet(
    onDismissRequest = { if (!isConfirming && !isAirdropping) onDismiss() },
    containerColor = StarDust9,
    contentColor = MoonLight,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text("Paper buy", style = MaterialTheme.typography.headlineSmall, color = MoonLight)
      Text("$assetName ($assetSymbol)", style = MaterialTheme.typography.titleMedium, color = MoonLight)
      Text("Choose a simulated entry amount", style = MaterialTheme.typography.bodyMedium, color = StarDust3)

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
        color = MoonNight,
        border = BorderStroke(1.dp, StarDust7),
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
        "This is a paper trade on devnet. No real money moves.",
        style = MaterialTheme.typography.bodyMedium,
        color = MoonLight,
        fontWeight = FontWeight.Medium,
      )
      Text(attribution, style = MaterialTheme.typography.labelSmall, color = StarDust3)

      if (!connected && transactionSignature == null) {
        OutlinedButton(
          onClick = onConnectWallet,
          modifier = Modifier.fillMaxWidth().height(50.dp),
        ) {
          Text("Connect Devnet wallet")
        }
      }

      if (needsDevnetSol && transactionSignature == null) {
        Text(
          "This Devnet wallet needs SOL for the network fee. Request test SOL, then press Confirm paper buy yourself.",
          style = MaterialTheme.typography.bodySmall,
          color = StarDust3,
        )
        OutlinedButton(
          enabled = !isAirdropping,
          onClick = {
            if (!isAirdropping) {
              isAirdropping = true
              message = null
              scope.launch {
                try {
                  val funded = onGetDevnetSol()
                  message = if (funded) {
                    needsDevnetSol = false
                    "Devnet SOL is confirmed. Review the details and tap Confirm paper buy."
                  } else {
                    "The Devnet airdrop did not complete. Try again or use the Solana faucet."
                  }
                } catch (cancelled: CancellationException) {
                  throw cancelled
                } catch (error: Throwable) {
                  message = error.message ?: "Could not request Devnet SOL."
                } finally {
                  isAirdropping = false
                }
              }
            }
          },
          modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
          if (isAirdropping) CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
          else Text("Get devnet SOL")
        }
      }

      message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = if (needsDevnetSol) Tongue else GeckoGreen) }

      transactionSignature?.let { signature ->
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = BrightGreen.copy(alpha = 0.10f),
          border = BorderStroke(1.dp, BrightGreen),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Paper position saved", color = BrightGreen, style = MaterialTheme.typography.titleSmall)
            Text(signature, color = MoonLight, style = MaterialTheme.typography.bodySmall, maxLines = 2)
            TextButton(onClick = { uriHandler.openUri("https://explorer.solana.com/tx/$signature?cluster=devnet") }) {
              Text("View on Solana Explorer")
            }
          }
        }
      }

      if (transactionSignature == null) {
        Button(
          enabled = connected && !isConfirming && !isAirdropping,
          onClick = {
            if (!isConfirming) {
              isConfirming = true
              message = null
              scope.launch {
                try {
                  when (val outcome = onConfirm(selectedUsd, entryPriceUsd)) {
                    is PaperBuyOutcome.Success -> {
                      transactionSignature = outcome.position.signature
                      needsDevnetSol = false
                      message = null
                    }
                    PaperBuyOutcome.NeedsDevnetSol -> {
                      needsDevnetSol = true
                      message = "Not enough Devnet SOL to pay the transaction fee."
                    }
                    is PaperBuyOutcome.Failure -> {
                      needsDevnetSol = false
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
          colors = ButtonDefaults.buttonColors(containerColor = ActionLime, contentColor = MoonNight),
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
          colors = ButtonDefaults.buttonColors(containerColor = ActionLime, contentColor = MoonNight),
          modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text("Done") }
      }

      TextButton(onClick = { uriHandler.openUri("https://faucet.solana.com") }) {
        Text("Solana Devnet faucet")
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
    Text(label, color = StarDust3, style = MaterialTheme.typography.bodySmall)
    Text(value, color = MoonLight, style = MaterialTheme.typography.bodySmall.tabular)
  }
}
