package app.tailride.data

import app.tailride.core.AssetRef
import app.tailride.core.LoadedCourse
import app.tailride.core.TimeRange
import app.tailride.game.CourseBuildResult

sealed interface CourseLoadResult {
  data class Success(val loaded: LoadedCourse) : CourseLoadResult

  data class Error(val message: String) : CourseLoadResult
}

interface CourseRepository {
  suspend fun getFeaturedAssets(): List<AssetRef>

  suspend fun getDailyAsset(): AssetRef

  suspend fun getCourse(assetKey: String, range: TimeRange): CourseLoadResult
}
