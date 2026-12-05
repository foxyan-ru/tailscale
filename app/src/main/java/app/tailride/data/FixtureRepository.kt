package app.tailride.data

import android.content.Context
import app.tailride.core.AssetRef
import app.tailride.core.Candle
import app.tailride.core.Course
import app.tailride.core.HazardType
import app.tailride.core.LiquidityEvent
import app.tailride.core.LoadedCourse
import app.tailride.core.RiskChipData
import app.tailride.core.RiskSummary
import app.tailride.core.RiskTone
import app.tailride.core.SecuritySummary
import app.tailride.core.TimeRange
import app.tailride.game.CourseBuildResult
import app.tailride.game.CourseBuilder
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

// SYNTHETIC DEVELOPMENT FIXTURE REPOSITORY — replaced by real proxy-backed
// CoinGecko / GeckoTerminal repository in Phase 5.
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

  override suspend fun getFeaturedAssets(): List<AssetRef> = loadAll().map { it.asset }

  override suspend fun getDailyAsset(): AssetRef = loadAll().first().asset

  override suspend fun getCourse(assetKey: String, range: TimeRange): CourseLoadResult {
    val payload =
      loadAll().firstOrNull { it.asset.assetKey == assetKey }
        ?: return CourseLoadResult.Error("Track not found.")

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
      is CourseBuildResult.Error -> CourseLoadResult.Error(built.message)
      is CourseBuildResult.Success -> {
        val chips = buildRiskChips(built.course, payload.riskSummary, payload.securitySummary)
        CourseLoadResult.Success(
          LoadedCourse(
            asset = payload.asset,
            course = built.course,
            riskChips = chips,
            securitySummary = payload.securitySummary,
            onchainDataPresent = payload.asset.isOnchain,
            isSampleSnapshot = true,
            snapshotDateLabel = payload.snapshotDate,
          ),
        )
      }
    }
  }

  private fun buildRiskChips(
    course: Course,
    summary: RiskSummary,
    security: SecuritySummary?,
  ): List<RiskChipData> {
    val chips = mutableListOf<RiskChipData>()

    val cliffCount = course.hazards.count { it.type == HazardType.CLIFF }
    val chasmCount =
      course.hazards.count { it.type == HazardType.CHASM || it.type == HazardType.END_OF_LINE }
    val maxDropInt = course.stats.maxDrawdownPct.roundToInt()

    chips +=
      RiskChipData(
        title = "Max drop $maxDropInt%",
        subtitle = "Worst peak-to-trough drop in this range",
        tone =
          when {
            maxDropInt >= 45 -> RiskTone.DANGER
            maxDropInt >= 20 -> RiskTone.CAUTION
            else -> RiskTone.GOOD
          },
      )

    if (cliffCount > 0) {
      chips +=
        RiskChipData(
          title = if (cliffCount == 1) "1 cliff" else "$cliffCount cliffs",
          subtitle = "Sudden 25 percent or larger single-step drops",
          tone = RiskTone.DANGER,
        )
    }

    if (chasmCount > 0) {
      chips +=
        RiskChipData(
          title = if (chasmCount == 1) "1 liquidity chasm" else "$chasmCount liquidity chasms",
          subtitle = "Pool depth dropped sharply here",
          tone = RiskTone.DANGER,
        )
    }

    if (security != null) {
      security.mintAuthorityActive?.let { mintActive ->
        chips +=
          RiskChipData(
            title = if (mintActive) "Can mint more" else "Supply locked",
            subtitle =
              if (mintActive) {
                "The creator can still create more of this token"
              } else {
                "No new tokens can be created by the creator"
              },
            tone = if (mintActive) RiskTone.DANGER else RiskTone.GOOD,
          )
      }
      security.freezeAuthorityActive?.let { freezeActive ->
        chips +=
          RiskChipData(
            title = if (freezeActive) "Can freeze wallets" else "No freeze power",
            subtitle =
              if (freezeActive) {
                "The creator can pause transfers in holder wallets"
              } else {
                "Transfers cannot be frozen by the creator"
              },
            tone = if (freezeActive) RiskTone.DANGER else RiskTone.GOOD,
          )
      }
      security.top10HoldersPct?.let { pct ->
        val pctInt = pct.roundToInt()
        chips +=
          RiskChipData(
            title = "Top 10 hold $pctInt%",
            subtitle = "Ten wallets hold $pctInt percent of it",
            tone =
              when {
                pctInt >= 50 -> RiskTone.DANGER
                pctInt >= 25 -> RiskTone.CAUTION
                else -> RiskTone.GOOD
              },
          )
      }
      security.poolAgeDays?.let { days ->
        chips +=
          RiskChipData(
            title = if (days == 1) "Pool 1 day old" else "Pool $days days old",
            subtitle =
              if (days < 14) {
                "Very young pool with a short trading track record"
              } else {
                "How long this pool has been active"
              },
            tone = if (days < 14) RiskTone.CAUTION else RiskTone.INFO,
          )
      }
      security.liquidityUsd?.let { liq ->
        val formatted =
          if (liq >= 1000.0) "$${(liq / 1000.0).roundToInt()}k pool" else "$${liq.roundToInt()} pool"
        chips +=
          RiskChipData(
            title = formatted,
            subtitle =
              if (liq < 25_000.0) {
                "Thin depth makes selling larger amounts harder"
              } else {
                "How easy it is to sell without moving the price"
              },
            tone = if (liq < 25_000.0) RiskTone.DANGER else RiskTone.GOOD,
          )
      }
    } else if (cliffCount == 0 && chasmCount == 0) {
      chips +=
        RiskChipData(
          title = "0 cliffs",
          subtitle = summary.volatilityLabel,
          tone = RiskTone.GOOD,
        )
      val retInt = course.stats.returnPct.roundToInt()
      chips +=
        RiskChipData(
          title = if (retInt >= 0) "Return +$retInt%" else "Return $retInt%",
          subtitle = "Change from start to finish",
          tone = if (retInt >= 0) RiskTone.GOOD else RiskTone.CAUTION,
        )
    }

    return chips
  }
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
