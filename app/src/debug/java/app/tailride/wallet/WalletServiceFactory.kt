package app.tailride.wallet

import android.content.Context
import app.tailride.data.remote.ProxyApiClient
import com.example.BuildConfig
import com.solana.mobilewalletadapter.clientlib.ActivityResultSender
import kotlinx.coroutines.CoroutineScope

object WalletServiceFactory {
  fun create(
    context: Context,
    activityResultSender: ActivityResultSender,
    apiClient: ProxyApiClient,
    scope: CoroutineScope,
  ): WalletService =
    if (BuildConfig.PREVIEW_WALLET) {
      PreviewWalletService()
    } else {
      MwaWalletService(
        activityResultSender = activityResultSender,
        sessionStore = WalletSessionStore(context),
        seekerChecker = SeekerGenesisChecker(apiClient = apiClient),
        scope = scope,
      )
    }
}
