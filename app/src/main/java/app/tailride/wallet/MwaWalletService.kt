package app.tailride.wallet

import android.content.ActivityNotFoundException
import android.net.Uri
import app.tailride.core.WalletResult
import app.tailride.core.WalletState
import com.funkatronics.encoders.Base58
import com.solana.mobilewalletadapter.clientlib.ActivityResultSender
import com.solana.mobilewalletadapter.clientlib.ConnectionIdentity
import com.solana.mobilewalletadapter.clientlib.MobileWalletAdapter
import com.solana.mobilewalletadapter.clientlib.Solana
import com.solana.mobilewalletadapter.clientlib.TransactionResult
import com.solana.mobilewalletadapter.clientlib.protocol.MobileWalletAdapterClient
import com.solana.mobilewalletadapter.clientlib.protocol.JsonRpc20Client
import com.solana.mobilewalletadapter.common.signin.SignInWithSolana
import java.util.concurrent.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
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
  private val sessionRestored = CompletableDeferred<Unit>()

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

  init {
    scope.launch {
      try {
        mutex.withLock { restorePersistedSession() }
      } finally {
        sessionRestored.complete(Unit)
      }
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
    walletAdapter.blockchain = Solana.Devnet
    activePublicKeyBytes = decodedKey
    _state.value =
      WalletState.Connected(
        address = persisted.publicKeyBase58,
        label = persisted.accountLabel,
        isSeekerHolder = persisted.isSeekerHolder,
      )
    refreshSeekerStatusInBackground(persisted.publicKeyBase58)
  }

  override suspend fun connect(): WalletResult<WalletState.Connected> {
    sessionRestored.await()
    return mutex.withLock { reauthorizeWithSiws(expectedPublicKey = null) }
  }

  /**
   * Renew an expired MWA authorization with a fresh SIWS prompt. The old public key is pinned
   * during renewals so an authorization refresh cannot silently switch accounts.
   */
  private suspend fun reauthorizeWithSiws(
    expectedPublicKey: ByteArray?,
  ): WalletResult<WalletState.Connected> {
    val previousState = _state.value as? WalletState.Connected
    _state.value = WalletState.Connecting
    walletAdapter.authToken = null
    walletAdapter.blockchain = Solana.Devnet

    val siwsNonce = SealMessageBuilder.generateNonceHex()
    val signInPayload =
      SignInWithSolana.Payload(
        SeekerConstants.SIWS_DOMAIN,
        null as ByteArray?,
        SeekerConstants.SIWS_STATEMENT,
        Uri.parse(SeekerConstants.IDENTITY_URI),
        "1",
        SeekerConstants.SOLANA_CLUSTER,
        siwsNonce,
        null,
        null,
        null,
        null,
        null,
      )

    val txResult =
      runTransactTimed {
        walletAdapter.blockchain = Solana.Devnet
        walletAdapter.transact(activityResultSender, signInPayload = signInPayload) { authResult ->
          authResult
        }
      }

    suspend fun restorePreviousState() {
      walletAdapter.authToken = null
      if (expectedPublicKey != null) {
        // The old token is known to have expired. Do not show a stale Connected state or
        // reload the same expired token after process restart.
        activePublicKeyBytes = null
        try {
          sessionStore.clear()
        } catch (_: Throwable) {
          // The in-memory state still has to return to a retryable disconnected state.
        }
        _state.value = WalletState.Disconnected
      } else {
        _state.value = previousState ?: WalletState.Disconnected
      }
    }

    return when (txResult) {
      is TimedTransactResult.Timeout -> {
        restorePreviousState()
        WalletResult.Error("Wallet connection timed out. Tap Retry to try again.")
      }
      is TimedTransactResult.Result -> {
        when (val res = txResult.value) {
          is TransactionResult.Success -> {
            val authResult = res.authResult
            val signInResult = authResult.signInResult
            val account = authResult.accounts.firstOrNull()
            val pubBytes = signInResult?.publicKey

            if (pubBytes == null || pubBytes.size != 32) {
              restorePreviousState()
              return WalletResult.Error("Wallet did not return a valid SIWS public key.")
            }
            if (account?.publicKey != null && !account.publicKey.contentEquals(pubBytes)) {
              restorePreviousState()
              return WalletResult.Error("Wallet SIWS proof did not match the authorized account.")
            }
            if (expectedPublicKey != null && !expectedPublicKey.contentEquals(pubBytes)) {
              restorePreviousState()
              return WalletResult.Error("The wallet selected a different account. Reconnect and try again.")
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
                expectedStatement = SeekerConstants.SIWS_STATEMENT,
                expectedUri = SeekerConstants.IDENTITY_URI,
                expectedVersion = "1",
                expectedChain = SeekerConstants.SOLANA_CLUSTER,
              )

            if (!verified) {
              restorePreviousState()
              return WalletResult.Error(
                "Sign-In With Solana signature verification failed. Tap Retry to connect again.",
              )
            }

            val newToken = authResult.authToken
            val label = account?.accountLabel ?: previousState?.label
            val seekerKnown = previousState?.isSeekerHolder == true
            try {
              sessionStore.save(
                PersistedWalletSession(
                  authToken = newToken,
                  publicKeyBase58 = addressBase58,
                  accountLabel = label,
                  isSeekerHolder = seekerKnown,
                  updatedAtMs = System.currentTimeMillis(),
                ),
              )
            } catch (cancelled: CancellationException) {
              throw cancelled
            } catch (_: Throwable) {
              restorePreviousState()
              return WalletResult.Error("Could not securely save the wallet session. Try connecting again.")
            }

            walletAdapter.authToken = newToken
            activePublicKeyBytes = pubBytes
            val connected =
              WalletState.Connected(
                address = addressBase58,
                label = label,
                isSeekerHolder = seekerKnown,
              )
            _state.value = connected
            refreshSeekerStatusInBackground(addressBase58)
            WalletResult.Success(connected)
          }
          is TransactionResult.NoWalletFound -> {
            restorePreviousState()
            WalletResult.NoWalletInstalled
          }
          is TransactionResult.Failure -> {
            restorePreviousState()
            mapFailure(res)
          }
        }
      }
    }
  }

  override suspend fun disconnect() {
    sessionRestored.await()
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
      try {
        sessionStore.clear()
      } finally {
        _state.value = WalletState.Disconnected
      }
    }
  }

  override suspend fun signMessage(bytes: ByteArray): WalletResult<ByteArray> {
    sessionRestored.await()
    return mutex.withLock {
      val currentConnected = _state.value as? WalletState.Connected
      val keyBytes = activePublicKeyBytes
      if (currentConnected == null || keyBytes == null) {
        return@withLock WalletResult.Error("Connect your wallet first.")
      }

      walletAdapter.blockchain = Solana.Devnet

      var outcome = executeSignMessage(bytes, keyBytes)
      if (outcome is SignRetryResult.AuthExpired) {
        when (val renewed = reauthorizeWithSiws(expectedPublicKey = keyBytes)) {
          is WalletResult.Success -> outcome = executeSignMessage(bytes, keyBytes)
          WalletResult.NoWalletInstalled -> return@withLock WalletResult.NoWalletInstalled
          WalletResult.Cancelled -> return@withLock WalletResult.Cancelled
          is WalletResult.Error -> return@withLock WalletResult.Error(renewed.message)
        }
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
  }

  override suspend fun signAndSendTransaction(bytes: ByteArray): WalletResult<String> {
    sessionRestored.await()
    return mutex.withLock {
      val currentConnected = _state.value as? WalletState.Connected
      if (currentConnected == null || activePublicKeyBytes == null) {
        return@withLock WalletResult.Error("Connect your wallet first.")
      }

      walletAdapter.blockchain = Solana.Devnet

      var outcome = executeSignAndSendTransaction(bytes)
      if (outcome is SignRetryResult.AuthExpired) {
        val expectedKey = activePublicKeyBytes
          ?: return@withLock WalletResult.Error("Connect your wallet first.")
        when (val renewed = reauthorizeWithSiws(expectedPublicKey = expectedKey)) {
          is WalletResult.Success -> outcome = executeSignAndSendTransaction(bytes)
          WalletResult.NoWalletInstalled -> return@withLock WalletResult.NoWalletInstalled
          WalletResult.Cancelled -> return@withLock WalletResult.Cancelled
          is WalletResult.Error -> return@withLock WalletResult.Error(renewed.message)
        }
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
  }

  private suspend fun executeSignMessage(
    bytes: ByteArray,
    expectedKeyBytes: ByteArray,
  ): SignRetryResult<ByteArray> {
    val timed =
      runTransactTimed {
        walletAdapter.transact(activityResultSender) { authResult ->
          val targetAddr = authResult.accounts.firstOrNull()?.publicKey ?: expectedKeyBytes
          if (!targetAddr.contentEquals(expectedKeyBytes)) {
            throw IllegalStateException("The wallet selected a different account. Reconnect and try again.")
          }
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
            if (!signerKey.contentEquals(expectedKeyBytes)) {
              return SignRetryResult.Failure("The wallet selected a different account. Reconnect and try again.")
            }
            if (signature == null || signature.size != 64) {
              return SignRetryResult.Failure("Wallet returned an invalid detached signature.")
            }
            if (!SiwsVerifier.verifyEd25519(signerKey, bytes, signature)) {
              return SignRetryResult.Failure("Signed payload failed local Ed25519 verification.")
            }
            persistUpdatedAuth(authResult, signerKey)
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
  ): SignRetryResult<String> {
    val timed =
      runTransactTimed {
        walletAdapter.transact(activityResultSender) { authResult ->
          val expectedKey = activePublicKeyBytes
            ?: throw IllegalStateException("Wallet session expired. Reconnect and retry.")
          val authorizedKey = authResult.accounts.firstOrNull()?.publicKey ?: expectedKey
          if (!authorizedKey.contentEquals(expectedKey)) {
            throw IllegalStateException("The wallet selected a different account. Reconnect and try again.")
          }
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
            val expectedKey = activePublicKeyBytes
              ?: return SignRetryResult.Failure("Wallet session expired. Reconnect and retry.")
            val signerKey = authResult.accounts.firstOrNull()?.publicKey ?: expectedKey
            if (!signerKey.contentEquals(expectedKey)) {
              return SignRetryResult.Failure("The wallet selected a different account. Reconnect and try again.")
            }
            persistUpdatedAuth(authResult, signerKey)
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
  ) {
    val addressBase58 = Base58.encodeToString(keyBytes)
    val prevConnected = _state.value as? WalletState.Connected
    val label = authResult.accounts.firstOrNull()?.accountLabel ?: prevConnected?.label
    val isSeeker = prevConnected?.isSeekerHolder ?: false
    walletAdapter.authToken = authResult.authToken
    activePublicKeyBytes = keyBytes
    walletAdapter.blockchain = Solana.Devnet
    sessionStore.save(
      PersistedWalletSession(
        authToken = authResult.authToken,
        publicKeyBase58 = addressBase58,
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
    } catch (cancelled: CancellationException) {
      currentCoroutineContext().ensureActive()
      TimedTransactResult.Result(
        TransactionResult.Failure<T>("Wallet session cancelled", cancelled),
      )
    } catch (t: Throwable) {
      TimedTransactResult.Result(
        TransactionResult.Failure<T>(t.message ?: "Wallet interaction failed", Exception(t)),
      )
    }

  private fun mapFailure(failure: TransactionResult.Failure<*>): WalletResult<Nothing> {
    val msg = failure.message.orEmpty() + " " + failure.e.message.orEmpty()
    val lower = msg.lowercase()
    val rpcCode = (failure.e as? JsonRpc20Client.JsonRpc20RemoteException)?.code
    return when {
      rpcCode == -3 || rpcCode == -4 ->
        WalletResult.Cancelled
      rpcCode == -7 ->
        WalletResult.Error("This wallet does not support the requested Devnet chain. Enable Devnet and retry.")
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
    if (rpcCode == -3 || rpcCode == -4) {
      return SignRetryResult.Cancelled
    }
    if (
      rpcCode == -32002 ||
        rpcCode == -1 ||
        ("authorization" in msg && ("invalid" in msg || "failed" in msg)) ||
        "auth_token" in msg ||
        "unauthorized" in msg
    ) {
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
