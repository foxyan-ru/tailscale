package app.tailride.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

// Corner radii: Trailhead scale. 10dp controls, 16dp compact cards/buttons,
// 18dp passport, 20dp cards/pills, 22dp dock top, 24dp largest sheets.
val TailrideShapes =
  Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp),
  )

object TrailheadRadii {
  val stamp = 4.dp
  val postcardStamp = 3.dp
  val control = 10.dp
  val map = 14.dp
  val button = 16.dp
  val cardCompact = 16.dp
  val passport = 18.dp
  val card = 20.dp
  val pill = 20.dp
  val dockTop = 22.dp
  val sheet = 24.dp
}
