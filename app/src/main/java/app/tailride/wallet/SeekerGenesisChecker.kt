package app.tailride.wallet

import app.tailride.data.remote.ApiResult
import app.tailride.data.remote.ProxyApiClient

/**
 * Read-only Seeker Genesis ownership check delegated to the Tailride proxy.
 * The app never calls Solana mainnet RPC for eligibility; the proxy owns that lookup.
 */
class SeekerGenesisChecker(
  private val apiClient: ProxyApiClient,
) {
  suspend fun checkOwnsSeekerGenesisToken(ownerAddressBase58: String): Boolean {
    if (ownerAddressBase58.isBlank()) return false
    return when (val result = apiClient.getSeeker(ownerAddressBase58)) {
      is ApiResult.Success -> result.data.holdsSgt
      ApiResult.Offline,
      ApiResult.RateLimited,
      ApiResult.NotFound,
      is ApiResult.ServerError -> false
    }
  }
}
