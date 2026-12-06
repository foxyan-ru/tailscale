package app.tailride.wallet

import app.tailride.core.WalletResult
import app.tailride.core.WalletState
import java.security.MessageDigest
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// DEBUG-ONLY simulated wallet for UI previews when BuildConfig.PREVIEW_WALLET is true.
// Not compiled into release builds.
class PreviewWalletService : WalletService {
  private val _state = MutableStateFlow<WalletState>(WalletState.Disconnected)
  override val state: StateFlow<WalletState> = _state.asStateFlow()

  override suspend fun connect(cluster: String): WalletResult<WalletState.Connected> {
    _state.value = WalletState.Connecting
    delay(450L)
    val connected =
      WalletState.Connected(
        address = "7xKXtg2CW87d97TXJSDpbD5jBkheTqA83TZRuJosgAsU",
        label = "Seeker Preview",
        isSeekerHolder = true,
        cluster = cluster,
      )
    _state.value = connected
    return WalletResult.Success(connected)
  }

  override suspend fun disconnect() {
    _state.value = WalletState.Disconnected
  }

  override suspend fun signMessage(
    bytes: ByteArray,
    cluster: String,
  ): WalletResult<ByteArray> {
    val current = _state.value
    if (current !is WalletState.Connected) {
      return WalletResult.Error("Connect your wallet first.")
    }
    delay(300L)
    val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
    val sig = ByteArray(64)
    for (i in sig.indices) {
      sig[i] = digest[i % digest.size]
    }
    return WalletResult.Success(sig)
  }

  override suspend fun signAndSendTransaction(
    bytes: ByteArray,
    cluster: String,
  ): WalletResult<String> {
    val current = _state.value
    if (current !is WalletState.Connected) {
      return WalletResult.Error("Connect your wallet first.")
    }
    delay(350L)
    return WalletResult.Success("5PreviewTxSigTailrideDemo1111111111111111111111")
  }
}
