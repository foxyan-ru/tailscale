package app.tailride.game

import app.tailride.core.Course
import app.tailride.core.HazardType
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// Pure Kotlin deterministic terrain query & physics step helpers (zero per-step allocations).
class TerrainLookup(val course: Course) {
  val x: FloatArray = course.x
  val y: FloatArray = course.y
  val size: Int = x.size
  val maxX: Float = if (x.isNotEmpty()) x[x.lastIndex] else 0f

  val chasmStartX: FloatArray
  val chasmEndX: FloatArray
  val chasmRimY: FloatArray

  val isMudBin: BooleanArray = BooleanArray(size)
  val isBoostBin: BooleanArray = BooleanArray(size)
  val isPumpBin: BooleanArray = BooleanArray(size)

  init {
    val chasmStarts = ArrayList<Float>()
    val chasmEnds = ArrayList<Float>()
    val chasmRims = ArrayList<Float>()

    for (h in course.hazards) {
      when (h.type) {
        HazardType.MUD -> {
          val lo = h.binIndex.coerceIn(0, size - 1)
          val hi = h.endBinIndex.coerceIn(lo, size - 1)
          for (i in lo..hi) isMudBin[i] = true
        }
        HazardType.BOOST -> {
          val lo = h.binIndex.coerceIn(0, size - 1)
          val hi = min(size - 1, lo + 1)
          for (i in lo..hi) isBoostBin[i] = true
        }
        HazardType.PUMP -> {
          val lo = h.binIndex.coerceIn(0, size - 1)
          val hi = min(size - 1, lo + 1)
          for (i in lo..hi) isPumpBin[i] = true
        }
        HazardType.CHASM -> {
          val idx = h.binIndex.coerceIn(0, size - 1)
          val sx = x[idx]
          val w = h.widthDp.coerceAtLeast(Tuning.CHASM_MIN_WIDTH_DP)
          // Clamp chasm before final xMax unless it's END_OF_LINE so normal chasms are jumpable
          val ex = min(maxX - Tuning.X_STEP_DP, sx + w)
          if (ex > sx + 1f) {
            chasmStarts += sx
            chasmEnds += ex
            chasmRims += y[idx]
          }
        }
        HazardType.END_OF_LINE -> {
          // Final chasm at the end of the track (if liquidity vanished)
          val idx = h.binIndex.coerceIn(0, size - 1)
          val sx = x[idx]
          val ex = maxX - 1f
          if (ex > sx + 1f) {
            chasmStarts += sx
            chasmEnds += ex
            chasmRims += y[idx]
          }
        }
        HazardType.CLIFF -> Unit
      }
    }

    chasmStartX = chasmStarts.toFloatArray()
    chasmEndX = chasmEnds.toFloatArray()
    chasmRimY = chasmRims.toFloatArray()
  }

  fun binForX(px: Float): Int {
    if (size < 2) return 0
    if (px <= x[0]) return 0
    if (px >= x[size - 1]) return size - 2

    var low = 0
    var high = size - 1
    while (low <= high) {
      val middle = (low + high) ushr 1
      if (x[middle] <= px) {
        low = middle + 1
      } else {
        high = middle - 1
      }
    }
    return high.coerceIn(0, size - 2)
  }

  fun heightAt(px: Float): Float {
    if (size == 0) return 0f
    if (size == 1 || px <= x[0]) return y[0]
    if (px >= maxX) return y[size - 1]
    val i = binForX(px)
    val x0 = x[i]
    val x1 = x[i + 1]
    val dx = x1 - x0
    if (dx <= 0f) return y[i]
    val t = ((px - x0) / dx).coerceIn(0f, 1f)
    return y[i] + (y[i + 1] - y[i]) * t
  }

  fun tangentAngleRadAt(px: Float): Float {
    if (size < 2) return 0f
    val i = binForX(px)
    val dx = x[i + 1] - x[i]
    val dy = y[i + 1] - y[i]
    return atan2(dy, max(0.001f, dx))
  }

  // Returns index of chasm if px is strictly inside a chasm gap, or -1 if solid ground exists.
  fun chasmIndexAt(px: Float): Int {
    for (k in chasmStartX.indices) {
      if (px > chasmStartX[k] && px < chasmEndX[k]) {
        return k
      }
    }
    return -1
  }
}

class RiderSnapshot {
  var px: Float = 0f
  var py: Float = 0f
  var vx: Float = 0f
  var vy: Float = 0f
  var grounded: Boolean = true
  var angleDeg: Float = 0f
  var tick: Int = 0
  var combo: Int = 1
  var points: Int = 0
  var speed: Float = 0f

  fun copyFrom(other: RiderSnapshot) {
    px = other.px
    py = other.py
    vx = other.vx
    vy = other.vy
    grounded = other.grounded
    angleDeg = other.angleDeg
    tick = other.tick
    combo = other.combo
    points = other.points
    speed = other.speed
  }
}

object Physics {

  fun radToDeg(rad: Float): Float = (rad * (180.0 / PI)).toFloat()

  fun angleDiffDeg(aDeg: Float, bDeg: Float): Float {
    var diff = (aDeg - bDeg) % 360f
    if (diff > 180f) diff -= 360f
    if (diff < -180f) diff += 360f
    return if (diff < 0f) -diff else diff
  }

  fun step(
    state: RiderSnapshot,
    terrain: TerrainLookup,
    held: Boolean,
    dt: Float,
    rookieAssist: Boolean,
    rookieInvulnRemaining: Float,
    boostCooldownRemaining: Float,
    outStepFlags: StepOutcome,
  ) {
    outStepFlags.reset()
    val x = state.px
    val y = state.py

    if (state.grounded) {
      val chasmIdx = terrain.chasmIndexAt(x)
      if (chasmIdx >= 0) {
        // Ground vanished beneath the rider (entered a CHASM) -> go airborne!
        state.grounded = false
        stepAirborne(state, terrain, held, dt, rookieAssist, rookieInvulnRemaining, outStepFlags)
        return
      }

      val theta = terrain.tangentAngleRadAt(x)
      val sinT = sin(theta)
      val cosT = cos(theta)
      var speed = hypot(state.vx, state.vy)
      val bin = terrain.binForX(x)

      // Gravity along tangent: downhill is theta < 0 => -sinT > 0 => positive accel
      var slopeAccel = -Tuning.GRAVITY * sinT * Tuning.SLOPE_ACCEL_FACTOR
      if (held && theta < 0f) {
        slopeAccel *= Tuning.DIVE_SLOPE_BONUS
      }

      val activeFriction = if (terrain.isMudBin[bin]) Tuning.MUD_FRICTION else Tuning.FRICTION
      speed += slopeAccel * dt
      speed *= (1f - activeFriction * dt).coerceAtLeast(0f)

      if (terrain.isBoostBin[bin] && boostCooldownRemaining <= 0f) {
        speed += Tuning.BOOST_IMPULSE
        outStepFlags.boostTriggered = true
      }

      speed = speed.coerceIn(0f, Tuning.MAX_SPEED)
      val nextVx = speed * cosT
      val nextVy = speed * sinT

      val nextX = x + nextVx * dt
      val nextFreeG =
        if (held) Tuning.GRAVITY + Tuning.DIVE_EXTRA_GRAVITY else Tuning.GRAVITY * Tuning.FLOAT_FACTOR
      val nextFreeY = y + nextVy * dt - 0.5f * nextFreeG * dt * dt

      val nextChasmIdx = terrain.chasmIndexAt(nextX)
      if (nextChasmIdx >= 0) {
        // Launched across a chasm edge
        state.px = nextX
        state.py = nextFreeY
        state.vx = nextVx
        state.vy = nextVy - nextFreeG * dt
        state.grounded = false
        state.angleDeg = radToDeg(atan2(state.vy, max(1f, state.vx)))
        state.speed = hypot(state.vx, state.vy)
        return
      }

      val nextGroundY = terrain.heightAt(nextX)
      // Natural takeoff when terrain falls away faster than gravity pulls the rider down
      val takeoffThreshold = if (terrain.isPumpBin[bin]) 0.05f else Tuning.TAKEOFF_CLEARANCE_DP
      if (nextFreeY > nextGroundY + takeoffThreshold && speed > Tuning.MIN_SPEED) {
        state.px = nextX
        state.py = nextFreeY
        state.vx = nextVx
        state.vy = nextVy - nextFreeG * dt
        state.grounded = false
        state.angleDeg = radToDeg(atan2(state.vy, max(1f, state.vx)))
        state.speed = hypot(state.vx, state.vy)
      } else {
        state.px = nextX
        state.py = nextGroundY
        val nextTheta = terrain.tangentAngleRadAt(nextX)
        state.vx = speed * cos(nextTheta)
        state.vy = speed * sin(nextTheta)
        state.grounded = true
        state.angleDeg = radToDeg(nextTheta)
        state.speed = speed
      }
    } else {
      stepAirborne(state, terrain, held, dt, rookieAssist, rookieInvulnRemaining, outStepFlags)
    }
  }

  private fun stepAirborne(
    state: RiderSnapshot,
    terrain: TerrainLookup,
    held: Boolean,
    dt: Float,
    rookieAssist: Boolean,
    rookieInvulnRemaining: Float,
    outStepFlags: StepOutcome,
  ) {
    val gravity =
      if (held) Tuning.GRAVITY + Tuning.DIVE_EXTRA_GRAVITY else Tuning.GRAVITY * Tuning.FLOAT_FACTOR

    val prevX = state.px
    val nextVy = state.vy - gravity * dt
    val nextX = prevX + state.vx * dt
    val nextY = state.py + nextVy * dt

    val chasmIdx = terrain.chasmIndexAt(nextX)
    if (chasmIdx >= 0) {
      state.px = nextX
      state.py = nextY
      state.vy = nextVy
      state.grounded = false
      state.angleDeg = radToDeg(atan2(state.vy, max(1f, state.vx)))
      state.speed = hypot(state.vx, state.vy)

      val rimY = terrain.chasmRimY[chasmIdx]
      if (nextY < rimY - Tuning.CHASM_FALL_DEPTH_DP) {
        outStepFlags.fellInChasm = true
      }
      return
    }

    val groundY = terrain.heightAt(nextX)
    val slopeRad = terrain.tangentAngleRadAt(nextX)
    // Ground's vertical velocity at the rider's horizontal speed. Requiring the rider
    // to move down relative to the surface prevents a rising rider from "landing" early.
    val surfaceVy = state.vx * (sin(slopeRad) / max(0.001f, cos(slopeRad)))
    if (nextY <= groundY && nextVy <= surfaceVy) {
      // Landing! Measure angle between velocity vector and terrain tangent
      val velAngleDeg = radToDeg(atan2(nextVy, max(1f, state.vx)))
      val slopeAngleDeg = radToDeg(slopeRad)
      val impactAngleDeg = angleDiffDeg(velAngleDeg, slopeAngleDeg)
      val crashLimit =
        Tuning.CRASH_ANGLE_DEG + (if (rookieAssist) Tuning.ROOKIE_CRASH_ANGLE_BONUS_DEG else 0f)

      if (rookieInvulnRemaining <= 0f && impactAngleDeg > crashLimit) {
        state.px = nextX
        state.py = groundY
        state.vy = nextVy
        state.angleDeg = velAngleDeg
        state.speed = hypot(state.vx, state.vy)
        outStepFlags.crashed = true
      } else if (impactAngleDeg <= Tuning.PERFECT_LANDING_DEG) {
        val landingSpeed = hypot(state.vx, nextVy).coerceIn(Tuning.MIN_SPEED, Tuning.MAX_SPEED)
        state.px = nextX
        state.py = groundY
        state.vx = landingSpeed * cos(slopeRad)
        state.vy = landingSpeed * sin(slopeRad)
        state.grounded = true
        state.angleDeg = slopeAngleDeg
        state.speed = landingSpeed
        outStepFlags.perfectLanding = true
      } else {
        val landingSpeed =
          (hypot(state.vx, nextVy) * (1f - Tuning.LANDING_ENERGY_LOSS)).coerceAtMost(Tuning.MAX_SPEED)
        state.px = nextX
        state.py = groundY
        state.vx = landingSpeed * cos(slopeRad)
        state.vy = landingSpeed * sin(slopeRad)
        state.grounded = true
        state.angleDeg = slopeAngleDeg
        state.speed = landingSpeed
        outStepFlags.normalLanding = true
      }
    } else {
      state.px = nextX
      state.py = nextY
      state.vy = nextVy
      state.grounded = false
      state.angleDeg = radToDeg(atan2(nextVy, max(1f, state.vx)))
      state.speed = hypot(state.vx, state.vy)
    }
  }
}

class StepOutcome {
  var normalLanding: Boolean = false
  var perfectLanding: Boolean = false
  var boostTriggered: Boolean = false
  var crashed: Boolean = false
  var fellInChasm: Boolean = false

  fun reset() {
    normalLanding = false
    perfectLanding = false
    boostTriggered = false
    crashed = false
    fellInChasm = false
  }
}
