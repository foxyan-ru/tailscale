package app.tailride.data

import android.content.Context
import app.tailride.core.AssetRef
import app.tailride.core.Candle
import app.tailride.core.DailyChallenge
import app.tailride.core.LiquidityEvent
import app.tailride.core.LoadedCourse
import app.tailride.core.RiskSummary
import app.tailride.core.SecuritySummary
import app.tailride.core.TimeRange
import app.tailride.game.CourseBuildResult
import app.tailride.game.CourseBuilder
import app.tailride.game.Tuning
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

// SYNTHETIC DEVELOPMENT FIXTURES ONLY. They are replaced by live proxy data in Phase 5.
class FixtureRepository(private val context: Context) : CourseRepository {

  private val json = Json { ignoreUnknownKeys = true }

  private val fixtureFiles =
    listOf(
      "fixtures/calm_gold.json",
      "fixtures/steady_climber.json",
      "fixtures/volatile_crash.json",
      "fixtures/liquidity_collapse.json",
    )

  @Volatile
  private var cachedFixtures: List<FixtureCoursePayload>? = null

  private suspend fun loadAll(): List<FixtureCoursePayload> {
    cachedFixtures?.let { return it }
    return withContext(Dispatchers.IO) {
      cachedFixtures ?: fixtureFiles.map { path ->
        context.assets.open(path).bufferedReader().use { reader ->
          json.decodeFromString<FixtureCoursePayload>(reader.readText())
        }
      }.also { cachedFixtures = it }
    }
  }

  override suspend fun getFeaturedAssets(): RemoteState<List<AssetRef>> {
    val assets = loadAll().map { it.asset }
    return if (assets.isEmpty()) RemoteState.Empty else RemoteState.Success(assets)
  }

  override suspend fun getDailyChallenge(): RemoteState<DailyChallenge> {
    val fixture = loadAll().firstOrNull() ?: return RemoteState.Empty
    return RemoteState.Success(
      DailyChallenge(
        date = fixture.snapshotDate,
        key = fixture.asset.assetKey,
        mystery = false,
        range = TimeRange.D30,
        asset = fixture.asset,
      ),
    )
  }

  override suspend fun searchAssets(query: String): RemoteState<List<AssetRef>> {
    val normalized = query.trim().lowercase()
    if (normalized.isEmpty()) return RemoteState.Empty
    val matches =
      loadAll()
        .map { it.asset }
        .filter { asset ->
          asset.name.lowercase().contains(normalized) ||
            asset.symbol.lowercase().contains(normalized) ||
            asset.kind.displayLabel.lowercase().contains(normalized)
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
        ?: return CourseLoadResult.ServerError("Track not found.")

    val targetCount =
      when (range) {
        TimeRange.D7 -> 30
        TimeRange.D30 -> 38
        TimeRange.D90 -> 46
        TimeRange.Y1 -> 54
        TimeRange.MAX -> payload.candles.size
      }.coerceAtLeast(Tuning.MIN_VALID_CANDLES)

    val sortedCandles = payload.candles.sortedBy { it.t }
    val selectedCandles =
      if (sortedCandles.size > targetCount) sortedCandles.takeLast(targetCount) else sortedCandles
    val firstTimestamp = selectedCandles.firstOrNull()?.t ?: 0L
    val liquidity =
      payload.liquiditySeries
        ?.filter { point -> point.t >= firstTimestamp }
        ?.map { point -> point.t to point.usd }
        ?.takeIf { it.isNotEmpty() }
    val events = payload.events?.filter { it.t >= firstTimestamp }

    return when (
      val built =
        CourseBuilder.build(
          assetKey = payload.asset.assetKey,
          range = range,
          candles = selectedCandles,
          liquiditySeries = liquidity,
          events = events,
        )
    ) {
      is CourseBuildResult.Error -> CourseLoadResult.ServerError(built.message)
      is CourseBuildResult.Success -> {
        val riskChips =
          RiskChipBuilder.build(
            course = built.course,
            security = payload.securitySummary,
            fallbackSummary = payload.riskSummary,
          )
        CourseLoadResult.Success(
          LoadedCourse(
            asset = payload.asset,
            course = built.course,
            riskChips = riskChips,
            securitySummary = payload.securitySummary,
            onchainDataPresent = payload.asset.isOnchain,
            isSampleSnapshot = true,
            snapshotDateLabel = payload.snapshotDate,
            isMystery = isMystery,
          ),
        )
      }
    }
  }

  override suspend fun getLeaderboard(courseHash: String): RemoteState<List<app.tailride.core.LeaderboardEntry>> =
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
