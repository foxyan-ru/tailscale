package app.tailride.game

import app.tailride.core.Course
import app.tailride.core.EndReason
import app.tailride.core.HazardType
import app.tailride.core.PriceStats
import app.tailride.core.RideVerdict

data class HazardRecap(
  val cleared: Int,
  val total: Int,
  val hasLiquidityDrops: Boolean,
)

object Stats {

  fun computeRiddenPriceStats(
    course: Course,
    endBinIndex: Int,
  ): PriceStats {
    val prices = course.binPrices
    if (prices.isEmpty()) return course.stats

    val lastIdx = endBinIndex.coerceIn(0, prices.lastIndex)
    val startPrice = prices[0]
    val endPrice = prices[lastIdx]
    val returnPct = if (startPrice > 0.0) ((endPrice - startPrice) / startPrice) * 100.0 else 0.0

    var peak = startPrice
    var maxDrawdownPct = 0.0
    var worstFromStartPct = 0.0
    var underwaterCount = 0

    for (i in 0..lastIdx) {
      val p = prices[i]
      if (p > peak) peak = p
      if (peak > 0.0) {
        val dd = ((peak - p) / peak) * 100.0
        if (dd > maxDrawdownPct) maxDrawdownPct = dd
      }
      if (startPrice > 0.0) {
        val lossFromStart = ((startPrice - p) / startPrice * 100.0).coerceAtLeast(0.0)
        if (lossFromStart > worstFromStartPct) worstFromStartPct = lossFromStart
      }
      if (p < startPrice) underwaterCount++
    }

    val daysUnderwaterPct = (underwaterCount.toDouble() / (lastIdx + 1).toDouble()) * 100.0

    var worstMove = 0.0
    var bestMove = 0.0
    for (i in 1..lastIdx) {
      val prev = prices[i - 1]
      val curr = prices[i]
      if (prev > 0.0) {
        val move = ((curr - prev) / prev) * 100.0
        if (move < worstMove) worstMove = move
        if (move > bestMove) bestMove = move
      }
    }

    return PriceStats(
      startPrice = startPrice,
      endPrice = endPrice,
      returnPct = returnPct,
      maxDrawdownPct = maxDrawdownPct,
      daysUnderwaterPct = daysUnderwaterPct,
      worstBinMovePct = worstMove,
      bestBinMovePct = bestMove,
      liquidityChangePct = course.stats.liquidityChangePct,
      worstFromStartPct = worstFromStartPct,
    )
  }

  fun computeVerdict(
    course: Course,
    riddenStats: PriceStats,
    endReason: EndReason,
  ): RideVerdict {
    val endsInCollapse = course.hazards.any { it.type == HazardType.END_OF_LINE }
    if (endReason == EndReason.CHASM && endsInCollapse) {
      return RideVerdict.RUG_SHAPED
    }

    val maxDrop = riddenStats.maxDrawdownPct
    return when {
      maxDrop < 15.0 -> RideVerdict.SMOOTH_CRUISER
      maxDrop < 40.0 -> RideVerdict.BUMPY
      maxDrop < 70.0 -> RideVerdict.ROLLERCOASTER
      else -> RideVerdict.CLIFF_DIVER
    }
  }

  fun computeHazardRecap(
    course: Course,
    endBinIndex: Int,
    endReason: EndReason,
  ): HazardRecap {
    val chasms =
      course.hazards.filter { it.type == HazardType.CHASM || it.type == HazardType.END_OF_LINE }
    val cliffs = course.hazards.filter { it.type == HazardType.CLIFF }
    val tracked = if (chasms.isNotEmpty()) chasms else cliffs
    val total = tracked.size
    if (total == 0) {
      return HazardRecap(cleared = 0, total = 0, hasLiquidityDrops = false)
    }

    val cleared =
      tracked.count { h ->
        if (endReason == EndReason.FINISHED) {
          true
        } else {
          h.endBinIndex < endBinIndex
        }
      }

    return HazardRecap(
      cleared = cleared.coerceIn(0, total),
      total = total,
      hasLiquidityDrops = chasms.isNotEmpty(),
    )
  }
}
