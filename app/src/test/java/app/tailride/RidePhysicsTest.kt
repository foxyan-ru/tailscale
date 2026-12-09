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
import app.tailride.game.TerrainLookup
import app.tailride.game.Tuning
import java.security.MessageDigest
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
      assertEquals(baselineInputHash, run.inputHash)
      assertEquals(baseline.inputLog, run.inputLog)
      assertEquals(course.courseHash, run.courseHash)
      val baselineState = app.tailride.game.RiderSnapshot()
      val runState = app.tailride.game.RiderSnapshot()
      baseline.readInterpolated(1f, baselineState)
      run.readInterpolated(1f, runState)
      assertEquals(baselineState.px, runState.px, 0f)
      assertEquals(baselineState.py, runState.py, 0f)
      assertEquals(baselineState.vx, runState.vx, 0f)
      assertEquals(baselineState.vy, runState.vy, 0f)
      assertEquals(baselineState.grounded, runState.grounded)
    }
  }

  @Test
  fun `input hash covers only held state transitions`() {
    val firstCourse =
      Course(
        courseId = "hash_a",
        assetKey = "asset_a",
        range = TimeRange.D30,
        x = floatArrayOf(0f, 10f, 30f),
        y = floatArrayOf(0f, 0f, 0f),
        hazards = emptyList(),
        checkpoints = emptyList(),
        stats = PriceStats(1.0, 1.0, 0.0, 0.0, 0.0, 0.0, 0.0),
        courseHash = "course_hash_a",
      )
    val secondCourse = firstCourse.copy(courseId = "hash_b", assetKey = "asset_b", courseHash = "course_hash_b")
    val first = RideSession(firstCourse, rookieAssist = false)
    val second = RideSession(secondCourse, rookieAssist = false)

    assertTrue(first.inputLog.isEmpty())
    first.setHeld(true)
    second.setHeld(true)
    first.setHeld(true)
    second.setHeld(true)
    first.stepFixed()
    second.stepFixed()
    first.setHeld(false)
    second.setHeld(false)

    assertEquals(listOf(InputEvent(0, true), InputEvent(1, false)), first.inputLog)
    assertEquals(first.inputLog, second.inputLog)
    assertEquals(first.inputHash, second.inputHash)

    val expectedBytes = "0:1,1:0".toByteArray(Charsets.UTF_8)
    val expectedHash =
      MessageDigest.getInstance("SHA-256").digest(expectedBytes)
        .joinToString("") { byte -> "%02x".format(byte) }
    assertEquals(expectedHash, first.inputHash)
    assertEquals("course_hash_a", first.courseHash)
    assertEquals("course_hash_b", second.courseHash)
  }

  @Test
  fun `terrain interpolation supports nonuniform course x coordinates`() {
    val course =
      Course(
        courseId = "irregular_x",
        assetKey = "gold",
        range = TimeRange.D30,
        x = floatArrayOf(0f, 10f, 30f),
        y = floatArrayOf(0f, 10f, 0f),
        hazards = emptyList(),
        checkpoints = emptyList(),
        stats = PriceStats(100.0, 100.0, 0.0, 0.0, 0.0, 0.0, 0.0),
        courseHash = "irregular_x_hash",
      )
    val terrain = TerrainLookup(course)

    assertEquals(1, terrain.binForX(20f))
    assertEquals(5f, terrain.heightAt(20f), 0.0001f)
    assertEquals(kotlin.math.atan2(-10f, 20f), terrain.tangentAngleRadAt(20f), 0.0001f)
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
  fun `steep uphill at the start never traps the ride`() {
    val n = 140
    val risePerBin =
      (Tuning.X_STEP_DP * kotlin.math.tan(Math.toRadians(Tuning.MAX_STANDARD_SLOPE_DEGREES))).toFloat()
    val climbBins = 70
    val course =
      Course(
        courseId = "steep_start",
        assetKey = "steep_start",
        range = TimeRange.D30,
        x = FloatArray(n) { it * Tuning.X_STEP_DP },
        y = FloatArray(n) { i -> minOf(i, climbBins) * risePerBin },
        hazards = emptyList(),
        checkpoints = listOf(28, 56, 84, 112),
        stats = PriceStats(100.0, 140.0, 40.0, 10.0, 20.0, -6.0, 8.0),
        courseHash = "steep_start_hash",
      )

    val session = simulate(course, emptyList(), rookieAssist = false)

    assertTrue("A steep start must not hang the simulation", session.isFinished)
    assertTrue(
      "The rider should climb out of the protected opening instead of wedging at the start",
      session.survivalPct >= (Tuning.STALL_PROTECTION_PROGRESS * 100).toInt(),
    )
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
