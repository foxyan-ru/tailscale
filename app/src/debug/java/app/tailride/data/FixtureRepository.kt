package app.tailride.data

import android.content.Context
import app.tailride.core.AssetRef
import app.tailride.core.Candle
import app.tailride.core.DailyChallenge
import app.tailride.core.LeaderboardEntry
import app.tailride.core.LiquidityEvent
import app.tailride.core.LoadedCourse
import app.tailride.core.RiskSummary
import app.tailride.core.SecuritySummary
import app.tailride.core.TimeRange
import app.tailride.game.CourseBuildError
import app.tailride.game.CourseBuildResult
import app.tailride.game.CourseBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

// DEBUG-ONLY SYNTHETIC DEVELOPMENT FIXTURE REPOSITORY — enabled only when
// BuildConfig.USE_FIXTURES is true in debug builds.
class FixtureRepository(private val context: Context) : CourseRepository {

  private val json = Json { ignoreUnknownKeys = true }

  private val fixtureFiles =
    listOf(
      "fixtures/calm_gold.json",
      "fixtures/steady_climber.json",
      "fixtures/volatile_crash.json",
      "fixtures/liquidity_collapse.json",
    )

  private var cachedFixtures: List<FixtureCoursePayload>? = null

  private suspend fun loadAll(): List<FixtureCoursePayload> {
    cachedFixtures?.let {
      return it
    }
    return withContext(Dispatchers.IO) {
      val loaded =
        fixtureFiles.map { path ->
          context.assets.open(path).bufferedReader().use { reader ->
            json.decodeFromString<FixtureCoursePayload>(reader.readText())
          }
        }
      cachedFixtures = loaded
      loaded
    }
  }

  override suspend fun getFeaturedAssets(): RemoteState<List<AssetRef>> {
    val list = loadAll().map { it.asset }
    return if (list.isEmpty()) RemoteState.Empty else RemoteState.Success(list)
  }

  override suspend fun getDailyChallenge(): RemoteState<DailyChallenge> {
    val first = loadAll().firstOrNull() ?: return RemoteState.Empty
    return RemoteState.Success(
      DailyChallenge(
        date = first.snapshotDate,
        key = first.asset.assetKey,
        mystery = true,
        range = TimeRange.fromCode(first.range),
        asset = first.asset,
      ),
    )
  }

  override suspend fun searchAssets(query: String): RemoteState<List<AssetRef>> {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return RemoteState.Empty
    val matches =
      loadAll()
        .map { it.asset }
        .filter { asset ->
          asset.name.lowercase().contains(q) ||
            asset.symbol.lowercase().contains(q) ||
            asset.address?.lowercase()?.contains(q) == true ||
            asset.assetKey.lowercase().contains(q)
        }
    return if (matches.isEmpty()) RemoteState.Empty else RemoteState.Success(matches)
  }

  override suspend fun getCourse(
    assetKey: String,
    range: TimeRange,
    isMystery: Boolean,
  ): CourseLoadResult {
    val payload =
      loadAll().firstOrNull { it.asset.assetKey == assetKey }
        ?: return CourseLoadResult.Empty

    val targetCount =
      when (range) {
        TimeRange.D7 -> 30
        TimeRange.D30 -> 38
        TimeRange.D90 -> 46
        TimeRange.Y1 -> 54
        TimeRange.MAX -> payload.candles.size
      }.coerceAtLeast(30)

    val sortedCandles = payload.candles.sortedBy { it.t }
    val slicedCandles =
      if (sortedCandles.size > targetCount) {
        sortedCandles.takeLast(targetCount)
      } else {
        sortedCandles
      }
    val minTimestamp = slicedCandles.firstOrNull()?.t ?: 0L
    val liqPairs =
      payload.liquiditySeries
        ?.filter { it.t >= minTimestamp }
        ?.map { it.t to it.usd }
        ?.takeIf { it.isNotEmpty() }
    val events = payload.events?.filter { it.t >= minTimestamp }

    return when (
      val built =
        CourseBuilder.build(
          assetKey = payload.asset.assetKey,
          range = range,
          candles = slicedCandles,
          liquiditySeries = liqPairs,
          events = events,
        )
    ) {
      is CourseBuildResult.Error ->
        if (built.error == CourseBuildError.INSUFFICIENT_CANDLES) {
          CourseLoadResult.Empty
        } else {
          CourseLoadResult.ServerError(built.message)
        }
      is CourseBuildResult.Success -> {
        val chips = RiskChipBuilder.build(built.course, payload.securitySummary, payload.riskSummary)
        CourseLoadResult.Success(
          LoadedCourse(
            asset = payload.asset,
            course = built.course,
            riskChips = chips,
            securitySummary = payload.securitySummary,
            onchainDataPresent = payload.asset.isOnchain,
            isSampleSnapshot = true,
            isSavedSnapshot = false,
            snapshotDateLabel = payload.snapshotDate,
            isMystery = isMystery,
          ),
        )
      }
    }
  }

  override suspend fun getLeaderboard(courseHash: String): RemoteState<List<LeaderboardEntry>> =
    RemoteState.Empty
}

@Serializable
private data class LiquidityPointJson(
  val t: Long,
  val usd: Double,
)

@Serializable
private data class FixtureCoursePayload(
  val asset: AssetRef,
  val range: String,
  val snapshotDate: String,
  val riskSummary: RiskSummary,
  val securitySummary: SecuritySummary? = null,
  val liquiditySeries: List<LiquidityPointJson>? = null,
  val events: List<LiquidityEvent>? = null,
  val candles: List<Candle>,
)
