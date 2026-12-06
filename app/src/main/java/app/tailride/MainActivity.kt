package app.tailride

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import app.tailride.ui.AppContainer
import app.tailride.ui.MainViewModel
import app.tailride.ui.TailrideApp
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
      statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
    )
    setContent {
      TailrideTheme {
        TailrideApp(viewModel = viewModel)
      }
    }
  }
}
