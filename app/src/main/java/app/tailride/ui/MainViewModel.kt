package app.tailride.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.tailride.core.AssetRef
import app.tailride.core.DailyChallenge
import app.tailride.core.RideResult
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
import app.tailride.data.SettingsDataStore
import app.tailride.data.db.TailrideDatabase
import app.tailride.data.remote.ProxyApiClient
import app.tailride.wallet.WalletService
import app.tailride.wallet.WalletServiceFactory
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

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
  val walletService: WalletService =
    WalletServiceFactory.create(
      context = appContext,
      activityResultSender = activityResultSender,
      okHttpClient = okHttpClient,
      scope = walletScope,
    )
  val settingsDataStore = SettingsDataStore(appContext)
  val rideHistoryRepository = RideHistoryRepository(database.rideHistoryDao())
}

data class MainUiState(
  val dailyState: RemoteState<DailyChallenge> = RemoteState.Loading,
  val featuredState: RemoteState<List<AssetRef>> = RemoteState.Loading,
  val searchQuery: String = "",
  val searchState: RemoteState<List<AssetRef>>? = null,
  val showWalletNotInstalledDialog: Boolean = false,
  val walletMessage: String? = null,
)

class MainViewModel(
  private val courseRepository: CourseRepository,
  private val walletService: WalletService,
  private val settingsDataStore: SettingsDataStore,
  private val rideHistoryRepository: RideHistoryRepository,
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

  val rideHistory: StateFlow<List<RideResult>> =
    rideHistoryRepository.history.stateIn(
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
        featuredState = RemoteState.Loading,
      )
    }
    viewModelScope.launch {
      coroutineScope {
        val featuredDeferred = async { courseRepository.getFeaturedAssets() }
        val dailyDeferred = async { courseRepository.getDailyChallenge() }
        val featured = featuredDeferred.await()
        val daily = dailyDeferred.await()
        _uiState.update {
          it.copy(
            dailyState = daily,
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
        is WalletState.Connected -> walletService.disconnect()
        is WalletState.Connecting -> Unit
        is WalletState.Disconnected -> {
          when (val result = walletService.connect()) {
            is WalletResult.Success -> Unit
            is WalletResult.NoWalletInstalled ->
              _uiState.update { it.copy(showWalletNotInstalledDialog = true) }
            is WalletResult.Cancelled -> Unit
            is WalletResult.Error ->
              _uiState.update { it.copy(walletMessage = result.message) }
          }
        }
      }
    }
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

  fun recordCompletedRide(result: RideResult) {
    inMemoryRides[result.rideId] = result
    viewModelScope.launch {
      rideHistoryRepository.saveRide(result)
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
        settingsDataStore = container.settingsDataStore,
        rideHistoryRepository = container.rideHistoryRepository,
      ) as T
    }
  }
}
