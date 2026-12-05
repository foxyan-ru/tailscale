package app.tailride.wallet

import app.tailride.core.WalletResult
import app.tailride.core.WalletState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// Placeholder MWA implementation until Solana Mobile MWA 2.0 is wired in the wallet phase.
// Never simulates signing; reports NoWalletInstalled safely so the user sees the install prompt.
class PendingMwaWalletService : WalletService {
  private val _state = MutableStateFlow<WalletState>(WalletState.Disconnected)
  override val state: StateFlow<WalletState> = _state.asStateFlow()

  override suspend fun connect(): WalletResult<WalletState.Connected> {
    _state.value = WalletState.Disconnected
    return WalletResult.NoWalletInstalled
  }

  override suspend fun disconnect() {
    _state.value = WalletState.Disconnected
  }

  override suspend fun signMessage(bytes: ByteArray): WalletResult<ByteArray> =
    WalletResult.NoWalletInstalled

  override suspend fun signAndSendTransaction(
    bytes: ByteArray,
    cluster: String,
  ): WalletResult<String> = WalletResult.NoWalletInstalled
}
