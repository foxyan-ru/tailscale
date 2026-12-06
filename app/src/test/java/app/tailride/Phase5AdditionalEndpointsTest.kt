package app.tailride

import app.tailride.data.remote.ApiResult
import app.tailride.data.remote.ProxyApiClient
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class Phase5AdditionalEndpointsTest {
  private lateinit var server: MockWebServer

  @Before fun setUp() { server = MockWebServer().also { it.start() } }
  @After fun tearDown() { server.shutdown() }

  @Test
  fun `price seeker quote and not found statuses use their contract routes`() = runTest {
    val api = ProxyApiClient(baseUrl = server.url("/").toString())

    server.enqueue(
      MockResponse().setBody(
        """{"priceUsd":12.5,"asOf":"2026-12-06T12:00:00Z","onchainAttribution":"On-chain data provided by GeckoTerminal"}""",
      ),
    )
    val price = api.getPrice("coin:bitcoin")
    assertTrue(price is ApiResult.Success)
    assertEquals(12.5, (price as ApiResult.Success).data.priceUsd, 1e-9)
    assertEquals(
      "On-chain data provided by GeckoTerminal",
      price.data.onchainAttribution,
    )
    assertTrue(server.takeRequest().path!!.startsWith("/v1/price?key="))

    server.enqueue(MockResponse().setBody("""{"holdsSgt":true}"""))
    val seeker = api.getSeeker("wallet-address")
    assertTrue(seeker is ApiResult.Success)
    assertTrue((seeker as ApiResult.Success).data.holdsSgt)
    assertTrue(server.takeRequest().path!!.startsWith("/v1/seeker?address="))

    server.enqueue(MockResponse().setBody("""{"outAmount":"123456","priceImpactPct":0.12}"""))
    val quote = api.getQuote("coin:bitcoin", 25.0)
    assertTrue(quote is ApiResult.Success)
    assertTrue(server.takeRequest().path!!.startsWith("/v1/quote?key="))

    server.enqueue(MockResponse().setResponseCode(404))
    assertTrue(api.getQuote("coin:missing", 25.0) is ApiResult.NotFound)
  }
}
