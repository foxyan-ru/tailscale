package app.tailride.data

import app.tailride.core.AssetRef
import app.tailride.core.DailyChallenge
import app.tailride.core.LeaderboardEntry
import app.tailride.core.LoadedCourse
import app.tailride.core.TailrideConstants
import app.tailride.core.TimeRange
import app.tailride.data.db.CourseCacheDao
import app.tailride.data.db.CourseCacheEntity
import app.tailride.data.remote.ApiResult
import app.tailride.data.remote.CourseResponseDto
import app.tailride.data.remote.ProxyApiClient
import app.tailride.game.CourseBuildError
import app.tailride.game.CourseBuildResult
import app.tailride.game.CourseBuilder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ProxyCourseRepository(
  private val apiClient: ProxyApiClient,
  private val courseCacheDao: CourseCacheDao,
  private val clockMs: () -> Long = { System.currentTimeMillis() },
) : CourseRepository {

  override suspend fun getFeaturedAssets(): RemoteState<List<AssetRef>> =
    when (val res = apiClient.getFeatured()) {
      is ApiResult.Success -> {
        val assets = res.data.toAssets()
        if (assets.isEmpty()) RemoteState.Empty else RemoteState.Success(assets)
      }
      is ApiResult.Offline -> RemoteState.Offline
      is ApiResult.RateLimited -> RemoteState.RateLimited
      is ApiResult.NotFound -> RemoteState.Empty
      is ApiResult.ServerError -> RemoteState.ServerError
    }

  override suspend fun getDailyChallenge(): RemoteState<DailyChallenge> =
    when (val res = apiClient.getDaily()) {
      is ApiResult.Success -> {
        val daily = res.data
        val range = TimeRange.fromCode(daily.range)
        val asset = daily.course.asset.toAssetRef().copy(key = daily.key.ifBlank { daily.course.asset.key })
        val now = clockMs()
        val dateLabel = formatDateLabel(daily.course.fetchedAtEpochMs(now), daily.date)
        val rawCourseJson = apiClient.encodeCourseJson(daily.course)
        val courseHash =
          (CourseBuilder.build(
            assetKey = asset.assetKey,
            range = range,
            candles = daily.course.toCandles(),
            liquiditySeries = daily.course.toLiquidityPairs(),
            events = daily.course.events,
          ) as? CourseBuildResult.Success)?.course?.courseHash.orEmpty()
        courseCacheDao.upsert(
          CourseCacheEntity(
            cacheKey = CourseCacheEntity.makeKey(asset.assetKey, range.code),
            assetKey = asset.assetKey,
            rangeCode = range.code,
            payloadJson = rawCourseJson,
            cachedAtMs = now,
            dateLabel = dateLabel,
          ),
        )
        RemoteState.Success(
          DailyChallenge(
            date = daily.date,
            key = asset.assetKey,
            mystery = daily.mystery,
            range = range,
            asset = asset,
            courseHash = courseHash,
          ),
        )
      }
      is ApiResult.Offline -> RemoteState.Offline
      is ApiResult.RateLimited -> RemoteState.RateLimited
      is ApiResult.NotFound -> RemoteState.Empty
      is ApiResult.ServerError -> RemoteState.ServerError
    }

  override suspend fun searchAssets(query: String): RemoteState<List<AssetRef>> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return RemoteState.Empty
    return when (val res = apiClient.search(trimmed)) {
      is ApiResult.Success -> {
        val assets = res.data.results.map { it.toAssetRef() }
        if (assets.isEmpty()) RemoteState.Empty else RemoteState.Success(assets)
      }
      is ApiResult.Offline -> RemoteState.Offline
      is ApiResult.RateLimited -> RemoteState.RateLimited
      is ApiResult.NotFound -> RemoteState.Empty
      is ApiResult.ServerError -> RemoteState.ServerError
    }
  }

  override suspend fun getCourse(
    assetKey: String,
    range: TimeRange,
    isMystery: Boolean,
  ): CourseLoadResult {
    val cacheKey = CourseCacheEntity.makeKey(assetKey, range.code)
    val cached = courseCacheDao.get(cacheKey)
    val now = clockMs()

    if (cached != null && (now - cached.cachedAtMs) in 0L until TailrideConstants.COURSE_CACHE_TTL_MS) {
      val cachedDto = apiClient.parseCourseJson(cached.payloadJson)
      if (cachedDto != null) {
        val built = buildLoadedCourse(cachedDto, range, isSavedSnapshot = false, cached.dateLabel, isMystery)
        if (built is CourseLoadResult.Success) return built
      }
    }

    return when (val res = apiClient.getCourse(assetKey, range.code)) {
      is ApiResult.Success -> {
        val dto = res.data
        val dateLabel = formatDateLabel(dto.fetchedAtEpochMs(now), dto.fetchedAtRawString())
        val result = buildLoadedCourse(dto, range, isSavedSnapshot = false, dateLabel, isMystery)
        if (result is CourseLoadResult.Success) {
          courseCacheDao.upsert(
            CourseCacheEntity(
              cacheKey = cacheKey,
              assetKey = assetKey,
              rangeCode = range.code,
              payloadJson = res.rawBody,
              cachedAtMs = now,
              dateLabel = dateLabel,
            ),
          )
        }
        result
      }
      is ApiResult.Offline -> {
        if (cached != null) {
          val cachedDto = apiClient.parseCourseJson(cached.payloadJson)
          if (cachedDto != null) {
            return buildLoadedCourse(
              dto = cachedDto,
              range = range,
              isSavedSnapshot = true,
              snapshotDateLabel = cached.dateLabel,
              isMystery = isMystery,
            )
          }
        }
        CourseLoadResult.Offline
      }
      is ApiResult.RateLimited -> CourseLoadResult.RateLimited
      is ApiResult.NotFound -> CourseLoadResult.Empty
      is ApiResult.ServerError -> CourseLoadResult.ServerError(res.message)
    }
  }

  override suspend fun getLeaderboard(courseHash: String): RemoteState<List<LeaderboardEntry>> =
    when (val res = apiClient.getLeaderboard(courseHash)) {
      is ApiResult.Success -> {
        val entries = res.data.toDomainList()
        if (entries.isEmpty()) RemoteState.Empty else RemoteState.Success(entries)
      }
      is ApiResult.Offline -> RemoteState.Offline
      is ApiResult.RateLimited -> RemoteState.RateLimited
      is ApiResult.NotFound -> RemoteState.Empty
      is ApiResult.ServerError -> RemoteState.ServerError
    }

  private fun buildLoadedCourse(
    dto: CourseResponseDto,
    range: TimeRange,
    isSavedSnapshot: Boolean,
    snapshotDateLabel: String,
    isMystery: Boolean,
  ): CourseLoadResult {
    val asset = dto.asset.toAssetRef()
    val candles = dto.toCandles()
    val liquidityPairs = dto.toLiquidityPairs()
    return when (
      val built =
        CourseBuilder.build(
          assetKey = asset.assetKey,
          range = range,
          candles = candles,
          liquiditySeries = liquidityPairs,
          events = dto.events,
        )
    ) {
      is CourseBuildResult.Error -> {
        if (built.error == CourseBuildError.INSUFFICIENT_CANDLES) {
          CourseLoadResult.Empty
        } else {
          CourseLoadResult.ServerError(built.message)
        }
      }
      is CourseBuildResult.Success -> {
        val security = dto.security?.toSecuritySummary()
        val chips = RiskChipBuilder.build(built.course, security)
        val hasOnchain = asset.isOnchain || !dto.onchainAttribution.isNullOrBlank()
        CourseLoadResult.Success(
          LoadedCourse(
            asset = asset,
            course = built.course,
            riskChips = chips,
            securitySummary = security,
            onchainDataPresent = hasOnchain,
            isSampleSnapshot = false,
            isSavedSnapshot = isSavedSnapshot,
            snapshotDateLabel = snapshotDateLabel,
            isMystery = isMystery,
            attributionText = dto.attribution ?: TailrideConstants.DEFAULT_COINGECKO_ATTRIBUTION,
            onchainAttributionText =
              if (hasOnchain) {
                dto.onchainAttribution ?: TailrideConstants.DEFAULT_GECKOTERMINAL_ATTRIBUTION
              } else {
                null
              },
          ),
        )
      }
    }
  }

  private fun formatDateLabel(epochMs: Long, rawDate: String?): String {
    if (!rawDate.isNullOrBlank() && rawDate.length >= 10 && rawDate[4] == '-') {
      return rawDate.take(10)
    }
    return SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(epochMs))
  }
}
