package app.tailride.ui.theme

import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * Keeps the status/navigation bar icons readable against the current screen.
 *
 * [enabled] means "the screen behind the bars is dark", so the icons turn light.
 * The previous appearance is restored when the composable leaves the composition,
 * which lets an always-dark game screen override a light app shell and pop back.
 */
@Composable
fun DarkSystemBars(enabled: Boolean) {
  val view = LocalView.current
  if (view.isInEditMode) return
  DisposableEffect(enabled, view) {
    val window = (view.context as? Activity)?.window
    val controller = window?.let { WindowCompat.getInsetsController(it, view) }
    val previousStatus = controller?.isAppearanceLightStatusBars
    val previousNav = controller?.isAppearanceLightNavigationBars
    controller?.isAppearanceLightStatusBars = !enabled
    controller?.isAppearanceLightNavigationBars = !enabled
    onDispose {
      if (controller != null) {
        previousStatus?.let { controller.isAppearanceLightStatusBars = it }
        previousNav?.let { controller.isAppearanceLightNavigationBars = it }
      }
    }
  }
}
