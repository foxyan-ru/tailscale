package app.tailride.wallet

import app.tailride.core.WalletResult
import app.tailride.core.WalletState
import kotlinx.coroutines.flow.StateFlow

/** All wallet operations are Devnet-only; no cluster parameter or mainnet signing path exists. */
interface WalletService {
  val state: StateFlow<WalletState>
  suspend fun connect(): WalletResult<WalletState.Connected>
  suspend fun disconnect()
  suspend fun signMessage(bytes: ByteArray): WalletResult<ByteArray>
  suspend fun signAndSendTransaction(bytes: ByteArray): WalletResult<String>
}
