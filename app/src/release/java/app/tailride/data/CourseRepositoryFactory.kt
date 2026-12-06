package app.tailride.data

import android.content.Context
import app.tailride.data.db.CourseCacheDao
import app.tailride.data.remote.ProxyApiClient

object CourseRepositoryFactory {
  fun create(
    context: Context,
    apiClient: ProxyApiClient,
    courseCacheDao: CourseCacheDao,
  ): CourseRepository =
    ProxyCourseRepository(apiClient = apiClient, courseCacheDao = courseCacheDao)
}
