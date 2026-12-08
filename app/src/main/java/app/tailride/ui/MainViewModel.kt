package app.tailride.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.tailride.core.AssetRef
import app.tailride.core.DailyChallenge
import app.tailride.core.RideResult
import app.tailride.core.PaperPosition
import app.tailride.core.TimeRange
import com.solana.mobilewalletadapter.clientlib.ActivityResultSender
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import app.tailride.core.WalletResult
import app.tailride.core.WalletState
import app.tailride.data.CourseLoadResult
import app.tailride.data.CourseRepository
import app.tailride.data.CourseRepositoryFactory
import app.tailride.data.RemoteState
import app.tailride.data.RideHistoryRepository
import app.tailride.data.PaperPositionRepository
import app.tailride.data.SettingsDataStore
import app.tailride.data.DailyStreak
import app.tailride.data.db.TailrideDatabase
import app.tailride.data.remote.ApiResult
import app.tailride.data.remote.ProxyApiClient
import app.tailride.wallet.DevnetAirdropResult
import app.tailride.wallet.DevnetMemoPrepResult
import app.tailride.wallet.SealMessageBuilder
import app.tailride.wallet.SolanaRpcBridge
import app.tailride.wallet.WalletService
import app.tailride.wallet.WalletServiceFactory
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.nio.charset.StandardCharsets
import com.funkatronics.encoders.Base58
import java.util.UUID

class AppContainer(
  context: Context,
  activityResultSender: ActivityResultSender,
) {
  private val appContext = context.applicationContext
  private val walletScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val okHttpClient = ProxyApiClient.defaultOkHttpClient()

  val database = TailrideDatabase.getInstance(appContext)
  val apiClient = ProxyApiClient(client = okHttpClient)
  val courseRepository: CourseRepository =
    CourseRepositoryFactory.create(
      context = appContext,
      apiClient = apiClient,
      courseCacheDao = database.courseCacheDao(),
    )
  val solanaRpcBridge = SolanaRpcBridge(okHttpClient)
  val walletService: WalletService =
    WalletServiceFactory.create(
      context = appContext,
      activityResultSender = activityResultSender,
      apiClient = apiClient,
      scope = walletScope,
    )
  val settingsDataStore = SettingsDataStore(appContext)
  val rideHistoryRepository = RideHistoryRepository(database.rideHistoryDao())
  val paperPositionRepository = PaperPositionRepository(database.paperPositionDao())
}

sealed interface SealRideOutcome {
  data class Success(
    val signature: String,
    val rank: Int? = null,
  ) : SealRideOutcome
  data class Failure(val message: String) : SealRideOutcome
}

sealed interface PaperPriceResult {
  data class Available(
    val priceUsd: Double,
    val asOf: String,
    val attribution: String,
  ) : PaperPriceResult
  data class Unavailable(val message: String) : PaperPriceResult
}

sealed interface PaperBuyOutcome {
  data class Success(val position: PaperPosition, val notice: String? = null) : PaperBuyOutcome
  data class Failure(val message: String) : PaperBuyOutcome
}

data class MainUiState(
  val dailyState: RemoteState<DailyChallenge> = RemoteState.Loading,
  val dailyLeaderboardState: RemoteState<List<app.tailride.core.LeaderboardEntry>> = RemoteState.Loading,
  val featuredState: RemoteState<List<AssetRef>> = RemoteState.Loading,
  val searchQuery: String = "",
  val searchState: RemoteState<List<AssetRef>>? = null,
  val showWalletNotInstalledDialog: Boolean = false,
  val walletMessage: String? = null,
)

class MainViewModel(
  private val courseRepository: CourseRepository,
  private val walletService: WalletService,
  private val apiClient: ProxyApiClient,
  private val solanaRpcBridge: SolanaRpcBridge,
  private val settingsDataStore: SettingsDataStore,
  private val rideHistoryRepository: RideHistoryRepository,
  private val paperPositionRepository: PaperPositionRepository,
) : ViewModel() {

  val walletState: StateFlow<WalletState> = walletService.state

  val rookieAssist: StateFlow<Boolean> =
    settingsDataStore.rookieAssistFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = true,
    )

  val reduceMotionEnabled: StateFlow<Boolean> =
    settingsDataStore.reduceMotionFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = false,
    )

  /** "light" (default), "dark" or "system". */
  val appearance: StateFlow<String> =
    settingsDataStore.appearanceFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = "light",
    )

  val rideHistory: StateFlow<List<RideResult>> =
    rideHistoryRepository.history.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  val dailyStreak: StateFlow<DailyStreak> =
    settingsDataStore.dailyStreakFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = DailyStreak(),
    )

  private val currentPaperPrices = MutableStateFlow<Map<String, Double>>(emptyMap())

  val paperPositions: StateFlow<List<PaperPosition>> =
    combine(paperPositionRepository.positions, currentPaperPrices) { saved, prices ->
      saved.map { it.copy(currentPriceUsd = prices[it.assetKey]) }
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  private val _uiState = MutableStateFlow(MainUiState())
  val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

  private val inMemoryRides = LinkedHashMap<String, RideResult>()
  private var searchJob: Job? = null

  init {
    loadHome()
  }

  fun loadHome() {
    _uiState.update {
      it.copy(
        dailyState = RemoteState.Loading,
        dailyLeaderboardState = RemoteState.Loading,
        featuredState = RemoteState.Loading,
      )
    }
    viewModelScope.launch {
      coroutineScope {
        val featuredDeferred = async { courseRepository.getFeaturedAssets() }
        val dailyDeferred = async { courseRepository.getDailyChallenge() }
        val featured = featuredDeferred.await()
        val daily = dailyDeferred.await()
        val dailyLeaderboard =
          (daily as? RemoteState.Success)?.data?.courseHash
            ?.takeIf { it.isNotBlank() }
            ?.let { courseRepository.getLeaderboard(it) }
            ?: RemoteState.Empty
        _uiState.update {
          it.copy(
            dailyState = daily,
            dailyLeaderboardState = dailyLeaderboard,
            featuredState = featured,
          )
        }
      }
    }
  }

  fun onSearchQueryChanged(query: String) {
    _uiState.update { it.copy(searchQuery = query) }
    searchJob?.cancel()
    val trimmed = query.trim()
    if (trimmed.isEmpty()) {
      _uiState.update { it.copy(searchState = null) }
      return
    }
    _uiState.update { it.copy(searchState = RemoteState.Loading) }
    searchJob =
      viewModelScope.launch {
        delay(300L)
        val result = courseRepository.searchAssets(trimmed)
        _uiState.update { it.copy(searchState = result) }
      }
  }

  fun retrySearch() {
    val trimmed = _uiState.value.searchQuery.trim()
    if (trimmed.isEmpty()) return
    searchJob?.cancel()
    _uiState.update { it.copy(searchState = RemoteState.Loading) }
    searchJob =
      viewModelScope.launch {
        val result = courseRepository.searchAssets(trimmed)
        _uiState.update { it.copy(searchState = result) }
      }
  }

  fun onWalletChipClick() {
    viewModelScope.launch {
      when (walletService.state.value) {
        is WalletState.Connected,
        is WalletState.Connecting -> Unit
        is WalletState.Disconnected -> {
          when (val result = walletService.connect()) {
            is WalletResult.Success -> Unit
            is WalletResult.NoWalletInstalled ->
              _uiState.update { it.copy(showWalletNotInstalledDialog = true) }
            is WalletResult.Cancelled ->
              _uiState.update { it.copy(walletMessage = "Wallet request was declined. Tap Connect to retry.") }
            is WalletResult.Error ->
              _uiState.update { it.copy(walletMessage = result.message) }
          }
        }
      }
    }
  }

  fun disconnectWallet() {
    viewModelScope.launch {
      walletService.disconnect()
    }
  }

  suspend fun sealRide(rideId: String): SealRideOutcome {
    val wallet = walletService.state.value as? WalletState.Connected
      ?: return SealRideOutcome.Failure("Connect your wallet before sealing this ride.")
    val ride = loadRideResult(rideId)
      ?: return SealRideOutcome.Failure("This ride could not be loaded. Reopen the report and retry.")
    ride.sealedSignature?.let {
      return SealRideOutcome.Success(signature = it)
    }

    val nonce = SealMessageBuilder.generateNonceHex()
    val issuedAt = System.currentTimeMillis() / 1_000L
    val survivalBasisPoints = (ride.survivalPct * 100).coerceIn(0, 10_000)
    val message =
      try {
        SealMessageBuilder.buildMessage(
          courseHash = ride.courseHash,
          assetKey = ride.asset.assetKey,
          rangeCode = ride.range.code,
          survivalBasisPoints = survivalBasisPoints,
          inputHash = ride.inputHash,
          nonceHex = nonce,
          issuedAtUnix = issuedAt,
        )
      } catch (error: IllegalArgumentException) {
        return SealRideOutcome.Failure(error.message ?: "Ride data cannot be sealed.")
      }

    val signatureBytes =
      when (val signed = walletService.signMessage(message.toByteArray(StandardCharsets.UTF_8))) {
        is WalletResult.Success -> signed.value
        is WalletResult.NoWalletInstalled ->
          return SealRideOutcome.Failure("No compatible wallet was found. Install or open a Solana wallet and retry.")
        is WalletResult.Cancelled ->
          return SealRideOutcome.Failure("Signing was cancelled in your wallet. You can retry when ready.")
        is WalletResult.Error -> return SealRideOutcome.Failure(signed.message)
      }
    if (signatureBytes.size != 64) {
      return SealRideOutcome.Failure("The wallet returned an invalid signature. Retry the seal.")
    }

    val signature = Base58.encodeToString(signatureBytes)
    return when (
      val posted =
        apiClient.postSealedRide(
          app.tailride.data.remote.SealRideRequestDto(
            message = message,
            signature = signature,
            publicKey = wallet.address,
          ),
        )
    ) {
      is ApiResult.Success -> {
        if (!posted.data.ok) {
          SealRideOutcome.Failure("The proxy did not confirm the sealed ride. Retry the submission.")
        } else {
          val sealedRide = ride.copy(sealedSignature = signature)
          // Upsert the full result so a fast Seal tap cannot race the initial ride insert.
          rideHistoryRepository.saveRide(sealedRide)
          inMemoryRides[rideId] = sealedRide
          // Ride sealing is a detached message signature; it never submits a SOL transaction.
          SealRideOutcome.Success(
            signature = signature,
            rank = posted.data.rank,
          )
        }
      }
      ApiResult.Offline ->
        SealRideOutcome.Failure("You appear to be offline. Reconnect and retry the seal.")
      ApiResult.RateLimited ->
        SealRideOutcome.Failure("The proxy is rate limited. Wait a moment, then retry the seal.")
      ApiResult.NotFound ->
        SealRideOutcome.Failure("The seal endpoint was not found on the proxy.")
      is ApiResult.ServerError ->
        SealRideOutcome.Failure(posted.message)
    }
  }

  suspend fun loadLeaderboard(courseHash: String): RemoteState<List<app.tailride.core.LeaderboardEntry>> {
    if (courseHash.isBlank()) return RemoteState.Empty
    return courseRepository.getLeaderboard(courseHash)
  }

  suspend fun loadPaperBuyPrice(assetKey: String): PaperPriceResult =
    when (val response = apiClient.getPrice(assetKey)) {
      is ApiResult.Success -> {
        val price = response.data.priceUsd
        if (price.isFinite() && price > 0.0) {
          PaperPriceResult.Available(
            priceUsd = price,
            asOf = response.data.asOf,
            attribution =
              response.data.attribution?.takeIf { it.isNotBlank() }
                ?: response.data.onchainAttribution?.takeIf { it.isNotBlank() }
                ?: if (assetKey.startsWith("onchain:")) {
                  "On-chain data provided by GeckoTerminal"
                } else {
                  "Powered by CoinGecko API"
                },
          )
        } else {
          PaperPriceResult.Unavailable("A valid live price is not available for this asset.")
        }
      }
      ApiResult.Offline -> PaperPriceResult.Unavailable("Live pricing is unavailable while offline.")
      ApiResult.RateLimited -> PaperPriceResult.Unavailable("The price service is busy. Try again in a moment.")
      ApiResult.NotFound -> PaperPriceResult.Unavailable(
        "A live price is not available for this asset, so paper buying is disabled.",
      )
      is ApiResult.ServerError -> PaperPriceResult.Unavailable(response.message)
    }

  fun refreshPaperPositions() {
    viewModelScope.launch {
      val saved = paperPositionRepository.positions.first()
      val keys = saved.map { it.assetKey }.distinct()
      val fresh = LinkedHashMap<String, Double>()
      coroutineScope {
        keys.map { key ->
          async {
            when (val response = apiClient.getPrice(key)) {
              is ApiResult.Success ->
                response.data.priceUsd.takeIf { it.isFinite() && it > 0.0 }?.let { key to it }
              else -> null
            }
          }
        }.forEach { deferred -> deferred.await()?.let { (key, price) -> fresh[key] = price } }
      }
      currentPaperPrices.value = fresh
    }
  }

  suspend fun getDevnetBalanceLamports(address: String): Long? =
    solanaRpcBridge.getBalanceLamports(address)

  suspend fun requestDevnetAirdrop(): DevnetAirdropResult {
    val wallet = walletService.state.value as? WalletState.Connected
      ?: return DevnetAirdropResult.Failed("Connect a Solana wallet before requesting Devnet SOL.")
    return solanaRpcBridge.requestDevnetAirdrop(wallet.address)
  }

  suspend fun buyPaperPosition(
    rideId: String,
    usdAmount: Double,
    entryPriceUsd: Double,
  ): PaperBuyOutcome {
    val wallet = walletService.state.value as? WalletState.Connected
      ?: return PaperBuyOutcome.Failure("Connect your Solana wallet before confirming the paper buy.")
    val ride = loadRideResult(rideId)
      ?: return PaperBuyOutcome.Failure("This report could not be loaded. Reopen it and retry.")
    if (!entryPriceUsd.isFinite() || entryPriceUsd <= 0.0) {
      return PaperBuyOutcome.Failure("A valid entry price is required. Paper buying is disabled for this asset.")
    }
    val issuedAt = System.currentTimeMillis() / 1_000L
    val memo = try {
      app.tailride.wallet.PaperTradeMessageBuilder.build(
        assetKey = ride.asset.assetKey,
        usdAmount = usdAmount,
        entryPriceUsd = entryPriceUsd,
        issuedAtUnix = issuedAt,
        courseHash = ride.courseHash,
      )
    } catch (error: IllegalArgumentException) {
      return PaperBuyOutcome.Failure(error.message ?: "This report cannot be used for a paper trade.")
    }

    var signature: String? = null
    var localNotice: String? = null
    try {
      when (val prepared = solanaRpcBridge.prepareDevnetPaperMemoTransaction(wallet.address, memo)) {
        DevnetMemoPrepResult.InsufficientDevnetSol -> {
          localNotice = "Saved. Not recorded on devnet (no devnet SOL)."
        }
        is DevnetMemoPrepResult.RpcFailed -> {
          localNotice = "Saved locally. Devnet memo could not be prepared: ${prepared.reason}"
        }
        is DevnetMemoPrepResult.Ready -> {
          when (val sent = walletService.signAndSendTransaction(prepared.serializedTx)) {
            is WalletResult.Success -> signature = sent.value
            WalletResult.NoWalletInstalled ->
              localNotice = "Saved locally. The wallet app was unavailable for the optional Devnet memo."
            WalletResult.Cancelled ->
              localNotice = "Saved locally. Devnet memo signing was cancelled."
            is WalletResult.Error ->
              localNotice = "Saved locally. The Devnet memo was not recorded: ${sent.message}"
          }
        }
      }
    } catch (cancelled: kotlinx.coroutines.CancellationException) {
      throw cancelled
    } catch (error: Throwable) {
      localNotice =
        "Saved locally. The optional Devnet memo could not be recorded: ${error.message ?: "unknown error"}"
    }

    val position =
      PaperPosition(
        positionId = signature ?: "local-${UUID.randomUUID()}",
        assetKey = ride.asset.assetKey,
        assetName = ride.asset.name,
        assetSymbol = ride.asset.symbol,
        usdAmount = usdAmount,
        entryPriceUsd = entryPriceUsd,
        quantity = usdAmount / entryPriceUsd,
        courseHash = ride.courseHash,
        signature = signature,
        createdAtUnix = issuedAt,
        currentPriceUsd = entryPriceUsd,
      )
    paperPositionRepository.save(position.copy(currentPriceUsd = null))
    currentPaperPrices.update { it + (ride.asset.assetKey to entryPriceUsd) }
    return PaperBuyOutcome.Success(
      position = position,
      notice = localNotice,
    )
  }

  fun dismissWalletDialog() {
    _uiState.update { it.copy(showWalletNotInstalledDialog = false) }
  }

  fun clearWalletMessage() {
    _uiState.update { it.copy(walletMessage = null) }
  }

  fun setRookieAssist(enabled: Boolean) {
    viewModelScope.launch {
      settingsDataStore.setRookieAssist(enabled)
    }
  }

  fun setReduceMotion(enabled: Boolean) {
    viewModelScope.launch {
      settingsDataStore.setReduceMotion(enabled)
    }
  }

  fun setAppearance(value: String) {
    viewModelScope.launch {
      settingsDataStore.setAppearance(value)
    }
  }

  fun recordCompletedRide(result: RideResult) {
    inMemoryRides[result.rideId] = result
    viewModelScope.launch {
      rideHistoryRepository.saveRide(result)
      val daily = (_uiState.value.dailyState as? RemoteState.Success)?.data
      if (daily != null && daily.courseHash.isNotBlank() && daily.courseHash == result.courseHash) {
        settingsDataStore.recordDailyCompletion(daily.date)
      }
    }
  }

  suspend fun loadRideResult(rideId: String): RideResult? {
    val cached = inMemoryRides[rideId]
    if (cached != null) return cached
    val fromDb = rideHistoryRepository.getRide(rideId) ?: return null
    val loaded =
      (courseRepository.getCourse(fromDb.asset.assetKey, fromDb.range) as? CourseLoadResult.Success)
        ?.loaded
    return if (loaded != null) {
      fromDb.copy(terrainX = loaded.course.x, terrainY = loaded.course.y)
    } else {
      fromDb
    }
  }

  suspend fun loadCourse(
    assetKey: String,
    range: TimeRange,
    isMystery: Boolean = false,
  ): CourseLoadResult = courseRepository.getCourse(assetKey, range, isMystery)

  class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return MainViewModel(
        courseRepository = container.courseRepository,
        walletService = container.walletService,
        apiClient = container.apiClient,
        solanaRpcBridge = container.solanaRpcBridge,
        settingsDataStore = container.settingsDataStore,
        rideHistoryRepository = container.rideHistoryRepository,
        paperPositionRepository = container.paperPositionRepository,
      ) as T
    }
  }
}
