package app.tailride.data.remote

import app.tailride.core.AssetKind
import app.tailride.core.AssetRef
import app.tailride.core.Candle
import app.tailride.core.LeaderboardEntry
import app.tailride.core.LiquidityEvent
import app.tailride.core.SecuritySummary
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull

@Serializable
data class ProxyAssetDto(
  val key: String,
  val kind: String,
  val name: String,
  val symbol: String,
  val logoUrl: String? = null,
  val network: String? = null,
  val address: String? = null,
) {
  fun toAssetRef(): AssetRef =
    AssetRef(
      kind = AssetKind.fromWire(kind),
      id = key,
      name = name,
      symbol = symbol,
      logoUrl = logoUrl,
      network = network,
      address = address,
      key = key,
    )
}

@Serializable
data class SearchResponseDto(
  val results: List<ProxyAssetDto> = emptyList(),
  // Compatibility with the pre-contract Worker /v1/featured response.
  val items: List<ProxyAssetDto> = emptyList(),
) {
  fun toAssets(): List<AssetRef> = results.ifEmpty { items }.map { it.toAssetRef() }
}

@Serializable
data class ProxySecurityDto(
  val mintAuthorityActive: Boolean? = null,
  val freezeAuthorityActive: Boolean? = null,
  val top10HolderPct: Double? = null,
  val holderCount: Int? = null,
  val poolAgeDays: Int? = null,
  val liquidityUsd: Double? = null,
  val notes: List<String>? = null,
) {
  fun toSecuritySummary(): SecuritySummary =
    SecuritySummary(
      mintAuthorityActive = mintAuthorityActive,
      freezeAuthorityActive = freezeAuthorityActive,
      top10HoldersPct = top10HolderPct,
      holderCount = holderCount,
      poolAgeDays = poolAgeDays,
      liquidityUsd = liquidityUsd,
      notes = notes,
    )
}

@Serializable
data class CourseResponseDto(
  val asset: ProxyAssetDto,
  val candles: List<List<Double>>,
  val liquidity: List<List<Double>>? = null,
  val events: List<LiquidityEvent>? = null,
  val security: ProxySecurityDto? = null,
  val fetchedAt: JsonElement? = null,
  val attribution: String? = null,
  val onchainAttribution: String? = null,
) {
  fun toCandles(): List<Candle> =
    candles.mapNotNull { row ->
      if (row.size < 5) return@mapNotNull null
      val t = row[0].toLong()
      val o = row[1]
      val h = row[2]
      val l = row[3]
      val c = row[4]
      val v = if (row.size >= 6) row[5] else 0.0
      Candle(t = t, o = o, h = h, l = l, c = c, v = v)
    }

  fun toLiquidityPairs(): List<Pair<Long, Double>>? =
    liquidity
      ?.mapNotNull { row ->
        if (row.size < 2) null else row[0].toLong() to row[1]
      }
      ?.takeIf { it.isNotEmpty() }

  fun fetchedAtEpochMs(fallbackMs: Long): Long {
    val prim = fetchedAt as? JsonPrimitive ?: return fallbackMs
    prim.longOrNull?.let { raw ->
      return if (raw in 1L..9_999_999_999L) raw * 1000L else raw
    }
    return fallbackMs
  }

  fun fetchedAtRawString(): String? = (fetchedAt as? JsonPrimitive)?.contentOrNull
}

@Serializable
data class DailyResponseDto(
  val date: String,
  val key: String,
  val mystery: Boolean = true,
  val range: String = "30d",
  val course: CourseResponseDto,
)

@Serializable
data class LeaderboardEntryDto(
  val rank: Int? = null,
  val address: String? = null,
  val publicKey: String? = null,
  val survivalPct: Int? = null,
  val survivalBp: Int? = null,
  val points: Int = 0,
  val verdict: String = "",
  val sealedAt: String? = null,
  val createdAt: String? = null,
  val isGoldenRider: Boolean = false,
)

@Serializable
data class LeaderboardResponseDto(
  val results: List<LeaderboardEntryDto> = emptyList(),
  val entries: List<LeaderboardEntryDto> = emptyList(),
  val rides: List<LeaderboardEntryDto> = emptyList(),
) {
  fun toDomainList(): List<LeaderboardEntry> {
    val list =
      when {
        results.isNotEmpty() -> results
        entries.isNotEmpty() -> entries
        else -> rides
      }
    return list.take(50).mapIndexed { idx, dto ->
      LeaderboardEntry(
        rank = dto.rank ?: (idx + 1),
        address = dto.address ?: dto.publicKey.orEmpty(),
        survivalPct = dto.survivalPct ?: ((dto.survivalBp ?: 0) / 100),
        points = dto.points,
        verdict = dto.verdict,
        sealedAt = dto.sealedAt ?: dto.createdAt,
        isGoldenRider = dto.isGoldenRider,
      )
    }
  }
}

@Serializable
data class SealRideRequestDto(
  val message: String,
  val signature: String,
  val publicKey: String,
)

@Serializable
data class SealRideResponseDto(
  val ok: Boolean = false,
  val rank: Int? = null,
)


@Serializable
data class PriceResponseDto(
  val priceUsd: Double,
  val asOf: String,
  val attribution: String? = null,
  val onchainAttribution: String? = null,
)

@Serializable
data class SeekerResponseDto(val holdsSgt: Boolean)

@Serializable
data class QuoteResponseDto(val outAmount: JsonElement? = null, val priceImpactPct: Double? = null)
