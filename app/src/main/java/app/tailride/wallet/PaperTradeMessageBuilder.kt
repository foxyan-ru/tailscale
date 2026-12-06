package app.tailride.wallet

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Builds the compact UTF-8 Memo payload for a Devnet-only paper position. */
object PaperTradeMessageBuilder {
  fun build(
    assetKey: String,
    usdAmount: Double,
    entryPriceUsd: Double,
    issuedAtUnix: Long,
    courseHash: String,
  ): String {
    require(assetKey.isNotBlank()) { "assetKey is required" }
    require(usdAmount == 10.0 || usdAmount == 50.0 || usdAmount == 100.0) {
      "Paper amount must be $10, $50, or $100"
    }
    require(entryPriceUsd.isFinite() && entryPriceUsd > 0.0) { "Entry price must be positive" }
    require(issuedAtUnix > 0L) { "timestamp must be positive" }
    require(courseHash.matches(Regex("^[0-9a-fA-F]{64}$"))) {
      "courseHash must be 64 hexadecimal characters"
    }

    return buildJsonObject {
      put("version", JsonPrimitive(1))
      put("type", JsonPrimitive("paper"))
      put("assetKey", JsonPrimitive(assetKey))
      put("usd", JsonPrimitive(usdAmount))
      put("entryPrice", JsonPrimitive(entryPriceUsd))
      put("timestamp", JsonPrimitive(issuedAtUnix))
      put("courseHash", JsonPrimitive(courseHash.lowercase()))
    }.toString()
  }
}
