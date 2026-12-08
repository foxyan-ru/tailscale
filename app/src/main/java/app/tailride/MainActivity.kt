package app.tailride

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tailride.data.APPEARANCE_DARK
import app.tailride.data.APPEARANCE_SYSTEM
import app.tailride.ui.AppContainer
import app.tailride.ui.MainViewModel
import app.tailride.ui.TailrideApp
import app.tailride.ui.theme.DarkSystemBars
import app.tailride.ui.theme.TailrideTheme
import com.solana.mobilewalletadapter.clientlib.ActivityResultSender

class MainActivity : ComponentActivity() {

  private val activityResultSender = ActivityResultSender(this)

  private val viewModel: MainViewModel by viewModels {
    MainViewModel.Factory(AppContainer(applicationContext, activityResultSender))
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
    )
    setContent {
      val appearance by viewModel.appearance.collectAsStateWithLifecycle()
      val darkTheme =
        when (appearance) {
          APPEARANCE_DARK -> true
          APPEARANCE_SYSTEM -> isSystemInDarkTheme()
          else -> false
        }
      DarkSystemBars(enabled = darkTheme)
      TailrideTheme(darkTheme = darkTheme) {
        TailrideApp(viewModel = viewModel)
      }
    }
  }
}
