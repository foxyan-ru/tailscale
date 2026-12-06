package app.tailride

import app.tailride.core.Candle
import app.tailride.core.HazardType
import app.tailride.core.LiquidityEvent
import app.tailride.core.LiquidityEventKind
import app.tailride.core.TimeRange
import app.tailride.game.CourseBuildError
import app.tailride.game.CourseBuildResult
import app.tailride.game.CourseBuilder
import app.tailride.game.Tuning
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.tan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CourseBuilderTest {

  private fun candleAt(index: Int, close: Double, volume: Double = 1000.0): Candle {
    val t = 1_760_000_000_000L + index * 86_400_000L
    return Candle(t = t, o = close, h = close * 1.01, l = close * 0.99, c = close, v = volume)
  }

  @Test
  fun `same input gives the same hash on repeated runs`() {
    val candles =
      (0 until 45).map { i ->
        val price = 100.0 + (i % 5) * 4.0 + i * 0.8
        candleAt(i, price, volume = if (i == 20) 9000.0 else 1000.0)
      }
    val liq = listOf(candles.first().t to 100_000.0, candles.last().t to 95_000.0)

    val first = CourseBuilder.build("coin_btc", TimeRange.D30, candles, liq) as CourseBuildResult.Success
    val second = CourseBuilder.build("coin_btc", TimeRange.D30, candles, liq) as CourseBuildResult.Success

    assertEquals(first.course.courseHash, second.course.courseHash)
    assertEquals(first.course.courseId, second.course.courseId)
    assertEquals(first.course, second.course)
  }

  @Test
  fun `single minus 30 percent bin produces exactly one CLIFF at the right index`() {
    val candles =
      (0 until 40).map { i ->
        val price =
          when {
            i < 15 -> 100.0 + i * 0.5 // gentle steady climb before drop
            i == 15 -> (100.0 + 14 * 0.5) * 0.70 // exact -30% drop in bin 15
            else -> (100.0 + 14 * 0.5) * 0.70 + (i - 15) * 0.4
          }
        candleAt(i, price)
      }

    val result = CourseBuilder.build("coin_test", TimeRange.D30, candles) as CourseBuildResult.Success
    val cliffs = result.course.hazards.filter { it.type == HazardType.CLIFF }

    assertEquals(1, cliffs.size)
    assertEquals(15, cliffs.first().binIndex)
  }

  @Test
  fun `flat series produces MUD and no CLIFF`() {
    val candles =
      (0 until 40).map { i ->
        // Tiny 0.05% oscillation, well under 0.2% per bin
        val price = 100.0 * (1.0 + if (i % 2 == 0) 0.0002 else -0.0002)
        candleAt(i, price)
      }

    val result = CourseBuilder.build("gold_flat", TimeRange.D30, candles) as CourseBuildResult.Success
    val muds = result.course.hazards.filter { it.type == HazardType.MUD }
    val cliffs = result.course.hazards.filter { it.type == HazardType.CLIFF }

    assertTrue("Expected at least one MUD hazard", muds.isNotEmpty())
    assertTrue("Expected no CLIFF hazards", cliffs.isEmpty())
    assertEquals(1, muds.first().binIndex)
    assertEquals(39, muds.first().endBinIndex)
  }

  @Test
  fun `fewer than 30 candles returns an error`() {
    val candles29 = (0 until 29).map { i -> candleAt(i, 100.0 + i) }
    val result = CourseBuilder.build("coin_short", TimeRange.D7, candles29)

    assertTrue(result is CourseBuildResult.Error)
    assertEquals(CourseBuildError.INSUFFICIENT_CANDLES, (result as CourseBuildResult.Error).error)

    // Also test dropping non-positive closes brings valid count below 30
    val withBadCandles = (0 until 32).map { i -> candleAt(i, if (i < 4) 0.0 else 100.0 + i) }
    val filteredResult = CourseBuilder.build("coin_bad", TimeRange.D7, withBadCandles)
    assertTrue(filteredResult is CourseBuildResult.Error)
  }

  @Test
  fun `no y value is NaN or infinite and slopes obey clamping`() {
    // Extreme spikes and drops, plus resampling from 1000 candles down to 800
    val candles =
      (0 until 1000).map { i ->
        val price =
          when {
            i == 250 -> 500.0 // huge pump
            i == 500 -> 10.0 // massive cliff
            i == 501 -> 200.0 // sharp rebound
            else -> 100.0 + (i % 17) * 3.0
          }
        candleAt(i, price, volume = if (i == 100) 25_000.0 else 1000.0)
      }

    val result = CourseBuilder.build("coin_wild", TimeRange.MAX, candles) as CourseBuildResult.Success
    val course = result.course

    assertEquals(Tuning.MAX_COURSE_BINS, course.x.size)
    assertEquals(Tuning.MAX_COURSE_BINS, course.y.size)
    for (i in course.y.indices) {
      assertFalse("y[$i] is NaN", course.y[i].isNaN())
      assertFalse("y[$i] is infinite", course.y[i].isInfinite())
      assertEquals(i * Tuning.X_STEP_DP, course.x[i], 0.001f)
    }

    val cliffBins = course.hazards.filter { it.type == HazardType.CLIFF }.map { it.binIndex }.toSet()
    val maxStandardSlopeRad = Math.toRadians(Tuning.MAX_STANDARD_SLOPE_DEGREES + 0.05)
    val maxStandardDy = Tuning.X_STEP_DP * tan(maxStandardSlopeRad)

    for (i in 1 until course.y.size) {
      if (i !in cliffBins) {
        val dy = abs(course.y[i] - course.y[i - 1])
        assertTrue(
          "Non-cliff slope at $i exceeded 65 deg: dy=$dy max=$maxStandardDy",
          dy <= maxStandardDy,
        )
        val angleDeg = Math.toDegrees(atan2(dy.toDouble(), Tuning.X_STEP_DP.toDouble()))
        assertTrue(angleDeg <= 65.05)
      }
    }
  }

  @Test
  fun `detects pump, boost, chasm, end of line, checkpoints, and unsmoothed price stats`() {
    val candles =
      (0 until 40).map { i ->
        val price =
          when {
            i < 10 -> 100.0
            i == 10 -> 150.0 // +50% -> PUMP
            i < 35 -> 150.0 - (i - 10) * 2.0
            else -> 2.0 // collapsed near zero -> END_OF_LINE
          }
        val vol = if (i == 12) 10_000.0 else 1000.0 // 10x median -> BOOST
        candleAt(i, price, volume = vol)
      }

    val liqSeries =
      listOf(
        candles[0].t to 200_000.0,
        candles[20].t to 200_000.0,
        candles[22].t to 90_000.0, // -55% within 2 bins -> CHASM
        candles[39].t to 200.0, // near zero -> END_OF_LINE
      )
    val events =
      listOf(
        LiquidityEvent(t = candles[28].t, kind = LiquidityEventKind.REMOVE, usd = 50_000.0), // >40% of 90k
      )

    val result =
      CourseBuilder.build("solana_token_test", TimeRange.D30, candles, liqSeries, events)
        as CourseBuildResult.Success
    val types = result.course.hazards.map { it.type }.toSet()

    assertTrue(HazardType.PUMP in types)
    assertTrue(HazardType.BOOST in types)
    assertTrue(HazardType.CHASM in types)
    assertTrue(HazardType.END_OF_LINE in types)
    assertEquals(4, result.course.checkpoints.size)

    // Verify PriceStats came from original series (start 100.0, peak 150.0, end 2.0)
    assertEquals(100.0, result.course.stats.startPrice, 0.001)
    assertEquals(2.0, result.course.stats.endPrice, 0.001)
    assertEquals(-98.0, result.course.stats.returnPct, 0.01)
    assertTrue(result.course.stats.maxDrawdownPct > 98.0)
    assertTrue(result.course.stats.bestBinMovePct >= 49.9)
  }


  @Test
  fun \`cliff uses a 75 degree down-ramp and a flat landing pad\`() {
    val candles =
      (0 until 40).map { i ->
        val price =
          when {
            i < 15 -> 100.0 + i * 0.5
            i == 15 -> (100.0 + 14 * 0.5) * 0.70
            else -> (100.0 + 14 * 0.5) * 0.70 + (i - 15) * 0.4
          }
        candleAt(i, price)
      }

    val course =
      (CourseBuilder.build("coin_cliff", TimeRange.D30, candles) as CourseBuildResult.Success).course
    val cliff = course.hazards.single { it.type == HazardType.CLIFF }

    assertEquals(15, cliff.binIndex)
    assertEquals(19, cliff.endBinIndex)
    val dy = abs(course.y[15] - course.y[14])
    val angle = Math.toDegrees(kotlin.math.atan2(dy.toDouble(), Tuning.X_STEP_DP.toDouble()))
    assertEquals(75.0, angle, 0.05)

    for (i in 16..19) {
      assertEquals("Landing pad should stay level at bin $i", course.y[15], course.y[i], 0.001f)
    }
  }

  @Test
  fun \`liquidity series ending early creates end of line but price collapse alone does not\`() {
    val candles =
      (0 until 40).map { i ->
        val price =
          when {
            i < 39 -> 100.0 - i * 0.7
            else -> 2.0
          }
        candleAt(i, price)
      }

    val priceOnly =
      (CourseBuilder.build("coin_price_only_crash", TimeRange.D30, candles) as CourseBuildResult.Success)
        .course
    assertTrue(priceOnly.hazards.none { it.type == HazardType.END_OF_LINE })

    val liquidity =
      listOf(
        candles[0].t to 100_000.0,
        candles[20].t to 90_000.0,
        candles[30].t to 80_000.0,
      )
    val withEarlyEnd =
      (CourseBuilder.build("coin_early_liquidity_end", TimeRange.D30, candles, liquidity) as CourseBuildResult.Success)
        .course

    val endHazards = withEarlyEnd.hazards.filter { it.type == HazardType.END_OF_LINE }
    assertEquals(1, endHazards.size)
    assertEquals("The end", endHazards.single().label)
  }

  @Test
  fun \`liquidity chasm has bounded width and level terrain through its far edge\`() {
    val candles = (0 until 40).map { i -> candleAt(i, 100.0) }
    val liquidity =
      listOf(
        candles[0].t to 100_000.0,
        candles[10].t to 100_000.0,
        candles[12].t to 50_000.0,
        candles[39].t to 50_000.0,
      )

    val course =
      (CourseBuilder.build("coin_liquidity_chasm", TimeRange.D30, candles, liquidity) as CourseBuildResult.Success)
        .course
    val chasm = course.hazards.single { it.type == HazardType.CHASM }

    assertTrue(chasm.widthDp in 40f..120f)
    for (i in chasm.binIndex..chasm.endBinIndex) {
      assertEquals(course.y[chasm.binIndex], course.y[i], 0.001f)
    }
  }

}
