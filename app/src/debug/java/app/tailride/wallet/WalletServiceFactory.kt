package app.tailride.wallet

import android.content.Context
import com.example.BuildConfig
import com.solana.mobilewalletadapter.clientlib.ActivityResultSender
import kotlinx.coroutines.CoroutineScope
import okhttp3.OkHttpClient

object WalletServiceFactory {
  fun create(
    context: Context,
    activityResultSender: ActivityResultSender,
    okHttpClient: OkHttpClient,
    scope: CoroutineScope,
  ): WalletService =
    if (BuildConfig.PREVIEW_WALLET) {
      PreviewWalletService()
    } else {
      MwaWalletService(
        activityResultSender = activityResultSender,
        sessionStore = WalletSessionStore(context),
        seekerChecker = SeekerGenesisChecker(okHttpClient = okHttpClient),
        scope = scope,
      )
    }
}
