package app.tailride.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import app.tailride.core.PaperPosition

@Entity(
  tableName = "paper_positions",
  indices = [Index(value = ["assetKey"]), Index(value = ["signature"], unique = true)],
)
data class PaperPositionEntity(
  @PrimaryKey val positionId: String,
  val assetKey: String,
  val assetName: String,
  val assetSymbol: String,
  val usdAmount: Double,
  val entryPriceUsd: Double,
  val quantity: Double,
  val courseHash: String,
  val signature: String?,
  val createdAtUnix: Long,
) {
  fun toDomain(): PaperPosition =
    PaperPosition(
      positionId = positionId,
      assetKey = assetKey,
      assetName = assetName,
      assetSymbol = assetSymbol,
      usdAmount = usdAmount,
      entryPriceUsd = entryPriceUsd,
      quantity = quantity,
      courseHash = courseHash,
      signature = signature,
      createdAtUnix = createdAtUnix,
    )

  companion object {
    fun fromDomain(position: PaperPosition): PaperPositionEntity =
      PaperPositionEntity(
        positionId = position.positionId,
        assetKey = position.assetKey,
        assetName = position.assetName,
        assetSymbol = position.assetSymbol,
        usdAmount = position.usdAmount,
        entryPriceUsd = position.entryPriceUsd,
        quantity = position.quantity,
        courseHash = position.courseHash,
        signature = position.signature,
        createdAtUnix = position.createdAtUnix,
      )
  }
}
