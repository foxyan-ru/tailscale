package app.tailride.wallet

import android.content.ActivityNotFoundException
import android.net.Uri
import app.tailride.core.WalletResult
import app.tailride.core.WalletState
import com.funkatronics.encoders.Base58
import com.solana.mobilewalletadapter.clientlib.ActivityResultSender
import com.solana.mobilewalletadapter.clientlib.Blockchain
import com.solana.mobilewalletadapter.clientlib.ConnectionIdentity
import com.solana.mobilewalletadapter.clientlib.MobileWalletAdapter
import com.solana.mobilewalletadapter.clientlib.Solana
import com.solana.mobilewalletadapter.clientlib.TransactionResult
import com.solana.mobilewalletadapter.clientlib.protocol.MobileWalletAdapterClient
import com.solana.mobilewalletadapter.clientlib.protocol.JsonRpc20Client
import com.solana.mobilewalletadapter.common.signin.SignInWithSolana
import java.util.concurrent.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout

class MwaWalletService(
  private val activityResultSender: ActivityResultSender,
  private val sessionStore: WalletSessionStore,
  private val seekerChecker: SeekerGenesisChecker,
  private val scope: CoroutineScope,
) : WalletService {

  private val _state = MutableStateFlow<WalletState>(WalletState.Disconnected)
  override val state: StateFlow<WalletState> = _state.asStateFlow()

  private val mutex = Mutex()

  private val walletAdapter =
    MobileWalletAdapter(
      connectionIdentity =
        ConnectionIdentity(
          identityUri = Uri.parse(SeekerConstants.IDENTITY_URI),
          iconUri = Uri.parse(SeekerConstants.IDENTITY_ICON_PATH),
          identityName = SeekerConstants.IDENTITY_NAME,
        ),
    )

  private var activePublicKeyBytes: ByteArray? = null
  private var activeCluster: String = SeekerConstants.CLUSTER_DEVNET

  init {
    scope.launch {
      restorePersistedSession()
    }
  }

  private suspend fun restorePersistedSession() {
    val persisted = sessionStore.load() ?: return
    val decodedKey =
      try {
        Base58.decode(persisted.publicKeyBase58)
      } catch (_: Throwable) {
        sessionStore.clear()
        return
      }
    if (decodedKey.size != 32) {
      sessionStore.clear()
      return
    }
    walletAdapter.authToken = persisted.authToken
    walletAdapter.blockchain = blockchainForCluster(persisted.cluster)
    activePublicKeyBytes = decodedKey
    activeCluster = persisted.cluster
    _state.value =
      WalletState.Connected(
        address = persisted.publicKeyBase58,
        label = persisted.accountLabel,
        isSeekerHolder = persisted.isSeekerHolder,
        cluster = persisted.cluster,
      )
    refreshSeekerStatusInBackground(persisted.publicKeyBase58)
  }

  override suspend fun connect(cluster: String): WalletResult<WalletState.Connected> =
    mutex.withLock {
      _state.value = WalletState.Connecting
      val previousState =
        activePublicKeyBytes?.let { pub ->
          WalletState.Connected(
            address = Base58.encodeToString(pub),
            isSeekerHolder = (_state.value as? WalletState.Connected)?.isSeekerHolder ?: false,
            cluster = activeCluster,
          )
        }

      // Fresh explicit connect forces SIWS + fresh authorization for the target cluster.
      walletAdapter.authToken = null
      walletAdapter.blockchain = blockchainForCluster(cluster)

      val siwsNonce = SealMessageBuilder.generateNonceHex()
      val signInPayload =
        SignInWithSolana.Payload(
          SeekerConstants.SIWS_DOMAIN,
          null as ByteArray?,
          SeekerConstants.SIWS_STATEMENT,
          null,
          null,
          cluster,
          siwsNonce,
          null,
          null,
          null,
          null,
          null,
        )

      val txResult =
        runTransactTimed {
          walletAdapter.transact(activityResultSender, signInPayload = signInPayload) { authResult ->
            authResult
          }
        }

      return@withLock when (txResult) {
        is TimedTransactResult.Timeout -> {
          _state.value = previousState ?: WalletState.Disconnected
          WalletResult.Error("Wallet connection timed out. Tap Retry to try again.")
        }
        is TimedTransactResult.Result -> {
          when (val res = txResult.value) {
            is TransactionResult.Success -> {
              val authResult = res.authResult
              val signInResult = authResult.signInResult
              val account = authResult.accounts.firstOrNull()
              val pubBytes = signInResult?.publicKey ?: account?.publicKey
              if (pubBytes == null || pubBytes.size != 32) {
                walletAdapter.authToken = null
                _state.value = WalletState.Disconnected
                return@withLock WalletResult.Error("Wallet did not return a valid Solana account.")
              }
              if (signInResult == null) {
                walletAdapter.authToken = null
                _state.value = WalletState.Disconnected
                return@withLock WalletResult.Error(
                  "Sign-In With Solana proof was missing from wallet response.",
                )
              }

              val addressBase58 = Base58.encodeToString(pubBytes)
              val verified =
                SiwsVerifier.verifySignInResult(
                  publicKey32 = pubBytes,
                  signedMessage = signInResult.signedMessage,
                  signature64 = signInResult.signature,
                  expectedDomain = SeekerConstants.SIWS_DOMAIN,
                  expectedNonce = siwsNonce,
                  expectedAddress = addressBase58,
                )

              if (!verified) {
                walletAdapter.authToken = null
                _state.value = WalletState.Disconnected
                return@withLock WalletResult.Error(
                  "Sign-In With Solana signature verification failed. Tap Retry to connect again.",
                )
              }

              val newToken = authResult.authToken
              walletAdapter.authToken = newToken
              activePublicKeyBytes = pubBytes
              activeCluster = cluster
              val label = account?.accountLabel

              val isSeeker =
                try {
                  seekerChecker.checkOwnsSeekerGenesisToken(addressBase58)
                } catch (_: Throwable) {
                  false
                }

              sessionStore.save(
                PersistedWalletSession(
                  authToken = newToken,
                  publicKeyBase58 = addressBase58,
                  cluster = cluster,
                  accountLabel = label,
                  isSeekerHolder = isSeeker,
                  updatedAtMs = System.currentTimeMillis(),
                ),
              )

              val connected =
                WalletState.Connected(
                  address = addressBase58,
                  label = label,
                  isSeekerHolder = isSeeker,
                  cluster = cluster,
                )
              _state.value = connected
              WalletResult.Success(connected)
            }
            is TransactionResult.NoWalletFound -> {
              _state.value = previousState ?: WalletState.Disconnected
              WalletResult.NoWalletInstalled
            }
            is TransactionResult.Failure -> {
              _state.value = previousState ?: WalletState.Disconnected
              mapFailure(res)
            }
          }
        }
      }
    }

  override suspend fun disconnect() {
    mutex.withLock {
      val token = walletAdapter.authToken
      if (!token.isNullOrBlank()) {
        try {
          withTimeout(10_000L) {
            walletAdapter.disconnect(activityResultSender)
          }
        } catch (_: Throwable) {
          // Best-effort deauthorize; always clear local session state cleanly.
        }
      }
      walletAdapter.authToken = null
      activePublicKeyBytes = null
      activeCluster = SeekerConstants.CLUSTER_DEVNET
      sessionStore.clear()
      _state.value = WalletState.Disconnected
    }
  }

  override suspend fun signMessage(
    bytes: ByteArray,
    cluster: String,
  ): WalletResult<ByteArray> =
    mutex.withLock {
      val currentConnected = _state.value as? WalletState.Connected
      val keyBytes = activePublicKeyBytes
      if (currentConnected == null || keyBytes == null) {
        return@withLock WalletResult.Error("Connect your wallet first.")
      }

      if (activeCluster != cluster) {
        walletAdapter.authToken = null
      }
      walletAdapter.blockchain = blockchainForCluster(cluster)

      var outcome = executeSignMessage(bytes, keyBytes, cluster)
      if (outcome is SignRetryResult.AuthExpired) {
        walletAdapter.authToken = null
        outcome = executeSignMessage(bytes, keyBytes, cluster)
      }

      return@withLock when (outcome) {
        is SignRetryResult.Success -> WalletResult.Success(outcome.value)
        is SignRetryResult.NoWallet -> WalletResult.NoWalletInstalled
        is SignRetryResult.Cancelled -> WalletResult.Cancelled
        is SignRetryResult.AuthExpired ->
          WalletResult.Error("Wallet session expired. Reconnect and tap Retry.")
        is SignRetryResult.Failure -> WalletResult.Error(outcome.message)
      }
    }

  override suspend fun signAndSendTransaction(
    bytes: ByteArray,
    cluster: String,
  ): WalletResult<String> =
    mutex.withLock {
      val currentConnected = _state.value as? WalletState.Connected
      if (currentConnected == null || activePublicKeyBytes == null) {
        return@withLock WalletResult.Error("Connect your wallet first.")
      }

      if (activeCluster != cluster) {
        walletAdapter.authToken = null
      }
      walletAdapter.blockchain = blockchainForCluster(cluster)

      var outcome = executeSignAndSendTransaction(bytes, cluster)
      if (outcome is SignRetryResult.AuthExpired) {
        walletAdapter.authToken = null
        outcome = executeSignAndSendTransaction(bytes, cluster)
      }

      return@withLock when (outcome) {
        is SignRetryResult.Success -> WalletResult.Success(outcome.value)
        is SignRetryResult.NoWallet -> WalletResult.NoWalletInstalled
        is SignRetryResult.Cancelled -> WalletResult.Cancelled
        is SignRetryResult.AuthExpired ->
          WalletResult.Error("Wallet session expired. Reconnect and tap Retry.")
        is SignRetryResult.Failure -> WalletResult.Error(outcome.message)
      }
    }

  private suspend fun executeSignMessage(
    bytes: ByteArray,
    expectedKeyBytes: ByteArray,
    cluster: String,
  ): SignRetryResult<ByteArray> {
    val timed =
      runTransactTimed {
        walletAdapter.transact(activityResultSender) { authResult ->
          val targetAddr = authResult.accounts.firstOrNull()?.publicKey ?: expectedKeyBytes
          val signResult =
            signMessagesDetached(
              messages = arrayOf(bytes),
              addresses = arrayOf(targetAddr),
            )
          authResult to signResult
        }
      }

    return when (timed) {
      is TimedTransactResult.Timeout ->
        SignRetryResult.Failure("Wallet signing timed out. Tap Retry to sign again.")
      is TimedTransactResult.Result -> {
        when (val res = timed.value) {
          is TransactionResult.Success -> {
            val (authResult, signResult) = res.payload
            val signedItem = signResult.messages.firstOrNull()
            val signature = signedItem?.signatures?.firstOrNull()
            val signerKey = authResult.accounts.firstOrNull()?.publicKey ?: expectedKeyBytes
            if (signature == null || signature.size != 64) {
              return SignRetryResult.Failure("Wallet returned an invalid detached signature.")
            }
            if (!SiwsVerifier.verifyEd25519(signerKey, bytes, signature)) {
              return SignRetryResult.Failure("Signed payload failed local Ed25519 verification.")
            }
            persistUpdatedAuth(authResult, signerKey, cluster)
            SignRetryResult.Success(signature)
          }
          is TransactionResult.NoWalletFound -> SignRetryResult.NoWallet
          is TransactionResult.Failure -> classifySignFailure(res)
        }
      }
    }
  }

  private suspend fun executeSignAndSendTransaction(
    serializedTx: ByteArray,
    cluster: String,
  ): SignRetryResult<String> {
    val timed =
      runTransactTimed {
        walletAdapter.transact(activityResultSender) { authResult ->
          val sendResult =
            signAndSendTransactions(
              transactions = arrayOf(serializedTx),
            )
          authResult to sendResult
        }
      }

    return when (timed) {
      is TimedTransactResult.Timeout ->
        SignRetryResult.Failure("Transaction approval timed out.")
      is TimedTransactResult.Result -> {
        when (val res = timed.value) {
          is TransactionResult.Success -> {
            val (authResult, sendResult) = res.payload
            val sigBytes = sendResult.signatures.firstOrNull()
            if (sigBytes == null || sigBytes.isEmpty()) {
              return SignRetryResult.Failure("Wallet did not return a transaction signature.")
            }
            val signerKey = authResult.accounts.firstOrNull()?.publicKey ?: activePublicKeyBytes
            if (signerKey != null) {
              persistUpdatedAuth(authResult, signerKey, cluster)
            }
            SignRetryResult.Success(Base58.encodeToString(sigBytes))
          }
          is TransactionResult.NoWalletFound -> SignRetryResult.NoWallet
          is TransactionResult.Failure -> classifySignFailure(res)
        }
      }
    }
  }

  private suspend fun persistUpdatedAuth(
    authResult: MobileWalletAdapterClient.AuthorizationResult,
    keyBytes: ByteArray,
    cluster: String,
  ) {
    val addressBase58 = Base58.encodeToString(keyBytes)
    val prevConnected = _state.value as? WalletState.Connected
    val label = authResult.accounts.firstOrNull()?.accountLabel ?: prevConnected?.label
    val isSeeker = prevConnected?.isSeekerHolder ?: false
    walletAdapter.authToken = authResult.authToken
    activePublicKeyBytes = keyBytes
    activeCluster = cluster
    sessionStore.save(
      PersistedWalletSession(
        authToken = authResult.authToken,
        publicKeyBase58 = addressBase58,
        cluster = cluster,
        accountLabel = label,
        isSeekerHolder = isSeeker,
        updatedAtMs = System.currentTimeMillis(),
      ),
    )
    _state.value =
      WalletState.Connected(
        address = addressBase58,
        label = label,
        isSeekerHolder = isSeeker,
        cluster = cluster,
      )
  }

  private fun refreshSeekerStatusInBackground(addressBase58: String) {
    scope.launch(Dispatchers.IO) {
      val verified = seekerChecker.checkOwnsSeekerGenesisToken(addressBase58)
      val current = _state.value
      if (current is WalletState.Connected && current.address == addressBase58) {
        if (current.isSeekerHolder != verified) {
          _state.value = current.copy(isSeekerHolder = verified)
          sessionStore.updateSeekerStatus(verified)
        }
      }
    }
  }

  private fun blockchainForCluster(cluster: String): Blockchain =
    when (cluster) {
      SeekerConstants.CLUSTER_MAINNET -> Solana.Mainnet
      else -> Solana.Devnet
    }

  private suspend fun <T> runTransactTimed(
    block: suspend () -> TransactionResult<T>,
  ): TimedTransactResult<T> =
    try {
      val result = withTimeout(TRANSACT_TIMEOUT_MS) { block() }
      TimedTransactResult.Result(result)
    } catch (_: TimeoutCancellationException) {
      TimedTransactResult.Timeout
    } catch (e: ActivityNotFoundException) {
      TimedTransactResult.Result(TransactionResult.NoWalletFound(e.message ?: "No wallet installed"))
    } catch (e: CancellationException) {
      TimedTransactResult.Result(
        TransactionResult.Failure<T>("Wallet session cancelled", e),
      )
    } catch (t: Throwable) {
      TimedTransactResult.Result(
        TransactionResult.Failure<T>(t.message ?: "Wallet interaction failed", Exception(t)),
      )
    }

  private fun mapFailure(failure: TransactionResult.Failure<*>): WalletResult<Nothing> {
    val msg = failure.message.orEmpty() + " " + failure.e.message.orEmpty()
    val lower = msg.lowercase()
    return when {
      failure.e is CancellationException ||
        "declin" in lower ||
        "reject" in lower ||
        "cancel" in lower ||
        "denied" in lower -> WalletResult.Cancelled
      "timeout" in lower || "timed out" in lower ->
        WalletResult.Error("Wallet request timed out. Tap Retry to try again.")
      "closed" in lower || "eof" in lower || "websocket" in lower || "disconnected" in lower ->
        WalletResult.Error("Wallet closed before finishing. Tap Retry to reconnect.")
      else ->
        WalletResult.Error(
          failure.message.takeIf { !it.isNullOrBlank() }
            ?: "Could not complete wallet request. Tap Retry.",
        )
    }
  }

  private fun <T> classifySignFailure(failure: TransactionResult.Failure<*>): SignRetryResult<T> {
    val exc = failure.e
    val msg = (failure.message.orEmpty() + " " + exc.message.orEmpty()).lowercase()
    val rpcCode = (exc as? JsonRpc20Client.JsonRpc20RemoteException)?.code
    if (rpcCode == -32002 || "authorization" in msg && "invalid" in msg || "auth_token" in msg) {
      return SignRetryResult.AuthExpired
    }
    return when (val mapped = mapFailure(failure)) {
      is WalletResult.Cancelled -> SignRetryResult.Cancelled
      is WalletResult.NoWalletInstalled -> SignRetryResult.NoWallet
      is WalletResult.Error -> SignRetryResult.Failure(mapped.message)
      is WalletResult.Success -> SignRetryResult.Failure("Unexpected wallet state")
    }
  }

  private sealed interface TimedTransactResult<out T> {
    data class Result<T>(val value: TransactionResult<T>) : TimedTransactResult<T>

    data object Timeout : TimedTransactResult<Nothing>
  }

  private sealed interface SignRetryResult<out T> {
    data class Success<T>(val value: T) : SignRetryResult<T>

    data object NoWallet : SignRetryResult<Nothing>

    data object Cancelled : SignRetryResult<Nothing>

    data object AuthExpired : SignRetryResult<Nothing>

    data class Failure(val message: String) : SignRetryResult<Nothing>
  }

  companion object {
    private const val TRANSACT_TIMEOUT_MS = 45_000L
  }
}
