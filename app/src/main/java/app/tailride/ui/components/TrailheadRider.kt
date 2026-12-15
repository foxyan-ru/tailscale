package app.tailride.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import app.tailride.ui.theme.LocalReduceMotion
import app.tailride.ui.theme.TailColors
import app.tailride.ui.theme.TrailheadMotion

enum class TrailheadRiderPose { GROUNDED, AIRBORNE, CRASHED }

/**
 * The Trailhead rider redrawn with Compose primitives: scarf, helmet, torso, leg, board
 * and two wheels. Pose and lean are presentation only; ride state comes from RiderSnapshot.
 */
@Composable
fun TrailheadRider(
  modifier: Modifier = Modifier,
  pose: TrailheadRiderPose = TrailheadRiderPose.GROUNDED,
  diving: Boolean = false,
  bodyColor: androidx.compose.ui.graphics.Color = TailColors.tokens.clay,
  boardColor: androidx.compose.ui.graphics.Color = TailColors.tokens.lineStrong,
  animate: Boolean = true,
) {
  val reduceMotion = LocalReduceMotion.current
  val transition = rememberInfiniteTransition(label = "trailhead_rider")
  val bobRaw by
    transition.animateFloat(
      initialValue = 0f,
      targetValue = -2.5f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = TrailheadMotion.BOB_MS),
        repeatMode = RepeatMode.Reverse,
      ),
      label = "rider_bob",
    )
  val flutterRaw by
    transition.animateFloat(
      initialValue = 0f,
      targetValue = -14f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = TrailheadMotion.FLUTTER_MS),
        repeatMode = RepeatMode.Reverse,
      ),
      label = "rider_scarf",
    )
  val bob = if (animate && !reduceMotion) bobRaw else 0f
  val flutter = if (animate && !reduceMotion) flutterRaw else 0f
  val helmet = TailColors.tokens.sun
  val ink = TailColors.tokens.lineStrong
  val scarf = TailColors.tokens.clay

  Canvas(modifier = modifier) {
    val sx = size.width / 58f
    val sy = size.height / 46f
    fun p(x: Float, y: Float) = Offset(x * sx, y * sy)
    val poseRotation =
      when (pose) {
        TrailheadRiderPose.GROUNDED -> 0f
        TrailheadRiderPose.AIRBORNE -> -12f
        TrailheadRiderPose.CRASHED -> 74f
      }

    withTransform({
      rotate(degrees = poseRotation, pivot = Offset(size.width * 0.45f, size.height * 0.72f))
      translate(left = 0f, top = bob * sy)
    }) {
      // Board and wheels
      drawLine(
        color = boardColor,
        start = p(7f, 36f),
        end = p(51f, 34f),
        strokeWidth = 5f * sy,
        cap = StrokeCap.Round,
      )
      drawLine(
        color = helmet,
        start = p(9f, 34f),
        end = p(49f, 32f),
        strokeWidth = 1.5f * sy,
        cap = StrokeCap.Round,
      )
      drawCircle(color = ink, radius = 4.5f * sy, center = p(14f, 40f))
      drawCircle(color = helmet, radius = 2f * sy, center = p(14f, 40f))
      drawCircle(color = ink, radius = 4.5f * sy, center = p(44f, 38f))
      drawCircle(color = helmet, radius = 2f * sy, center = p(44f, 38f))

      // Leg
      drawLine(
        color = bodyColor,
        start = p(28f, 26f),
        end = p(22f, 36f),
        strokeWidth = 3.5f * sy,
        cap = StrokeCap.Round,
      )

      // Torso leans into a dive
      rotate(degrees = if (diving) -20f else 0f, pivot = Offset(28f * sx, 24f * sy)) {
        drawLine(
          color = bodyColor,
          start = p(28f, 26f),
          end = p(23f, 17f),
          strokeWidth = 9f * sy,
          cap = StrokeCap.Round,
        )
      }

      // Extended arm
      drawLine(
        color = bodyColor,
        start = p(27f, 22f),
        end = p(40f, 26f),
        strokeWidth = 3f * sy,
        cap = StrokeCap.Round,
      )

      // Scarf trails behind
      val scarfPath =
        Path().apply {
          moveTo(23f * sx, 17f * sy)
          quadraticTo(16f * sx, (15f + flutter * 0.2f) * sy, 10f * sx, (17f - flutter * 0.3f) * sy)
        }
      drawPath(
        scarfPath,
        color = scarf,
        style = Stroke(width = 5f * sy, cap = StrokeCap.Round),
      )

      // Helmet
      drawCircle(color = helmet, radius = 7f * sy, center = p(34f, 12f))
      drawCircle(
        color = ink,
        radius = 7f * sy,
        center = p(34f, 12f),
        style = Stroke(width = 2f * sy),
      )
    }
  }
}
