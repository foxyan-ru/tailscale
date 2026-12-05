package app.tailride.wallet

import com.example.BuildConfig

object WalletServiceFactory {
  fun create(): WalletService =
    if (BuildConfig.PREVIEW_WALLET) {
      PreviewWalletService()
    } else {
      PendingMwaWalletService()
    }
}
