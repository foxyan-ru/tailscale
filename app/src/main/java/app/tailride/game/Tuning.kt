package app.tailride.game

// Single tuning file for course generation and game physics constants (no Android imports).
object Tuning {
  // CourseBuilder constants (dp world units; +y is up)
  const val MIN_VALID_CANDLES = 30
  const val MAX_COURSE_BINS = 800
  const val X_STEP_DP = 14f
  const val WORLD_HEIGHT_SCALE_DP = 900.0
  const val LOG_RETURN_AMPLITUDE_FLOOR = 0.25
  const val SMOOTHING_DIVISOR = 120
  const val CLIFF_LANDING_BINS = 4
  const val END_OF_LINE_CHASM_BINS = 8
  // Treat the liquidity feed as stale when it misses 3 bins or 10% of the selected time window.
  const val END_OF_LINE_MISSING_BINS = 3
  const val END_OF_LINE_MISSING_FRACTION = 0.10

  // Hazard thresholds
  const val CLIFF_DROP_THRESHOLD = -0.25
  const val PUMP_RISE_THRESHOLD = 0.40
  const val BOOST_VOLUME_MULTIPLIER = 3.0
  const val BOOST_SEVERITY_DIVISOR = 3.0
  const val MIN_HAZARD_SEVERITY = 0.20f
  const val MUD_SEVERITY_DIVISOR = 50.0f
  const val MUD_MIN_CONSECUTIVE_BINS = 25
  const val MUD_MAX_ABS_CHANGE = 0.002
  const val CHASM_LIQUIDITY_DROP_THRESHOLD = -0.40
  const val CHASM_LOOKBACK_BINS = 3
  const val CHASM_REMOVE_EVENT_THRESHOLD = 0.40
  const val CHASM_SEVERITY_THRESHOLD = 0.40
  const val CHASM_SEVERITY_RANGE = 0.60
  const val CHASM_MIN_WIDTH_DP = 40f
  const val CHASM_MAX_WIDTH_DP = 120f
  const val END_OF_LINE_LIQUIDITY_FLOOR_USD = 500.0
  const val END_OF_LINE_LIQUIDITY_PEAK_RATIO = 0.05

  // Slope clamping
  const val MAX_STANDARD_SLOPE_DEGREES = 65.0
  const val CLIFF_SLOPE_DEGREES = 75.0

  // Checkpoints (fractions of course length)
  val CHECKPOINT_FRACTIONS = doubleArrayOf(0.20, 0.40, 0.60, 0.80)

  // Physics constants (fixed timestep 1/120s, pure Kotlin)
  const val FIXED_DT = 1f / 120f
  const val MAX_SUBSTEPS_PER_FRAME = 6
  const val GRAVITY = 1800f
  const val DIVE_EXTRA_GRAVITY = 2600f
  const val FLOAT_FACTOR = 0.55f
  const val SLOPE_ACCEL_FACTOR = 1.0f
  const val DIVE_SLOPE_BONUS = 1.8f
  const val FRICTION = 0.02f
  const val MUD_FRICTION = 0.25f
  const val BOOST_IMPULSE = 220f
  const val MIN_SPEED = 60f
  const val STALL_SECONDS = 4.0f
  const val ROOKIE_STALL_SECONDS = 8.0f
  const val STALL_PROTECTION_PROGRESS = 0.15f
  const val FLAT_SLOPE_THRESHOLD_DEG = 2.0f
  const val AUTO_PUSH_ACCELERATION = 90f
  const val AUTO_PUSH_SPEED_MARGIN = 12f
  const val CRASH_ANGLE_DEG = 50f
  const val PERFECT_LANDING_DEG = 12f
  const val LANDING_ENERGY_LOSS = 0.05f
  const val START_SPEED = 160f

  // Rider feel & assist tuning
  const val MAX_SPEED = 950f
  const val ROOKIE_CRASH_ANGLE_BONUS_DEG = 10f
  const val ROOKIE_INVULN_SECONDS = 1.5f
  const val TAKEOFF_CLEARANCE_DP = 0.25f
  const val CHASM_FALL_DEPTH_DP = 130f
  const val PERFECT_LANDING_POINTS = 100
  const val PUMP_AIRTIME_BONUS_POINTS = 50
  const val DISTANCE_POINTS_PER_DP = 0.25f
  const val BOOST_COOLDOWN_SECONDS = 0.6f
  const val STALL_MESSAGE = "Out of momentum"
  const val CRASH_MESSAGE = "Ouch. The price fell off a cliff here."
  const val CHASM_MESSAGE = "Ouch. The floor disappeared here."
  const val FINISH_MESSAGE = "Nice ride. You made it through!"
}
