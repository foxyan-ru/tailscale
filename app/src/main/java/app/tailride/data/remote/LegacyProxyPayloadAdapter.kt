package app.tailride.data.remote

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * Adapts the earlier Worker payload (key/kind/candles/meta) to the mobile API contract.
 * New {asset, candles, liquidity, security} responses are decoded directly by ProxyApiClient.
 */
internal object LegacyProxyPayloadAdapter {
  fun decodeCourse(json: Json, element: JsonElement): CourseResponseDto {
    val legacy = json.decodeFromJsonElement<LegacyCoursePayload>(element)
    val meta = legacy.meta
    val pool = meta.objectAt("pool")
    val holders = meta.objectAt("tokenHolders")
    val distribution = holders?.objectAt("distributionPercentage")
    val securityData = meta.objectAt("security")

    val volumesByTime =
      legacy.volumes.orEmpty().mapNotNull { row ->
        if (row.size < 2) null else row[0].toLong() to row[1]
      }.toMap()
    val candles =
      legacy.candles.mapNotNull { row ->
        when {
          row.size < 5 -> null
          row.size >= 6 -> row.take(6)
          else -> row.take(5) + listOf(volumesByTime[row[0].toLong()] ?: 0.0)
        }
      }

    val latestTimestamp = candles.lastOrNull()?.firstOrNull()?.toLong()
    val reserveUsd = pool?.numberAt("reserveUsd")
    val liquidity =
      if (latestTimestamp != null && reserveUsd != null) {
        listOf(listOf(latestTimestamp.toDouble(), reserveUsd))
      } else null

    val onchain =
      legacy.onchain == true ||
        legacy.kind.equals("onchain", ignoreCase = true) ||
        legacy.key.startsWith("onchain:")
    val assetId = legacy.key.substringAfterLast(':').ifBlank { legacy.key }
    val name = meta.stringAt("name") ?: meta.stringAt("symbol") ?: assetId
    val symbol = meta.stringAt("symbol") ?: name.take(8).uppercase()
    val network = meta.stringAt("network") ?: if (onchain) "solana" else null
    val address = meta.stringAt("address")
      ?: if (legacy.key.startsWith("onchain:solana:")) assetId else null

    val security =
      securityData?.let { raw ->
        ProxySecurityDto(
          mintAuthorityActive = raw.authorityActive("mintAuthority"),
          freezeAuthorityActive = raw.authorityActive("freezeAuthority"),
          top10HolderPct = distribution?.numberAt("top10")
            ?: distribution?.numberAt("top_10")
            ?: distribution?.numberAt("top_10_percent"),
          holderCount = holders?.intAt("count"),
          liquidityUsd = reserveUsd,
          notes = null,
        )
      }

    return CourseResponseDto(
      asset = ProxyAssetDto(
        key = legacy.key,
        kind = legacy.kind,
        name = name,
        symbol = symbol,
        logoUrl = meta.stringAt("imageUrl") ?: meta.stringAt("image"),
        network = network,
        address = address,
      ),
      candles = candles,
      liquidity = liquidity,
      events = null,
      security = security,
      fetchedAt = legacy.generatedAt ?: legacy.date?.let { JsonPrimitive(it) },
      attribution = legacy.attribution,
      onchainAttribution = legacy.onchainAttribution,
    )
  }

  fun decodeDaily(json: Json, element: JsonElement): DailyResponseDto {
    val daily = json.decodeFromJsonElement<LegacyDailyFields>(element)
    val course = decodeCourse(json, element)
    val fetchedDate = (course.fetchedAt as? JsonPrimitive)?.contentOrNull?.take(10).orEmpty()
    return DailyResponseDto(
      date = daily.date?.takeIf { it.isNotBlank() } ?: fetchedDate,
      key = daily.key?.takeIf { it.isNotBlank() } ?: course.asset.key,
      mystery = daily.mystery ?: true,
      range = daily.range?.takeIf { it.isNotBlank() } ?: "30d",
      course = course,
    )
  }

  private fun JsonObject.objectAt(key: String): JsonObject? = this[key] as? JsonObject
  private fun JsonObject.stringAt(key: String): String? =
    (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
  private fun JsonObject.numberAt(key: String): Double? =
    (this[key] as? JsonPrimitive)?.doubleOrNull
  private fun JsonObject.intAt(key: String): Int? =
    (this[key] as? JsonPrimitive)?.intOrNull

  private fun JsonObject.authorityActive(key: String): Boolean? {
    val value = this[key] ?: return null
    if (value === JsonNull) return false
    val content = (value as? JsonPrimitive)?.contentOrNull ?: return true
    return content.toBooleanStrictOrNull() ?: content.isNotBlank()
  }
}

@Serializable
private data class LegacyCoursePayload(
  val key: String,
  val kind: String,
  val range: String = "30d",
  val candles: List<List<Double>> = emptyList(),
  val volumes: List<List<Double>>? = null,
  val meta: JsonObject = JsonObject(emptyMap()),
  val generatedAt: JsonElement? = null,
  val date: String? = null,
  val onchain: Boolean? = null,
  val attribution: String? = null,
  val onchainAttribution: String? = null,
)

@Serializable
private data class LegacyDailyFields(
  val date: String? = null,
  val key: String? = null,
  val mystery: Boolean? = null,
  val range: String? = null,
)
