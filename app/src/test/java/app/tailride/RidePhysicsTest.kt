package app.tailride

import app.tailride.core.Candle
import app.tailride.core.Course
import app.tailride.core.EndReason
import app.tailride.core.Hazard
import app.tailride.core.HazardType
import app.tailride.core.PriceStats
import app.tailride.core.TimeRange
import app.tailride.game.CourseBuildResult
import app.tailride.game.CourseBuilder
import app.tailride.game.InputEvent
import app.tailride.game.RideSession
import app.tailride.game.Tuning
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RidePhysicsTest {

  private fun candleAt(index: Int, close: Double, volume: Double = 1000.0): Candle {
    val t = 1_760_000_000_000L + index * 86_400_000L
    return Candle(t = t, o = close, h = close * 1.02, l = close * 0.98, c = close, v = volume)
  }

  private fun simulate(course: Course, inputScript: List<InputEvent>, rookieAssist: Boolean): RideSession {
    val session = RideSession(course = course, rookieAssist = rookieAssist)
    var scriptIdx = 0
    val maxTicks = 60 * 120 // 60s safety cap
    while (!session.isFinished && session.tick < maxTicks) {
      while (scriptIdx < inputScript.size && inputScript[scriptIdx].tick <= session.tick) {
        session.setHeld(inputScript[scriptIdx].held)
        scriptIdx++
      }
      session.stepFixed()
    }
    return session
  }

  @Test
  fun `determinism - same course and same InputLog give identical final state and points across 5 runs`() {
    val candles =
      (0 until 60).map { i ->
        val wave = 100.0 + kotlin.math.sin(i * 0.35) * 28.0 + i * 0.6
        candleAt(i, wave, volume = if (i == 22) 9000.0 else 1000.0)
      }
    val course = (CourseBuilder.build("coin_wave", TimeRange.D30, candles) as CourseBuildResult.Success).course
    val script =
      listOf(
        InputEvent(0, false),
        InputEvent(60, true),
        InputEvent(180, false),
        InputEvent(320, true),
        InputEvent(420, false),
      )

    val baseline = simulate(course, script, rookieAssist = true)
    val baselineInputHash = baseline.computeInputHash()

    repeat(4) {
      val run = simulate(course, script, rookieAssist = true)
      assertEquals(baseline.tick, run.tick)
      assertEquals(baseline.distance, run.distance, 0.0f)
      assertEquals(baseline.points, run.points)
      assertEquals(baseline.survivalPct, run.survivalPct)
      assertEquals(baseline.perfectLandings, run.perfectLandings)
      assertEquals(baseline.bestCombo, run.bestCombo)
      assertEquals(baseline.endReason, run.endReason)
      assertEquals(baselineInputHash, run.computeInputHash())
      assertEquals(course.courseHash, run.course.courseHash)
    }
  }

  @Test
  fun `flat course never crashes with no input`() {
    val candles = (0 until 40).map { i -> candleAt(i, 100.0) }
    val course = (CourseBuilder.build("gold_flat", TimeRange.D30, candles) as CourseBuildResult.Success).course

    val session = simulate(course, emptyList(), rookieAssist = false)

    assertTrue("Simulation should terminate cleanly", session.isFinished)
    assertEquals(0, session.crashes)
    assertNotEquals(EndReason.CRASH, session.endReason)
    assertNotEquals(EndReason.CHASM, session.endReason)

    // Also verify a smooth flat course without MUD finishes at xMax
    val n = 40
    val smoothFlat =
      Course(
        courseId = "smooth_flat",
        assetKey = "gold_flat",
        range = TimeRange.D30,
        x = FloatArray(n) { it * Tuning.X_STEP_DP },
        y = FloatArray(n) { 0f },
        hazards = emptyList(),
        checkpoints = listOf(8, 16, 24, 32),
        stats = PriceStats(100.0, 100.0, 0.0, 0.0, 0.0, 0.0, 0.0),
        courseHash = "flat_hash",
      )
    val smoothRun = simulate(smoothFlat, emptyList(), rookieAssist = false)
    assertEquals(EndReason.FINISHED, smoothRun.endReason)
    assertEquals(100, smoothRun.survivalPct)
    assertEquals(0, smoothRun.crashes)
  }

  @Test
  fun `course with a very wide chasm ends with endReason CHASM`() {
    val n = 60
    val wideChasm =
      Hazard(
        binIndex = 15,
        endBinIndex = 45,
        type = HazardType.CHASM,
        severity = 1.0f,
        widthDp = 420f, // far wider than jumpable distance at START_SPEED
        label = "Liquidity chasm",
      )
    val course =
      Course(
        courseId = "wide_chasm_course",
        assetKey = "solana_rug",
        range = TimeRange.D30,
        x = FloatArray(n) { it * Tuning.X_STEP_DP },
        y = FloatArray(n) { 0f },
        hazards = listOf(wideChasm),
        checkpoints = listOf(12, 24, 36, 48),
        stats = PriceStats(1.0, 0.1, -90.0, 90.0, 50.0, -50.0, 5.0),
        courseHash = "chasm_hash",
      )

    val session = simulate(course, emptyList(), rookieAssist = false)
    assertTrue(session.isFinished)
    assertEquals(EndReason.CHASM, session.endReason)
    assertTrue(session.crashes >= 1)
  }
}
