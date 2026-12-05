package app.tailride.game

import app.tailride.core.Candle
import app.tailride.core.Course
import app.tailride.core.Hazard
import app.tailride.core.HazardType
import app.tailride.core.LiquidityEvent
import app.tailride.core.LiquidityEventKind
import app.tailride.core.PriceStats
import app.tailride.core.TimeRange
import java.security.MessageDigest
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.tan

enum class CourseBuildError {
  INSUFFICIENT_CANDLES,
  INVALID_SERIES,
}

sealed interface CourseBuildResult {
  data class Success(val course: Course) : CourseBuildResult

  data class Error(
    val error: CourseBuildError,
    val message: String,
  ) : CourseBuildResult
}

object CourseBuilder {

  fun build(
    assetKey: String,
    range: TimeRange,
    candles: List<Candle>,
    liquiditySeries: List<Pair<Long, Double>>? = null,
    events: List<LiquidityEvent>? = null,
  ): CourseBuildResult {
    // 1. Drop candles with non-positive/non-finite close. Require at least 30.
    val validCandles =
      candles
        .asSequence()
        .filter { it.c.isFinite() && it.c > 0.0 }
        .sortedBy { it.t }
        .toList()

    if (validCandles.size < Tuning.MIN_VALID_CANDLES) {
      return CourseBuildResult.Error(
        error = CourseBuildError.INSUFFICIENT_CANDLES,
        message = "At least ${Tuning.MIN_VALID_CANDLES} valid candles are required.",
      )
    }

    // 2. Resample to M = min(N, 800) equal-time bins.
    val n = validCandles.size
    val m = min(n, Tuning.MAX_COURSE_BINS)
    val bins = resampleToEqualTimeBins(validCandles, m)

    // 3. Log returns and world height y[i] = r[i] / A * 900.
    val firstClose = bins[0].close
    if (!firstClose.isFinite() || firstClose <= 0.0) {
      return CourseBuildResult.Error(
        error = CourseBuildError.INVALID_SERIES,
        message = "Initial close price must be positive.",
      )
    }

    val logReturns = DoubleArray(m)
    var maxAbsReturn = 0.0
    for (i in 0 until m) {
      val r = ln(bins[i].close / firstClose)
      val safeR = if (r.isFinite()) r else 0.0
      logReturns[i] = safeR
      val absR = abs(safeR)
      if (absR > maxAbsReturn) maxAbsReturn = absR
    }

    val amplitude = max(Tuning.LOG_RETURN_AMPLITUDE_FLOOR, maxAbsReturn)
    val rawY = FloatArray(m)
    for (i in 0 until m) {
      val height = (logReturns[i] / amplitude) * Tuning.WORLD_HEIGHT_SCALE_DP
      rawY[i] = if (height.isFinite()) height.toFloat() else 0f
    }

    // 4. x[i] = i * 14 units.
    val x = FloatArray(m) { i -> i * Tuning.X_STEP_DP }

    // 6. Hazard detection on bin-to-bin changes (before smoothing).
    val hazards = mutableListOf<Hazard>()
    val unsmoothedIndices = BooleanArray(m)
    val cliffIndices = BooleanArray(m)

    val binMoves = DoubleArray(m)
    for (i in 1 until m) {
      val prev = bins[i - 1].close
      val curr = bins[i].close
      val move = if (prev > 0.0) (curr - prev) / prev else 0.0
      binMoves[i] = if (move.isFinite()) move else 0.0

      if (move <= Tuning.CLIFF_DROP_THRESHOLD) {
        val severity = ((-move - abs(Tuning.CLIFF_DROP_THRESHOLD)) / 0.50).toFloat().coerceIn(0.2f, 1f)
        hazards +=
          Hazard(
            binIndex = i,
            type = HazardType.CLIFF,
            severity = severity,
            label = "Cliff drop",
          )
        unsmoothedIndices[i] = true
        cliffIndices[i] = true
      } else if (move >= Tuning.PUMP_RISE_THRESHOLD) {
        val severity = ((move - Tuning.PUMP_RISE_THRESHOLD) / 0.80).toFloat().coerceIn(0.2f, 1f)
        hazards +=
          Hazard(
            binIndex = i,
            type = HazardType.PUMP,
            severity = severity,
            label = "Pump ramp",
          )
        unsmoothedIndices[i] = true
      }
    }

    // BOOST: volume above 3x median volume.
    val medianVol = computeMedianVolume(bins)
    if (medianVol > 0.0) {
      val boostThreshold = medianVol * Tuning.BOOST_VOLUME_MULTIPLIER
      for (i in 1 until m - 1) {
        if (!cliffIndices[i] && bins[i].volume > boostThreshold) {
          val severity = ((bins[i].volume / boostThreshold) / 3.0).toFloat().coerceIn(0.2f, 1f)
          hazards +=
            Hazard(
              binIndex = i,
              type = HazardType.BOOST,
              severity = severity,
              label = "Volume boost",
            )
        }
      }
    }

    // MUD: 25 or more consecutive bins where |move| < 0.2%.
    var streakStart = -1
    for (i in 1 until m) {
      if (abs(binMoves[i]) < Tuning.MUD_MAX_ABS_CHANGE) {
        if (streakStart == -1) streakStart = i
      } else {
        if (streakStart != -1) {
          val len = i - streakStart
          if (len >= Tuning.MUD_MIN_CONSECUTIVE_BINS) {
            val severity = (len / 50f).coerceIn(0.2f, 1f)
            hazards +=
              Hazard(
                binIndex = streakStart,
                endBinIndex = i - 1,
                type = HazardType.MUD,
                severity = severity,
                label = "Mud flat",
              )
          }
          streakStart = -1
        }
      }
    }
    if (streakStart != -1) {
      val len = m - streakStart
      if (len >= Tuning.MUD_MIN_CONSECUTIVE_BINS) {
        val severity = (len / 50f).coerceIn(0.2f, 1f)
        hazards +=
          Hazard(
            binIndex = streakStart,
            endBinIndex = m - 1,
            type = HazardType.MUD,
            severity = severity,
            label = "Mud flat",
          )
      }
    }

    // CHASM & END_OF_LINE from liquiditySeries and LiquidityEvents.
    val sortedLiquidity =
      liquiditySeries
        ?.filter { it.second.isFinite() && it.second >= 0.0 }
        ?.sortedBy { it.first }
        .orEmpty()

    val binReserves: DoubleArray? =
      if (sortedLiquidity.isNotEmpty()) {
        mapLiquidityToBins(bins, sortedLiquidity)
      } else {
        null
      }

    val chasmRanges = mutableListOf<IntRange>()
    if (binReserves != null) {
      var lastChasmBin = -10
      for (i in 1 until m) {
        if (i - lastChasmBin <= Tuning.CHASM_LOOKBACK_BINS) continue
        val currRes = binReserves[i]
        var worstDrop = 0.0
        for (k in 1..Tuning.CHASM_LOOKBACK_BINS) {
          val prevIdx = i - k
          if (prevIdx >= 0 && binReserves[prevIdx] > 0.0) {
            val drop = (currRes - binReserves[prevIdx]) / binReserves[prevIdx]
            if (drop < worstDrop) worstDrop = drop
          }
        }
        if (worstDrop <= Tuning.CHASM_LIQUIDITY_DROP_THRESHOLD) {
          val severity =
            ((-worstDrop - abs(Tuning.CHASM_LIQUIDITY_DROP_THRESHOLD)) / 0.60)
              .toFloat()
              .coerceIn(0.15f, 1f)
          val width =
            Tuning.CHASM_MIN_WIDTH_DP +
              severity * (Tuning.CHASM_MAX_WIDTH_DP - Tuning.CHASM_MIN_WIDTH_DP)
          val endBin = min(m - 1, i + 1)
          hazards +=
            Hazard(
              binIndex = i,
              endBinIndex = endBin,
              type = HazardType.CHASM,
              severity = severity,
              widthDp = width,
              label = "Liquidity chasm",
            )
          chasmRanges += i..endBin
          lastChasmBin = i
        }
      }
    }

    // REMOVE events exceeding 40% of reserve.
    val validEvents = events?.sortedBy { it.t }.orEmpty()
    for (event in validEvents) {
      if (event.kind != LiquidityEventKind.REMOVE || !event.usd.isFinite() || event.usd <= 0.0) {
        continue
      }
      val binIdx = findBinForTime(bins, event.t)
      val reserveBefore =
        if (sortedLiquidity.isNotEmpty()) {
          sortedLiquidity.lastOrNull { it.first <= event.t }?.second ?: sortedLiquidity.first().second
        } else {
          binReserves?.getOrNull(binIdx) ?: 0.0
        }
      if (reserveBefore > 0.0 && event.usd / reserveBefore > Tuning.CHASM_REMOVE_EVENT_THRESHOLD) {
        val alreadyCovered = chasmRanges.any { binIdx in it }
        if (!alreadyCovered) {
          val ratio = (event.usd / reserveBefore).coerceIn(0.4, 1.0)
          val severity = ((ratio - 0.4) / 0.6).toFloat().coerceIn(0.2f, 1f)
          val width =
            Tuning.CHASM_MIN_WIDTH_DP +
              severity * (Tuning.CHASM_MAX_WIDTH_DP - Tuning.CHASM_MIN_WIDTH_DP)
          val endBin = min(m - 1, binIdx + 1)
          hazards +=
            Hazard(
              binIndex = binIdx,
              endBinIndex = endBin,
              type = HazardType.CHASM,
              severity = severity,
              widthDp = width,
              label = "Liquidity chasm",
            )
          chasmRanges += binIdx..endBin
        }
      }
    }

    // END_OF_LINE: final bins show liquidity near zero or series collapses early to near zero.
    val liquidityNearZero =
      if (binReserves != null) {
        val peakReserve = binReserves.maxOrNull() ?: 0.0
        val tailReserve = binReserves.last()
        tailReserve <= Tuning.END_OF_LINE_LIQUIDITY_FLOOR_USD ||
          (peakReserve > 0.0 && tailReserve <= peakReserve * Tuning.END_OF_LINE_LIQUIDITY_PEAK_RATIO)
      } else {
        false
      }
    val peakClose = bins.maxOf { it.close }
    val priceCollapsedNearZero =
      peakClose > 0.0 && bins.last().close <= peakClose * Tuning.END_OF_LINE_PRICE_COLLAPSE_RATIO

    if (liquidityNearZero || priceCollapsedNearZero) {
      val endStart = max(1, m - 2)
      hazards +=
        Hazard(
          binIndex = endStart,
          endBinIndex = m - 1,
          type = HazardType.END_OF_LINE,
          severity = 1f,
          widthDp = Tuning.CHASM_MAX_WIDTH_DP,
          label = "The end",
        )
    }

    // 5. Smooth y with centered moving average of window w = max(1, M / 120),
    // skipping bins flagged as CLIFF or PUMP.
    val window = max(1, m / Tuning.SMOOTHING_DIVISOR)
    val smoothedY = FloatArray(m)
    for (i in 0 until m) {
      if (unsmoothedIndices[i]) {
        smoothedY[i] = rawY[i]
      } else {
        val lo = max(0, i - window)
        val hi = min(m - 1, i + window)
        var sum = 0.0
        var count = 0
        for (j in lo..hi) {
          sum += rawY[j]
          count++
        }
        val avg = if (count > 0) (sum / count).toFloat() else rawY[i]
        smoothedY[i] = if (avg.isFinite()) avg else rawY[i]
      }
    }

    // 7. Clamp any non-CLIFF slope to <= 65 degrees; CLIFF allows up to 75 degrees.
    val maxStandardDy =
      (Tuning.X_STEP_DP * tan(Math.toRadians(Tuning.MAX_STANDARD_SLOPE_DEGREES))).toFloat()
    val maxCliffDy =
      (Tuning.X_STEP_DP * tan(Math.toRadians(Tuning.CLIFF_SLOPE_DEGREES))).toFloat()

    val finalY = FloatArray(m)
    finalY[0] = if (smoothedY[0].isFinite()) smoothedY[0] else 0f
    for (i in 1 until m) {
      val targetDy = smoothedY[i] - finalY[i - 1]
      val clampedDy =
        if (cliffIndices[i]) {
          targetDy.coerceIn(-maxCliffDy, maxStandardDy)
        } else {
          targetDy.coerceIn(-maxStandardDy, maxStandardDy)
        }
      val nextVal = finalY[i - 1] + clampedDy
      finalY[i] = if (nextVal.isFinite()) nextVal else finalY[i - 1]
    }

    // Level both sides of every CHASM so gaps are jumpable.
    for (rangeSpan in chasmRanges) {
      val leftIdx = (rangeSpan.first - 1).coerceIn(0, m - 1)
      val rightIdx = rangeSpan.last.coerceIn(0, m - 1)
      val levelY = finalY[leftIdx]
      for (k in rangeSpan.first..rightIdx) {
        finalY[k] = levelY
      }
    }

    // 8. Checkpoints at 20, 40, 60, and 80 percent of the course.
    val checkpoints =
      Tuning.CHECKPOINT_FRACTIONS
        .map { frac -> ((m - 1) * frac).roundToInt().coerceIn(1, max(1, m - 2)) }
        .distinct()
        .sorted()

    // 9. PriceStats from the original (not smoothed) series.
    val stats = computePriceStats(validCandles, bins, binReserves)

    // Order hazards deterministically by binIndex then type ordinal.
    val orderedHazards =
      hazards.sortedWith(compareBy<Hazard> { it.binIndex }.thenBy { it.type.ordinal })

    // 10. Canonical SHA-256 hash.
    val courseHash = computeCourseHash(assetKey, range, Tuning.X_STEP_DP, finalY, orderedHazards)
    val courseId = "${assetKey}_${range.code}_${courseHash.take(12)}"

    val binPrices = DoubleArray(m) { i -> bins[i].close }
    val binTimestamps = LongArray(m) { i -> bins[i].timestamp }

    return CourseBuildResult.Success(
      Course(
        courseId = courseId,
        assetKey = assetKey,
        range = range,
        x = x,
        y = finalY,
        hazards = orderedHazards,
        checkpoints = checkpoints,
        stats = stats,
        courseHash = courseHash,
        binPrices = binPrices,
        binTimestamps = binTimestamps,
      ),
    )
  }

  private data class ResampledBin(
    val timestamp: Long,
    val close: Double,
    val binHigh: Double,
    val binLow: Double,
    val volume: Double,
  )

  private fun resampleToEqualTimeBins(candles: List<Candle>, m: Int): List<ResampledBin> {
    val tStart = candles.first().t
    val tEnd = candles.last().t
    val span = (tEnd - tStart).toDouble()

    val closes = DoubleArray(m) { Double.NaN }
    val highs = DoubleArray(m) { Double.NEGATIVE_INFINITY }
    val lows = DoubleArray(m) { Double.POSITIVE_INFINITY }
    val vols = DoubleArray(m) { 0.0 }
    val hasData = BooleanArray(m)

    for (idx in candles.indices) {
      val c = candles[idx]
      val bin =
        if (span > 0.0) {
          (((c.t - tStart) / span) * m).toInt().coerceIn(0, m - 1)
        } else {
          ((idx.toDouble() / max(1, candles.size - 1)) * (m - 1)).roundToInt().coerceIn(0, m - 1)
        }

      closes[bin] = c.c
      val safeHigh = if (c.h.isFinite() && c.h > 0.0) max(c.h, c.c) else c.c
      val safeLow = if (c.l.isFinite() && c.l > 0.0) min(c.l, c.c) else c.c
      if (safeHigh > highs[bin]) highs[bin] = safeHigh
      if (safeLow < lows[bin]) lows[bin] = safeLow
      if (c.v.isFinite() && c.v > 0.0) vols[bin] += c.v
      hasData[bin] = true
    }

    // Forward-fill / back-fill any empty bin so close is always positive and finite.
    val firstPresent = hasData.indexOfFirst { it }.coerceAtLeast(0)
    var lastClose = closes[firstPresent]
    val result = ArrayList<ResampledBin>(m)

    for (i in 0 until m) {
      val binTime =
        if (span > 0.0) {
          tStart + (((i + 1).toDouble() / m.toDouble()) * span).toLong()
        } else {
          tStart + i
        }
      if (hasData[i]) {
        lastClose = closes[i]
        result +=
          ResampledBin(
            timestamp = binTime,
            close = closes[i],
            binHigh = highs[i],
            binLow = lows[i],
            volume = vols[i],
          )
      } else {
        result +=
          ResampledBin(
            timestamp = binTime,
            close = lastClose,
            binHigh = lastClose,
            binLow = lastClose,
            volume = 0.0,
          )
      }
    }
    return result
  }

  private fun computeMedianVolume(bins: List<ResampledBin>): Double {
    val nonZero = bins.map { it.volume }.filter { it > 0.0 }.sorted()
    if (nonZero.isEmpty()) return 0.0
    val mid = nonZero.size / 2
    return if (nonZero.size % 2 == 0) {
      (nonZero[mid - 1] + nonZero[mid]) / 2.0
    } else {
      nonZero[mid]
    }
  }

  private fun mapLiquidityToBins(
    bins: List<ResampledBin>,
    sortedLiquidity: List<Pair<Long, Double>>,
  ): DoubleArray {
    val result = DoubleArray(bins.size)
    var liqIdx = 0
    for (i in bins.indices) {
      val t = bins[i].timestamp
      while (liqIdx + 1 < sortedLiquidity.size && sortedLiquidity[liqIdx + 1].first <= t) {
        liqIdx++
      }
      result[i] = sortedLiquidity[liqIdx].second
    }
    return result
  }

  private fun findBinForTime(bins: List<ResampledBin>, t: Long): Int {
    for (i in bins.indices) {
      if (bins[i].timestamp >= t) return i
    }
    return bins.lastIndex
  }

  private fun computePriceStats(
    originalCandles: List<Candle>,
    bins: List<ResampledBin>,
    binReserves: DoubleArray?,
  ): PriceStats {
    val startPrice = originalCandles.first().c
    val endPrice = originalCandles.last().c
    val returnPct = ((endPrice - startPrice) / startPrice) * 100.0

    var peak = startPrice
    var maxDrawdownPct = 0.0
    var underwaterCount = 0

    for (candle in originalCandles) {
      if (candle.c > peak) peak = candle.c
      val drawdown = ((peak - candle.c) / peak) * 100.0
      if (drawdown > maxDrawdownPct) maxDrawdownPct = drawdown
      if (candle.c < startPrice) underwaterCount++
    }

    val daysUnderwaterPct = (underwaterCount.toDouble() / originalCandles.size.toDouble()) * 100.0

    var worstBinMovePct = 0.0
    var bestBinMovePct = 0.0
    for (i in 1 until bins.size) {
      val prev = bins[i - 1].close
      val curr = bins[i].close
      if (prev > 0.0) {
        val pct = ((curr - prev) / prev) * 100.0
        if (pct < worstBinMovePct) worstBinMovePct = pct
        if (pct > bestBinMovePct) bestBinMovePct = pct
      }
    }

    val liquidityChangePct =
      if (binReserves != null && binReserves.size >= 2 && binReserves.first() > 0.0) {
        ((binReserves.last() - binReserves.first()) / binReserves.first()) * 100.0
      } else {
        null
      }

    return PriceStats(
      startPrice = startPrice,
      endPrice = endPrice,
      returnPct = returnPct,
      maxDrawdownPct = maxDrawdownPct,
      daysUnderwaterPct = daysUnderwaterPct,
      worstBinMovePct = worstBinMovePct,
      bestBinMovePct = bestBinMovePct,
      liquidityChangePct = liquidityChangePct,
    )
  }

  private fun computeCourseHash(
    assetKey: String,
    range: TimeRange,
    xStep: Float,
    y: FloatArray,
    hazards: List<Hazard>,
  ): String {
    val sb = StringBuilder(y.size * 6 + 128)
    sb.append("v1|")
      .append(assetKey)
      .append('|')
      .append(range.code)
      .append('|')
      .append(String.format(Locale.US, "%.1f", xStep))
      .append('|')

    for (i in y.indices) {
      if (i > 0) sb.append(',')
      val tenths = (y[i] * 10f).roundToInt()
      val quantized = if (tenths == 0) 0f else tenths / 10f
      sb.append(String.format(Locale.US, "%.1f", quantized))
    }

    sb.append('|')
    for (i in hazards.indices) {
      if (i > 0) sb.append(';')
      val h = hazards[i]
      sb.append(h.binIndex)
        .append(':')
        .append(h.endBinIndex)
        .append(':')
        .append(h.type.name)
        .append(':')
        .append(String.format(Locale.US, "%.2f", h.severity))
        .append(':')
        .append(h.label)
    }

    val digest = MessageDigest.getInstance("SHA-256").digest(sb.toString().toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { byte -> "%02x".format(Locale.US, byte) }
  }
}
