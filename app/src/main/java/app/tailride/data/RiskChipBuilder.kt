package app.tailride.data

import app.tailride.core.Course
import app.tailride.core.HazardType
import app.tailride.core.RiskChipData
import app.tailride.core.RiskSummary
import app.tailride.core.RiskTone
import app.tailride.core.SecuritySummary
import kotlin.math.roundToInt

object RiskChipBuilder {

  fun build(
    course: Course,
    security: SecuritySummary?,
    fallbackSummary: RiskSummary? = null,
  ): List<RiskChipData> {
    val chips = mutableListOf<RiskChipData>()

    val cliffCount = course.hazards.count { it.type == HazardType.CLIFF }
    val chasmCount =
      course.hazards.count { it.type == HazardType.CHASM || it.type == HazardType.END_OF_LINE }
    val maxDropInt = course.stats.maxDrawdownPct.roundToInt()

    chips +=
      RiskChipData(
        title = "Max drop $maxDropInt%",
        subtitle = "Worst peak-to-trough drop in this range",
        tone =
          when {
            maxDropInt >= 45 -> RiskTone.DANGER
            maxDropInt >= 20 -> RiskTone.CAUTION
            else -> RiskTone.GOOD
          },
      )

    if (cliffCount > 0) {
      chips +=
        RiskChipData(
          title = if (cliffCount == 1) "1 cliff" else "$cliffCount cliffs",
          subtitle = "Sudden 25 percent or larger single-step drops",
          tone = RiskTone.DANGER,
        )
    }

    if (chasmCount > 0) {
      chips +=
        RiskChipData(
          title = if (chasmCount == 1) "1 liquidity chasm" else "$chasmCount liquidity chasms",
          subtitle = "Pool depth dropped sharply here",
          tone = RiskTone.DANGER,
        )
    }

    if (security != null) {
      security.mintAuthorityActive?.let { mintActive ->
        chips +=
          RiskChipData(
            title = if (mintActive) "Can mint more" else "Supply locked",
            subtitle =
              if (mintActive) {
                "The creator can still create more of this token"
              } else {
                "No new tokens can be created by the creator"
              },
            tone = if (mintActive) RiskTone.DANGER else RiskTone.GOOD,
          )
      }
      security.freezeAuthorityActive?.let { freezeActive ->
        chips +=
          RiskChipData(
            title = if (freezeActive) "Can freeze wallets" else "No freeze power",
            subtitle =
              if (freezeActive) {
                "The creator can pause transfers in holder wallets"
              } else {
                "Transfers cannot be frozen by the creator"
              },
            tone = if (freezeActive) RiskTone.DANGER else RiskTone.GOOD,
          )
      }
      security.top10HoldersPct?.let { pct ->
        val pctInt = pct.roundToInt()
        chips +=
          RiskChipData(
            title = "Top 10 hold $pctInt%",
            subtitle = "Ten wallets hold $pctInt percent of it",
            tone =
              when {
                pctInt >= 50 -> RiskTone.DANGER
                pctInt >= 25 -> RiskTone.CAUTION
                else -> RiskTone.GOOD
              },
          )
      }
      security.poolAgeDays?.let { days ->
        chips +=
          RiskChipData(
            title = if (days == 1) "Pool 1 day old" else "Pool $days days old",
            subtitle =
              if (days < 14) {
                "Very young pool with a short trading track record"
              } else {
                "How long this pool has been active"
              },
            tone = if (days < 14) RiskTone.CAUTION else RiskTone.INFO,
          )
      }
      security.liquidityUsd?.let { liq ->
        val formatted =
          when {
            liq >= 1_000_000.0 -> "$${String.format(java.util.Locale.US, "%.1f", liq / 1_000_000.0)}m pool"
            liq >= 1000.0 -> "$${(liq / 1000.0).roundToInt()}k pool"
            else -> "$${liq.roundToInt()} pool"
          }
        chips +=
          RiskChipData(
            title = formatted,
            subtitle =
              if (liq < 25_000.0) {
                "Thin depth makes selling larger amounts harder"
              } else {
                "How easy it is to sell without moving the price"
              },
            tone = if (liq < 25_000.0) RiskTone.DANGER else RiskTone.GOOD,
          )
      }
    } else if (cliffCount == 0 && chasmCount == 0) {
      chips +=
        RiskChipData(
          title = "0 cliffs",
          subtitle = fallbackSummary?.volatilityLabel ?: "No sharp single-step sell-offs",
          tone = RiskTone.GOOD,
        )
      val retInt = course.stats.returnPct.roundToInt()
      chips +=
        RiskChipData(
          title = if (retInt >= 0) "Return +$retInt%" else "Return $retInt%",
          subtitle = "Change from start to finish",
          tone = if (retInt >= 0) RiskTone.GOOD else RiskTone.CAUTION,
        )
    }

    return chips
  }
}
