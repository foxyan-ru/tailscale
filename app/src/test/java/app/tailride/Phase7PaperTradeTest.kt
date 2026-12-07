package app.tailride

import app.tailride.core.PaperPosition
import app.tailride.data.db.PaperPositionEntity
import app.tailride.wallet.PaperTradeMessageBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase7PaperTradeTest {
  @Test
  fun paperMemoIsCompactAndUsesCanonicalFieldOrder() {
    val courseHash = "a".repeat(64)
    val message =
      PaperTradeMessageBuilder.build(
        assetKey = "coin:bitcoin",
        usdAmount = 50.0,
        entryPriceUsd = 100_000.0,
        issuedAtUnix = 1_700_000_000L,
        courseHash = courseHash,
      )

    assertEquals(
      """{"version":1,"type":"paper","assetKey":"coin:bitcoin","usd":50.0,"entryPrice":100000.0,"timestamp":1700000000,"courseHash":"${courseHash}"}""",
      message,
    )
    assertTrue(message.none { it.isWhitespace() })
  }

  @Test
  fun paperMemoRejectsUnsupportedAmountAndInvalidEntryPrice() {
    val courseHash = "b".repeat(64)
    assertThrows(IllegalArgumentException::class.java) {
      PaperTradeMessageBuilder.build("coin:bitcoin", 25.0, 100.0, 1_700_000_000L, courseHash)
    }
    assertThrows(IllegalArgumentException::class.java) {
      PaperTradeMessageBuilder.build("coin:bitcoin", 50.0, 0.0, 1_700_000_000L, courseHash)
    }
  }

  @Test
  fun localPaperPositionPersistsWithoutAnOnchainSignature() {
    val local =
      PaperPosition(
        positionId = "local-position-1",
        assetKey = "coin:bitcoin",
        assetName = "Bitcoin",
        assetSymbol = "BTC",
        usdAmount = 50.0,
        entryPriceUsd = 100_000.0,
        quantity = 0.0005,
        courseHash = "d".repeat(64),
        signature = null,
        createdAtUnix = 1_700_000_001L,
      )

    assertNull(local.explorerUrl)
    val restored = PaperPositionEntity.fromDomain(local).toDomain()
    assertNull(restored.signature)
    assertNull(restored.explorerUrl)
    assertEquals(local.positionId, restored.positionId)
    assertEquals(local.quantity, restored.quantity, 1e-9)
  }

  @Test
  fun paperPositionCalculatesPnlAndPersistsTransactionIdentity() {
    val position =
      PaperPosition(
        positionId = "devnet-signature",
        assetKey = "coin:bitcoin",
        assetName = "Bitcoin",
        assetSymbol = "BTC",
        usdAmount = 50.0,
        entryPriceUsd = 100.0,
        quantity = 0.5,
        courseHash = "c".repeat(64),
        signature = "devnet-signature",
        createdAtUnix = 1_700_000_000L,
        currentPriceUsd = 110.0,
      )

    assertEquals(5.0, position.unrealizedPnlUsd!!, 1e-9)
    assertEquals(10.0, position.unrealizedPnlPct!!, 1e-9)
    assertEquals(
      "https://explorer.solana.com/tx/devnet-signature?cluster=devnet",
      position.explorerUrl,
    )

    val restored = PaperPositionEntity.fromDomain(position).toDomain()
    assertEquals(position.positionId, restored.positionId)
    assertEquals(position.signature, restored.signature)
    assertEquals(position.courseHash, restored.courseHash)
    assertEquals(position.quantity, restored.quantity, 1e-9)
  }
}
