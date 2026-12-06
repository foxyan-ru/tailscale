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
import kotlin.math.ceil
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

/**
 * Deterministic, Android-free conversion of market candles into rideable terrain.
 *
 * Market values are used only to derive the course, hazards, and report statistics.
 * Terrain smoothing, cliff ramps, landing pads, and chasms never feed back into PriceStats.
 */
object CourseBuilder {

  fun build(
    assetKey: String,
    range: TimeRange,
    candles: List<Candle>,
    liquiditySeries: List<Pair<Long, Double>>? = null,
    events: List<LiquidityEvent>? = null,
  ): CourseBuildResult {
    val validCandles =
      candles
        .asSequence()
        .filter { it.c.isFinite() && it.c > 0.0 }
        .sortedBy { it.t }
        .toList()

    if (validCandles.size < Tuning.MIN_VALID_CANDLES) {
      return CourseBuildResult.Error(
        error = CourseBuildError.INSUFFICIENT_CANDLES,
        message = "At least 30 valid candles are required.",
      )
    }

    val binCount = min(validCandles.size, Tuning.MAX_COURSE_BINS)
    val bins = resampleToEqualTimeBins(validCandles, binCount)
    val firstClose = bins.first().close
    if (!firstClose.isFinite() || firstClose <= 0.0) {
      return CourseBuildResult.Error(
        error = CourseBuildError.INVALID_SERIES,
        message = "Initial close price must be positive.",
      )
    }

    // Use log differences instead of close / firstClose to avoid overflowing the ratio.
    val logReturns = DoubleArray(binCount)
    var maxAbsLogReturn = 0.0
    for (i in bins.indices) {
      val value = ln(bins[i].close) - ln(firstClose)
      if (!value.isFinite()) {
        return CourseBuildResult.Error(
          error = CourseBuildError.INVALID_SERIES,
          message = "Price history contains an invalid logarithmic return.",
        )
      }
      logReturns[i] = value
      maxAbsLogReturn = max(maxAbsLogReturn, abs(value))
    }

    val amplitude = max(Tuning.LOG_RETURN_AMPLITUDE_FLOOR, maxAbsLogReturn)
    val rawY =
      FloatArray(binCount) { i ->
        ((logReturns[i] / amplitude) * Tuning.WORLD_HEIGHT_SCALE_DP).toFloat()
      }
    if (rawY.any { !it.isFinite() }) {
      return CourseBuildResult.Error(
        error = CourseBuildError.INVALID_SERIES,
        message = "Price history could not be represented as finite terrain.",
      )
    }

    val x = FloatArray(binCount) { i -> i * Tuning.X_STEP_DP }
    val hazards = ArrayList<Hazard>()
    val cliffBins = BooleanArray(binCount)
    val pumpBins = BooleanArray(binCount)
    val binMoves = DoubleArray(binCount)

    // Detect price movement hazards on unsmoothed, resampled close values.
    for (i in 1 until binCount) {
      val previous = bins[i - 1].close
      val current = bins[i].close
      val move = (current - previous) / previous
      binMoves[i] = if (move.isFinite()) move else 0.0

      when {
        move <= Tuning.CLIFF_DROP_THRESHOLD -> {
          cliffBins[i] = true
          val severity =
            (-move)
              .toFloat()
              .coerceIn(abs(Tuning.CLIFF_DROP_THRESHOLD).toFloat(), 1f)
          hazards +=
            Hazard(
              binIndex = i,
              endBinIndex = min(binCount - 1, i + Tuning.CLIFF_LANDING_BINS),
              type = HazardType.CLIFF,
              severity = severity,
              label = "Cliff drop",
            )
        }

        move >= Tuning.PUMP_RISE_THRESHOLD -> {
          pumpBins[i] = true
          val severity =
            move
              .toFloat()
              .coerceIn(Tuning.PUMP_RISE_THRESHOLD.toFloat(), 1f)
          hazards +=
            Hazard(
              binIndex = i,
              endBinIndex = min(binCount - 1, i + 1),
              type = HazardType.PUMP,
              severity = severity,
              label = "Pump ramp",
            )
        }
      }
    }

    detectBoosts(bins, hazards)
    detectMud(binMoves, hazards)

    val sortedLiquidity =
      liquiditySeries
        .orEmpty()
        .filter { (_, usd) -> usd.isFinite() && usd >= 0.0 }
        .sortedBy { it.first }

    val binReserves =
      if (sortedLiquidity.isNotEmpty()) {
        mapLiquidityToBins(bins, sortedLiquidity)
      } else {
        null
      }

    val chasmRanges = ArrayList<IntRange>()
    if (binReserves != null) {
      detectLiquidityChasms(binReserves, hazards, chasmRanges)
    }
    if (sortedLiquidity.isNotEmpty()) {
      detectRemovalEventChasms(
        bins = bins,
        liquidity = sortedLiquidity,
        events = events.orEmpty(),
        hazards = hazards,
        chasmRanges = chasmRanges,
      )
    }

    // A price-only crash is not evidence that the course has run out of liquidity.
    // End-of-line is reserved for near-zero liquidity or a liquidity series that stops early.
    val liquidityNearZero =
      binReserves?.let { reserves ->
        val peakReserve = reserves.maxOrNull() ?: 0.0
        val tailReserve = reserves.last()
        tailReserve <= Tuning.END_OF_LINE_LIQUIDITY_FLOOR_USD ||
          (peakReserve > 0.0 && tailReserve <= peakReserve * Tuning.END_OF_LINE_LIQUIDITY_PEAK_RATIO)
      } ?: false
    val liquidityStoppedEarly =
      sortedLiquidity.isNotEmpty() && liquiditySeriesStopsEarly(bins, sortedLiquidity)

    if (liquidityNearZero || liquidityStoppedEarly) {
      val endStart = max(1, binCount - 1 - Tuning.END_OF_LINE_CHASM_BINS)
      hazards +=
        Hazard(
          binIndex = endStart,
          endBinIndex = binCount - 1,
          type = HazardType.END_OF_LINE,
          severity = 1f,
          widthDp = Tuning.END_OF_LINE_CHASM_BINS * Tuning.X_STEP_DP,
          label = "The end",
        )
      chasmRanges += endStart..(binCount - 1)
    }

    // Smooth only normal terrain. Cliff and pump bins are preserved as source points.
    val smoothedY = smoothTerrain(rawY, cliffBins, pumpBins)

    // Non-cliff segments are limited to 65 degrees. A CLIFF is a deliberate 75-degree
    // down-ramp followed by a four-bin landing pad, unless another special ramp starts first.
    val maxStandardDy =
      (Tuning.X_STEP_DP * tan(Math.toRadians(Tuning.MAX_STANDARD_SLOPE_DEGREES))).toFloat()
    val cliffDy =
      (Tuning.X_STEP_DP * tan(Math.toRadians(Tuning.CLIFF_SLOPE_DEGREES))).toFloat()
    val terrainY = FloatArray(binCount)
    terrainY[0] = smoothedY[0].takeIf { it.isFinite() } ?: 0f
    var landingUntil = -1
    for (i in 1 until binCount) {
      when {
        cliffBins[i] -> {
          terrainY[i] = terrainY[i - 1] - cliffDy
          landingUntil = min(binCount - 1, i + Tuning.CLIFF_LANDING_BINS)
        }

        i <= landingUntil -> {
          terrainY[i] = terrainY[i - 1]
        }

        else -> {
          val desiredDelta = smoothedY[i] - terrainY[i - 1]
          val boundedDelta = desiredDelta.coerceIn(-maxStandardDy, maxStandardDy)
          val next = terrainY[i - 1] + boundedDelta
          terrainY[i] = if (next.isFinite()) next else terrainY[i - 1]
        }
      }
    }

    // The terrain on each side of a chasm is level and aligned. The visual/physics gap
    // width is represented by Hazard.widthDp; this range keeps the terrain level to its far rim.
    for (span in chasmRanges.sortedBy { it.first }) {
      val start = span.first.coerceIn(0, binCount - 1)
      val end = span.last.coerceIn(start, binCount - 1)
      val rimHeight = terrainY[start]
      for (i in start..end) {
        terrainY[i] = rimHeight
      }
    }

    // Final safety guard: the engine must never return NaN or infinite terrain.
    for (i in terrainY.indices) {
      if (!terrainY[i].isFinite()) {
        terrainY[i] = if (i == 0) 0f else terrainY[i - 1]
      }
    }

    val checkpoints =
      Tuning.CHECKPOINT_FRACTIONS
        .map { fraction ->
          ((binCount - 1) * fraction).roundToInt().coerceIn(1, max(1, binCount - 2))
        }
        .distinct()
        .sorted()

    val stats = computePriceStats(bins, binReserves)
    val orderedHazards =
      hazards.sortedWith(compareBy<Hazard> { it.binIndex }.thenBy { it.type.ordinal })

    val courseHash =
      computeCourseHash(
        assetKey = assetKey,
        range = range,
        xStep = Tuning.X_STEP_DP,
        y = terrainY,
        hazards = orderedHazards,
      )
    val courseId = assetKey + "_" + range.code + "_" + courseHash.take(12)

    return CourseBuildResult.Success(
      Course(
        courseId = courseId,
        assetKey = assetKey,
        range = range,
        x = x,
        y = terrainY,
        hazards = orderedHazards,
        checkpoints = checkpoints,
        stats = stats,
        courseHash = courseHash,
        binPrices = DoubleArray(binCount) { i -> bins[i].close },
        binTimestamps = LongArray(binCount) { i -> bins[i].timestamp },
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

  private fun resampleToEqualTimeBins(candles: List<Candle>, binCount: Int): List<ResampledBin> {
    val startTime = candles.first().t
    val endTime = candles.last().t
    val timeSpan = endTime.toDouble() - startTime.toDouble()

    val closes = DoubleArray(binCount) { Double.NaN }
    val highs = DoubleArray(binCount) { Double.NEGATIVE_INFINITY }
    val lows = DoubleArray(binCount) { Double.POSITIVE_INFINITY }
    val volumes = DoubleArray(binCount)
    val hasData = BooleanArray(binCount)

    for (index in candles.indices) {
      val candle = candles[index]
      val relativeTime =
        if (timeSpan > 0.0) {
          (candle.t.toDouble() - startTime.toDouble()) / timeSpan
        } else {
          index.toDouble() / max(1, candles.size - 1)
        }
      val binIndex =
        (relativeTime * binCount)
          .toInt()
          .coerceIn(0, binCount - 1)

      // Candles are sorted, so the last close written into a time bin is its closing value.
      closes[binIndex] = candle.c
      val high = if (candle.h.isFinite() && candle.h > 0.0) max(candle.h, candle.c) else candle.c
      val low = if (candle.l.isFinite() && candle.l > 0.0) min(candle.l, candle.c) else candle.c
      highs[binIndex] = max(highs[binIndex], high)
      lows[binIndex] = min(lows[binIndex], low)
      if (candle.v.isFinite() && candle.v > 0.0) {
        volumes[binIndex] += candle.v
      }
      hasData[binIndex] = true
    }

    // Empty time buckets carry the most recent close and have zero volume.
    val firstPresent = hasData.indexOfFirst { it }.coerceAtLeast(0)
    var lastClose = closes[firstPresent]
    val result = ArrayList<ResampledBin>(binCount)
    for (i in 0 until binCount) {
      val bucketTime =
        if (timeSpan > 0.0) {
          (startTime.toDouble() + ((i + 1).toDouble() / binCount) * timeSpan).toLong()
        } else {
          startTime + i
        }

      if (hasData[i]) {
        lastClose = closes[i]
        result +=
          ResampledBin(
            timestamp = bucketTime,
            close = closes[i],
            binHigh = highs[i],
            binLow = lows[i],
            volume = volumes[i],
          )
      } else {
        result +=
          ResampledBin(
            timestamp = bucketTime,
            close = lastClose,
            binHigh = lastClose,
            binLow = lastClose,
            volume = 0.0,
          )
      }
    }
    return result
  }

  private fun detectBoosts(bins: List<ResampledBin>, hazards: MutableList<Hazard>) {
    val medianVolume = median(bins.map { it.volume }.filter { it > 0.0 })
    if (medianVolume <= 0.0) return

    val threshold = medianVolume * Tuning.BOOST_VOLUME_MULTIPLIER
    for (i in 1 until bins.lastIndex) {
      val volume = bins[i].volume
      if (volume > threshold) {
        val severity =
          (volume / threshold / Tuning.BOOST_SEVERITY_DIVISOR)
            .toFloat()
            .coerceIn(Tuning.MIN_HAZARD_SEVERITY, 1f)
        hazards +=
          Hazard(
            binIndex = i,
            endBinIndex = min(bins.lastIndex, i + 1),
            type = HazardType.BOOST,
            severity = severity,
            label = "Volume boost",
          )
      }
    }
  }

  private fun detectMud(binMoves: DoubleArray, hazards: MutableList<Hazard>) {
    var streakStart = -1

    fun appendStreak(endInclusive: Int) {
      if (streakStart < 0) return
      val length = endInclusive - streakStart + 1
      if (length >= Tuning.MUD_MIN_CONSECUTIVE_BINS) {
        val severity = (length / Tuning.MUD_SEVERITY_DIVISOR).toFloat().coerceIn(0.2f, 1f)
        hazards +=
          Hazard(
            binIndex = streakStart,
            endBinIndex = endInclusive,
            type = HazardType.MUD,
            severity = severity,
            label = "Mud flat",
          )
      }
      streakStart = -1
    }

    for (i in 1 until binMoves.size) {
      if (abs(binMoves[i]) < Tuning.MUD_MAX_ABS_CHANGE) {
        if (streakStart == -1) streakStart = i
      } else {
        appendStreak(i - 1)
      }
    }
    appendStreak(binMoves.lastIndex)
  }

  private fun detectLiquidityChasms(
    reserves: DoubleArray,
    hazards: MutableList<Hazard>,
    chasmRanges: MutableList<IntRange>,
  ) {
    var lastChasmBin = -Tuning.CHASM_LOOKBACK_BINS - 1

    for (i in 1 until reserves.size) {
      if (i - lastChasmBin <= Tuning.CHASM_LOOKBACK_BINS) continue
      if (chasmRanges.any { i in it }) continue

      val currentReserve = reserves[i]
      var worstDrop = 0.0
      for (lookback in 1..Tuning.CHASM_LOOKBACK_BINS) {
        val previousIndex = i - lookback
        if (previousIndex >= 0 && reserves[previousIndex] > 0.0) {
          val drop = (currentReserve - reserves[previousIndex]) / reserves[previousIndex]
          worstDrop = min(worstDrop, drop)
        }
      }

      if (worstDrop <= Tuning.CHASM_LIQUIDITY_DROP_THRESHOLD) {
        val severity = chasmSeverity(-worstDrop)
        val width = chasmWidth(severity)
        val endIndex = chasmEndIndex(i, width, reserves.size)
        hazards +=
          Hazard(
            binIndex = i,
            endBinIndex = endIndex,
            type = HazardType.CHASM,
            severity = severity,
            widthDp = width,
            label = "Liquidity chasm",
          )
        chasmRanges += i..endIndex
        lastChasmBin = i
      }
    }
  }

  private fun detectRemovalEventChasms(
    bins: List<ResampledBin>,
    liquidity: List<Pair<Long, Double>>,
    events: List<LiquidityEvent>,
    hazards: MutableList<Hazard>,
    chasmRanges: MutableList<IntRange>,
  ) {
    val orderedEvents = events.sortedWith(compareBy<LiquidityEvent> { it.t }.thenBy { it.kind.ordinal })
    for (event in orderedEvents) {
      if (event.kind != LiquidityEventKind.REMOVE || !event.usd.isFinite() || event.usd <= 0.0) {
        continue
      }
      if (event.t > bins.last().timestamp) continue

      val previousReserve =
        liquidity.lastOrNull { it.first <= event.t }?.second ?: continue
      if (previousReserve <= 0.0) continue

      val removalRatio = event.usd / previousReserve
      if (removalRatio <= Tuning.CHASM_REMOVE_EVENT_THRESHOLD) continue

      val binIndex = findBinForTime(bins, event.t)
      if (chasmRanges.any { binIndex in it }) continue

      val severity = chasmSeverity(removalRatio)
      val width = chasmWidth(severity)
      val endIndex = chasmEndIndex(binIndex, width, bins.size)
      hazards +=
        Hazard(
          binIndex = binIndex,
          endBinIndex = endIndex,
          type = HazardType.CHASM,
          severity = severity,
          widthDp = width,
          label = "Liquidity chasm",
        )
      chasmRanges += binIndex..endIndex
    }
  }

  private fun chasmSeverity(dropRatio: Double): Float =
    ((dropRatio - Tuning.CHASM_SEVERITY_THRESHOLD) / Tuning.CHASM_SEVERITY_RANGE)
      .toFloat()
      .coerceIn(Tuning.MIN_HAZARD_SEVERITY, 1f)

  private fun chasmWidth(severity: Float): Float =
    Tuning.CHASM_MIN_WIDTH_DP +
      severity * (Tuning.CHASM_MAX_WIDTH_DP - Tuning.CHASM_MIN_WIDTH_DP)

  private fun chasmEndIndex(startIndex: Int, widthDp: Float, binCount: Int): Int {
    val binsToFlatten = ceil(widthDp / Tuning.X_STEP_DP).toInt().coerceAtLeast(1)
    return min(binCount - 1, startIndex + binsToFlatten)
  }

  private fun smoothTerrain(
    rawY: FloatArray,
    cliffBins: BooleanArray,
    pumpBins: BooleanArray,
  ): FloatArray {
    val windowWidth = max(1, rawY.size / Tuning.SMOOTHING_DIVISOR)
    val leftReach = (windowWidth - 1) / 2
    val rightReach = windowWidth / 2
    val smoothed = FloatArray(rawY.size)

    for (i in rawY.indices) {
      if (cliffBins[i] || pumpBins[i] || windowWidth == 1) {
        smoothed[i] = rawY[i]
      } else {
        val start = max(0, i - leftReach)
        val end = min(rawY.lastIndex, i + rightReach)
        var sum = 0.0
        var count = 0
        for (j in start..end) {
          sum += rawY[j].toDouble()
          count++
        }
        val average = (sum / count).toFloat()
        smoothed[i] = if (average.isFinite()) average else rawY[i]
      }
    }
    return smoothed
  }

  private fun mapLiquidityToBins(
    bins: List<ResampledBin>,
    sortedLiquidity: List<Pair<Long, Double>>,
  ): DoubleArray {
    val result = DoubleArray(bins.size)
    var liquidityIndex = 0

    for (i in bins.indices) {
      val timestamp = bins[i].timestamp
      while (
        liquidityIndex + 1 < sortedLiquidity.size &&
          sortedLiquidity[liquidityIndex + 1].first <= timestamp
      ) {
        liquidityIndex++
      }
      result[i] = sortedLiquidity[liquidityIndex].second
    }
    return result
  }

  private fun liquiditySeriesStopsEarly(
    bins: List<ResampledBin>,
    sortedLiquidity: List<Pair<Long, Double>>,
  ): Boolean {
    if (sortedLiquidity.isEmpty() || bins.size < 2) return false

    val totalDuration =
      bins.last().timestamp.toDouble() - bins.first().timestamp.toDouble()
    if (totalDuration <= 0.0) return false

    val missingDuration =
      bins.last().timestamp.toDouble() - sortedLiquidity.last().first.toDouble()
    val binDuration = totalDuration / max(1, bins.lastIndex)
    val minimumTail = max(
      binDuration * Tuning.END_OF_LINE_MISSING_BINS,
      totalDuration * Tuning.END_OF_LINE_MISSING_FRACTION,
    )
    return missingDuration > minimumTail
  }

  private fun findBinForTime(bins: List<ResampledBin>, timestamp: Long): Int {
    for (i in bins.indices) {
      if (bins[i].timestamp >= timestamp) return i
    }
    return bins.lastIndex
  }

  private fun median(values: List<Double>): Double {
    if (values.isEmpty()) return 0.0
    val sorted = values.sorted()
    val middle = sorted.size / 2
    return if (sorted.size % 2 == 0) {
      (sorted[middle - 1] + sorted[middle]) / 2.0
    } else {
      sorted[middle]
    }
  }

  private fun computePriceStats(
    bins: List<ResampledBin>,
    binReserves: DoubleArray?,
  ): PriceStats {
    val startPrice = bins.first().close
    val endPrice = bins.last().close
    val returnPct = ((endPrice - startPrice) / startPrice) * 100.0

    var peakPrice = startPrice
    var maxDrawdownPct = 0.0
    var underwaterBins = 0

    for (bin in bins) {
      if (bin.close > peakPrice) peakPrice = bin.close
      val drawdown = ((peakPrice - bin.close) / peakPrice) * 100.0
      maxDrawdownPct = max(maxDrawdownPct, drawdown)
      if (bin.close < startPrice) underwaterBins++
    }

    var worstBinMovePct = 0.0
    var bestBinMovePct = 0.0
    for (i in 1 until bins.size) {
      val previous = bins[i - 1].close
      val current = bins[i].close
      val movePct = ((current - previous) / previous) * 100.0
      worstBinMovePct = min(worstBinMovePct, movePct)
      bestBinMovePct = max(bestBinMovePct, movePct)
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
      daysUnderwaterPct = underwaterBins.toDouble() / bins.size.toDouble() * 100.0,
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
    val canonical = StringBuilder(y.size * 6 + hazards.size * 48 + 128)
    canonical
      .append(assetKey)
      .append('|')
      .append(range.code)
      .append('|')
      .append(formatTenths(xStep))
      .append('|')

    for (i in y.indices) {
      if (i > 0) canonical.append(',')
      canonical.append(formatTenths(y[i]))
    }

    canonical.append('|')
    for (i in hazards.indices) {
      if (i > 0) canonical.append(';')
      val hazard = hazards[i]
      canonical
        .append(hazard.binIndex)
        .append(':')
        .append(hazard.endBinIndex)
        .append(':')
        .append(hazard.type.name)
        .append(':')
        .append(String.format(Locale.US, "%.3f", hazard.severity))
        .append(':')
        .append(formatTenths(hazard.widthDp))
        .append(':')
        .append(hazard.label)
    }

    val digest =
      MessageDigest.getInstance("SHA-256")
        .digest(canonical.toString().toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { byte -> "%02x".format(Locale.US, byte) }
  }

  private fun formatTenths(value: Float): String =
    String.format(Locale.US, "%.1f", value)
}
