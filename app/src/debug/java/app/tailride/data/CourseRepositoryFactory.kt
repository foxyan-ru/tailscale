package app.tailride.data

import android.content.Context
import app.tailride.data.db.CourseCacheDao
import app.tailride.data.remote.ProxyApiClient
import com.example.BuildConfig

object CourseRepositoryFactory {
  fun create(
    context: Context,
    apiClient: ProxyApiClient,
    courseCacheDao: CourseCacheDao,
  ): CourseRepository =
    if (BuildConfig.USE_FIXTURES) {
      FixtureRepository(context)
    } else {
      ProxyCourseRepository(apiClient = apiClient, courseCacheDao = courseCacheDao)
    }
}
