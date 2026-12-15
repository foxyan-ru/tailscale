package app.tailride.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.dp
import app.tailride.core.Hazard
import app.tailride.core.HazardType
import app.tailride.ui.theme.BoostAmber
import app.tailride.ui.theme.MoonLight
import app.tailride.ui.theme.MoonNight
import app.tailride.ui.theme.StarDust7
import app.tailride.ui.theme.StarDust9
import app.tailride.ui.theme.TailColors
import app.tailride.ui.theme.TerrainBlue
import app.tailride.ui.theme.TerrainViolet

/** Shared playable terrain silhouette for Garage and ride-history thumbnails. */
@Composable
fun CourseTerrainPreview(
  x: FloatArray,
  y: FloatArray,
  hazards: List<Hazard> = emptyList(),
  accent: Color,
  progressFraction: Float? = null,
  crashAtProgress: Boolean = false,
  checkpoints: List<Int> = emptyList(),
  showStartMarker: Boolean = false,
  showGrain: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val mapInk = TailColors.tokens.lineStrong
  val campClay = TailColors.tokens.clay
  val grainColor = TailColors.tokens.grain
  Canvas(modifier = modifier) {
    val count = minOf(x.size, y.size)
    if (count < 2) return@Canvas
    val padX = 10.dp.toPx()
    val padTop = 12.dp.toPx()
    val padBottom = 9.dp.toPx()
    val width = (size.width - padX * 2f).coerceAtLeast(1f)
    val height = (size.height - padTop - padBottom).coerceAtLeast(1f)
    val maxX = (x[count - 1] - x[0]).coerceAtLeast(1f)
    var minY = Float.POSITIVE_INFINITY
    var maxY = Float.NEGATIVE_INFINITY
    for (i in 0 until count) {
      minY = minOf(minY, y[i])
      maxY = maxOf(maxY, y[i])
    }
    val spanY = (maxY - minY).coerceAtLeast(1f)
    val baseline = size.height - padBottom

    if (showGrain) {
      val step = 14.dp.toPx()
      var gx = step / 2f
      while (gx < size.width) {
        var gy = step / 2f
        while (gy < size.height) {
          drawCircle(grainColor, radius = 1f, center = Offset(gx, gy))
          gy += step
        }
        gx += step
      }
    }

    fun point(index: Int): Offset {
      val nx = ((x[index] - x[0]) / maxX).coerceIn(0f, 1f)
      val ny = ((y[index] - minY) / spanY).coerceIn(0f, 1f)
      return Offset(padX + nx * width, padTop + (1f - ny) * height)
    }

    // Draw a softened mountain ridge rather than a jagged price-chart polyline.
    val ridge = Path().apply {
      val first = point(0)
      moveTo(first.x, first.y)
      for (i in 1 until count) {
        val previous = point(i - 1)
        val current = point(i)
        val midpoint = Offset((previous.x + current.x) * 0.5f, (previous.y + current.y) * 0.5f)
        quadraticTo(previous.x, previous.y, midpoint.x, midpoint.y)
      }
      val last = point(count - 1)
      lineTo(last.x, last.y)
    }
    val terrain = Path().apply {
      addPath(ridge)
      lineTo(padX + width, baseline)
      lineTo(padX, baseline)
      close()
    }
    val contour = Path().apply {
      val first = point(0)
      moveTo(first.x, (first.y + 16.dp.toPx()).coerceAtMost(baseline - 2.dp.toPx()))
      for (i in 1 until count) {
        val previous = point(i - 1)
        val current = point(i)
        val previousY = (previous.y + 16.dp.toPx()).coerceAtMost(baseline - 2.dp.toPx())
        val currentY = (current.y + 16.dp.toPx()).coerceAtMost(baseline - 2.dp.toPx())
        quadraticTo(
          previous.x,
          previousY,
          (previous.x + current.x) * 0.5f,
          (previousY + currentY) * 0.5f,
        )
      }
      val last = point(count - 1)
      lineTo(last.x, (last.y + 16.dp.toPx()).coerceAtMost(baseline - 2.dp.toPx()))
    }

    drawPath(
      terrain,
      brush = androidx.compose.ui.graphics.Brush.verticalGradient(
        colors = listOf(accent.copy(alpha = 0.28f), accent.copy(alpha = 0.035f)),
        startY = padTop,
        endY = baseline,
      ),
    )
    drawPath(contour, color = MoonLight.copy(alpha = 0.10f), style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round))
    drawPath(ridge, color = accent.copy(alpha = 0.24f), style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round))
    if (progressFraction == null) {
      drawPath(ridge, color = accent, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
    } else {
      drawPath(
        ridge,
        color = accent.copy(alpha = 0.38f),
        style =
          Stroke(
            width = 2.dp.toPx(),
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())),
          ),
      )
      val marker = point((progressFraction.coerceIn(0f, 1f) * (count - 1)).toInt())
      clipRect(right = marker.x) {
        drawPath(ridge, color = accent, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
      }
    }

    var lastHazardX = Float.NEGATIVE_INFINITY
    val minHazardGap = 8.dp.toPx()
    hazards.sortedBy { it.binIndex }.forEach { hazard ->
      val marker = point(hazard.binIndex.coerceIn(0, count - 1))
      if (marker.x - lastHazardX < minHazardGap) return@forEach
      lastHazardX = marker.x
      val tint =
        when (hazard.type) {
          HazardType.PUMP -> BoostAmber
          HazardType.BOOST -> TerrainBlue
          HazardType.MUD -> TerrainViolet
          HazardType.CLIFF, HazardType.CHASM, HazardType.END_OF_LINE -> campClay
        }
      val poleTop = marker.y - 9.dp.toPx()
      drawLine(
        tint,
        Offset(marker.x, marker.y),
        Offset(marker.x, poleTop),
        strokeWidth = 1.5.dp.toPx(),
        cap = StrokeCap.Round,
      )
      val flag =
        Path().apply {
          moveTo(marker.x, poleTop)
          lineTo(marker.x + 6.dp.toPx(), poleTop + 3.dp.toPx())
          lineTo(marker.x, poleTop + 6.dp.toPx())
          close()
        }
      drawPath(flag, tint)
    }

    checkpoints.forEach { bin ->
      val marker = point(bin.coerceIn(0, count - 1))
      val poleTop = marker.y - 10.dp.toPx()
      drawLine(
        mapInk,
        Offset(marker.x, marker.y),
        Offset(marker.x, poleTop),
        strokeWidth = 1.5.dp.toPx(),
        cap = StrokeCap.Round,
      )
      val pennant =
        Path().apply {
          moveTo(marker.x, poleTop)
          lineTo(marker.x + 6.dp.toPx(), poleTop + 3.dp.toPx())
          lineTo(marker.x, poleTop + 6.dp.toPx())
          close()
        }
      drawPath(pennant, campClay)
    }

    if (showStartMarker) {
      val start = point(0)
      drawCircle(campClay.copy(alpha = 0.50f), radius = 8.dp.toPx(), center = start)
      drawCircle(MoonNight, radius = 4.dp.toPx(), center = start)
      drawCircle(campClay, radius = 3.dp.toPx(), center = start)
    }

    progressFraction?.let { raw ->
      val index = (raw.coerceIn(0f, 1f) * (count - 1)).toInt()
      val marker = point(index)
      if (crashAtProgress) {
        val arm = 7.dp.toPx()
        drawLine(
          campClay,
          Offset(marker.x - arm, marker.y - arm),
          Offset(marker.x + arm, marker.y + arm),
          strokeWidth = 2.5.dp.toPx(),
          cap = StrokeCap.Round,
        )
        drawLine(
          campClay,
          Offset(marker.x + arm, marker.y - arm),
          Offset(marker.x - arm, marker.y + arm),
          strokeWidth = 2.5.dp.toPx(),
          cap = StrokeCap.Round,
        )
      } else {
        drawCircle(MoonNight, radius = 9.dp.toPx(), center = marker)
        drawCircle(MoonLight, radius = 6.dp.toPx(), center = marker)
      }
    }
  }
}

@Composable
fun DailyRideBackdrop(accent: Color, modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    drawRect(StarDust9)
    val w = size.width
    val h = size.height
    for (index in 0..4) {
      val lift = index * h * 0.075f
      val contour = Path().apply {
        moveTo(-w * 0.08f, h * 0.78f - lift)
        cubicTo(w * 0.18f, h * 0.40f - lift, w * 0.38f, h * 0.98f - lift, w * 0.58f, h * 0.68f - lift)
        cubicTo(w * 0.76f, h * 0.40f - lift, w * 0.94f, h * 0.76f - lift, w * 1.12f, h * 0.46f - lift)
      }
      drawPath(contour, accent.copy(alpha = 0.11f + index * 0.012f), style = Stroke(width = (1.2f + index * 0.25f).dp.toPx(), cap = StrokeCap.Round))
    }
    val route = Path().apply {
      moveTo(w * 0.02f, h * 0.80f)
      cubicTo(w * 0.25f, h * 0.64f, w * 0.34f, h * 0.88f, w * 0.52f, h * 0.70f)
      cubicTo(w * 0.70f, h * 0.52f, w * 0.80f, h * 0.78f, w * 1.03f, h * 0.48f)
    }
    drawPath(route, accent.copy(alpha = 0.60f), style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
    drawCircle(BoostAmber, radius = 4.dp.toPx(), center = Offset(w * 0.72f, h * 0.57f))
    drawCircle(TerrainBlue, radius = 3.dp.toPx(), center = Offset(w * 0.35f, h * 0.80f))
  }
}
