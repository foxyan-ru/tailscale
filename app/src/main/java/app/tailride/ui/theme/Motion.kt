package app.tailride.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

/** Trailhead motion tokens from design-tokens.json. */
object TrailheadMotion {
  const val INSTANT_MS = 80
  const val FAST_MS = 120
  const val SHORT_MS = 150
  const val BASE_MS = 180
  const val MEDIUM_MS = 200
  const val TOAST_MS = 250
  const val STAMP_MS = 300
  const val FADE_MS = 400
  const val TICKET_MS = 500
  const val THEME_MS = 350

  const val FLICKER_MS = 1100
  const val BOB_MS = 1600
  const val FLUTTER_MS = 700
  const val PULSE_MS = 1800
  const val DRIFT_MS = 26_000
  const val BIRDFLY_MS = 9000
  const val TWINKLE_MS = 2600
  const val HINT_PULSE_MS = 2000
  const val POP_MS = 300
  const val STAMP_IN_MS = 300

  const val HINT_HIDE_DELAY_MS = 2400L
  const val CHIME_DELAY_MS = 220L

  val BackOut: Easing = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)
  val Standard: Easing = FastOutSlowInEasing
  val Linear: Easing = CubicBezierEasing(0f, 0f, 1f, 1f)
  val EaseInOut: Easing = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

  fun <T> trailTween(durationMs: Int = BASE_MS, easing: Easing = Standard): TweenSpec<T> =
    androidx.compose.animation.core.tween(durationMillis = durationMs, easing = easing)

  fun ticketTween(): TweenSpec<Float> =
    androidx.compose.animation.core.tween(durationMillis = TICKET_MS, easing = BackOut)

  fun stampSpring(): SpringSpec<Float> = spring(dampingRatio = 0.55f, stiffness = 400f)
}

object MotionTokens {
  const val DURATION_FAST_MS = 120
  const val DURATION_BASE_MS = 220
  const val DURATION_SLOW_MS = 400
  const val DURATION_CELEBRATE_MS = 900
  const val DURATION_NUMBER_COUNT_MS = 800
  const val DURATION_CONFETTI_MS = 1400
  const val DURATION_LANDING_SPRING_MS = 160
  const val IDLE_BOB_LIMIT_MS = 5000L

  const val CHIP_STAGGER_MS = 40
  const val MAX_STAGGERED_CHIPS = 6
  const val STAT_CARD_STAGGER_MS = 60

  val ScreenSlideDistance = 16.dp
  const val ButtonPressScale = 0.97f
  const val LandingSquashX = 1.2f
  const val LandingSquashY = 0.8f
  const val MaxCrashShakeDp = 4f

  val ParallaxSpeedRatios = floatArrayOf(0.2f, 0.4f, 0.6f)

  val StandardEasing: Easing = FastOutSlowInEasing

  fun <T> standardTween(durationMs: Int = DURATION_BASE_MS): TweenSpec<T> =
    tween(durationMillis = durationMs, easing = StandardEasing)

  fun <T> fastFadeTween(): TweenSpec<T> =
    tween(durationMillis = DURATION_FAST_MS, easing = StandardEasing)

  fun playfulSpring(): SpringSpec<Float> = spring(dampingRatio = 0.55f, stiffness = 400f)

  fun slideOffsetTween(): TweenSpec<IntOffset> =
    tween(durationMillis = DURATION_BASE_MS, easing = StandardEasing)
}

val LocalReduceMotion = staticCompositionLocalOf { false }

@Composable
fun rememberEffectiveReduceMotion(appToggleEnabled: Boolean): Boolean {
  if (appToggleEnabled) return true
  val context = LocalContext.current
  return isSystemAnimatorDisabled(context)
}

private fun isSystemAnimatorDisabled(context: Context): Boolean {
  return try {
    val scale =
      Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
      )
    scale == 0f
  } catch (_: Exception) {
    false
  }
}
