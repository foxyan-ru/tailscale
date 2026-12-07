package app.tailride.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class AssetKind(val wireName: String, val displayLabel: String) {
  @SerialName("coin") COIN("coin", "Coin"),
  @SerialName("solana_token") SOLANA_TOKEN("solana_token", "On-chain"),
  @SerialName("stock_etf") STOCK_ETF("stock_etf", "Stock / ETF"),
  @SerialName("gold") GOLD("gold", "Commodity");

  companion object {
    fun fromWire(raw: String?): AssetKind =
      when (raw?.trim()?.lowercase()) {
        "coin" -> COIN
        "onchain", "solana_token", "solana" -> SOLANA_TOKEN
        "stock", "stock_etf", "etf" -> STOCK_ETF
        "commodity", "gold" -> GOLD
        else -> COIN
      }
  }
}

@Serializable
enum class TimeRange(val code: String, val label: String) {
  D7("7d", "7D"),
  D30("30d", "30D"),
  D90("90d", "90D"),
  Y1("1y", "1Y"),
  MAX("max", "MAX");

  companion object {
    fun fromCode(code: String): TimeRange =
      entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: D30
  }
}

@Serializable
data class AssetRef(
  val kind: AssetKind,
  val id: String = "",
  val name: String,
  val symbol: String,
  val logoUrl: String? = null,
  val network: String? = null,
  val address: String? = null,
  val key: String? = null,
) {
  val assetKey: String
    get() = key?.takeIf { it.isNotBlank() } ?: "${kind.wireName}_$id"

  val isOnchain: Boolean
    get() = kind == AssetKind.SOLANA_TOKEN || !address.isNullOrBlank() || !network.isNullOrBlank()
}

@Serializable
data class Candle(
  val t: Long,
  val o: Double,
  val h: Double,
  val l: Double,
  val c: Double,
  val v: Double,
)

@Serializable
enum class LiquidityEventKind {
  @SerialName("ADD") ADD,
  @SerialName("REMOVE") REMOVE,
}

@Serializable
data class LiquidityEvent(
  val t: Long,
  val kind: LiquidityEventKind,
  val usd: Double,
)

@Serializable
data class RiskSummary(
  val volatilityLabel: String,
  val liquidityUsd: Double? = null,
  val topHolderPct: Double? = null,
  val mintAuthorityEnabled: Boolean? = null,
)

enum class RiskTone {
  GOOD,
  INFO,
  CAUTION,
  DANGER,
}

data class RiskChipData(
  val title: String,
  val subtitle: String? = null,
  val tone: RiskTone,
)

enum class HazardType {
  CLIFF,
  PUMP,
  BOOST,
  MUD,
  CHASM,
  END_OF_LINE,
}

data class Hazard(
  val binIndex: Int,
  val endBinIndex: Int = binIndex,
  val type: HazardType,
  val severity: Float,
  val widthDp: Float = 0f,
  val label: String,
)

data class PriceStats(
  val startPrice: Double,
  val endPrice: Double,
  val returnPct: Double,
  val maxDrawdownPct: Double,
  val daysUnderwaterPct: Double,
  val worstBinMovePct: Double,
  val bestBinMovePct: Double,
  val liquidityChangePct: Double? = null,
  val worstFromStartPct: Double = 0.0,
)

data class Course(
  val courseId: String,
  val assetKey: String,
  val range: TimeRange,
  val x: FloatArray,
  val y: FloatArray,
  val hazards: List<Hazard>,
  val checkpoints: List<Int>,
  val stats: PriceStats,
  val courseHash: String,
  val binPrices: DoubleArray = DoubleArray(0),
  val binTimestamps: LongArray = LongArray(0),
) {
  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (other !is Course) return false
    return courseId == other.courseId &&
      assetKey == other.assetKey &&
      range == other.range &&
      x.contentEquals(other.x) &&
      y.contentEquals(other.y) &&
      hazards == other.hazards &&
      checkpoints == other.checkpoints &&
      stats == other.stats &&
      courseHash == other.courseHash &&
      binPrices.contentEquals(other.binPrices) &&
      binTimestamps.contentEquals(other.binTimestamps)
  }

  override fun hashCode(): Int {
    var result = courseId.hashCode()
    result = 31 * result + assetKey.hashCode()
    result = 31 * result + range.hashCode()
    result = 31 * result + x.contentHashCode()
    result = 31 * result + y.contentHashCode()
    result = 31 * result + hazards.hashCode()
    result = 31 * result + checkpoints.hashCode()
    result = 31 * result + stats.hashCode()
    result = 31 * result + courseHash.hashCode()
    result = 31 * result + binPrices.contentHashCode()
    result = 31 * result + binTimestamps.contentHashCode()
    return result
  }
}

enum class EndReason {
  FINISHED,
  CRASH,
  CHASM,
  STALL,
}

@Serializable
data class SecuritySummary(
  val mintAuthorityActive: Boolean? = null,
  val freezeAuthorityActive: Boolean? = null,
  val top10HoldersPct: Double? = null,
  val holderCount: Int? = null,
  val poolAgeDays: Int? = null,
  val liquidityUsd: Double? = null,
  val notes: List<String>? = null,
)

data class LoadedCourse(
  val asset: AssetRef,
  val course: Course,
  val riskChips: List<RiskChipData>,
  val securitySummary: SecuritySummary? = null,
  val onchainDataPresent: Boolean,
  val isSampleSnapshot: Boolean,
  val isSavedSnapshot: Boolean = false,
  val snapshotDateLabel: String?,
  val isMystery: Boolean = false,
  val attributionText: String = TailrideConstants.DEFAULT_COINGECKO_ATTRIBUTION,
  val onchainAttributionText: String? = null,
)

data class DailyChallenge(
  val date: String,
  val key: String,
  val mystery: Boolean,
  val range: TimeRange,
  val asset: AssetRef,
  val courseHash: String = "",
)

data class LeaderboardEntry(
  val rank: Int,
  val address: String,
  val survivalPct: Int,
  val points: Int,
  val verdict: String,
  val sealedAt: String? = null,
  val isGoldenRider: Boolean = false,
)

enum class RideVerdict(val title: String, val summary: String) {
  SMOOTH_CRUISER("Smooth cruiser", "Calm slopes and steady footing the whole way."),
  BUMPY("Bumpy", "Small dips and choppy swells, nothing you could not handle."),
  ROLLERCOASTER("Rollercoaster", "Big climbs, sudden drops, and plenty of airtime."),
  CLIFF_DIVER("Cliff diver", "Sharp sell-offs tested your timing on every drop."),
  RUG_SHAPED(
    "Rug-shaped",
    "Price and available pool liquidity both fell sharply near the end of this chart.",
  ),
}

data class RideResult(
  val rideId: String,
  val asset: AssetRef,
  val range: TimeRange,
  val rookieAssist: Boolean,
  val survivalPct: Int,
  val verdict: RideVerdict,
  val maxDropPct: Double,
  val riddenReturnPct: Double = 0.0,
  val daysUnderwaterPct: Double = 0.0,
  val bestMovePct: Double = 0.0,
  val hazardsCleared: Int = 0,
  val hazardsTotal: Int = 0,
  val hasLiquidityDrops: Boolean = false,
  val endBinIndex: Int = 0,
  val perfectLandings: Int,
  val crashes: Int,
  val durationSec: Int,
  val distanceMeters: Int,
  val airtimeSeconds: Float = 0f,
  val bestCombo: Int = 1,
  val points: Int = 0,
  val endReason: EndReason = EndReason.FINISHED,
  val endMessage: String? = null,
  val inputHash: String = "",
  val courseHash: String = "",
  val sealedSignature: String? = null,
  val completedAtMs: Long,
  val isSampleSnapshot: Boolean,
  val isSavedSnapshot: Boolean = false,
  val snapshotDateLabel: String? = null,
  val onchainDataPresent: Boolean = false,
  val terrainX: FloatArray = FloatArray(0),
  val terrainY: FloatArray = FloatArray(0),
  val worstFromStartPct: Double? = null,
  // False only for history rows saved before market statistics were switched to the full range.
  val fullRangeStats: Boolean = true,
)

sealed interface WalletState {
  data object Disconnected : WalletState

  data object Connecting : WalletState

  data class Connected(
    val address: String,
    val label: String? = null,
    val isSeekerHolder: Boolean = false,
  ) : WalletState {
    val shortAddress: String
      get() =
        if (address.length > 10) "${address.take(4)}...${address.takeLast(4)}" else address
  }
}

sealed interface WalletResult<out T> {
  data class Success<T>(val value: T) : WalletResult<T>

  data object NoWalletInstalled : WalletResult<Nothing>

  data object Cancelled : WalletResult<Nothing>

  data class Error(val message: String) : WalletResult<Nothing>
}
