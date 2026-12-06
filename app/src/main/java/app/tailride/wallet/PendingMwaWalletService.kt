package app.tailride.wallet

import app.tailride.core.WalletResult
import app.tailride.core.WalletState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// Minimal test/fallback WalletService that never simulates signing and always reports NoWalletInstalled.
class PendingMwaWalletService : WalletService {
  private val _state = MutableStateFlow<WalletState>(WalletState.Disconnected)
  override val state: StateFlow<WalletState> = _state.asStateFlow()

  override suspend fun connect(cluster: String): WalletResult<WalletState.Connected> {
    _state.value = WalletState.Disconnected
    return WalletResult.NoWalletInstalled
  }

  override suspend fun disconnect() {
    _state.value = WalletState.Disconnected
  }

  override suspend fun signMessage(
    bytes: ByteArray,
    cluster: String,
  ): WalletResult<ByteArray> = WalletResult.NoWalletInstalled

  override suspend fun signAndSendTransaction(
    bytes: ByteArray,
    cluster: String,
  ): WalletResult<String> = WalletResult.NoWalletInstalled
}
