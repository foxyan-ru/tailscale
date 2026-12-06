package app.tailride.wallet

import app.tailride.core.WalletResult
import app.tailride.core.WalletState
import kotlinx.coroutines.flow.StateFlow

interface WalletService {
  val state: StateFlow<WalletState>

  suspend fun connect(cluster: String = SeekerConstants.CLUSTER_DEVNET): WalletResult<WalletState.Connected>

  suspend fun disconnect()

  suspend fun signMessage(
    bytes: ByteArray,
    cluster: String = SeekerConstants.CLUSTER_DEVNET,
  ): WalletResult<ByteArray>

  suspend fun signAndSendTransaction(
    bytes: ByteArray,
    cluster: String = SeekerConstants.CLUSTER_DEVNET,
  ): WalletResult<String>
}
