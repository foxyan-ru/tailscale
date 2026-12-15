package app.tailride.ui.theme

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max

/** Trailhead spacing scale from design-tokens.json. */
object TrailheadSpacing {
  val screenX = 16.dp
  val screenTop = 4.dp
  val screenGap = 13.dp

  val pageTop = 40.dp
  val pageX = 24.dp
  val pageBottom = 90.dp

  val cardPadding = 12.dp
  val cardCompact = 10.dp
  val cardTight = 8.dp

  val dockTop = 9.dp
  val dockX = 14.dp
  val dockBottom = 14.dp

  val gapXs = 5.dp
  val gapSm = 7.dp
  val gapMd = 8.dp
  val gapLg = 10.dp
  val gapXl = 13.dp

  val buttonPadding = 14.dp
  val buttonCompact = 11.dp
  val chipX = 8.dp
  val chipY = 5.dp
  val searchX = 13.dp
  val searchY = 11.dp
}

/** Hard, un-blurred offset shadows are the Trailhead signature. */
object TrailheadElevation {
  val cardX = 3.dp
  val cardY = 4.dp
  val searchX = 2.dp
  val searchY = 3.dp
  val button = 4.dp
  val go = 3.dp
  val signX = 2.dp
  val signY = 3.dp
}

/**
 * Draws a hard offset shadow behind the content. Unlike [Modifier.shadow] it is never
 * blurred. Pass the same corner radius as the surface drawn on top; a large radius
 * (999dp) yields a pill or circle.
 */
fun Modifier.hardOffsetShadow(
  color: Color,
  cornerRadius: Dp = TrailheadRadii.button,
  offsetX: Dp = TrailheadElevation.cardX,
  offsetY: Dp = TrailheadElevation.cardY,
): Modifier =
  drawBehind {
    drawRoundRect(
      color = color,
      topLeft = Offset(offsetX.toPx(), offsetY.toPx()),
      size = size,
      cornerRadius = CornerRadius(cornerRadius.toPx()),
    )
  }

/** Dashed ink border used by ghost buttons and map boxes. */
fun Modifier.dashedRoundBorder(
  color: Color,
  width: Dp = 2.dp,
  cornerRadius: Dp = TrailheadRadii.button,
  dash: Dp = 6.dp,
  gap: Dp = 4.dp,
): Modifier =
  drawBehind {
    drawRoundRect(
      color = color,
      size = size,
      cornerRadius = CornerRadius(cornerRadius.toPx()),
      style =
        Stroke(
          width = width.toPx(),
          pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash.toPx(), gap.toPx())),
        ),
    )
  }

/**
 * Extends an interactive element's hit area to at least 44dp without shrinking or
 * scaling its visual content. The content stays centred in the larger target.
 */
fun Modifier.minTouchTarget(minSize: Dp = 44.dp): Modifier =
  layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val minPx = minSize.roundToPx()
    val width = max(placeable.width, minPx)
    val height = max(placeable.height, minPx)
    layout(width, height) {
      placeable.place((width - placeable.width) / 2, (height - placeable.height) / 2)
    }
  }
