package app.tailride.core

fun RideResult.outcomeHeadline(): String =
  when (endReason) {
    EndReason.FINISHED -> "Finished the ride"
    EndReason.CRASH -> "Crashed at ${survivalPct}%"
    EndReason.CHASM -> "Crashed at ${survivalPct}%"
    EndReason.STALL -> "Lost momentum at ${survivalPct}%"
  }

fun pointCountLabel(points: Int): String =
  if (points == 1) "1 point" else "${points} points"

fun TimeRange.fullRangeLabel(): String =
  when (this) {
    TimeRange.D7 -> "7 days"
    TimeRange.D30 -> "30 days"
    TimeRange.D90 -> "90 days"
    TimeRange.Y1 -> "1 year"
    TimeRange.MAX -> "all available history"
  }
