package app.tailride.data

import app.tailride.core.AssetRef
import app.tailride.core.DailyChallenge
import app.tailride.core.LeaderboardEntry
import app.tailride.core.LoadedCourse
import app.tailride.core.TimeRange

enum class TransportErrorKind {
  OFFLINE,
  RATE_LIMITED,
  SERVER_ERROR,
}

sealed interface RemoteState<out T> {
  data object Loading : RemoteState<Nothing>

  data class Success<T>(val data: T) : RemoteState<T>

  data object Empty : RemoteState<Nothing>

  data object Offline : RemoteState<Nothing>

  data object RateLimited : RemoteState<Nothing>

  data object ServerError : RemoteState<Nothing>
}

sealed interface CourseLoadResult {
  data class Success(val loaded: LoadedCourse) : CourseLoadResult

  data object Empty : CourseLoadResult

  data object Offline : CourseLoadResult

  data object RateLimited : CourseLoadResult

  data class ServerError(val message: String) : CourseLoadResult
}

interface CourseRepository {
  suspend fun getFeaturedAssets(): RemoteState<List<AssetRef>>

  suspend fun getDailyChallenge(): RemoteState<DailyChallenge>

  suspend fun searchAssets(query: String): RemoteState<List<AssetRef>>

  suspend fun getCourse(
    assetKey: String,
    range: TimeRange,
    isMystery: Boolean = false,
  ): CourseLoadResult

  suspend fun getLeaderboard(courseHash: String): RemoteState<List<LeaderboardEntry>>
}

