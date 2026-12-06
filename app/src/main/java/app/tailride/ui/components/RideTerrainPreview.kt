package app.tailride.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import app.tailride.core.Hazard
import app.tailride.core.HazardType
import app.tailride.ui.theme.BoostAmber
import app.tailride.ui.theme.HazardRed
import app.tailride.ui.theme.MoonLight
import app.tailride.ui.theme.MoonNight
import app.tailride.ui.theme.StarDust7
import app.tailride.ui.theme.StarDust9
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
  modifier: Modifier = Modifier,
) {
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

    fun point(index: Int): Offset {
      val nx = ((x[index] - x[0]) / maxX).coerceIn(0f, 1f)
      val ny = ((y[index] - minY) / spanY).coerceIn(0f, 1f)
      return Offset(padX + nx * width, padTop + (1f - ny) * height)
    }

    val terrain = Path().apply {
      moveTo(padX, baseline)
      lineTo(point(0).x, point(0).y)
      for (i in 1 until count) lineTo(point(i).x, point(i).y)
      lineTo(padX + width, baseline)
      close()
    }
    val ridge = Path().apply {
      moveTo(point(0).x, point(0).y)
      for (i in 1 until count) lineTo(point(i).x, point(i).y)
    }

    drawLine(StarDust7.copy(alpha = 0.42f), Offset(padX, baseline), Offset(padX + width, baseline), strokeWidth = 1.dp.toPx())
    drawPath(terrain, color = accent.copy(alpha = 0.13f))
    drawPath(ridge, color = accent.copy(alpha = 0.96f), style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))

    hazards.forEach { hazard ->
      val marker = point(hazard.binIndex.coerceIn(0, count - 1))
      val tint = when (hazard.type) {
        HazardType.CLIFF, HazardType.CHASM, HazardType.END_OF_LINE -> HazardRed
        HazardType.PUMP -> BoostAmber
        HazardType.BOOST -> TerrainBlue
        HazardType.MUD -> TerrainViolet
      }
      drawCircle(MoonNight, radius = 6.dp.toPx(), center = marker)
      drawCircle(tint, radius = 4.dp.toPx(), center = marker)
      if (hazard.type == HazardType.CLIFF || hazard.type == HazardType.CHASM || hazard.type == HazardType.END_OF_LINE) {
        val flag = Path().apply {
          moveTo(marker.x, marker.y - 8.dp.toPx())
          lineTo(marker.x + 5.dp.toPx(), marker.y + 2.dp.toPx())
          lineTo(marker.x - 5.dp.toPx(), marker.y + 2.dp.toPx())
          close()
        }
        drawPath(flag, tint)
      }
    }

    progressFraction?.let { raw ->
      val index = (raw.coerceIn(0f, 1f) * (count - 1)).toInt()
      val marker = point(index)
      val markerColor = if (crashAtProgress) HazardRed else MoonLight
      drawCircle(MoonNight, radius = 9.dp.toPx(), center = marker)
      drawCircle(markerColor, radius = 6.dp.toPx(), center = marker)
      if (crashAtProgress) {
        drawLine(markerColor, Offset(marker.x - 3.dp.toPx(), marker.y - 3.dp.toPx()), Offset(marker.x + 3.dp.toPx(), marker.y + 3.dp.toPx()), strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
        drawLine(markerColor, Offset(marker.x + 3.dp.toPx(), marker.y - 3.dp.toPx()), Offset(marker.x - 3.dp.toPx(), marker.y + 3.dp.toPx()), strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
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
