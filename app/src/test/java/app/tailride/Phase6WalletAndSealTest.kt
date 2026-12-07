package app.tailride

import app.tailride.wallet.SealMessageBuilder
import app.tailride.wallet.SeekerConstants
import app.tailride.wallet.SiwsVerifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase6WalletAndSealTest {
  @Test
  fun `seal message has one exact canonical UTF8 representation`() {
    val message =
      SealMessageBuilder.buildMessage(
        courseHash = "0123456789abcdef".repeat(4),
        assetKey = "onchain:solana:DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263",
        rangeCode = "30d",
        survivalBasisPoints = 8_375,
        inputHash = "fedcba9876543210".repeat(4),
        nonceHex = "00112233445566778899aabbccddeeff",
        issuedAtUnix = 1_796_558_400L,
      )

    assertEquals(
      "tailride:v1|0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef|" +
        "onchain:solana:DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263|30d|8375|" +
        "fedcba9876543210fedcba9876543210fedcba9876543210fedcba9876543210|" +
        "00112233445566778899aabbccddeeff|1796558400",
      message,
    )
    assertEquals(message, String(message.toByteArray(Charsets.UTF_8), Charsets.UTF_8))
    assertEquals(64, SealMessageBuilder.sha256Hex(message).length)
  }

  @Test
  fun `seal nonce contains 16 random bytes encoded as lowercase hex`() {
    val nonce = SealMessageBuilder.generateNonceHex()
    assertEquals(32, nonce.length)
    assertTrue(nonce.matches(Regex("[0-9a-f]{32}")))
  }

  @Test
  fun `SIWS fixed Ed25519 vector verifies the expected domain address statement nonce and chain`() {
    val publicKey = hexToBytes("03a107bff3ce10be1d70dd18e74bc09967e4d6309ba50d5f1ddc8664125531b8")
    val signature =
      hexToBytes(
        "88f2df6236fc60f519af8d5833a0e57f3956b79a2aa17ff2d5aee628562f0f0a" +
          "a69c9288c0a473913d3ba24cd7e9c5b2e26136725ac02b075f87531a8204990e",
      )
    val address = "FAe4sisG95oZ42w7buUn5qEE4TAnfTTFPiguZUHmhiF"
    val message =
      """tailride.app wants you to sign in with your Solana account:
$address

Sign in to Tailride

URI: https://tailride.app
Version: 1
Chain ID: solana:devnet
Nonce: 00112233445566778899aabbccddeeff
Issued At: 2026-12-06T12:00:00Z"""

    assertTrue(
      SiwsVerifier.verifySignInResult(
        publicKey32 = publicKey,
        signedMessage = message.toByteArray(Charsets.UTF_8),
        signature64 = signature,
        expectedDomain = "tailride.app",
        expectedNonce = "00112233445566778899aabbccddeeff",
        expectedAddress = address,
        expectedStatement = "Sign in to Tailride",
        expectedUri = "https://tailride.app",
        expectedVersion = "1",
        expectedChain = SeekerConstants.SOLANA_CLUSTER,
      ),
    )
    assertFalse(
      SiwsVerifier.verifySignInResult(
        publicKey32 = publicKey,
        signedMessage = message.toByteArray(Charsets.UTF_8),
        signature64 = signature,
        expectedDomain = "tailride.app",
        expectedNonce = "00112233445566778899aabbccddeeff",
        expectedAddress = address,
        expectedStatement = "Sign in to Tailride",
        expectedUri = "https://tailride.app",
        expectedVersion = "1",
        expectedChain = "solana:mainnet",
      ),
    )
  }

  @Test
  fun `MWA identity uses an absolute dapp uri and a relative icon path`() {
    assertTrue(java.net.URI(SeekerConstants.IDENTITY_URI).isAbsolute)
    assertFalse(java.net.URI(SeekerConstants.IDENTITY_ICON_PATH).isAbsolute)
  }

  private fun hexToBytes(value: String): ByteArray =
    value.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
}
