package app.tailride

import app.tailride.core.TimeRange
import app.tailride.core.WalletResult
import app.tailride.core.WalletState
import app.tailride.ui.theme.assetAccentForKey
import app.tailride.wallet.PendingMwaWalletService
import app.tailride.wallet.PreviewWalletService
import java.io.File
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase1FixtureAndWalletTest {

  private val json = Json { ignoreUnknownKeys = true }

  @Test
  fun `all four synthetic fixture files exist and contain valid candles`() {
    val fixtureNames =
      listOf(
        "calm_gold.json",
        "steady_climber.json",
        "volatile_crash.json",
        "liquidity_collapse.json",
      )
    val baseDir =
      listOf(File("src/main/assets/fixtures"), File("app/src/main/assets/fixtures"))
        .first { it.exists() }

    for (name in fixtureNames) {
      val file = File(baseDir, name)
      assertTrue("Missing fixture $name", file.exists())
      val root = json.parseToJsonElement(file.readText()).jsonObject
      assertTrue(root.containsKey("asset"))
      assertTrue(root.containsKey("snapshotDate"))
      val candles = root["candles"]!!.jsonArray
      assertTrue("Expected >= 20 candles in $name", candles.size >= 20)
    }
  }

  @Test
  fun `preview wallet service connects, signs, and disconnects`() = runTest {
    val wallet = PreviewWalletService()
    assertEquals(WalletState.Disconnected, wallet.state.value)

    val connectResult = wallet.connect()
    assertTrue(connectResult is WalletResult.Success)
    assertTrue(wallet.state.value is WalletState.Connected)

    val sigResult = wallet.signMessage("tailride-test".toByteArray())
    assertTrue(sigResult is WalletResult.Success)
    assertEquals(64, (sigResult as WalletResult.Success).value.size)

    wallet.disconnect()
    assertEquals(WalletState.Disconnected, wallet.state.value)
  }

  @Test
  fun `pending mwa service never simulates signing`() = runTest {
    val wallet = PendingMwaWalletService()
    assertEquals(WalletResult.NoWalletInstalled, wallet.connect())
    assertEquals(WalletResult.NoWalletInstalled, wallet.signMessage(byteArrayOf(1, 2, 3)))
    assertEquals(
      WalletResult.NoWalletInstalled,
      wallet.signAndSendTransaction(byteArrayOf(1, 2, 3), "mainnet-beta"),
    )
  }

  @Test
  fun `asset accent hash is deterministic`() {
    val first = assetAccentForKey("gold_sample_gold")
    val second = assetAccentForKey("gold_sample_gold")
    assertEquals(first, second)
    assertEquals(TimeRange.D30, TimeRange.fromCode("30d"))
  }
}
