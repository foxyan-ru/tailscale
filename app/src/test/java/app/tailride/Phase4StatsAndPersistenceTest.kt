package app.tailride

import app.tailride.core.AssetKind
import app.tailride.core.AssetRef
import app.tailride.core.Course
import app.tailride.core.EndReason
import app.tailride.core.Hazard
import app.tailride.core.HazardType
import app.tailride.core.PriceStats
import app.tailride.core.RideResult
import app.tailride.core.outcomeHeadline
import app.tailride.core.pointCountLabel
import app.tailride.core.RideVerdict
import app.tailride.core.TimeRange
import app.tailride.core.survivalGaugeSweep
import app.tailride.data.db.RideHistoryEntity
import app.tailride.game.Stats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase4StatsAndPersistenceTest {

  private fun dummyCourse(
    binPrices: DoubleArray,
    hazards: List<Hazard> = emptyList(),
  ): Course =
    Course(
      courseId = "test-course",
      assetKey = "coin_test",
      range = TimeRange.D30,
      x = FloatArray(binPrices.size) { it * 14f },
      y = FloatArray(binPrices.size) { 0f },
      hazards = hazards,
      checkpoints = emptyList(),
      stats =
        PriceStats(
          startPrice = binPrices.firstOrNull() ?: 0.0,
          endPrice = binPrices.lastOrNull() ?: 0.0,
          returnPct = 0.0,
          maxDrawdownPct = 0.0,
          daysUnderwaterPct = 0.0,
          worstBinMovePct = 0.0,
          bestBinMovePct = 0.0,
        ),
      courseHash = "hash123",
      binPrices = binPrices,
      binTimestamps = LongArray(binPrices.size) { it * 86_400_000L },
    )

  @Test
  fun `computeRiddenPriceStats evaluates only up to endBinIndex`() {
    // Prices: [100, 120, 90, 95, 10]
    // Ridden through index 3 -> [100, 120, 90, 95]
    // start = 100, end = 95 -> return = -5%
    // peak = 120, trough = 90 -> maxDrawdown = (120 - 90) / 120 = 25%
    // underwater (< 100): 90 and 95 -> 2 / 4 = 50%
    // best move: +20% (100 -> 120)
    // worst move: -25% (120 -> 90)
    // Note: index 4 (price 10) must be ignored!
    val course = dummyCourse(doubleArrayOf(100.0, 120.0, 90.0, 95.0, 10.0))

    val stats = Stats.computeRiddenPriceStats(course, endBinIndex = 3)

    assertEquals(100.0, stats.startPrice, 1e-6)
    assertEquals(95.0, stats.endPrice, 1e-6)
    assertEquals(-5.0, stats.returnPct, 1e-6)
    assertEquals(25.0, stats.maxDrawdownPct, 1e-6)
    assertEquals(10.0, stats.worstFromStartPct, 1e-6)
    assertEquals(50.0, stats.daysUnderwaterPct, 1e-6)
    assertEquals(20.0, stats.bestBinMovePct, 1e-6)
    assertEquals(-25.0, stats.worstBinMovePct, 1e-6)
  }

  @Test
  fun `computeVerdict applies the full-range rug pattern to every ride outcome`() {
    val calmCourse = dummyCourse(doubleArrayOf(100.0, 105.0))
    fun statsWithDd(dd: Double) =
      PriceStats(100.0, 100.0, 0.0, dd, 0.0, 0.0, 0.0)

    assertEquals(
      RideVerdict.SMOOTH_CRUISER,
      Stats.computeVerdict(calmCourse, statsWithDd(14.9), EndReason.FINISHED),
    )
    assertEquals(
      RideVerdict.BUMPY,
      Stats.computeVerdict(calmCourse, statsWithDd(15.0), EndReason.FINISHED),
    )
    assertEquals(
      RideVerdict.BUMPY,
      Stats.computeVerdict(calmCourse, statsWithDd(39.9), EndReason.CRASH),
    )
    assertEquals(
      RideVerdict.ROLLERCOASTER,
      Stats.computeVerdict(calmCourse, statsWithDd(40.0), EndReason.CRASH),
    )
    assertEquals(
      RideVerdict.CLIFF_DIVER,
      Stats.computeVerdict(calmCourse, statsWithDd(70.0), EndReason.CRASH),
    )

    val collapseCourse =
      dummyCourse(
        binPrices = doubleArrayOf(100.0, 50.0, 10.0),
        hazards =
          listOf(
            Hazard(
              binIndex = 2,
              endBinIndex = 2,
              type = HazardType.END_OF_LINE,
              severity = 1f,
              label = "Liquidity collapse",
            ),
          ),
      )

    assertEquals(
      RideVerdict.RUG_SHAPED,
      Stats.computeVerdict(collapseCourse, statsWithDd(30.0), EndReason.CHASM),
    )
    // The full selected range still contains the liquidity-collapse pattern even if the rider crashed earlier.
    assertEquals(
      RideVerdict.RUG_SHAPED,
      Stats.computeVerdict(collapseCourse, statsWithDd(30.0), EndReason.CRASH),
    )
  }

  @Test
  fun `computeHazardRecap tracks liquidity drops and cliff drops accurately`() {
    val chasmsCourse =
      dummyCourse(
        binPrices = DoubleArray(40) { 100.0 },
        hazards =
          listOf(
            Hazard(binIndex = 5, endBinIndex = 7, type = HazardType.CHASM, severity = 0.8f, label = "Drop 1"),
            Hazard(binIndex = 15, endBinIndex = 17, type = HazardType.CHASM, severity = 0.9f, label = "Drop 2"),
            Hazard(binIndex = 36, endBinIndex = 39, type = HazardType.END_OF_LINE, severity = 1f, label = "End"),
          ),
      )

    val partial = Stats.computeHazardRecap(chasmsCourse, endBinIndex = 20, endReason = EndReason.CRASH)
    assertTrue(partial.hasLiquidityDrops)
    assertEquals(3, partial.total)
    assertEquals(2, partial.cleared)

    val finished = Stats.computeHazardRecap(chasmsCourse, endBinIndex = 39, endReason = EndReason.FINISHED)
    assertEquals(3, finished.cleared)

    val cliffCourse =
      dummyCourse(
        binPrices = DoubleArray(30) { 100.0 },
        hazards =
          listOf(
            Hazard(binIndex = 10, endBinIndex = 10, type = HazardType.CLIFF, severity = 0.7f, label = "Cliff"),
          ),
      )
    val cliffRecap = Stats.computeHazardRecap(cliffCourse, endBinIndex = 12, endReason = EndReason.FINISHED)
    assertFalse(cliffRecap.hasLiquidityDrops)
    assertEquals(1, cliffRecap.total)
    assertEquals(1, cliffRecap.cleared)
  }

  @Test
  fun `survival gauge sweep maps and clamps the score`() {
    assertEquals(0f, survivalGaugeSweep(0f), 1e-6f)
    assertEquals(25.2f, survivalGaugeSweep(14f), 1e-6f)
    assertEquals(90f, survivalGaugeSweep(50f), 1e-6f)
    assertEquals(180f, survivalGaugeSweep(100f), 1e-6f)
    assertEquals(0f, survivalGaugeSweep(-12f), 1e-6f)
    assertEquals(180f, survivalGaugeSweep(140f), 1e-6f)
  }

  @Test
  fun `RideHistoryEntity round trip preserves persistence fields`() {
    val original =
      RideResult(
        rideId = "ride-abc-123",
        asset = AssetRef(AssetKind.SOLANA_TOKEN, "vapr", "Vapor Pool", "VAPR"),
        range = TimeRange.D90,
        rookieAssist = false,
        survivalPct = 74,
        verdict = RideVerdict.RUG_SHAPED,
        maxDropPct = 82.5,
        worstFromStartPct = 91.2,
        riddenReturnPct = -44.2,
        daysUnderwaterPct = 61.0,
        bestMovePct = 28.4,
        hazardsCleared = 2,
        hazardsTotal = 3,
        hasLiquidityDrops = true,
        perfectLandings = 4,
        crashes = 1,
        durationSec = 42,
        distanceMeters = 520,
        airtimeSeconds = 6.5f,
        bestCombo = 3,
        points = 1480,
        endReason = EndReason.CHASM,
        endMessage = "Liquidity vanished.",
        inputHash = "in_hash_xyz",
        courseHash = "course_hash_xyz",
        sealedSignature = null,
        completedAtMs = 1_764_806_400_000L,
        isSampleSnapshot = true,
        snapshotDateLabel = "Dec 5, 2026",
        onchainDataPresent = true,
      )

    assertEquals("Dropped at 74%", original.outcomeHeadline())
    assertEquals("Finished the ride", original.copy(endReason = EndReason.FINISHED).outcomeHeadline())
    assertEquals("1 point", pointCountLabel(1))
    assertEquals("0 points", pointCountLabel(0))

    val entity = RideHistoryEntity.fromRideResult(original)
    assertEquals("ride-abc-123", entity.rideId)
    assertEquals("solana_token_vapr", entity.assetKey)
    assertEquals("90d", entity.range)
    assertEquals("course_hash_xyz", entity.courseHash)
    assertEquals("in_hash_xyz", entity.inputHash)
    assertEquals(74, entity.survivalPct)
    assertEquals(1480, entity.points)
    assertEquals("CHASM", entity.endReason)
    assertEquals(1_764_806_400_000L, entity.createdAt)
    assertEquals(91.2, entity.worstFromStartPct!!, 1e-6)
    assertNull(entity.sealedSignature)

    val restored = entity.toRideResult()
    assertEquals(original.rideId, restored.rideId)
    assertEquals(original.asset.assetKey, restored.asset.assetKey)
    assertEquals(original.range, restored.range)
    assertEquals(original.verdict, restored.verdict)
    assertEquals(original.survivalPct, restored.survivalPct)
    assertEquals(original.points, restored.points)
    assertTrue(restored.fullRangeStats)
    assertEquals(original.endReason, restored.endReason)
    assertEquals(original.hazardsCleared, restored.hazardsCleared)
    assertEquals(original.hazardsTotal, restored.hazardsTotal)
    assertEquals(original.hasLiquidityDrops, restored.hasLiquidityDrops)
    assertEquals(original.maxDropPct, restored.maxDropPct, 1e-6)
    assertEquals(original.worstFromStartPct!!, restored.worstFromStartPct!!, 1e-6)
    assertEquals(original.riddenReturnPct, restored.riddenReturnPct, 1e-6)

    val legacyRide = original.copy(worstFromStartPct = null)
    assertNull(RideHistoryEntity.fromRideResult(legacyRide).toRideResult().worstFromStartPct)
    assertEquals(original.daysUnderwaterPct, restored.daysUnderwaterPct, 1e-6)
    assertEquals(original.bestMovePct, restored.bestMovePct, 1e-6)
  }
}
