package app.tailride.core

object TailrideConstants {
  const val COINGECKO_ATTRIBUTION_URL =
    "https://www.coingecko.com/en/api?utm_source=tailride&utm_medium=referral"
  const val GECKOTERMINAL_ATTRIBUTION_URL =
    "https://www.geckoterminal.com?utm_source=tailride&utm_medium=referral"
  const val DEFAULT_COINGECKO_ATTRIBUTION = "Powered by CoinGecko API"
  const val DEFAULT_GECKOTERMINAL_ATTRIBUTION = "On-chain data provided by GeckoTerminal"
  const val COURSE_CACHE_TTL_MS = 15L * 60L * 1000L
  const val MAX_TERRAIN_POINTS = 800
  const val DEFAULT_RIDE_DURATION_SEC = 60
}
