package app.tailride

import app.tailride.core.AssetKind
import app.tailride.core.TailrideConstants
import app.tailride.core.TimeRange
import app.tailride.data.CourseLoadResult
import app.tailride.data.ProxyCourseRepository
import app.tailride.data.RemoteState
import app.tailride.data.db.CourseCacheDao
import app.tailride.data.db.CourseCacheEntity
import app.tailride.data.remote.ProxyApiClient
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class Phase5ProxyRepositoryTest {

  private lateinit var server: MockWebServer
  private lateinit var cacheDao: FakeCourseCacheDao
  private var nowMs: Long = 1_764_950_000_000L

  @Before
  fun setUp() {
    server = MockWebServer()
    server.start()
    cacheDao = FakeCourseCacheDao()
  }

  @After
  fun tearDown() {
    server.shutdown()
  }

  private fun createRepo(): ProxyCourseRepository {
    val apiClient = ProxyApiClient(baseUrl = server.url("/").toString())
    return ProxyCourseRepository(
      apiClient = apiClient,
      courseCacheDao = cacheDao,
      clockMs = { nowMs },
    )
  }

  private fun sampleCourseJson(
    key: String = "onchain_sol_bonk",
    kind: String = "onchain",
    name: String = "Bonk Token",
    symbol: String = "BONK",
  ): String {
    val rows =
      (0 until 32).joinToString(",") { i ->
        val t = 1_762_300_800_000L + i * 86_400_000L
        val close = 1.0 + i * 0.02
        "[$t, $close, ${close + 0.05}, ${close - 0.05}, $close, ${10000 + i * 100}]"
      }
    return """
      {
        "asset": {
          "key": "$key",
          "kind": "$kind",
          "name": "$name",
          "symbol": "$symbol",
          "logoUrl": "https://assets.example.com/bonk.png",
          "network": "solana",
          "address": "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263"
        },
        "candles": [$rows],
        "liquidity": [[1762300800000, 120000.0], [1764806400000, 135000.0]],
        "events": null,
        "security": {
          "mintAuthorityActive": false,
          "freezeAuthorityActive": false,
          "top10HolderPct": 22.4,
          "holderCount": 512000,
          "poolAgeDays": 420,
          "liquidityUsd": 135000.0,
          "notes": ["Mint disabled"]
        },
        "fetchedAt": "2026-12-05T12:00:00Z",
        "attribution": "Powered by CoinGecko API",
        "onchainAttribution": "On-chain data provided by GeckoTerminal"
      }
      """.trimIndent()
  }

  @Test
  fun `search parses all four asset kinds and caches course for 15 minutes`() = runTest {
    val repo = createRepo()

    server.enqueue(
      MockResponse()
        .setResponseCode(200)
        .setBody(
          """
          {
            "results": [
              {"key": "coin_bitcoin", "kind": "coin", "name": "Bitcoin", "symbol": "BTC", "logoUrl": null, "network": null, "address": null},
              {"key": "onchain_sol", "kind": "onchain", "name": "Wrapped SOL", "symbol": "SOL", "logoUrl": null, "network": "solana", "address": "So11111111111111111111111111111111111111112"},
              {"key": "stock_nvda", "kind": "stock", "name": "NVIDIA Token", "symbol": "NVDAx", "logoUrl": null, "network": "solana", "address": "NVDA111"},
              {"key": "commodity_xau", "kind": "commodity", "name": "Tether Gold", "symbol": "XAUT", "logoUrl": null, "network": null, "address": null}
            ]
          }
          """.trimIndent(),
        ),
    )

    val searchRes = repo.searchAssets("sol")
    assertTrue(searchRes is RemoteState.Success)
    val results = (searchRes as RemoteState.Success).data
    assertEquals(4, results.size)
    assertEquals(AssetKind.COIN, results[0].kind)
    assertEquals(AssetKind.SOLANA_TOKEN, results[1].kind)
    assertEquals(AssetKind.STOCK_ETF, results[2].kind)
    assertEquals(AssetKind.GOLD, results[3].kind)
    val req = server.takeRequest()
    assertTrue(req.path!!.startsWith("/v1/search?q=sol"))

    // Course fetch + 15-minute Room cache hit
    server.enqueue(MockResponse().setResponseCode(200).setBody(sampleCourseJson()))
    val firstCourse = repo.getCourse("onchain_sol_bonk", TimeRange.D30)
    assertTrue(firstCourse is CourseLoadResult.Success)
    val loaded1 = (firstCourse as CourseLoadResult.Success).loaded
    assertFalse(loaded1.isSavedSnapshot)
    assertTrue(loaded1.onchainDataPresent)
    assertEquals("Powered by CoinGecko API", loaded1.attributionText)
    assertEquals("On-chain data provided by GeckoTerminal", loaded1.onchainAttributionText)
    assertEquals(2, server.requestCount)

    // Advance 5 minutes (< 15 min TTL) -> served from cache without hitting network
    nowMs += 5L * 60L * 1000L
    val cachedCourse = repo.getCourse("onchain_sol_bonk", TimeRange.D30)
    assertTrue(cachedCourse is CourseLoadResult.Success)
    assertFalse((cachedCourse as CourseLoadResult.Success).loaded.isSavedSnapshot)
    assertEquals(2, server.requestCount)
  }

  @Test
  fun `daily endpoint preserves mystery flag and primes course cache`() = runTest {
    val repo = createRepo()
    val embedded = sampleCourseJson(key = "coin_secret", kind = "coin", name = "Secret Coin", symbol = "SCRT")
    server.enqueue(
      MockResponse()
        .setResponseCode(200)
        .setBody(
          """
          {
            "date": "2026-12-05",
            "key": "coin_secret",
            "mystery": true,
            "range": "30d",
            "course": $embedded
          }
          """.trimIndent(),
        ),
    )

    val dailyState = repo.getDailyChallenge()
    assertTrue(dailyState is RemoteState.Success)
    val daily = (dailyState as RemoteState.Success).data
    assertTrue(daily.mystery)
    assertEquals("2026-12-05", daily.date)
    assertEquals(TimeRange.D30, daily.range)

    // Subsequent getCourse uses primed cache without network call
    val courseRes = repo.getCourse("coin_secret", TimeRange.D30, isMystery = true)
    assertTrue(courseRes is CourseLoadResult.Success)
    assertTrue((courseRes as CourseLoadResult.Success).loaded.isMystery)
    assertEquals(1, server.requestCount)
  }

  @Test
  fun `http 429 maps to RateLimited across search and course`() = runTest {
    val repo = createRepo()
    server.enqueue(MockResponse().setResponseCode(429).setBody("Too Many Requests"))
    server.enqueue(MockResponse().setResponseCode(429).setBody("Too Many Requests"))

    assertEquals(RemoteState.RateLimited, repo.searchAssets("btc"))
    assertEquals(CourseLoadResult.RateLimited, repo.getCourse("coin_bitcoin", TimeRange.D30))
  }

  @Test
  fun `malformed JSON maps to ServerError across search and course`() = runTest {
    val repo = createRepo()
    server.enqueue(MockResponse().setResponseCode(200).setBody("{not valid json"))
    server.enqueue(MockResponse().setResponseCode(200).setBody("""{"asset": "broken"}"""))

    assertEquals(RemoteState.ServerError, repo.searchAssets("btc"))
    val courseRes = repo.getCourse("coin_bitcoin", TimeRange.D30)
    assertTrue(courseRes is CourseLoadResult.ServerError)
  }

  @Test
  fun `offline maps to Offline without cache and falls back to Saved snapshot when cached`() = runTest {
    val repo = createRepo()

    // 1. Prime cache
    server.enqueue(MockResponse().setResponseCode(200).setBody(sampleCourseJson(key = "coin_eth", kind = "coin", name = "Ethereum", symbol = "ETH")))
    val initial = repo.getCourse("coin_eth", TimeRange.D30)
    assertTrue(initial is CourseLoadResult.Success)

    // 2. Advance past 15 min TTL and shut down server to simulate offline
    nowMs += TailrideConstants.COURSE_CACHE_TTL_MS + 60_000L
    server.shutdown()

    // Uncached search & uncached course -> Offline
    assertEquals(RemoteState.Offline, repo.searchAssets("eth"))
    assertEquals(CourseLoadResult.Offline, repo.getCourse("coin_uncached", TimeRange.D30))

    // Cached course (even expired >15m) -> offline snapshot fallback with date label
    val fallback = repo.getCourse("coin_eth", TimeRange.D30)
    assertTrue(fallback is CourseLoadResult.Success)
    val loaded = (fallback as CourseLoadResult.Success).loaded
    assertTrue(loaded.isSavedSnapshot)
    assertEquals("2026-12-05", loaded.snapshotDateLabel)
  }

  @Test
  fun `each supported asset category builds a rideable course`() = runTest {
    val repo = createRepo()
    val cases =
      listOf(
        Triple("coin:bitcoin", "coin", AssetKind.COIN),
        Triple("onchain:solana:bonk", "onchain", AssetKind.SOLANA_TOKEN),
        Triple("stock:nvda", "stock", AssetKind.STOCK_ETF),
        Triple("commodity:xaut", "commodity", AssetKind.GOLD),
      )

    for ((key, kind, expectedKind) in cases) {
      var body = sampleCourseJson(
        key = key,
        kind = kind,
        name = "Sample $kind",
        symbol = kind.uppercase(),
      )
      if (kind != "onchain") {
        body = body
          .replace("\"network\": \"solana\"", "\"network\": null")
          .replace(
            "\"address\": \"DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263\"",
            "\"address\": null",
          )
          .replace(
            "\"onchainAttribution\": \"On-chain data provided by GeckoTerminal\"",
            "\"onchainAttribution\": null",
          )
      }

      server.enqueue(MockResponse().setResponseCode(200).setBody(body))
      val result = repo.getCourse(key, TimeRange.D30)
      assertTrue("Expected a playable course for $key", result is CourseLoadResult.Success)
      val loaded = (result as CourseLoadResult.Success).loaded
      assertEquals(expectedKind, loaded.asset.kind)
      assertEquals("Powered by CoinGecko API", loaded.attributionText)
      assertEquals(kind == "onchain", loaded.onchainDataPresent)
    }
    assertEquals(4, server.requestCount)
  }

  private class FakeCourseCacheDao : CourseCacheDao {
    private val store = LinkedHashMap<String, CourseCacheEntity>()

    override suspend fun get(cacheKey: String): CourseCacheEntity? = store[cacheKey]

    override suspend fun upsert(entity: CourseCacheEntity) {
      store[entity.cacheKey] = entity
    }
  }
}
