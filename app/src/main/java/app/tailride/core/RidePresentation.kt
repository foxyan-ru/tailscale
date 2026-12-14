package app.tailride.core

fun RideResult.outcomeHeadline(): String =
  when (endReason) {
    EndReason.FINISHED -> "Finished the ride"
    EndReason.CRASH -> "Crashed at ${survivalPct}%"
    EndReason.CHASM -> "Dropped at ${survivalPct}%"
    EndReason.STALL -> "Lost momentum at ${survivalPct}%"
  }

fun RideResult.shortOutcomeLabel(): String =
  when (endReason) {
    EndReason.FINISHED -> "Finished"
    EndReason.CRASH -> "Crashed"
    EndReason.CHASM -> "Dropped"
    EndReason.STALL -> "Stalled"
  }

fun pointCountLabel(points: Int): String =
  if (points == 1) "1 point" else "${points} points"

fun perfectLandingLabel(count: Int): String =
  if (count == 1) "1 perfect landing" else "$count perfect landings"

fun TimeRange.fullRangeLabel(): String =
  when (this) {
    TimeRange.D7 -> "7 days"
    TimeRange.D30 -> "30 days"
    TimeRange.D90 -> "90 days"
    TimeRange.Y1 -> "1 year"
    TimeRange.MAX -> "all available history"
  }

fun signedPercentLabel(value: Double): String {
  val rounded = kotlin.math.round(value).toInt()
  return when {
    rounded > 0 -> "+$rounded%"
    rounded < 0 -> "$rounded%"
    else -> "0%"
  }
}

/**
 * Sweep in degrees for the ride-report half-ring gauge. The score is clamped to
 * 0..100, so the arc can never overshoot the semicircle.
 */
fun survivalGaugeSweep(score: Float): Float = 180f * score.coerceIn(0f, 100f) / 100f
