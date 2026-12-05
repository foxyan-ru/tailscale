package app.tailride.wallet

object WalletServiceFactory {
  fun create(): WalletService = PendingMwaWalletService()
}
