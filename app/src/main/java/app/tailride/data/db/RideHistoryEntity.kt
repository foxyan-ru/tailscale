package app.tailride.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import app.tailride.core.AssetKind
import app.tailride.core.AssetRef
import app.tailride.core.EndReason
import app.tailride.core.RideResult
import app.tailride.core.RideVerdict
import app.tailride.core.TimeRange

@Entity(tableName = "ride_history")
data class RideHistoryEntity(
  @PrimaryKey val rideId: String,
  val assetKey: String,
  val range: String,
  val courseHash: String,
  val inputHash: String,
  val survivalPct: Int,
  val points: Int,
  val endReason: String,
  val createdAt: Long,
  val sealedSignature: String?,
  val assetId: String,
  val assetKind: String,
  val assetName: String,
  val assetSymbol: String,
  val verdictName: String,
  val maxDropPct: Double,
  @ColumnInfo(defaultValue = "NULL") val worstFromStartPct: Double?,
  val riddenReturnPct: Double,
  val daysUnderwaterPct: Double,
  val bestMovePct: Double,
  val hazardsCleared: Int,
  val hazardsTotal: Int,
  val hasLiquidityDrops: Boolean,
  val rookieAssist: Boolean,
  val perfectLandings: Int,
  val crashes: Int,
  val durationSec: Int,
  val distanceMeters: Int,
  val airtimeSeconds: Float,
  val bestCombo: Int,
  val endMessage: String?,
  val isSampleSnapshot: Boolean,
  val snapshotDateLabel: String?,
  val onchainDataPresent: Boolean,
  @ColumnInfo(defaultValue = "0") val fullRangeStats: Boolean = false,
) {
  fun toRideResult(): RideResult {
    val kind =
      AssetKind.entries.firstOrNull { it.wireName == assetKind } ?: AssetKind.COIN
    val verdict =
      RideVerdict.entries.firstOrNull { it.name == verdictName } ?: RideVerdict.SMOOTH_CRUISER
    val reason =
      EndReason.entries.firstOrNull { it.name == endReason } ?: EndReason.FINISHED
    return RideResult(
      rideId = rideId,
      asset = AssetRef(kind = kind, id = assetId, name = assetName, symbol = assetSymbol, key = assetKey),
      range = TimeRange.fromCode(range),
      rookieAssist = rookieAssist,
      survivalPct = survivalPct,
      verdict = verdict,
      maxDropPct = maxDropPct,
      worstFromStartPct = worstFromStartPct,
      riddenReturnPct = riddenReturnPct,
      daysUnderwaterPct = daysUnderwaterPct,
      bestMovePct = bestMovePct,
      hazardsCleared = hazardsCleared,
      hazardsTotal = hazardsTotal,
      hasLiquidityDrops = hasLiquidityDrops,
      perfectLandings = perfectLandings,
      crashes = crashes,
      durationSec = durationSec,
      distanceMeters = distanceMeters,
      airtimeSeconds = airtimeSeconds,
      bestCombo = bestCombo,
      points = points,
      endReason = reason,
      endMessage = endMessage,
      inputHash = inputHash,
      courseHash = courseHash,
      sealedSignature = sealedSignature,
      completedAtMs = createdAt,
      isSampleSnapshot = isSampleSnapshot,
      snapshotDateLabel = snapshotDateLabel,
      onchainDataPresent = onchainDataPresent,
      fullRangeStats = fullRangeStats,
    )
  }

  companion object {
    fun fromRideResult(result: RideResult): RideHistoryEntity =
      RideHistoryEntity(
        rideId = result.rideId,
        assetKey = result.asset.assetKey,
        range = result.range.code,
        courseHash = result.courseHash,
        inputHash = result.inputHash,
        survivalPct = result.survivalPct,
        points = result.points,
        endReason = result.endReason.name,
        createdAt = result.completedAtMs,
        sealedSignature = result.sealedSignature,
        assetId = result.asset.id,
        assetKind = result.asset.kind.wireName,
        assetName = result.asset.name,
        assetSymbol = result.asset.symbol,
        verdictName = result.verdict.name,
        maxDropPct = result.maxDropPct,
        worstFromStartPct = result.worstFromStartPct,
        riddenReturnPct = result.riddenReturnPct,
        daysUnderwaterPct = result.daysUnderwaterPct,
        bestMovePct = result.bestMovePct,
        hazardsCleared = result.hazardsCleared,
        hazardsTotal = result.hazardsTotal,
        hasLiquidityDrops = result.hasLiquidityDrops,
        rookieAssist = result.rookieAssist,
        perfectLandings = result.perfectLandings,
        crashes = result.crashes,
        durationSec = result.durationSec,
        distanceMeters = result.distanceMeters,
        airtimeSeconds = result.airtimeSeconds,
        bestCombo = result.bestCombo,
        endMessage = result.endMessage,
        isSampleSnapshot = result.isSampleSnapshot,
        snapshotDateLabel = result.snapshotDateLabel,
        onchainDataPresent = result.onchainDataPresent,
        fullRangeStats = result.fullRangeStats,
      )
  }
}
