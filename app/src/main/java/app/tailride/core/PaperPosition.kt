package app.tailride.core

data class PaperPosition(
  val positionId: String,
  val assetKey: String,
  val assetName: String,
  val assetSymbol: String,
  val usdAmount: Double,
  val entryPriceUsd: Double,
  val quantity: Double,
  val courseHash: String,
  val signature: String?,
  val createdAtUnix: Long,
  val currentPriceUsd: Double? = null,
) {
  val unrealizedPnlUsd: Double?
    get() = currentPriceUsd?.let { (it - entryPriceUsd) * quantity }

  val unrealizedPnlPct: Double?
    get() = currentPriceUsd?.let { ((it / entryPriceUsd) - 1.0) * 100.0 }

  val explorerUrl: String?
    get() = signature?.let { "https://explorer.solana.com/tx/$it?cluster=devnet" }
}
