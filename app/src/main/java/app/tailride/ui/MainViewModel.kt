package app.tailride.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.tailride.core.AssetRef
import app.tailride.core.RideResult
import app.tailride.core.TimeRange
import app.tailride.core.WalletResult
import app.tailride.core.WalletState
import app.tailride.data.CourseLoadResult
import app.tailride.data.CourseRepository
import app.tailride.data.FixtureRepository
import app.tailride.data.RideHistoryRepository
import app.tailride.data.SettingsDataStore
import app.tailride.data.db.TailrideDatabase
import app.tailride.wallet.WalletService
import app.tailride.wallet.WalletServiceFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AppContainer(context: Context) {
  private val appContext = context.applicationContext
  val courseRepository: CourseRepository = FixtureRepository(appContext)
  val walletService: WalletService = WalletServiceFactory.create()
  val settingsDataStore = SettingsDataStore(appContext)
  val database = TailrideDatabase.getInstance(appContext)
  val rideHistoryRepository = RideHistoryRepository(database.rideHistoryDao())
}

data class MainUiState(
  val isLoadingHome: Boolean = true,
  val dailyAsset: AssetRef? = null,
  val featuredAssets: List<AssetRef> = emptyList(),
  val searchQuery: String = "",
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

  init {
    loadHome()
  }

  private fun loadHome() {
    viewModelScope.launch {
      val featured = courseRepository.getFeaturedAssets()
      val daily = courseRepository.getDailyAsset()
      _uiState.update {
        it.copy(
          isLoadingHome = false,
          dailyAsset = daily,
          featuredAssets = featured,
        )
      }
    }
  }

  fun onSearchQueryChanged(query: String) {
    _uiState.update { it.copy(searchQuery = query) }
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
    // Reconstruct terrain line from course repository if available for share card
    val loaded = (courseRepository.getCourse(fromDb.asset.assetKey, fromDb.range) as? CourseLoadResult.Success)?.loaded
    return if (loaded != null) {
      fromDb.copy(terrainX = loaded.course.x, terrainY = loaded.course.y)
    } else {
      fromDb
    }
  }

  suspend fun loadCourse(assetKey: String, range: TimeRange): CourseLoadResult =
    courseRepository.getCourse(assetKey, range)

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
