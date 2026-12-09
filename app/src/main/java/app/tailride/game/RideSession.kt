package app.tailride.game

import app.tailride.core.Course
import app.tailride.core.EndReason
import java.security.MessageDigest
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

data class InputEvent(
  val tick: Int,
  val held: Boolean,
)

class RideSession(
  val course: Course,
  val rookieAssist: Boolean = true,
) {
  val terrain = TerrainLookup(course)

  private val prevSnapshot = RiderSnapshot()
  private val currSnapshot = RiderSnapshot()
  private val stepOutcome = StepOutcome()

  private val _inputLog = mutableListOf<InputEvent>()
  val inputLog: List<InputEvent>
    get() = _inputLog

  var currentHeld: Boolean = false
    private set

  var isFinished: Boolean = false
    private set

  var endReason: EndReason? = null
    private set

  var endMessage: String? = null
    private set

  var airtimeSeconds: Float = 0f
    private set

  var perfectLandings: Int = 0
    private set

  var bestCombo: Int = 1
    private set

  var crashes: Int = 0
    private set

  var rookieAssistUsed: Boolean = false
    private set

  var rookieInvulnRemaining: Float = 0f
    private set

  var nextCheckpointIdx: Int = 0
    private set

  private var lastCheckpointX: Float = if (course.x.isNotEmpty()) course.x[0] else 0f
  private var boostCooldownRemaining: Float = 0f
  private var stallTimerSeconds: Float = 0f
  private var baseDistancePoints: Int = 0
  private var bonusPoints: Int = 0

  // Transient frame feedback counters read by the Canvas renderer (no list allocations)
  var lastNormalLandingTick: Int = -1
    private set
  var lastPerfectLandingTick: Int = -1
    private set
  var lastBoostTick: Int = -1
    private set
  var lastRookieSaveTick: Int = -1
    private set
  var lastCrashTick: Int = -1
    private set

  init {
    val startX = if (course.x.isNotEmpty()) course.x[0] else 0f
    val startY = terrain.heightAt(startX)
    val startAngleRad = terrain.tangentAngleRadAt(startX)
    currSnapshot.apply {
      px = startX
      py = startY
      vx = Tuning.START_SPEED * cos(startAngleRad)
      vy = Tuning.START_SPEED * sin(startAngleRad)
      grounded = true
      angleDeg = Physics.radToDeg(startAngleRad)
      tick = 0
      combo = 1
      points = 0
      speed = Tuning.START_SPEED
    }
    prevSnapshot.copyFrom(currSnapshot)
  }

  val tick: Int
    get() = currSnapshot.tick

  val inputHash: String
    get() = computeInputHash()

  val courseHash: String
    get() = course.courseHash

  val speed: Float
    get() = currSnapshot.speed

  val angleDeg: Float
    get() = currSnapshot.angleDeg

  val grounded: Boolean
    get() = currSnapshot.grounded

  val combo: Int
    get() = currSnapshot.combo

  val points: Int
    get() = currSnapshot.points

  val distance: Float
    get() = currSnapshot.px.coerceIn(0f, terrain.maxX)

  val survivalPct: Int
    get() {
      if (endReason == EndReason.FINISHED) return 100
      if (terrain.maxX <= 0f) return 0
      return ((currSnapshot.px / terrain.maxX) * 100f).roundToInt().coerceIn(0, 99)
    }

  val durationSeconds: Int
    get() = (currSnapshot.tick * Tuning.FIXED_DT).roundToInt().coerceAtLeast(1)

  fun setHeld(held: Boolean) {
    if (isFinished) return
    if (held != currentHeld) {
      currentHeld = held
      _inputLog += InputEvent(tick = currSnapshot.tick, held = held)
    }
  }

  fun stepFixed() {
    if (isFinished) return

    prevSnapshot.copyFrom(currSnapshot)

    if (rookieInvulnRemaining > 0f) {
      rookieInvulnRemaining = (rookieInvulnRemaining - Tuning.FIXED_DT).coerceAtLeast(0f)
    }
    if (boostCooldownRemaining > 0f) {
      boostCooldownRemaining = (boostCooldownRemaining - Tuning.FIXED_DT).coerceAtLeast(0f)
    }

    Physics.step(
      state = currSnapshot,
      terrain = terrain,
      held = currentHeld,
      dt = Tuning.FIXED_DT,
      rookieAssist = rookieAssist,
      rookieInvulnRemaining = rookieInvulnRemaining,
      boostCooldownRemaining = boostCooldownRemaining,
      outStepFlags = stepOutcome,
    )

    currSnapshot.tick += 1

    if (!currSnapshot.grounded) {
      airtimeSeconds += Tuning.FIXED_DT
    }

    // Update checkpoints
    while (nextCheckpointIdx < course.checkpoints.size) {
      val cpBin = course.checkpoints[nextCheckpointIdx]
      val cpX = course.x.getOrNull(cpBin) ?: break
      if (currSnapshot.px >= cpX) {
        lastCheckpointX = cpX
        nextCheckpointIdx++
      } else {
        break
      }
    }

    if (stepOutcome.boostTriggered) {
      boostCooldownRemaining = Tuning.BOOST_COOLDOWN_SECONDS
      lastBoostTick = currSnapshot.tick
    }

    if (stepOutcome.perfectLanding) {
      perfectLandings++
      currSnapshot.combo += 1
      if (currSnapshot.combo > bestCombo) bestCombo = currSnapshot.combo
      bonusPoints += Tuning.PERFECT_LANDING_POINTS * currSnapshot.combo
      lastPerfectLandingTick = currSnapshot.tick
    } else if (stepOutcome.normalLanding) {
      currSnapshot.combo = 1
      lastNormalLandingTick = currSnapshot.tick
    }

    baseDistancePoints = (currSnapshot.px * Tuning.DISTANCE_POINTS_PER_DP).roundToInt().coerceAtLeast(0)
    currSnapshot.points = baseDistancePoints + bonusPoints

    // Handle crash or chasm fall
    if (stepOutcome.crashed || stepOutcome.fellInChasm) {
      if (rookieAssist && !rookieAssistUsed) {
        rookieAssistUsed = true
        rookieInvulnRemaining = Tuning.ROOKIE_INVULN_SECONDS
        respawnAtCheckpoint()
        lastRookieSaveTick = currSnapshot.tick
      } else {
        crashes++
        isFinished = true
        endReason = if (stepOutcome.fellInChasm) EndReason.CHASM else EndReason.CRASH
        endMessage = if (stepOutcome.fellInChasm) Tuning.CHASM_MESSAGE else Tuning.CRASH_MESSAGE
        lastCrashTick = currSnapshot.tick
        return
      }
    }

    // Check finish line
    if (currSnapshot.px >= terrain.maxX) {
      currSnapshot.px = terrain.maxX
      currSnapshot.py = terrain.heightAt(terrain.maxX)
      isFinished = true
      endReason = EndReason.FINISHED
      endMessage = Tuning.FINISH_MESSAGE
      return
    }

    // Keep the opening section playable: a slow start must never end the ride.
    val progress =
      if (terrain.maxX > 0f) (currSnapshot.px / terrain.maxX).coerceIn(0f, 1f) else 0f
    val currentBin = terrain.binForX(currSnapshot.px)
    val slopeDegrees = abs(Physics.radToDeg(terrain.tangentAngleRadAt(currSnapshot.px)))
    val isMud = terrain.isMudBin.getOrNull(currentBin) == true
    val isFlat = slopeDegrees <= Tuning.FLAT_SLOPE_THRESHOLD_DEG

    // Gentle ground assistance offsets friction on sticky mud, nearly flat terrain,
    // and the protected opening section so a steep start can never trap the ride.
    val inOpening = progress < Tuning.STALL_PROTECTION_PROGRESS
    if (currSnapshot.grounded && currSnapshot.speed < Tuning.MIN_SPEED && (isMud || isFlat || inOpening)) {
      val tangent = terrain.tangentAngleRadAt(currSnapshot.px)
      val targetSpeed = Tuning.MIN_SPEED + Tuning.AUTO_PUSH_SPEED_MARGIN
      val pushedSpeed =
        if (inOpening) {
          // Hold the floor outright: on a steep climb gravity cancels an acceleration ramp.
          targetSpeed.coerceAtLeast(currSnapshot.speed)
        } else {
          (currSnapshot.speed + Tuning.AUTO_PUSH_ACCELERATION * Tuning.FIXED_DT)
            .coerceAtMost(targetSpeed)
        }
      currSnapshot.vx = pushedSpeed * cos(tangent)
      currSnapshot.vy = pushedSpeed * sin(tangent)
      currSnapshot.angleDeg = Physics.radToDeg(tangent)
      currSnapshot.speed = pushedSpeed
    }

    if (progress < Tuning.STALL_PROTECTION_PROGRESS) {
      stallTimerSeconds = 0f
    } else if (currSnapshot.speed < Tuning.MIN_SPEED) {
      stallTimerSeconds += Tuning.FIXED_DT
      val stallLimit = if (rookieAssist) Tuning.ROOKIE_STALL_SECONDS else Tuning.STALL_SECONDS
      if (stallTimerSeconds >= stallLimit) {
        isFinished = true
        endReason = EndReason.STALL
        endMessage = Tuning.STALL_MESSAGE
      }
    } else {
      stallTimerSeconds = 0f
    }
  }

  private fun respawnAtCheckpoint() {
    val rx = lastCheckpointX.coerceIn(0f, maxOf(0f, terrain.maxX - Tuning.X_STEP_DP))
    val ry = terrain.heightAt(rx)
    val rad = terrain.tangentAngleRadAt(rx)
    currSnapshot.px = rx
    currSnapshot.py = ry
    currSnapshot.vx = Tuning.START_SPEED * cos(rad)
    currSnapshot.vy = Tuning.START_SPEED * sin(rad)
    currSnapshot.grounded = true
    currSnapshot.angleDeg = Physics.radToDeg(rad)
    currSnapshot.speed = Tuning.START_SPEED
    currSnapshot.combo = 1
    prevSnapshot.copyFrom(currSnapshot)
    stallTimerSeconds = 0f
  }

  fun readInterpolated(alpha: Float, out: RiderSnapshot) {
    val t = alpha.coerceIn(0f, 1f)
    out.px = prevSnapshot.px + (currSnapshot.px - prevSnapshot.px) * t
    out.py = prevSnapshot.py + (currSnapshot.py - prevSnapshot.py) * t
    out.vx = prevSnapshot.vx + (currSnapshot.vx - prevSnapshot.vx) * t
    out.vy = prevSnapshot.vy + (currSnapshot.vy - prevSnapshot.vy) * t
    out.grounded = currSnapshot.grounded
    out.angleDeg = prevSnapshot.angleDeg + (currSnapshot.angleDeg - prevSnapshot.angleDeg) * t
    out.tick = currSnapshot.tick
    out.combo = currSnapshot.combo
    out.points = currSnapshot.points
    out.speed = prevSnapshot.speed + (currSnapshot.speed - prevSnapshot.speed) * t
  }

  fun computeInputHash(): String {
    val sb = StringBuilder(_inputLog.size * 10)
    for (i in _inputLog.indices) {
      if (i > 0) sb.append(',')
      val ev = _inputLog[i]
      sb.append(ev.tick).append(':').append(if (ev.held) 1 else 0)
    }
    val digest = MessageDigest.getInstance("SHA-256").digest(sb.toString().toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { b -> "%02x".format(Locale.US, b) }
  }
}
